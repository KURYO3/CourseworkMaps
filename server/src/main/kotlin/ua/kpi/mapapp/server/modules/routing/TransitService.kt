package ua.kpi.mapapp.server.modules.routing

import ua.kpi.mapapp.server.config.DatabaseFactory.withJdbcTransaction
import ua.kpi.mapapp.server.plugins.NotFoundException
import ua.kpi.mapapp.server.plugins.ValidationException
import java.sql.Connection
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// За даними PostGIS шукаємо прямі маршрути й маршрути з однією пересадкою.
class TransitService {

    private data class TransitLine(
        val id: String,
        val shortName: String,
        val name: String,
        val vehicleType: String,
        val avgSpeedMps: Double,
        val headwaySeconds: Int
    )

    private data class TransitStop(
        val id: String,
        val name: String,
        val lat: Double,
        val lon: Double,
        val transferGroup: String?
    )

    private data class NearbyStop(
        val stop: TransitStop,
        val walkDistanceMeters: Int
    )

    private data class TransitCandidate(
        val signature: String,
        val route: RouteDto
    )

    companion object {
        private const val MAX_WALK_RADIUS_METERS = 3500.0
        private const val WALK_SPEED_MPS = 1.35
        private const val WALK_DETOUR_FACTOR = 1.25
        private const val STOP_DWELL_SECONDS = 25
        private const val TRANSFER_SECONDS = 180
        private const val EARTH_RADIUS_METERS = 6_371_000.0
    }

    suspend fun calculateTransitRoutes(request: TransitRouteRequest): TransitRoutesResponse {
        if (request.startLat !in -90.0..90.0 || request.startLon !in -180.0..180.0 ||
            request.endLat !in -90.0..90.0 || request.endLon !in -180.0..180.0
        ) {
            throw ValidationException("Неправильні координати маршруту")
        }
        if (request.startLat == request.endLat && request.startLon == request.endLon) {
            throw ValidationException("Початкова та кінцева точки збігаються")
        }

        val maxResults = (1 + request.maxAlternates.coerceIn(0, 3))

        val routes = withJdbcTransaction { conn ->
            val startStops = findNearestStops(conn, request.startLat, request.startLon)
            val endStops = findNearestStops(conn, request.endLat, request.endLon)

            if (startStops.isEmpty() || endStops.isEmpty()) {
                throw NotFoundException("Поблизу обраних точок немає зупинок громадського транспорту")
            }

            val lines = loadLines(conn)
            val stopsById = loadStops(conn)
            val lineStopOrders = loadLineStopOrders(conn)

            val candidates = mutableListOf<TransitCandidate>()

            for (s in startStops) {
                for (e in endStops) {
                    if (s.stop.id == e.stop.id) continue
                    for ((lineId, orderedStopIds) in lineStopOrders) {
                        val iStart = orderedStopIds.indexOf(s.stop.id)
                        val iEnd = orderedStopIds.indexOf(e.stop.id)
                        if (iStart < 0 || iEnd < 0 || iStart == iEnd) continue

                        val line = lines[lineId] ?: continue
                        val rideStops = sliceStops(orderedStopIds, iStart, iEnd, stopsById)
                        val route = buildDirectRoute(request, s, e, line, rideStops)
                        candidates.add(TransitCandidate(signature = line.id, route = route))
                    }
                }
            }

            // Пересадка можлива на спільній зупинці або в межах одного пересадкового вузла.
            for (s in startStops) {
                for ((line1Id, stops1) in lineStopOrders) {
                    val iStart = stops1.indexOf(s.stop.id)
                    if (iStart < 0) continue
                    val line1 = lines[line1Id] ?: continue

                    for (e in endStops) {
                        for ((line2Id, stops2) in lineStopOrders) {
                            if (line1Id == line2Id) continue
                            val iEnd = stops2.indexOf(e.stop.id)
                            if (iEnd < 0) continue
                            val line2 = lines[line2Id] ?: continue

                            val transferPair = findBestTransfer(stops1, iStart, stops2, iEnd, stopsById) ?: continue
                            val (idx1, idx2) = transferPair
                            if (idx1 == iStart || idx2 == iEnd) continue

                            val leg1 = sliceStops(stops1, iStart, idx1, stopsById)
                            val leg2 = sliceStops(stops2, idx2, iEnd, stopsById)
                            val route = buildTransferRoute(request, s, e, line1, leg1, line2, leg2)
                            candidates.add(
                                TransitCandidate(
                                    signature = "${line1.id}->${line2.id}",
                                    route = route
                                )
                            )
                        }
                    }
                }
            }

            if (candidates.isEmpty()) {
                throw NotFoundException("Не вдалося знайти маршрут громадським транспортом")
            }

            // Для кожної комбінації ліній залишаємо найшвидший маршрут.
            candidates
                .groupBy { it.signature }
                .values
                .map { group -> group.minBy { it.route.durationSeconds } }
                .sortedBy { it.route.durationSeconds }
                .take(maxResults)
                .map { it.route }
        }

        return TransitRoutesResponse(routes = routes)
    }

    private fun findNearestStops(conn: Connection, lat: Double, lon: Double): List<NearbyStop> {
        val sql = """
            SELECT id, name, latitude, longitude, transfer_group,
                   ST_Distance(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS dist_m
            FROM transit_stops
            WHERE ST_DWithin(location, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
            ORDER BY dist_m ASC
            LIMIT 6
        """.trimIndent()

        return conn.prepareStatement(sql).use { stmt ->
            stmt.setDouble(1, lon)
            stmt.setDouble(2, lat)
            stmt.setDouble(3, lon)
            stmt.setDouble(4, lat)
            stmt.setDouble(5, MAX_WALK_RADIUS_METERS)
            stmt.executeQuery().use { rs ->
                buildList {
                    while (rs.next()) {
                        val rawDist = rs.getDouble("dist_m")
                        add(
                            NearbyStop(
                                stop = TransitStop(
                                    id = rs.getString("id"),
                                    name = rs.getString("name"),
                                    lat = rs.getDouble("latitude"),
                                    lon = rs.getDouble("longitude"),
                                    transferGroup = rs.getString("transfer_group")
                                ),
                                walkDistanceMeters = (rawDist * WALK_DETOUR_FACTOR).toInt().coerceAtLeast(20)
                            )
                        )
                    }
                }
            }
        }
    }

    private fun loadLines(conn: Connection): Map<String, TransitLine> =
        conn.prepareStatement("SELECT * FROM transit_lines").use { stmt ->
            stmt.executeQuery().use { rs ->
                buildMap {
                    while (rs.next()) {
                        val line = TransitLine(
                            id = rs.getString("id"),
                            shortName = rs.getString("short_name"),
                            name = rs.getString("name"),
                            vehicleType = rs.getString("vehicle_type"),
                            avgSpeedMps = rs.getDouble("avg_speed_mps"),
                            headwaySeconds = rs.getInt("headway_seconds")
                        )
                        put(line.id, line)
                    }
                }
            }
        }

    private fun loadStops(conn: Connection): Map<String, TransitStop> =
        conn.prepareStatement("SELECT id, name, latitude, longitude, transfer_group FROM transit_stops").use { stmt ->
            stmt.executeQuery().use { rs ->
                buildMap {
                    while (rs.next()) {
                        val stop = TransitStop(
                            id = rs.getString("id"),
                            name = rs.getString("name"),
                            lat = rs.getDouble("latitude"),
                            lon = rs.getDouble("longitude"),
                            transferGroup = rs.getString("transfer_group")
                        )
                        put(stop.id, stop)
                    }
                }
            }
        }

    private fun loadLineStopOrders(conn: Connection): Map<String, List<String>> {
        val grouped = linkedMapOf<String, MutableList<String>>()
        conn.prepareStatement(
            "SELECT line_id, stop_id FROM transit_line_stops ORDER BY line_id, stop_order ASC"
        ).use { stmt ->
            stmt.executeQuery().use { rs ->
                while (rs.next()) {
                    grouped.getOrPut(rs.getString("line_id")) { mutableListOf() }
                        .add(rs.getString("stop_id"))
                }
            }
        }
        return grouped
    }

    private fun findBestTransfer(
        stops1: List<String>,
        iStart: Int,
        stops2: List<String>,
        iEnd: Int,
        stopsById: Map<String, TransitStop>
    ): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var bestScore = Int.MAX_VALUE

        for (i in stops1.indices) {
            val s1 = stopsById[stops1[i]] ?: continue
            for (j in stops2.indices) {
                val s2 = stopsById[stops2[j]] ?: continue
                val sameStop = s1.id == s2.id
                val sameHub = s1.transferGroup != null && s1.transferGroup == s2.transferGroup
                if (sameStop || sameHub) {
                    val hops = abs(i - iStart) + abs(j - iEnd)
                    if (hops < bestScore) {
                        bestScore = hops
                        best = i to j
                    }
                }
            }
        }
        return best
    }

    private fun sliceStops(
        orderedStopIds: List<String>,
        fromIdx: Int,
        toIdx: Int,
        stopsById: Map<String, TransitStop>
    ): List<TransitStop> {
        val range = if (fromIdx <= toIdx) (fromIdx..toIdx).toList() else (fromIdx downTo toIdx).toList()
        return range.mapNotNull { stopsById[orderedStopIds[it]] }
    }

    private fun buildDirectRoute(
        request: TransitRouteRequest,
        startNear: NearbyStop,
        endNear: NearbyStop,
        line: TransitLine,
        rideStops: List<TransitStop>
    ): RouteDto {
        val startCoord = CoordinatesDto(request.startLat, request.startLon)
        val endCoord = CoordinatesDto(request.endLat, request.endLon)

        val polyline = buildList {
            add(startCoord)
            rideStops.forEach { add(CoordinatesDto(it.lat, it.lon)) }
            add(endCoord)
        }

        val walkStartDist = startNear.walkDistanceMeters
        val walkStartDur = (walkStartDist / WALK_SPEED_MPS).toInt().coerceAtLeast(30)
        val rideDist = pathDistanceMeters(rideStops)
        val stopsCount = (rideStops.size - 1).coerceAtLeast(1)
        val rideDur = (rideDist / line.avgSpeedMps).toInt() + stopsCount * STOP_DWELL_SECONDS + line.headwaySeconds / 2
        val walkEndDist = endNear.walkDistanceMeters
        val walkEndDur = (walkEndDist / WALK_SPEED_MPS).toInt().coerceAtLeast(30)

        val rideBeginIdx = 1
        val rideEndIdx = polyline.lastIndex - 1

        val maneuvers = listOf(
            ManeuverDto(
                type = 1,
                instruction = "Пройдіть до зупинки «${startNear.stop.name}»",
                distanceMetres = walkStartDist,
                durationSeconds = walkStartDur,
                beginShapeIndex = 0,
                endShapeIndex = rideBeginIdx
            ),
            ManeuverDto(
                type = 2,
                instruction = "${line.shortName}: їдьте до зупинки «${endNear.stop.name}» ($stopsCount зуп.)",
                distanceMetres = rideDist,
                durationSeconds = rideDur,
                beginShapeIndex = rideBeginIdx,
                endShapeIndex = rideEndIdx
            ),
            ManeuverDto(
                type = 4,
                instruction = "Вийдіть на зупинці «${endNear.stop.name}» і пройдіть до пункту призначення",
                distanceMetres = walkEndDist,
                durationSeconds = walkEndDur,
                beginShapeIndex = rideEndIdx,
                endShapeIndex = polyline.lastIndex
            )
        )

        return RouteDto(
            id = UUID.randomUUID().toString(),
            startName = request.startName,
            endName = request.endName,
            startCoordinates = startCoord,
            endCoordinates = endCoord,
            transportMode = "PUBLIC_TRANSPORT",
            distanceMetres = walkStartDist + rideDist + walkEndDist,
            durationSeconds = walkStartDur + rideDur + walkEndDur,
            polyline = polyline,
            maneuvers = maneuvers,
            isFavorite = false,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun buildTransferRoute(
        request: TransitRouteRequest,
        startNear: NearbyStop,
        endNear: NearbyStop,
        line1: TransitLine,
        leg1: List<TransitStop>,
        line2: TransitLine,
        leg2: List<TransitStop>
    ): RouteDto {
        val startCoord = CoordinatesDto(request.startLat, request.startLon)
        val endCoord = CoordinatesDto(request.endLat, request.endLon)

        val polyline = mutableListOf<CoordinatesDto>()
        polyline.add(startCoord)
        val leg1StartIdx = polyline.size
        leg1.forEach { polyline.add(CoordinatesDto(it.lat, it.lon)) }
        val leg1EndIdx = polyline.lastIndex
        val leg2StartIdx = polyline.size
        leg2.forEach { polyline.add(CoordinatesDto(it.lat, it.lon)) }
        val leg2EndIdx = polyline.lastIndex
        polyline.add(endCoord)

        val walkStartDist = startNear.walkDistanceMeters
        val walkStartDur = (walkStartDist / WALK_SPEED_MPS).toInt().coerceAtLeast(30)

        val ride1Dist = pathDistanceMeters(leg1)
        val stops1Count = (leg1.size - 1).coerceAtLeast(1)
        val ride1Dur = (ride1Dist / line1.avgSpeedMps).toInt() + stops1Count * STOP_DWELL_SECONDS + line1.headwaySeconds / 2

        val transferDist = haversineMeters(leg1.last().lat, leg1.last().lon, leg2.first().lat, leg2.first().lon)
            .toInt().coerceAtLeast(80)
        val transferDur = TRANSFER_SECONDS + line2.headwaySeconds / 2

        val ride2Dist = pathDistanceMeters(leg2)
        val stops2Count = (leg2.size - 1).coerceAtLeast(1)
        val ride2Dur = (ride2Dist / line2.avgSpeedMps).toInt() + stops2Count * STOP_DWELL_SECONDS

        val walkEndDist = endNear.walkDistanceMeters
        val walkEndDur = (walkEndDist / WALK_SPEED_MPS).toInt().coerceAtLeast(30)

        val maneuvers = listOf(
            ManeuverDto(
                type = 1,
                instruction = "Пройдіть до зупинки «${startNear.stop.name}»",
                distanceMetres = walkStartDist,
                durationSeconds = walkStartDur,
                beginShapeIndex = 0,
                endShapeIndex = leg1StartIdx
            ),
            ManeuverDto(
                type = 2,
                instruction = "${line1.shortName}: їдьте до зупинки «${leg1.last().name}» ($stops1Count зуп.)",
                distanceMetres = ride1Dist,
                durationSeconds = ride1Dur,
                beginShapeIndex = leg1StartIdx,
                endShapeIndex = leg1EndIdx
            ),
            ManeuverDto(
                type = 3,
                instruction = "Для пересадки перейдіть на зупинку «${leg2.first().name}» (${line2.shortName})",
                distanceMetres = transferDist,
                durationSeconds = transferDur,
                beginShapeIndex = leg1EndIdx,
                endShapeIndex = leg2StartIdx
            ),
            ManeuverDto(
                type = 2,
                instruction = "${line2.shortName}: їдьте до зупинки «${endNear.stop.name}» ($stops2Count зуп.)",
                distanceMetres = ride2Dist,
                durationSeconds = ride2Dur,
                beginShapeIndex = leg2StartIdx,
                endShapeIndex = leg2EndIdx
            ),
            ManeuverDto(
                type = 4,
                instruction = "Вийдіть на зупинці «${endNear.stop.name}» і пройдіть до пункту призначення",
                distanceMetres = walkEndDist,
                durationSeconds = walkEndDur,
                beginShapeIndex = leg2EndIdx,
                endShapeIndex = polyline.lastIndex
            )
        )

        return RouteDto(
            id = UUID.randomUUID().toString(),
            startName = request.startName,
            endName = request.endName,
            startCoordinates = startCoord,
            endCoordinates = endCoord,
            transportMode = "PUBLIC_TRANSPORT",
            distanceMetres = walkStartDist + ride1Dist + transferDist + ride2Dist + walkEndDist,
            durationSeconds = walkStartDur + ride1Dur + transferDur + ride2Dur + walkEndDur,
            polyline = polyline,
            maneuvers = maneuvers,
            isFavorite = false,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun pathDistanceMeters(stops: List<TransitStop>): Int {
        if (stops.size < 2) return 0
        var total = 0.0
        for (i in 0 until stops.lastIndex) {
            total += haversineMeters(stops[i].lat, stops[i].lon, stops[i + 1].lat, stops[i + 1].lon)
        }
        return (total * 1.12).toInt().coerceAtLeast(100)
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * atan2(sqrt(a), sqrt(1 - a))
    }
}
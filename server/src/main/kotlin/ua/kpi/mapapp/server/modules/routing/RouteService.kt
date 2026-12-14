package ua.kpi.mapapp.server.modules.routing

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.kpi.mapapp.server.config.DatabaseFactory.withJdbcTransaction
import ua.kpi.mapapp.server.plugins.ForbiddenException
import ua.kpi.mapapp.server.plugins.NotFoundException
import ua.kpi.mapapp.server.plugins.ValidationException
import java.sql.ResultSet
import java.sql.Types
import java.util.Locale
import java.util.UUID

class RouteService {

    private val json = Json { ignoreUnknownKeys = true }
    private val allowedModes = setOf("AUTO", "PEDESTRIAN", "BICYCLE", "PUBLIC_TRANSPORT")

    suspend fun listRoutes(userId: Long, favoriteOnly: Boolean): List<RouteDto> =
        withJdbcTransaction { conn ->
            val sql = if (favoriteOnly) {
                "SELECT * FROM routes WHERE user_id = ? AND is_favorite = TRUE ORDER BY timestamp DESC"
            } else {
                "SELECT * FROM routes WHERE user_id = ? ORDER BY timestamp DESC LIMIT 20"
            }

            conn.prepareStatement(sql).use { stmt ->
                stmt.setLong(1, userId)
                stmt.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) add(rs.toRouteDto())
                    }
                }
            }
        }

    suspend fun saveRoute(userId: Long, request: SaveRouteRequest): RouteDto {
        val mode = request.transportMode.uppercase().takeIf { it in allowedModes }
            ?: throw ValidationException("Невідомий спосіб пересування")
        validateCoords(request.startCoordinates)
        validateCoords(request.endCoordinates)
        if (request.distanceMetres < 0 || request.durationSeconds < 0) {
            throw ValidationException("Відстань і тривалість маршруту не можуть бути від'ємними")
        }

        val id = request.id?.trim()?.takeIf { it.isNotBlank() && it.length <= 64 }
            ?: UUID.randomUUID().toString()
        val now = request.timestamp ?: System.currentTimeMillis()
        val polylineJson = json.encodeToString(request.polyline)
        val maneuversJson = json.encodeToString(request.maneuvers)
        val linestringWkt = buildLinestringWkt(request.polyline)

        withJdbcTransaction { conn ->
            val existingOwner = conn.prepareStatement("SELECT user_id FROM routes WHERE id = ?").use { stmt ->
                stmt.setString(1, id)
                stmt.executeQuery().use { rs -> if (rs.next()) rs.getLong("user_id") else null }
            }
            if (existingOwner != null && existingOwner != userId) {
                throw ForbiddenException("Немає доступу до цього маршруту")
            }

            val sql = """
                INSERT INTO routes (
                    id, user_id, start_name, end_name, start_lat, start_lng, end_lat, end_lng,
                    transport_mode, distance_metres, duration_seconds, route_geom,
                    polyline_json, maneuvers_json, is_favorite, timestamp
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                    ST_GeogFromText(?), ?::jsonb, ?::jsonb, ?, ?
                )
                ON CONFLICT (id) DO UPDATE SET
                    start_name = EXCLUDED.start_name,
                    end_name = EXCLUDED.end_name,
                    transport_mode = EXCLUDED.transport_mode,
                    distance_metres = EXCLUDED.distance_metres,
                    duration_seconds = EXCLUDED.duration_seconds,
                    route_geom = EXCLUDED.route_geom,
                    polyline_json = EXCLUDED.polyline_json,
                    maneuvers_json = EXCLUDED.maneuvers_json,
                    is_favorite = EXCLUDED.is_favorite,
                    timestamp = EXCLUDED.timestamp
            """.trimIndent()

            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, id)
                stmt.setLong(2, userId)
                stmt.setString(3, request.startName.trim().ifBlank { "Моє місцезнаходження" })
                stmt.setString(4, request.endName.trim().ifBlank { "Пункт призначення" })
                stmt.setDouble(5, request.startCoordinates.latitude)
                stmt.setDouble(6, request.startCoordinates.longitude)
                stmt.setDouble(7, request.endCoordinates.latitude)
                stmt.setDouble(8, request.endCoordinates.longitude)
                stmt.setString(9, mode)
                stmt.setInt(10, request.distanceMetres)
                stmt.setInt(11, request.durationSeconds)
                if (linestringWkt != null) stmt.setString(12, linestringWkt) else stmt.setNull(12, Types.VARCHAR)
                stmt.setString(13, polylineJson)
                stmt.setString(14, maneuversJson)
                stmt.setBoolean(15, request.isFavorite)
                stmt.setLong(16, now)
                stmt.executeUpdate()
            }
        }

        return RouteDto(
            id = id,
            userId = userId,
            startName = request.startName.trim().ifBlank { "Моє місцезнаходження" },
            endName = request.endName.trim().ifBlank { "Пункт призначення" },
            startCoordinates = request.startCoordinates,
            endCoordinates = request.endCoordinates,
            transportMode = mode,
            distanceMetres = request.distanceMetres,
            durationSeconds = request.durationSeconds,
            polyline = request.polyline,
            maneuvers = request.maneuvers,
            isFavorite = request.isFavorite,
            timestamp = now
        )
    }

    suspend fun updateFavorite(userId: Long, routeId: String, isFavorite: Boolean) {
        val updated = withJdbcTransaction { conn ->
            conn.prepareStatement("UPDATE routes SET is_favorite = ? WHERE id = ? AND user_id = ?").use { stmt ->
                stmt.setBoolean(1, isFavorite)
                stmt.setString(2, routeId)
                stmt.setLong(3, userId)
                stmt.executeUpdate()
            }
        }
        if (updated == 0) throw NotFoundException("Маршрут не знайдено")
    }

    suspend fun deleteRoute(userId: Long, routeId: String) {
        val deleted = withJdbcTransaction { conn ->
            conn.prepareStatement("DELETE FROM routes WHERE id = ? AND user_id = ?").use { stmt ->
                stmt.setString(1, routeId)
                stmt.setLong(2, userId)
                stmt.executeUpdate()
            }
        }
        if (deleted == 0) throw NotFoundException("Маршрут не знайдено")
    }

    // PostGIS очікує порядок (довгота широта) і щонайменше дві точки для LINESTRING.
    private fun buildLinestringWkt(points: List<CoordinatesDto>): String? {
        if (points.size < 2) return null
        val coords = points.joinToString(",") { pt ->
            String.format(Locale.US, "%.6f %.6f", pt.longitude, pt.latitude)
        }
        return "SRID=4326;LINESTRING($coords)"
    }

    private fun validateCoords(coords: CoordinatesDto) {
        if (coords.latitude !in -90.0..90.0 || coords.longitude !in -180.0..180.0) {
            throw ValidationException("Неправильні координати маршруту")
        }
    }

    private fun ResultSet.toRouteDto(): RouteDto {
        val polyline = runCatching {
            json.decodeFromString<List<CoordinatesDto>>(getString("polyline_json"))
        }.getOrDefault(emptyList())
        val maneuvers = runCatching {
            json.decodeFromString<List<ManeuverDto>>(getString("maneuvers_json"))
        }.getOrDefault(emptyList())

        return RouteDto(
            id = getString("id"),
            userId = getLong("user_id"),
            startName = getString("start_name"),
            endName = getString("end_name"),
            startCoordinates = CoordinatesDto(getDouble("start_lat"), getDouble("start_lng")),
            endCoordinates = CoordinatesDto(getDouble("end_lat"), getDouble("end_lng")),
            transportMode = getString("transport_mode"),
            distanceMetres = getInt("distance_metres"),
            durationSeconds = getInt("duration_seconds"),
            polyline = polyline,
            maneuvers = maneuvers,
            isFavorite = getBoolean("is_favorite"),
            timestamp = getLong("timestamp")
        )
    }
}
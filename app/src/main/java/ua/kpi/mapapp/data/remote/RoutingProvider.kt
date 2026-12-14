package ua.kpi.mapapp.data.remote

import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Maneuver
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode
import ua.kpi.mapapp.data.remote.dto.TripDto
import ua.kpi.mapapp.data.remote.dto.ValhallaLocation
import ua.kpi.mapapp.data.remote.dto.ValhallaRouteRequest
import ua.kpi.mapapp.utils.PolylineDecoder
import java.util.UUID

interface RoutingProvider {
    fun supports(mode: TransportMode): Boolean

    suspend fun getRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode,
        startName: String,
        endName: String,
        userId: Long?,
        maxAlternates: Int = 2
    ): List<Route>
}

class StadiaRoutingProvider(
    private val api: StadiaRoutingApi,
    private val apiKey: String
) : RoutingProvider {

    override fun supports(mode: TransportMode): Boolean = when (mode) {
        TransportMode.AUTO,
        TransportMode.PEDESTRIAN,
        TransportMode.BICYCLE -> true
        TransportMode.PUBLIC_TRANSPORT -> false
    }

    override suspend fun getRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode,
        startName: String,
        endName: String,
        userId: Long?,
        maxAlternates: Int
    ): List<Route> {
        val costing = when (mode) {
            TransportMode.AUTO -> "auto"
            TransportMode.PEDESTRIAN -> "pedestrian"
            TransportMode.BICYCLE -> "bicycle"
            TransportMode.PUBLIC_TRANSPORT ->
                throw UnsupportedOperationException("Stadia Maps Valhalla API не підтримує громадський транспорт")
        }

        val request = ValhallaRouteRequest(
            locations = listOf(
                ValhallaLocation(start.latitude, start.longitude),
                ValhallaLocation(end.latitude, end.longitude)
            ),
            costing = costing,
            alternates = maxAlternates
        )

        val response = api.getRoute(apiKey, request)
        val allTrips = buildList {
            add(response.trip)
            response.alternates.orEmpty().forEach { add(it.trip) }
        }

        return allTrips.mapNotNull { trip ->
            mapTripToRoute(trip, start, end, mode, startName, endName, userId)
        }
    }

    private fun mapTripToRoute(
        trip: TripDto,
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode,
        startName: String,
        endName: String,
        userId: Long?
    ): Route? {
        val firstLeg = trip.legs.firstOrNull() ?: return null
        val decodedPolyline = PolylineDecoder.decode(firstLeg.shape, precision = 6)
        if (decodedPolyline.isEmpty()) return null

        val maneuvers = firstLeg.maneuvers.map { dto ->
            Maneuver(
                type = dto.type,
                instruction = dto.instruction,
                distanceMetres = (dto.lengthKm * 1000).toInt(),
                durationSeconds = dto.timeSeconds.toInt(),
                beginShapeIndex = dto.beginShapeIndex,
                endShapeIndex = dto.endShapeIndex
            )
        }

        return Route(
            id = UUID.randomUUID().toString(),
            userId = userId,
            startName = startName,
            endName = endName,
            startCoordinates = start,
            endCoordinates = end,
            transportMode = mode,
            distanceMetres = (trip.summary.lengthKm * 1000).toInt(),
            durationSeconds = trip.summary.timeSeconds.toInt(),
            polyline = decodedPolyline,
            maneuvers = maneuvers,
            isFavorite = false
        )
    }
}

class PublicTransitRoutingProvider : RoutingProvider {
    override fun supports(mode: TransportMode): Boolean = mode == TransportMode.PUBLIC_TRANSPORT

    override suspend fun getRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode,
        startName: String,
        endName: String,
        userId: Long?,
        maxAlternates: Int
    ): List<Route> {
        throw UnsupportedOperationException(
            "Маршрути громадського транспорту поки недоступні"
        )
    }
}
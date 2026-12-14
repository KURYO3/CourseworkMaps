package ua.kpi.mapapp.server.modules.routing

import kotlinx.serialization.Serializable

@Serializable
data class CoordinatesDto(
    val latitude: Double,
    val longitude: Double
)

@Serializable
data class ManeuverDto(
    val type: Int,
    val instruction: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val beginShapeIndex: Int,
    val endShapeIndex: Int
)

@Serializable
data class RouteDto(
    val id: String,
    val userId: Long? = null,
    val startName: String,
    val endName: String,
    val startCoordinates: CoordinatesDto,
    val endCoordinates: CoordinatesDto,
    val transportMode: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val polyline: List<CoordinatesDto>,
    val maneuvers: List<ManeuverDto> = emptyList(),
    val isFavorite: Boolean = false,
    val timestamp: Long
)

@Serializable
data class SaveRouteRequest(
    val id: String? = null,
    val startName: String,
    val endName: String,
    val startCoordinates: CoordinatesDto,
    val endCoordinates: CoordinatesDto,
    val transportMode: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val polyline: List<CoordinatesDto>,
    val maneuvers: List<ManeuverDto> = emptyList(),
    val isFavorite: Boolean = false,
    val timestamp: Long? = null
)

@Serializable
data class UpdateFavoriteRequest(
    val isFavorite: Boolean
)

@Serializable
data class TransitRouteRequest(
    val startLat: Double,
    val startLon: Double,
    val endLat: Double,
    val endLon: Double,
    val startName: String = "Моє місцезнаходження",
    val endName: String = "Пункт призначення",
    val maxAlternates: Int = 2
)

@Serializable
data class TransitRoutesResponse(
    val routes: List<RouteDto>
)
package ua.kpi.mapapp.data.models

data class Route(
    val id: String,
    val userId: Long? = null,
    val startName: String,
    val endName: String,
    val startCoordinates: Coordinates,
    val endCoordinates: Coordinates,
    val transportMode: TransportMode,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val polyline: List<Coordinates>,
    val maneuvers: List<Maneuver> = emptyList(),
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
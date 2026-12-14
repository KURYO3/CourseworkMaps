package ua.kpi.mapapp.data.models

data class LocationData(
    val coordinates: Coordinates,
    val speedMetersPerSecond: Float = 0f,
    val bearingDegrees: Float = 0f,
    val accuracyMeters: Float = Float.MAX_VALUE,
    val timestamp: Long = System.currentTimeMillis()
)
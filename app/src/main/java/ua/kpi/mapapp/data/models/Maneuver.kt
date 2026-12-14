package ua.kpi.mapapp.data.models

data class Maneuver(
    val type: Int,
    val instruction: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val beginShapeIndex: Int,
    val endShapeIndex: Int
)
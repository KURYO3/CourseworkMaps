package ua.kpi.mapapp.server.modules.poi

import kotlinx.serialization.Serializable

@Serializable
data class PoiDto(
    val id: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    val description: String = "",
    val authorId: String,
    val updatedAt: Long
)

@Serializable
data class CreatePoiRequest(
    val name: String,
    val type: String = "OTHER",
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    val description: String = ""
)

@Serializable
data class UpdatePoiRequest(
    val name: String,
    val type: String = "OTHER",
    val address: String = "",
    val description: String = ""
)

@Serializable
data class AlertDto(
    val id: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val description: String,
    val authorId: String,
    val timestamp: Long
)

@Serializable
data class CreateAlertRequest(
    val id: String? = null,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val description: String
)
package ua.kpi.mapapp.server.dto

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class HealthResponse(
    val status: String,
    val database: String,
    val version: String = "1.0.0",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class MessageResponse(
    val message: String
)
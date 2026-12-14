package ua.kpi.mapapp.server.modules.auth

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class UserDto(
    val id: Long,
    val name: String,
    val email: String,
    val createdAt: Long
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto
)

@Serializable
data class ProfileResponse(
    val user: UserDto,
    val savedPlacesCount: Int
)

@Serializable
data class SavedPlaceDto(
    val id: Long,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String = "OTHER",
    val note: String? = null,
    val createdAt: Long
)

@Serializable
data class CreateSavedPlaceRequest(
    val name: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val category: String = "OTHER",
    val note: String? = null
)

@Serializable
data class SearchHistoryDto(
    val id: Long,
    val query: String,
    val placeName: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val searchedAt: Long
)

@Serializable
data class CreateSearchHistoryRequest(
    val query: String,
    val placeName: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double
)
package ua.kpi.mapapp.data.remote.backend

data class RegisterRequestDto(
    val name: String,
    val email: String,
    val password: String
)

data class LoginRequestDto(
    val email: String,
    val password: String
)

data class BackendUserDto(
    val id: Long,
    val name: String,
    val email: String,
    val createdAt: Long
)

data class AuthResponseDto(
    val token: String,
    val user: BackendUserDto
)

data class BackendSavedPlaceDto(
    val id: Long,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String = "OTHER",
    val note: String? = null,
    val createdAt: Long
)

data class CreateSavedPlaceRequestDto(
    val name: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val category: String = "OTHER",
    val note: String? = null
)

data class BackendSearchHistoryDto(
    val id: Long,
    val query: String,
    val placeName: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val searchedAt: Long
)

data class CreateSearchHistoryRequestDto(
    val query: String,
    val placeName: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double
)

data class BackendPoiDto(
    val id: String,
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    val description: String = "",
    val authorId: String = "",
    val updatedAt: Long = 0L
)

data class CreatePoiRequestDto(
    val name: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    val description: String = ""
)

data class UpdatePoiRequestDto(
    val name: String,
    val type: String,
    val address: String = "",
    val description: String = ""
)

data class BackendAlertDto(
    val id: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val description: String,
    val authorId: String,
    val timestamp: Long
)

data class CreateAlertRequestDto(
    val id: String? = null,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val description: String
)

data class BackendCoordinatesDto(
    val latitude: Double,
    val longitude: Double
)

data class BackendManeuverDto(
    val type: Int,
    val instruction: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val beginShapeIndex: Int,
    val endShapeIndex: Int
)

data class BackendRouteDto(
    val id: String,
    val userId: Long? = null,
    val startName: String,
    val endName: String,
    val startCoordinates: BackendCoordinatesDto,
    val endCoordinates: BackendCoordinatesDto,
    val transportMode: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val polyline: List<BackendCoordinatesDto> = emptyList(),
    val maneuvers: List<BackendManeuverDto> = emptyList(),
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class SaveRouteRequestDto(
    val id: String,
    val startName: String,
    val endName: String,
    val startCoordinates: BackendCoordinatesDto,
    val endCoordinates: BackendCoordinatesDto,
    val transportMode: String,
    val distanceMetres: Int,
    val durationSeconds: Int,
    val polyline: List<BackendCoordinatesDto>,
    val maneuvers: List<BackendManeuverDto>,
    val isFavorite: Boolean,
    val timestamp: Long
)

data class UpdateFavoriteRequestDto(
    val isFavorite: Boolean
)

data class TransitRouteRequestDto(
    val startLat: Double,
    val startLon: Double,
    val endLat: Double,
    val endLon: Double,
    val startName: String,
    val endName: String,
    val maxAlternates: Int = 2
)

data class TransitRoutesResponseDto(
    val routes: List<BackendRouteDto> = emptyList()
)

data class MessageResponseDto(
    val message: String = ""
)
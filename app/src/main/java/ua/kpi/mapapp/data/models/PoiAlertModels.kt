package ua.kpi.mapapp.data.models

data class MapBounds(
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double
) {
    fun contains(lat: Double, lon: Double): Boolean =
        lat in minLat..maxLat && lon in minLon..maxLon
}

data class PoiUiState(
    val pois: List<POI> = emptyList(),
    val selectedCategory: PoiType? = null,
    val selectedPoi: POI? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class AlertUiState(
    val alerts: List<Alert> = emptyList(),
    val isLoading: Boolean = false,
    val isPublishing: Boolean = false,
    val errorMessage: String? = null
)
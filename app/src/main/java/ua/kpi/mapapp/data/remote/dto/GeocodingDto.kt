package ua.kpi.mapapp.data.remote.dto

import com.google.gson.annotations.SerializedName

// Stadia Maps повертає GeoJSON FeatureCollection. Порядок координат: довгота, широта.
data class GeocodingResponseDto(
    @SerializedName("features") val features: List<GeocodingFeatureDto> = emptyList()
)

data class GeocodingFeatureDto(
    @SerializedName("geometry") val geometry: GeometryDto?,
    @SerializedName("properties") val properties: GeocodingPropertiesDto?
)

data class GeometryDto(
    @SerializedName("type") val type: String?,
    @SerializedName("coordinates") val coordinates: List<Double>?
)

data class GeocodingPropertiesDto(
    @SerializedName("gid") val gid: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("label") val label: String?,
    @SerializedName("layer") val layer: String?,
    @SerializedName("street") val street: String?,
    @SerializedName("housenumber") val houseNumber: String?,
    @SerializedName("locality") val locality: String?,
    @SerializedName("region") val region: String?
)

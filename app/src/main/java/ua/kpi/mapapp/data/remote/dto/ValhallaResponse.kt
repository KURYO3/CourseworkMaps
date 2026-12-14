package ua.kpi.mapapp.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ValhallaRouteResponse(
    @SerializedName("trip") val trip: TripDto,
    @SerializedName("alternates") val alternates: List<AlternateTripWrapperDto>? = null
)

data class AlternateTripWrapperDto(
    @SerializedName("trip") val trip: TripDto
)

data class TripDto(
    @SerializedName("legs") val legs: List<LegDto>,
    @SerializedName("summary") val summary: SummaryDto
)

data class LegDto(
    @SerializedName("shape") val shape: String,
    @SerializedName("maneuvers") val maneuvers: List<ManeuverDto> = emptyList()
)

data class ManeuverDto(
    @SerializedName("type") val type: Int,
    @SerializedName("instruction") val instruction: String,
    @SerializedName("length") val lengthKm: Double,
    @SerializedName("time") val timeSeconds: Double,
    @SerializedName("begin_shape_index") val beginShapeIndex: Int,
    @SerializedName("end_shape_index") val endShapeIndex: Int
)

data class SummaryDto(
    @SerializedName("length") val lengthKm: Double,
    @SerializedName("time") val timeSeconds: Double
)
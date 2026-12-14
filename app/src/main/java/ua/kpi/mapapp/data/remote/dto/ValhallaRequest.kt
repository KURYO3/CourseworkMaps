package ua.kpi.mapapp.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ValhallaRouteRequest(
    @SerializedName("locations") val locations: List<ValhallaLocation>,
    @SerializedName("costing") val costing: String, // Режим Valhalla: "auto", "pedestrian" або "bicycle"
    @SerializedName("alternates") val alternates: Int = 2,
    @SerializedName("units") val units: String = "kilometers",
    @SerializedName("directions_options") val directionsOptions: DirectionsOptions = DirectionsOptions()
)

data class ValhallaLocation(
    @SerializedName("lat") val lat: Double,
    @SerializedName("lon") val lon: Double
)

data class DirectionsOptions(
    @SerializedName("units") val units: String = "kilometers",
    @SerializedName("language") val language: String = "uk-UA"
)
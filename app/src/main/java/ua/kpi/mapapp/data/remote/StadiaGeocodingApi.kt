package ua.kpi.mapapp.data.remote

import retrofit2.http.GET
import retrofit2.http.Query
import ua.kpi.mapapp.data.remote.dto.GeocodingResponseDto

interface StadiaGeocodingApi {

    // Пошук під час введення тексту.
    @GET("geocoding/v1/autocomplete")
    suspend fun autocomplete(
        @Query("text") text: String,
        @Query("focus.point.lat") focusLat: Double?,
        @Query("focus.point.lon") focusLon: Double?,
        @Query("boundary.country") country: String = "UA",
        @Query("lang") lang: String = "uk",
        @Query("size") size: Int = 10,
        @Query("api_key") apiKey: String = ApiConfig.STADIA_API_KEY
    ): GeocodingResponseDto
}

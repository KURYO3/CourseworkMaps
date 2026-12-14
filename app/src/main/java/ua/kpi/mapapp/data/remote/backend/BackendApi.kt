package ua.kpi.mapapp.data.remote.backend

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BackendApi {

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): AuthResponseDto

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): AuthResponseDto

    @GET("saved-places")
    suspend fun getSavedPlaces(): List<BackendSavedPlaceDto>

    @POST("saved-places")
    suspend fun savePlace(@Body request: CreateSavedPlaceRequestDto): BackendSavedPlaceDto

    @DELETE("saved-places")
    suspend fun deleteSavedPlaceByCoords(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double
    ): MessageResponseDto

    @GET("search-history")
    suspend fun getSearchHistory(@Query("limit") limit: Int = 20): List<BackendSearchHistoryDto>

    @POST("search-history")
    suspend fun addSearchHistory(@Body request: CreateSearchHistoryRequestDto): BackendSearchHistoryDto

    @DELETE("search-history")
    suspend fun clearSearchHistory(): MessageResponseDto

    @GET("pois")
    suspend fun getPois(
        @Query("minLat") minLat: Double? = null,
        @Query("maxLat") maxLat: Double? = null,
        @Query("minLon") minLon: Double? = null,
        @Query("maxLon") maxLon: Double? = null,
        @Query("type") type: String? = null
    ): List<BackendPoiDto>

    @POST("pois")
    suspend fun createPoi(@Body request: CreatePoiRequestDto): BackendPoiDto

    @PUT("pois/{id}")
    suspend fun updatePoi(
        @Path("id") poiId: String,
        @Body request: UpdatePoiRequestDto
    ): BackendPoiDto

    @DELETE("pois/{id}")
    suspend fun deletePoi(@Path("id") poiId: String): MessageResponseDto

    @GET("alerts")
    suspend fun getAlerts(
        @Query("minLat") minLat: Double? = null,
        @Query("maxLat") maxLat: Double? = null,
        @Query("minLon") minLon: Double? = null,
        @Query("maxLon") maxLon: Double? = null
    ): List<BackendAlertDto>

    @POST("alerts")
    suspend fun createAlert(@Body request: CreateAlertRequestDto): BackendAlertDto

    @DELETE("alerts/{id}")
    suspend fun deleteAlert(@Path("id") alertId: String): MessageResponseDto

    @GET("routes")
    suspend fun getRoutes(@Query("favorite") favoriteOnly: Boolean = false): List<BackendRouteDto>

    @POST("routes")
    suspend fun saveRoute(@Body request: SaveRouteRequestDto): BackendRouteDto

    @PATCH("routes/{id}/favorite")
    suspend fun updateFavoriteRoute(
        @Path("id") routeId: String,
        @Body request: UpdateFavoriteRequestDto
    ): MessageResponseDto

    @DELETE("routes/{id}")
    suspend fun deleteRoute(@Path("id") routeId: String): MessageResponseDto

    @POST("transit/routes")
    suspend fun getTransitRoutes(@Body request: TransitRouteRequestDto): TransitRoutesResponseDto
}
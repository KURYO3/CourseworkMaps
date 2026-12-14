package ua.kpi.mapapp.data.remote

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import ua.kpi.mapapp.data.remote.dto.ValhallaRouteRequest
import ua.kpi.mapapp.data.remote.dto.ValhallaRouteResponse

interface StadiaRoutingApi {

    @POST("route/v1")
    suspend fun getRoute(
        @Query("api_key") apiKey: String,
        @Body request: ValhallaRouteRequest
    ): ValhallaRouteResponse
}
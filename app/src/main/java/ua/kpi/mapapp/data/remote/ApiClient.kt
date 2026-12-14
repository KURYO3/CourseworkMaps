package ua.kpi.mapapp.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.TokenManager
import java.util.concurrent.TimeUnit

object ApiClient {

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val backendHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = TokenManager.getToken()
                val req = if (!token.isNullOrBlank()) {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    chain.request()
                }
                chain.proceed(req)
            }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.STADIA_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val backendRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.BACKEND_BASE_URL)
            .client(backendHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val routingApi: StadiaRoutingApi by lazy {
        retrofit.create(StadiaRoutingApi::class.java)
    }

    val geocodingApi: StadiaGeocodingApi by lazy {
        retrofit.create(StadiaGeocodingApi::class.java)
    }

    val backendApi: BackendApi by lazy {
        backendRetrofit.create(BackendApi::class.java)
    }
}
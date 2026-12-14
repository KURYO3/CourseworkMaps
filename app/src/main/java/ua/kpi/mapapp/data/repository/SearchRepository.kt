package ua.kpi.mapapp.data.repository

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.local.entity.SearchHistoryEntity
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.StadiaGeocodingApi
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.CreateSearchHistoryRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager
import ua.kpi.mapapp.data.remote.dto.GeocodingFeatureDto

class SearchRepository(
    context: Context,
    private val api: StadiaGeocodingApi = ApiClient.geocodingApi,
    private val backendApi: BackendApi = ApiClient.backendApi
) {
    private val historyDao = AppDatabase.getInstance(context).searchHistoryDao()

    suspend fun searchPlaces(query: String, near: Coordinates?): Result<List<Place>> =
        try {
            val places = api.autocomplete(
                text = query,
                focusLat = near?.latitude,
                focusLon = near?.longitude
            ).features.mapNotNull { it.toPlace() }
            Result.success(places)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    fun observeHistory(userId: Long?): Flow<List<Place>> =
        if (userId == null) flowOf(emptyList())
        else historyDao.observeRecent(userId, HISTORY_SHOWN).map { list ->
            list.map {
                Place(
                    id = "history:${it.id}",
                    name = it.placeName,
                    address = it.address,
                    latitude = it.latitude,
                    longitude = it.longitude
                )
            }
        }

    suspend fun addToHistory(userId: Long, query: String, place: Place) {
        historyDao.addAndTrim(
            SearchHistoryEntity(
                userId = userId,
                query = query,
                placeName = place.name,
                address = place.address,
                latitude = place.latitude,
                longitude = place.longitude
            ),
            keep = HISTORY_KEPT
        )
        if (TokenManager.hasToken()) {
            runCatching {
                backendApi.addSearchHistory(
                    CreateSearchHistoryRequestDto(
                        query = query,
                        placeName = place.name,
                        address = place.address,
                        latitude = place.latitude,
                        longitude = place.longitude
                    )
                )
            }
        }
    }

    suspend fun clearHistory(userId: Long) {
        historyDao.clear(userId)
        if (TokenManager.hasToken()) {
            runCatching { backendApi.clearSearchHistory() }
        }
    }

    // GeoJSON зберігає координати як [довгота, широта].
    private fun GeocodingFeatureDto.toPlace(): Place? {
        val coords = geometry?.coordinates ?: return null
        if (coords.size < 2) return null
        val props = properties ?: return null
        val name = props.name ?: props.label ?: return null

        val street = listOfNotNull(props.street, props.houseNumber).joinToString(" ")
        val address = listOf(street, props.locality.orEmpty())
            .filter { it.isNotBlank() && it != name }
            .joinToString(", ")
            .ifBlank { props.label ?: props.region.orEmpty() }

        return Place(
            id = props.gid ?: "${coords[1]},${coords[0]}",
            name = name,
            address = address,
            latitude = coords[1],
            longitude = coords[0]
        )
    }

    companion object {
        private const val HISTORY_SHOWN = 8
        private const val HISTORY_KEPT = 20
    }
}
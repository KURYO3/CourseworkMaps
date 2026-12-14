package ua.kpi.mapapp.data.repository

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.local.entity.SavedPlaceEntity
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.CreateSavedPlaceRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager

class SavedPlacesRepository(
    context: Context,
    private val backendApi: BackendApi = ApiClient.backendApi
) {

    private val dao = AppDatabase.getInstance(context).savedPlaceDao()

    fun observePlaces(userId: Long?): Flow<List<Place>> =
        if (userId == null) flowOf(emptyList())
        else dao.observeAll(userId).map { list -> list.map { it.toPlace() } }

    fun observeCount(userId: Long?): Flow<Int> =
        if (userId == null) flowOf(0) else dao.observeCount(userId)

    fun observeIsSaved(userId: Long?, place: Place): Flow<Boolean> =
        if (userId == null) flowOf(false)
        else dao.observeIsSaved(userId, place.latitude, place.longitude)

    suspend fun save(userId: Long, place: Place) {
        dao.insert(
            SavedPlaceEntity(
                userId = userId,
                name = place.name,
                address = place.address,
                latitude = place.latitude,
                longitude = place.longitude,
                category = place.category
            )
        )
        if (TokenManager.hasToken()) {
            runCatching {
                backendApi.savePlace(
                    CreateSavedPlaceRequestDto(
                        name = place.name,
                        address = place.address,
                        latitude = place.latitude,
                        longitude = place.longitude,
                        category = place.category.name
                    )
                )
            }
        }
    }

    suspend fun remove(userId: Long, place: Place) {
        dao.deleteByCoordinates(userId, place.latitude, place.longitude)
        if (TokenManager.hasToken()) {
            runCatching {
                backendApi.deleteSavedPlaceByCoords(place.latitude, place.longitude)
            }
        }
    }

    private fun SavedPlaceEntity.toPlace() = Place(
        id = "saved:$id",
        name = name,
        address = address,
        latitude = latitude,
        longitude = longitude,
        category = category
    )
}
package ua.kpi.mapapp.data.repository

import android.content.Context
import kotlinx.coroutines.flow.flowOf
import ua.kpi.mapapp.data.models.Place

class SavedPlacesRepository(context: Context) {
    fun observeIsSaved(userId: Long?, place: Place) = flowOf(false)
    suspend fun save(userId: Long, place: Place) {}
    suspend fun remove(userId: Long, place: Place) {}
}

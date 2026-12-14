package ua.kpi.mapapp.data.local.dao

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity

class InMemoryPoiCacheDao : PoiCacheDao {

    private val itemsFlow = MutableStateFlow<List<PoiCacheEntity>>(emptyList())

    override fun observeAll(): Flow<List<PoiCacheEntity>> = itemsFlow.asStateFlow()

    override suspend fun getInBounds(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<PoiCacheEntity> = itemsFlow.value.filter { entity ->
        entity.latitude in minLat..maxLat && entity.longitude in minLon..maxLon
    }

    override suspend fun upsertAll(items: List<PoiCacheEntity>) {
        if (items.isEmpty()) return
        itemsFlow.update { current ->
            val map = current.associateBy { it.id }.toMutableMap()
            items.forEach { map[it.id] = it }
            map.values.sortedByDescending { it.updatedAt }
        }
    }

    override suspend fun deleteById(poiId: String) {
        itemsFlow.update { current -> current.filterNot { it.id == poiId } }
    }

    override suspend fun deleteOlderThan(thresholdMillis: Long) {
        itemsFlow.update { current -> current.filter { it.updatedAt >= thresholdMillis } }
    }
}
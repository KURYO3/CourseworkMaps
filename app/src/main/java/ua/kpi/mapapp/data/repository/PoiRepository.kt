package ua.kpi.mapapp.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.mapapp.data.local.dao.PoiCacheDao
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.remote.poi.PoiRemoteDataSource

class PoiRepository(
    private val poiCacheDao: PoiCacheDao,
    private val remoteDataSource: PoiRemoteDataSource = PoiRemoteDataSource()
) {

    fun observeAllPois(): Flow<List<POI>> =
        poiCacheDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observePoisByType(type: PoiType): Flow<List<POI>> =
        poiCacheDao.observeByType(type).map { entities -> entities.map { it.toDomain() } }

    suspend fun getLocalPois(category: PoiType? = null): List<POI> {
        val entities = if (category != null) {
            poiCacheDao.getLocalPoisByType(category)
        } else {
            poiCacheDao.getLocalPois()
        }
        return entities.map { it.toDomain() }
    }

    suspend fun getCachedInBounds(bounds: MapBounds, category: PoiType? = null): List<POI> {
        val items = poiCacheDao.getInBounds(
            minLat = bounds.minLat,
            maxLat = bounds.maxLat,
            minLon = bounds.minLon,
            maxLon = bounds.maxLon
        ).map { it.toDomain() }
        return if (category != null) items.filter { it.type == category } else items
    }

    suspend fun fetchPois(
        bounds: MapBounds,
        category: PoiType? = null
    ): Result<List<POI>> {
        val remoteResult = remoteDataSource.fetchPois(bounds, category)
        return remoteResult.fold(
            onSuccess = { remotePois ->
                if (remotePois.isNotEmpty()) {
                    poiCacheDao.insertAll(remotePois.map { PoiCacheEntity.fromDomain(it) })
                }
                val resultList = if (category != null) {
                    remotePois.filter { it.type == category }
                } else {
                    remotePois
                }
                Result.success(resultList)
            },
            onFailure = { error ->
                val fallback = getCachedInBounds(bounds, category).ifEmpty {
                    getLocalPois(category)
                }
                if (fallback.isNotEmpty()) {
                    Result.success(fallback)
                } else {
                    Result.failure(error)
                }
            }
        )
    }

    suspend fun insertPoi(poi: POI) {
        poiCacheDao.insertPoi(PoiCacheEntity.fromDomain(poi))
    }

    suspend fun deletePoi(poiId: String) {
        poiCacheDao.deleteById(poiId)
    }
}
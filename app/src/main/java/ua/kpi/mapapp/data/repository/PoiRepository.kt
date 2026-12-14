package ua.kpi.mapapp.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ua.kpi.mapapp.data.local.dao.PoiCacheDao
import ua.kpi.mapapp.data.local.entity.PoiCacheEntity
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.BackendPoiDto
import ua.kpi.mapapp.data.remote.backend.CreatePoiRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager
import ua.kpi.mapapp.data.remote.backend.UpdatePoiRequestDto
import ua.kpi.mapapp.data.remote.poi.PoiRemoteDataSource

class PoiRepository(
    private val poiCacheDao: PoiCacheDao,
    private val remoteDataSource: PoiRemoteDataSource = PoiRemoteDataSource(),
    private val backendApi: BackendApi = ApiClient.backendApi
) {

    fun observeAllPois(): Flow<List<POI>> =
        poiCacheDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun fetchPois(
        bounds: MapBounds,
        category: PoiType? = null
    ): Result<List<POI>> = withContext(Dispatchers.IO) {
        try {
            // За однакових ID перевагу має точка інтересу з нашого сервера.
            val backendPois = runCatching {
                backendApi.getPois(
                    minLat = bounds.minLat,
                    maxLat = bounds.maxLat,
                    minLon = bounds.minLon,
                    maxLon = bounds.maxLon,
                    type = category?.name
                ).map { it.toDomain() }
            }.getOrDefault(emptyList())

            val externalResult = remoteDataSource.fetchPois(bounds, category)
            val externalPois = externalResult.getOrNull().orEmpty()

            val merged = LinkedHashMap<String, POI>()
            backendPois.forEach { merged[it.id] = it }
            externalPois.forEach { merged.putIfAbsent(it.id, it) }

            if (merged.isNotEmpty()) {
                val now = System.currentTimeMillis()
                poiCacheDao.upsertAll(
                    merged.values.map { PoiCacheEntity.fromDomain(it).copy(updatedAt = now) }
                )
                return@withContext Result.success(merged.values.toList())
            }

            // Якщо обидва джерела повернули порожні списки або запити не вдалися, перевіряємо кеш цієї області.
            val cached = poiCacheDao.getInBounds(
                bounds.minLat,
                bounds.maxLat,
                bounds.minLon,
                bounds.maxLon
            ).map { it.toDomain() }.let { list ->
                if (category != null) list.filter { it.type == category } else list
            }

            if (cached.isNotEmpty()) {
                Result.success(cached)
            } else {
                externalResult.fold(
                    onSuccess = { Result.success(emptyList()) },
                    onFailure = { Result.failure(it) }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPoi(
        name: String,
        type: PoiType,
        latitude: Double,
        longitude: Double,
        address: String,
        description: String
    ): Result<POI> = withContext(Dispatchers.IO) {
        if (!TokenManager.hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("Увійдіть в акаунт, щоб додавати точки інтересу")
            )
        }
        try {
            val created = backendApi.createPoi(
                CreatePoiRequestDto(
                    name = name.trim(),
                    type = type.name,
                    latitude = latitude,
                    longitude = longitude,
                    address = address.trim(),
                    description = description.trim()
                )
            ).toDomain()
            poiCacheDao.upsertAll(listOf(PoiCacheEntity.fromDomain(created)))
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePoi(
        poiId: String,
        name: String,
        type: PoiType,
        address: String,
        description: String
    ): Result<POI> = withContext(Dispatchers.IO) {
        if (!TokenManager.hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("Увійдіть в акаунт, щоб редагувати точки інтересу")
            )
        }
        try {
            val updated = backendApi.updatePoi(
                poiId = poiId,
                request = UpdatePoiRequestDto(
                    name = name.trim(),
                    type = type.name,
                    address = address.trim(),
                    description = description.trim()
                )
            ).toDomain()
            poiCacheDao.upsertAll(listOf(PoiCacheEntity.fromDomain(updated)))
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePoi(poiId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!TokenManager.hasToken()) {
            return@withContext Result.failure(
                IllegalStateException("Увійдіть в акаунт, щоб видаляти точки інтересу")
            )
        }
        try {
            backendApi.deletePoi(poiId)
            poiCacheDao.deleteById(poiId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun BackendPoiDto.toDomain(): POI = POI(
        id = id,
        name = name,
        type = runCatching { PoiType.valueOf(type) }.getOrDefault(PoiType.OTHER),
        latitude = latitude,
        longitude = longitude,
        address = address,
        description = description,
        authorId = authorId
    )
}
package ua.kpi.mapapp.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import ua.kpi.mapapp.data.local.dao.RouteDao
import ua.kpi.mapapp.data.local.entity.RouteEntity
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.RoutingProvider
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.BackendCoordinatesDto
import ua.kpi.mapapp.data.remote.backend.BackendManeuverDto
import ua.kpi.mapapp.data.remote.backend.SaveRouteRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager
import ua.kpi.mapapp.data.remote.backend.UpdateFavoriteRequestDto

class RoutingRepository(
    private val providers: List<RoutingProvider>,
    private val routeDao: RouteDao,
    private val backendApi: BackendApi = ApiClient.backendApi
) {

    fun observeRecentRoutes(userId: Long?): Flow<List<Route>> =
        routeDao.getRecentRoutes(userId).map { entities ->
            entities.map { it.toDomain() }
        }

    fun observeFavoriteRoutes(userId: Long?): Flow<List<Route>> {
        if (userId == null) return flowOf(emptyList())
        return routeDao.getFavoriteRoutes(userId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun fetchRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode,
        startName: String = "Моє місцезнаходження",
        endName: String = "Пункт призначення",
        userId: Long? = null,
        saveToHistory: Boolean = true
    ): Result<List<Route>> = withContext(Dispatchers.IO) {
        try {
            val provider = providers.firstOrNull { it.supports(mode) }
                ?: return@withContext Result.failure(
                    IllegalStateException("Немає джерела маршрутів для режиму $mode")
                )

            val routes = provider.getRoutes(
                start = start,
                end = end,
                mode = mode,
                startName = startName,
                endName = endName,
                userId = userId
            )

            if (routes.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Сервер не повернув жодного маршруту")
                )
            }

            if (saveToHistory) {
                val primary = routes.first()
                routeDao.insertRoute(RouteEntity.fromDomain(primary))
                if (userId != null && TokenManager.hasToken()) {
                    runCatching { backendApi.saveRoute(primary.toSaveRequest()) }
                }
            }

            Result.success(routes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setFavorite(route: Route, userId: Long, isFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            val ownedRoute = route.copy(userId = userId, isFavorite = isFavorite)
            routeDao.insertRoute(RouteEntity.fromDomain(ownedRoute))
            routeDao.updateFavoriteStatus(route.id, userId, isFavorite)

            if (TokenManager.hasToken()) {
                runCatching {
                    backendApi.saveRoute(ownedRoute.toSaveRequest())
                    backendApi.updateFavoriteRoute(route.id, UpdateFavoriteRequestDto(isFavorite))
                }
            }
        }

    suspend fun deleteRoute(routeId: String, userId: Long?) = withContext(Dispatchers.IO) {
        routeDao.deleteRouteById(routeId, userId)
        if (userId != null && TokenManager.hasToken()) {
            runCatching { backendApi.deleteRoute(routeId) }
        }
    }

    private fun Route.toSaveRequest() = SaveRouteRequestDto(
        id = id,
        startName = startName,
        endName = endName,
        startCoordinates = BackendCoordinatesDto(startCoordinates.latitude, startCoordinates.longitude),
        endCoordinates = BackendCoordinatesDto(endCoordinates.latitude, endCoordinates.longitude),
        transportMode = transportMode.name,
        distanceMetres = distanceMetres,
        durationSeconds = durationSeconds,
        polyline = polyline.map { BackendCoordinatesDto(it.latitude, it.longitude) },
        maneuvers = maneuvers.map {
            BackendManeuverDto(
                type = it.type,
                instruction = it.instruction,
                distanceMetres = it.distanceMetres,
                durationSeconds = it.durationSeconds,
                beginShapeIndex = it.beginShapeIndex,
                endShapeIndex = it.endShapeIndex
            )
        },
        isFavorite = isFavorite,
        timestamp = timestamp
    )
}
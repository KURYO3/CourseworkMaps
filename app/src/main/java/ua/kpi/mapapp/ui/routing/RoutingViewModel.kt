package ua.kpi.mapapp.ui.routing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode
import ua.kpi.mapapp.data.repository.RoutingRepository
import ua.kpi.mapapp.services.LocationService
import ua.kpi.mapapp.services.NavigationEngine

@OptIn(ExperimentalCoroutinesApi::class)
class RoutingViewModel(
    private val routingRepository: RoutingRepository,
    private val locationService: LocationService,
    private val navigationEngine: NavigationEngine
) : ViewModel() {

    private val currentUserId = MutableStateFlow<Long?>(null)

    private val _uiState = MutableStateFlow(RoutingUiState())
    val uiState: StateFlow<RoutingUiState> = _uiState.asStateFlow()

    val navigationState: StateFlow<NavigationState> = navigationEngine.navigationState

    val recentRoutes: StateFlow<List<Route>> = currentUserId
        .flatMapLatest { userId -> routingRepository.observeRecentRoutes(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteRoutes: StateFlow<List<Route>> = currentUserId
        .flatMapLatest { userId -> routingRepository.observeFavoriteRoutes(userId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var routeCalculationJob: Job? = null
    private var rerouteJob: Job? = null

    fun setCurrentUser(userId: Long?) {
        if (currentUserId.value == userId) return
        currentUserId.value = userId
        _uiState.update { state ->
            state.copy(
                routes = state.routes.map { it.copy(isFavorite = false) },
                selectedRoute = state.selectedRoute?.copy(isFavorite = false)
            )
        }
    }

    fun clearRouteSelection() {
        routeCalculationJob?.cancel()
        stopNavigation()
        _uiState.value = RoutingUiState(transportMode = _uiState.value.transportMode)
    }

    fun calculateRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode = _uiState.value.transportMode,
        startName: String = "Початкова точка",
        endName: String = "Пункт призначення"
    ) {
        if (start.latitude == end.latitude && start.longitude == end.longitude) {
            _uiState.update { it.copy(errorMessage = "Початкова та кінцева точки збігаються") }
            return
        }

        routeCalculationJob?.cancel()
        routeCalculationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    startPoint = start,
                    endPoint = end,
                    startName = startName,
                    endName = endName,
                    transportMode = mode,
                    isLoading = true,
                    errorMessage = null
                )
            }

            val result = routingRepository.fetchRoutes(
                start = start,
                end = end,
                mode = mode,
                startName = startName,
                endName = endName,
                userId = currentUserId.value
            )

            result.onSuccess { routes ->
                _uiState.update {
                    it.copy(
                        routes = routes,
                        selectedRoute = routes.firstOrNull(),
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        routes = emptyList(),
                        selectedRoute = null,
                        isLoading = false,
                        errorMessage = error.localizedMessage ?: "Не вдалося побудувати маршрут"
                    )
                }
            }
        }
    }

    fun changeTransportMode(mode: TransportMode) {
        val state = _uiState.value
        if (state.transportMode == mode) return

        _uiState.update { it.copy(transportMode = mode) }
        val start = state.startPoint ?: return
        val end = state.endPoint ?: return
        calculateRoutes(start, end, mode, state.startName, state.endName)
    }

    fun selectRoute(routeId: String) {
        _uiState.update { state ->
            val target = state.routes.firstOrNull { it.id == routeId } ?: state.selectedRoute
            state.copy(selectedRoute = target)
        }
    }

    fun toggleFavorite(route: Route) {
        val uid = currentUserId.value
        if (uid == null) {
            _uiState.update {
                it.copy(errorMessage = "Увійдіть в акаунт, щоб зберігати маршрути")
            }
            return
        }

        viewModelScope.launch {
            val newStatus = !route.isFavorite
            routingRepository.setFavorite(route, uid, newStatus)
            _uiState.update { state ->
                val updatedRoutes = state.routes.map {
                    if (it.id == route.id) it.copy(isFavorite = newStatus) else it
                }
                val updatedSelected = state.selectedRoute?.let {
                    if (it.id == route.id) it.copy(isFavorite = newStatus) else it
                }
                state.copy(routes = updatedRoutes, selectedRoute = updatedSelected, errorMessage = null)
            }
        }
    }

    fun startNavigation() {
        val route = _uiState.value.selectedRoute ?: return
        navigationEngine.startNavigation(
            route = route,
            scope = viewModelScope,
            onRerouteRequested = { currentCoords ->
                performReroute(currentCoords, route)
            }
        )
    }

    fun stopNavigation() {
        rerouteJob?.cancel()
        navigationEngine.stopNavigation()
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun updateRoadAlerts(alerts: List<ua.kpi.mapapp.data.models.Alert>) {
        navigationEngine.updateRoadAlerts(alerts)
    }

    fun openSavedRoute(route: Route) {
        routeCalculationJob?.cancel()
        stopNavigation()
        _uiState.value = RoutingUiState(
            startPoint = route.startCoordinates,
            endPoint = route.endCoordinates,
            startName = route.startName,
            endName = route.endName,
            routes = listOf(route),
            selectedRoute = route,
            transportMode = route.transportMode,
            isLoading = false,
            errorMessage = null
        )
    }

    fun deleteRoute(routeId: String) {
        viewModelScope.launch {
            routingRepository.deleteRoute(routeId, currentUserId.value)
        }
    }

    private fun performReroute(currentCoords: Coordinates, previousRoute: Route) {
        rerouteJob?.cancel()
        rerouteJob = viewModelScope.launch {
            val result = routingRepository.fetchRoutes(
                start = currentCoords,
                end = previousRoute.endCoordinates,
                mode = previousRoute.transportMode,
                startName = "Моє місцезнаходження",
                endName = previousRoute.endName,
                userId = currentUserId.value,
                saveToHistory = false
            )
            result.onSuccess { routes ->
                val newPrimary = routes.firstOrNull()
                if (newPrimary == null) {
                    navigationEngine.onRerouteFailed("Сервер не повернув оновлений маршрут")
                    return@onSuccess
                }
                navigationEngine.updateActiveRoute(newPrimary)
                _uiState.update { it.copy(routes = routes, selectedRoute = newPrimary) }
            }.onFailure { error ->
                navigationEngine.onRerouteFailed(error.localizedMessage)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        navigationEngine.stopNavigation()
    }
}
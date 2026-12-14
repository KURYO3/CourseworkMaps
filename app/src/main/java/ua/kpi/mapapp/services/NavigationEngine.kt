package ua.kpi.mapapp.services

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.LocationData
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.ui.alerts.displayName
import ua.kpi.mapapp.ui.routing.NavigationState
import ua.kpi.mapapp.utils.GeometryUtils

class NavigationEngine(
    private val locationService: LocationService,
    private val notificationService: NotificationService
) {

    companion object {
        private const val BASE_OFF_ROUTE_THRESHOLD_METERS = 45.0
        private const val MAX_ACCEPTABLE_ACCURACY_METERS = 50f
        private const val OFF_ROUTE_CONFIRMATION_COUNT = 3
        private const val REROUTE_COOLDOWN_MS = 15_000L
        private const val ARRIVAL_THRESHOLD_METERS = 25.0
        private const val ARRIVAL_MAX_REMAINING_METERS = 60
        private const val MANEUVER_ALERT_DISTANCE_METERS = 150
        private const val ROAD_ALERT_TRIGGER_METERS = 300.0
        private const val ROAD_ALERT_ROUTE_CORRIDOR_METERS = 80.0
        private const val LOCAL_SEARCH_BACK = 3
        private const val LOCAL_SEARCH_FORWARD = 25
    }

    private val _navigationState = MutableStateFlow(NavigationState())
    val navigationState: StateFlow<NavigationState> = _navigationState.asStateFlow()

    private var activeRoute: Route? = null
    private var trackingJob: Job? = null
    private var lastMatchedSegmentIndex = 0
    private var consecutiveOffRouteReadings = 0
    private var lastRerouteRequestTimeMs = 0L
    private var lastNotifiedManeuverIndex = -1

    @Volatile
    private var activeAlerts: List<Alert> = emptyList()
    private val notifiedAlertIds = mutableSetOf<String>()

    fun updateRoadAlerts(alerts: List<Alert>) {
        activeAlerts = alerts
    }

    fun startNavigation(
        route: Route,
        scope: CoroutineScope,
        onRerouteRequested: (currentPosition: Coordinates) -> Unit
    ) {
        stopNavigation()
        activeRoute = route
        lastMatchedSegmentIndex = 0
        consecutiveOffRouteReadings = 0
        lastNotifiedManeuverIndex = -1
        notifiedAlertIds.clear()

        val upcoming = route.maneuvers.getOrNull(1) ?: route.maneuvers.firstOrNull()
        _navigationState.value = NavigationState(
            isNavigating = true,
            activeRoute = route,
            currentManeuver = upcoming,
            nextManeuver = route.maneuvers.getOrNull(2),
            distanceToNextManeuverMetres = route.maneuvers.firstOrNull()?.distanceMetres ?: 0,
            remainingDistanceMetres = route.distanceMetres,
            remainingDurationSeconds = route.durationSeconds
        )

        trackingJob = scope.launch {
            locationService.observeLocationUpdates()
                .catch { e ->
                    _navigationState.value = _navigationState.value.copy(
                        statusMessage = "Помилка GPS: ${e.localizedMessage}"
                    )
                }
                .collect { location ->
                    processLocationUpdate(location, onRerouteRequested)
                }
        }
    }

    fun updateActiveRoute(newRoute: Route) {
        activeRoute = newRoute
        lastMatchedSegmentIndex = 0
        consecutiveOffRouteReadings = 0
        lastNotifiedManeuverIndex = -1
        val upcoming = newRoute.maneuvers.getOrNull(1) ?: newRoute.maneuvers.firstOrNull()
        _navigationState.value = _navigationState.value.copy(
            activeRoute = newRoute,
            isOffRoute = false,
            isRerouting = false,
            currentManeuver = upcoming,
            nextManeuver = newRoute.maneuvers.getOrNull(2),
            remainingDistanceMetres = newRoute.distanceMetres,
            remainingDurationSeconds = newRoute.durationSeconds,
            statusMessage = "Маршрут оновлено"
        )
    }

    fun onRerouteFailed(reason: String?) {
        _navigationState.value = _navigationState.value.copy(
            isRerouting = false,
            statusMessage = reason ?: "Не вдалося перерахувати маршрут. Спробуємо ще раз пізніше."
        )
    }

    fun stopNavigation() {
        trackingJob?.cancel()
        trackingJob = null
        activeRoute = null
        lastMatchedSegmentIndex = 0
        consecutiveOffRouteReadings = 0
        lastNotifiedManeuverIndex = -1
        notifiedAlertIds.clear()
        notificationService.clearNavigationNotifications()
        _navigationState.value = NavigationState()
    }

    private fun processLocationUpdate(
        location: LocationData,
        onRerouteRequested: (Coordinates) -> Unit
    ) {
        val route = activeRoute ?: return
        val currentCoords = location.coordinates

        // Неточний сигнал GPS може хибно показати прибуття або відхилення.
        if (location.accuracyMeters > MAX_ACCEPTABLE_ACCURACY_METERS) {
            _navigationState.value = _navigationState.value.copy(
                currentLocation = location,
                statusMessage = "Очікування точнішого сигналу GPS..."
            )
            return
        }

        // Шукаємо сегмент поблизу попереднього, щоб уникнути стрибків на розворотах.
        val effectiveThreshold = BASE_OFF_ROUTE_THRESHOLD_METERS + (location.accuracyMeters * 0.5)
        var (distanceToRoute, closestSegmentIndex) = GeometryUtils.distanceToPolylineInRange(
            point = currentCoords,
            polyline = route.polyline,
            startIndex = lastMatchedSegmentIndex - LOCAL_SEARCH_BACK,
            endIndex = lastMatchedSegmentIndex + LOCAL_SEARCH_FORWARD
        )

        // Якщо найближчий сегмент за межами порога, перевіряємо весь маршрут.
        if (distanceToRoute > effectiveThreshold) {
            val (globalDist, globalIdx) = GeometryUtils.distanceToPolylineInRange(
                point = currentCoords,
                polyline = route.polyline
            )
            if (globalDist < distanceToRoute) {
                distanceToRoute = globalDist
                closestSegmentIndex = globalIdx
            }
        }

        if (distanceToRoute <= effectiveThreshold) {
            lastMatchedSegmentIndex = closestSegmentIndex
            consecutiveOffRouteReadings = 0
        } else {
            consecutiveOffRouteReadings++
        }

        val remainingDist = GeometryUtils.distanceAlongPolylineMeters(
            currentLocation = currentCoords,
            polyline = route.polyline,
            fromSegmentIndex = closestSegmentIndex,
            toPointIndex = route.polyline.lastIndex
        )

        // Для прибуття враховуємо пряму відстань до пункту призначення і залишок маршруту.
        val distanceToDestination = GeometryUtils.haversineDistanceMeters(
            currentCoords,
            route.endCoordinates
        )
        if (distanceToDestination <= ARRIVAL_THRESHOLD_METERS &&
            remainingDist <= ARRIVAL_MAX_REMAINING_METERS
        ) {
            notificationService.showManeuverNotification(
                title = "Прибуття",
                message = "Ви прибули: ${route.endName}"
            )
            _navigationState.value = _navigationState.value.copy(
                isNavigating = false,
                hasArrived = true,
                remainingDistanceMetres = 0,
                remainingDurationSeconds = 0,
                currentLocation = location,
                statusMessage = "Ви прибули"
            )
            trackingJob?.cancel()
            return
        }

        // Перераховуємо маршрут після підтвердженого відхилення й паузи між спробами.
        val isConfirmedOffRoute = consecutiveOffRouteReadings >= OFF_ROUTE_CONFIRMATION_COUNT
        val now = System.currentTimeMillis()
        var isRerouting = _navigationState.value.isRerouting

        if (isConfirmedOffRoute && !isRerouting && (now - lastRerouteRequestTimeMs) >= REROUTE_COOLDOWN_MS) {
            lastRerouteRequestTimeMs = now
            isRerouting = true
            consecutiveOffRouteReadings = 0
            notificationService.showManeuverNotification(
                title = "Відхилення від маршруту",
                message = "Перерахунок маршруту..."
            )
            onRerouteRequested(currentCoords)
        }

        val aheadAlertMessage = checkRoadAlertsAhead(currentCoords, route, closestSegmentIndex)

        // Вимірюємо відстань до початку наступного маневру вздовж полілінії.
        val activeLegManeuverIdx = route.maneuvers.indexOfFirst {
            closestSegmentIndex < it.endShapeIndex
        }.takeIf { it >= 0 } ?: route.maneuvers.lastIndex

        val upcomingManeuverIdx = (activeLegManeuverIdx + 1)
            .coerceAtMost(route.maneuvers.lastIndex)
        val upcomingManeuver = route.maneuvers.getOrNull(upcomingManeuverIdx)
        val followingManeuver = route.maneuvers.getOrNull(upcomingManeuverIdx + 1)

        val distanceToTurn = if (upcomingManeuver != null) {
            GeometryUtils.distanceAlongPolylineMeters(
                currentLocation = currentCoords,
                polyline = route.polyline,
                fromSegmentIndex = closestSegmentIndex,
                toPointIndex = upcomingManeuver.beginShapeIndex
            )
        } else {
            remainingDist
        }

        if (upcomingManeuver != null &&
            distanceToTurn <= MANEUVER_ALERT_DISTANCE_METERS &&
            upcomingManeuverIdx != lastNotifiedManeuverIndex
        ) {
            lastNotifiedManeuverIndex = upcomingManeuverIdx
            notificationService.showManeuverNotification(
                title = "Через $distanceToTurn м",
                message = upcomingManeuver.instruction
            )
        }

        val progressRatio = if (route.distanceMetres > 0) {
            (remainingDist.toDouble() / route.distanceMetres).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        _navigationState.value = _navigationState.value.copy(
            currentLocation = location,
            currentManeuver = upcomingManeuver,
            nextManeuver = followingManeuver,
            distanceToNextManeuverMetres = distanceToTurn,
            remainingDistanceMetres = remainingDist,
            remainingDurationSeconds = (route.durationSeconds * progressRatio).toInt(),
            isOffRoute = isConfirmedOffRoute,
            isRerouting = isRerouting,
            statusMessage = aheadAlertMessage
        )
    }

    private fun checkRoadAlertsAhead(
        currentCoords: Coordinates,
        route: Route,
        currentSegmentIndex: Int
    ): String? {
        for (alert in activeAlerts) {
            val alertCoords = Coordinates(alert.latitude, alert.longitude)
            val distToUser = GeometryUtils.haversineDistanceMeters(currentCoords, alertCoords)
            if (distToUser > ROAD_ALERT_TRIGGER_METERS) continue

            val (distToRoute, alertSegment) = GeometryUtils.distanceToPolylineInRange(
                point = alertCoords,
                polyline = route.polyline,
                startIndex = currentSegmentIndex,
                endIndex = route.polyline.lastIndex - 1
            )
            if (distToRoute <= ROAD_ALERT_ROUTE_CORRIDOR_METERS && alertSegment >= currentSegmentIndex) {
                val msg = "Попереду (${distToUser.toInt()} м): ${alert.type.displayName}"
                if (notifiedAlertIds.add(alert.id)) {
                    notificationService.showManeuverNotification(
                        title = msg,
                        message = alert.description.ifBlank { "Будьте уважні на цій ділянці маршруту" }
                    )
                }
                return msg
            }
        }
        return null
    }
}
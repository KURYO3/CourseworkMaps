package ua.kpi.mapapp.ui.routing

import ua.kpi.mapapp.data.models.LocationData
import ua.kpi.mapapp.data.models.Maneuver
import ua.kpi.mapapp.data.models.Route

data class NavigationState(
    val isNavigating: Boolean = false,
    val hasArrived: Boolean = false,
    val activeRoute: Route? = null,
    val currentLocation: LocationData? = null,
    val currentManeuver: Maneuver? = null,
    val nextManeuver: Maneuver? = null,
    val distanceToNextManeuverMetres: Int = 0,
    val remainingDistanceMetres: Int = 0,
    val remainingDurationSeconds: Int = 0,
    val isOffRoute: Boolean = false,
    val isRerouting: Boolean = false,
    val statusMessage: String? = null
)
package ua.kpi.mapapp.ui.routing

import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode

data class RoutingUiState(
    val startPoint: Coordinates? = null,
    val endPoint: Coordinates? = null,
    val startName: String = "Моє місцезнаходження",
    val endName: String = "",
    val routes: List<Route> = emptyList(),
    val selectedRoute: Route? = null,
    val transportMode: TransportMode = TransportMode.AUTO,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)
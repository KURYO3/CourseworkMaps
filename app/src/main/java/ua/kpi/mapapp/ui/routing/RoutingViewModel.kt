package ua.kpi.mapapp.ui.routing

import androidx.lifecycle.ViewModel
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.TransportMode

class RoutingViewModel : ViewModel() {
    fun setCurrentUser(userId: Long?) {}
    fun stopNavigation() {}
    fun calculateRoutes(
        start: Coordinates,
        end: Coordinates,
        mode: TransportMode = TransportMode.AUTO,
        startName: String = "",
        endName: String = ""
    ) {}
}

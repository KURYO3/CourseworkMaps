package ua.kpi.mapapp.ui.routing

import androidx.fragment.app.Fragment
import org.maplibre.android.maps.MapLibreMap

interface RoutingMapBridge {
    fun getMapLibreMap(): MapLibreMap?
    fun centerCameraOn(latitude: Double, longitude: Double)
    fun renderNavigationPanel(state: NavigationState)
}

class RoutingFragment : Fragment()

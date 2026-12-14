package ua.kpi.mapapp.ui.routing

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.models.Route
import ua.kpi.mapapp.data.models.TransportMode
import ua.kpi.mapapp.databinding.FragmentRoutingBinding

interface RoutingMapBridge {
    fun getMapLibreMap(): MapLibreMap?
    fun centerCameraOn(latitude: Double, longitude: Double)
    fun renderNavigationPanel(state: NavigationState)
}

class RoutingFragment : Fragment(R.layout.fragment_routing) {

    private var _binding: FragmentRoutingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RoutingViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { RoutingViewModelFactory(requireContext()) }
    )
    private val mapBridge: RoutingMapBridge? get() = parentFragment as? RoutingMapBridge

    private val drawnPolylines = mutableListOf<Polyline>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentRoutingBinding.bind(view)

        setupListeners()
        observeStates()
    }

    private fun setupListeners() {
        binding.btnCloseRouting.setOnClickListener {
            clearPolylines()
            viewModel.clearRouteSelection()
        }

        binding.chipGroupTransport.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipAuto -> TransportMode.AUTO
                R.id.chipPedestrian -> TransportMode.PEDESTRIAN
                R.id.chipBicycle -> TransportMode.BICYCLE
                R.id.chipPublicTransport -> TransportMode.PUBLIC_TRANSPORT
                else -> return@setOnCheckedStateChangeListener
            }
            viewModel.changeTransportMode(mode)
        }

        binding.btnFavoriteRoute.setOnClickListener {
            viewModel.uiState.value.selectedRoute?.let { viewModel.toggleFavorite(it) }
        }

        binding.btnStartNavigation.setOnClickListener {
            viewModel.startNavigation()
        }
    }

    private fun observeStates() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state -> renderRoutingState(state) }
                }
                launch {
                    viewModel.navigationState.collect { navState ->
                        mapBridge?.renderNavigationPanel(navState)
                        binding.routingCard.isVisible =
                            !navState.isNavigating && (stateHasContent(viewModel.uiState.value))
                        navState.currentLocation?.let { loc ->
                            mapBridge?.centerCameraOn(
                                loc.coordinates.latitude,
                                loc.coordinates.longitude
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stateHasContent(state: RoutingUiState): Boolean =
        state.isLoading || state.routes.isNotEmpty() || state.endPoint != null

    private fun renderRoutingState(state: RoutingUiState) {
        val isNavigating = viewModel.navigationState.value.isNavigating
        binding.routingCard.isVisible = !isNavigating && stateHasContent(state)
        binding.progressRouting.isVisible = state.isLoading
        binding.tvRouteTitle.text = "${state.startName} → ${state.endName}"

        val selected = state.selectedRoute
        binding.btnStartNavigation.isEnabled = selected != null && !state.isLoading
        binding.btnFavoriteRoute.isEnabled = selected != null && !state.isLoading
        binding.btnFavoriteRoute.text =
            if (selected?.isFavorite == true) "★ Збережено" else "Зберегти"

        renderRouteOptionsList(state.routes, selected?.id)

        state.errorMessage?.let { msg ->
            Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
            viewModel.clearErrorMessage()
        }

        val map = mapBridge?.getMapLibreMap() ?: return
        renderRoutesOnMap(map, state.routes, selected?.id)
    }

    private fun renderRouteOptionsList(routes: List<Route>, selectedId: String?) {
        val container = binding.routesContainer
        container.removeAllViews()

        routes.forEachIndexed { index, route ->
            val isSelected = route.id == selectedId
            val card = MaterialCardView(requireContext()).apply {
                radius = 16f
                strokeWidth = if (isSelected) 4 else 1
                strokeColor = if (isSelected) Color.parseColor("#1565C0") else Color.LTGRAY
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 10 }
                setOnClickListener { viewModel.selectRoute(route.id) }
            }

            val mins = (route.durationSeconds / 60).coerceAtLeast(1)
            val km = String.format("%.1f км", route.distanceMetres / 1000.0)
            val label = if (index == 0) "Основний" else "Альтернатива $index"

            val tv = TextView(requireContext()).apply {
                text = "$label • $mins хв ($km)"
                textSize = 14f
                setPadding(24, 18, 24, 18)
                setTextColor(if (isSelected) Color.parseColor("#1565C0") else Color.DKGRAY)
            }

            card.addView(tv)
            container.addView(card)
        }
    }

    private fun renderRoutesOnMap(
        map: MapLibreMap,
        routes: List<Route>,
        selectedRouteId: String?
    ) {
        if (map.style?.isFullyLoaded != true) return
        clearPolylines()
        if (routes.isEmpty()) return

        routes.filter { it.id != selectedRouteId }.forEach { alt ->
            val pts = alt.polyline.map { LatLng(it.latitude, it.longitude) }
            if (pts.isNotEmpty()) {
                drawnPolylines.add(
                    map.addPolyline(
                        PolylineOptions()
                            .addAll(pts)
                            .color(Color.parseColor("#9E9E9E"))
                            .width(5f)
                    )
                )
            }
        }

        // Малюємо обраний маршрут поверх альтернативних.
        val primary = routes.firstOrNull { it.id == selectedRouteId } ?: routes.first()
        val primaryPts = primary.polyline.map { LatLng(it.latitude, it.longitude) }
        if (primaryPts.isNotEmpty()) {
            drawnPolylines.add(
                map.addPolyline(
                    PolylineOptions()
                        .addAll(primaryPts)
                        .color(Color.parseColor("#1565C0"))
                        .width(7f)
                )
            )
        }
    }

    private fun clearPolylines() {
        val map = mapBridge?.getMapLibreMap()
        if (map != null) {
            drawnPolylines.forEach { runCatching { map.removePolyline(it) } }
        }
        drawnPolylines.clear()
    }

    override fun onDestroyView() {
        clearPolylines()
        _binding = null
        super.onDestroyView()
    }
}
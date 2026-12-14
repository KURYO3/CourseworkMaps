package ua.kpi.mapapp.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import ua.kpi.mapapp.MainActivity
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.local.AppDatabase
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.ui.alerts.displayName
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.remote.ApiConfig
import ua.kpi.mapapp.data.remote.alerts.RealtimeAlertsDataSource
import ua.kpi.mapapp.data.repository.AlertRepository
import ua.kpi.mapapp.data.repository.PoiRepository
import ua.kpi.mapapp.data.repository.SavedPlacesRepository
import ua.kpi.mapapp.databinding.BottomSheetPlaceBinding
import ua.kpi.mapapp.databinding.FragmentMapBinding
import ua.kpi.mapapp.services.LocationService
import ua.kpi.mapapp.ui.alerts.AlertCreatorDialog
import ua.kpi.mapapp.ui.alerts.AlertCreatorHost
import ua.kpi.mapapp.ui.alerts.AlertViewModel
import ua.kpi.mapapp.ui.common.PlaceAdapter
import ua.kpi.mapapp.ui.common.applySystemBarInsets
import ua.kpi.mapapp.ui.common.hideKeyboard
import ua.kpi.mapapp.ui.poi.PoiBottomSheet
import ua.kpi.mapapp.ui.poi.PoiSheetHost
import ua.kpi.mapapp.ui.poi.PoiViewModel
import ua.kpi.mapapp.ui.poi.PoiViewModelFactory
import ua.kpi.mapapp.ui.poi.PoiEditorDialog
import ua.kpi.mapapp.ui.poi.PoiEditorHost
import ua.kpi.mapapp.ui.routing.SavedRoutesBottomSheet
import ua.kpi.mapapp.ui.routing.NavigationState
import ua.kpi.mapapp.ui.routing.RoutingMapBridge
import ua.kpi.mapapp.ui.routing.RoutingViewModel
import ua.kpi.mapapp.ui.routing.RoutingViewModelFactory
import ua.kpi.mapapp.ui.saved.SavedPlacesFragment
import ua.kpi.mapapp.ui.search.SearchUiState
import ua.kpi.mapapp.ui.search.SearchViewModel
import java.util.Locale
import kotlin.math.hypot

class MapFragment : Fragment(), RoutingMapBridge, PoiSheetHost, AlertCreatorHost, PoiEditorHost {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels()
    private val searchViewModel: SearchViewModel by viewModels()
    private val routingViewModel: RoutingViewModel by viewModels {
        RoutingViewModelFactory(requireContext())
    }
    private val poiViewModel: PoiViewModel by viewModels {
        val db = AppDatabase.getInstance(requireContext())
        val repo = PoiRepository(db.poiCacheDao())
        val savedRepo = SavedPlacesRepository(requireContext())
        PoiViewModelFactory(repo, savedRepo)
    }
    private val alertViewModel: AlertViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = AlertRepository(RealtimeAlertsDataSource())
                return AlertViewModel(repo) as T
            }
        }
    }

    private lateinit var locationService: LocationService
    private var maplibreMap: MapLibreMap? = null
    private var cameraRequestJob: Job? = null

    private enum class MapLayer(val styleId: String, val titleRes: Int) {
        LIGHT("alidade_smooth", R.string.layer_light),
        DARK("alidade_smooth_dark", R.string.layer_dark),
        OUTDOORS("outdoors", R.string.layer_outdoors),
        BRIGHT("osm_bright", R.string.layer_bright)
    }

    private var currentLayer = MapLayer.LIGHT
    private var isStyleRequested = false

    private data class City(val name: String, val center: LatLng)

    private val cities = listOf(
        City("Київ", LatLng(50.4490, 30.4570)),
        City("Львів", LatLng(49.8397, 24.0297)),
        City("Одеса", LatLng(46.4825, 30.7233)),
        City("Харків", LatLng(49.9935, 36.2304)),
        City("Дніпро", LatLng(48.4647, 35.0462))
    )

    private val searchAdapter = PlaceAdapter(onClick = { place -> onSearchResultClicked(place) })

    private var selectedMarker: Marker? = null
    private var markerIconFactory: MarkerIconFactory? = null
    private val poiMarkers = mutableListOf<Marker>()
    private val alertMarkers = mutableListOf<Marker>()
    private var poiByMarkerId: Map<Long, POI> = emptyMap()
    private var alertByMarkerId: Map<Long, Alert> = emptyMap()

    private val accumulatedPoisById = LinkedHashMap<String, POI>()
    private var lastRenderedPoiIds: List<String>? = null
    private var lastRenderedAlertsSnapshot: List<Alert>? = null
    private var lastFetchedCenter: LatLng? = null
    private var lastFetchedCategory: PoiType? = null
    private var activePoiCategory: PoiType? = null

    private var placeSheet: BottomSheetDialog? = null
    private var savedStateObserver: Observer<Boolean>? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (!isAdded) return@registerForActivityResult
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            enableLocationComponent()
            centerOnUserLocation()
        } else {
            showMessage(getString(R.string.location_permission_denied))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(requireContext())
        locationService = LocationService(requireContext())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.mapView.onCreate(savedInstanceState)
        isStyleRequested = false
        markerIconFactory = MarkerIconFactory(requireContext())

        routingViewModel.setCurrentUser(AuthRepository.getInstance(requireContext()).currentUserId)

        binding.topUiContainer.applySystemBarInsets(top = true)
        binding.bottomCardContent.applySystemBarInsets(bottom = true)

        setupBottomPanel()
        setupSearch()
        setupRoutingControls()

        parentFragmentManager.setFragmentResultListener(
            SavedPlacesFragment.RESULT_KEY, viewLifecycleOwner
        ) { _, bundle ->
            showPlace(SavedPlacesFragment.placeFromResult(bundle))
        }

        binding.mapView.getMapAsync { map ->
            if (!isAdded || _binding == null) return@getMapAsync
            this.maplibreMap = map
            map.uiSettings.isCompassEnabled = false
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            initMapStyle(map)
        }

        binding.bottomCard.doOnLayout { updateMapUiMargins() }
    }

    private fun setupRoutingControls() {
        binding.navigationPanel.onStopClickListener = {
            routingViewModel.stopNavigation()
        }
    }

    private fun initMapStyle(map: MapLibreMap) {
        if (isStyleRequested) return
        isStyleRequested = true

        val city = cities.first()
        binding.tvCity.text = city.name

        map.setStyle(Style.Builder().fromUri(ApiConfig.styleUrl(currentLayer.styleId))) { _ ->
            if (!isAdded || _binding == null || maplibreMap == null) return@setStyle
            if (viewModel.selectedPlace.value == null) {
                map.cameraPosition = CameraPosition.Builder()
                    .target(city.center)
                    .zoom(14.0)
                    .build()
            }

            if (hasLocationPermission()) enableLocationComponent()
            updateMapUiMargins()

            setupUiListeners()
            observePoiAndAlerts()
            schedulePoiRequest(force = true, debounceMs = 150L)

            viewModel.selectedPlace.value?.let { addSelectedMarker(it) }
        }
    }

    private fun updateMapUiMargins() {
        val map = maplibreMap ?: return
        val b = _binding ?: return
        val bottom = b.bottomCard.height + dp(8)
        map.uiSettings.setLogoMargins(dp(16), 0, 0, bottom)
        map.uiSettings.setAttributionMargins(dp(100), 0, 0, bottom)
    }

    private fun setupUiListeners() {
        val map = maplibreMap ?: return

        binding.fabMyLocation.setOnClickListener {
            if (hasLocationPermission()) {
                enableLocationComponent()
                centerOnUserLocation()
            } else {
                requestLocationPermission()
            }
        }

        map.addOnCameraMoveListener {
            _binding?.ivCompassArrow?.rotation = -map.cameraPosition.bearing.toFloat()
        }
        map.addOnCameraIdleListener {
            if (!isAdded || _binding == null) return@addOnCameraIdleListener
            map.cameraPosition.target?.let {
                searchViewModel.focusPoint = Coordinates(it.latitude, it.longitude)
            }
            schedulePoiRequest(force = false, debounceMs = 400L)
        }
        binding.btnCompass.setOnClickListener {
            map.animateCamera(CameraUpdateFactory.bearingTo(0.0), 400)
        }

        binding.btnLayers.setOnClickListener { showLayersDialog() }
        binding.cardCity.setOnClickListener { showCityDialog() }

        binding.chipGroupCategories.setOnCheckedStateChangeListener { _, checkedIds ->
            val category = when (checkedIds.firstOrNull()) {
                R.id.chipCafes -> PoiType.CAFE
                R.id.chipTransport -> PoiType.TRANSPORT
                R.id.chipParks -> PoiType.PARK
                else -> null
            }
            activePoiCategory = category
            viewModel.onCategorySelected(category)
            poiViewModel.selectCategory(category)
            lastRenderedPoiIds = null
            refreshDisplayedPoiMarkers()
            schedulePoiRequest(force = true, debounceMs = 200L)
        }

        map.setOnMarkerClickListener { marker ->
            val clickedPoi = poiByMarkerId[marker.id]
            if (clickedPoi != null) {
                poiViewModel.selectPoi(clickedPoi)
                openPoiBottomSheet(clickedPoi)
                return@setOnMarkerClickListener true
            }

            val clickedAlert = alertByMarkerId[marker.id]
            if (clickedAlert != null) {
                showAlertDetailsDialog(clickedAlert)
                return@setOnMarkerClickListener true
            }

            false
        }

        map.addOnMapLongClickListener { point ->
            if (!isAdded) return@addOnMapLongClickListener true
            val coordsLabel = String.format(Locale.US, "%.4f, %.4f", point.latitude, point.longitude)
            val options = arrayOf(
                "Прокласти маршрут сюди",
                "Додати дорожнє попередження",
                "Додати точку інтересу"
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(coordsLabel)
                .setItems(options) { _, which ->
                    if (!isAdded) return@setItems
                    when (which) {
                        0 -> {
                            val targetPlace = Place(
                                id = "custom:${point.latitude},${point.longitude}",
                                name = coordsLabel,
                                address = "",
                                latitude = point.latitude,
                                longitude = point.longitude
                            )
                            addSelectedMarker(targetPlace)
                            startRouteTo(
                                destination = Coordinates(point.latitude, point.longitude),
                                destinationName = targetPlace.name
                            )
                        }
                        1 -> {
                            val userId = AuthRepository.getInstance(requireContext()).currentUserId
                            if (userId == null) {
                                showMessage("Увійдіть в акаунт, щоб додавати дорожні попередження")
                            } else {
                                AlertCreatorDialog.newInstance(point.latitude, point.longitude)
                                    .show(childFragmentManager, AlertCreatorDialog.TAG)
                            }
                        }
                        2 -> openPoiCreator(point.latitude, point.longitude)
                        3 -> SavedRoutesBottomSheet.newInstance()
                            .show(childFragmentManager, SavedRoutesBottomSheet.TAG)
                    }
                }
                .show()
            true
        }
    }

    private fun openPoiCreator(lat: Double, lon: Double) {
        val userId = AuthRepository.getInstance(requireContext()).currentUserId
        if (userId == null) {
            showMessage("Увійдіть в акаунт, щоб додавати точки інтересу")
            return
        }
        PoiEditorDialog.newInstanceForCreate(lat, lon)
            .show(childFragmentManager, PoiEditorDialog.TAG)
    }

    override fun onEditPoi(poi: POI) {
        PoiEditorDialog.newInstanceForEdit(poi)
            .show(childFragmentManager, PoiEditorDialog.TAG)
    }

    override fun onDeletePoi(poi: POI) {
        val userId = AuthRepository.getInstance(requireContext()).currentUserId
        poiViewModel.deletePoi(poi, userId) { deletedId ->
            accumulatedPoisById.remove(deletedId)
            lastRenderedPoiIds = null
            refreshDisplayedPoiMarkers()
        }
    }

    override fun onPoiFormSubmitted(
        existingId: String?,
        name: String,
        type: PoiType,
        latitude: Double,
        longitude: Double,
        address: String,
        description: String
    ) {
        val userId = AuthRepository.getInstance(requireContext()).currentUserId
        if (existingId.isNullOrBlank()) {
            poiViewModel.createPoi(name, type, latitude, longitude, address, description, userId) { created ->
                accumulatedPoisById[created.id] = created
                lastRenderedPoiIds = null
                refreshDisplayedPoiMarkers()
            }
        } else {
            poiViewModel.updatePoi(existingId, name, type, address, description, userId) { updated ->
                accumulatedPoisById[updated.id] = updated
                lastRenderedPoiIds = null
                refreshDisplayedPoiMarkers()
            }
        }
    }

    override fun onAlertFormSubmitted(
        type: AlertType,
        latitude: Double,
        longitude: Double,
        description: String
    ) {
        val userId = AuthRepository.getInstance(requireContext()).currentUserId?.toString().orEmpty()
        val submitted = alertViewModel.publishAlert(
            type = type,
            latitude = latitude,
            longitude = longitude,
            description = description,
            authorId = userId
        )
        if (submitted) {
            showMessage("Дорожнє попередження додано")
        }
    }

    override fun onBuildRouteToPoi(poi: POI) {
        startRouteTo(
            destination = Coordinates(poi.latitude, poi.longitude),
            destinationName = poi.name
        )
    }

    private fun setupBottomPanel() {
        binding.btnVoiceSearch.setOnClickListener {
            showMessage(getString(R.string.voice_not_ready))
        }

        selectNavItem(binding.navMap)
        binding.navMap.setOnClickListener { selectNavItem(binding.navMap) }
        binding.navRoutes.setOnClickListener {
            closeSearch()
            SavedRoutesBottomSheet.newInstance()
                .show(childFragmentManager, SavedRoutesBottomSheet.TAG)
        }
        binding.navSaved.setOnClickListener {
            closeSearch()
            (activity as? MainActivity)?.openSavedPlaces()
        }
        binding.navProfile.setOnClickListener {
            closeSearch()
            (activity as? MainActivity)?.openProfile()
        }
    }

    private fun selectNavItem(item: TextView) {
        listOf(binding.navMap, binding.navSaved, binding.navProfile).forEach {
            it.isSelected = it == item
        }
    }

    private fun setupSearch() {
        binding.rvSearchResults.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchResults.adapter = searchAdapter

        binding.etSearch.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) searchViewModel.setActive(true)
        }
        binding.etSearch.doAfterTextChanged { text ->
            val value = text?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
            binding.btnVoiceSearch.visibility = if (value.isEmpty()) View.VISIBLE else View.GONE
            searchViewModel.onQueryChanged(value)
        }
        binding.etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchAdapter.currentList.firstOrNull()?.let { onSearchResultClicked(it) }
                    ?: v.hideKeyboard()
                true
            } else false
        }
        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.text?.clear()
            binding.etSearch.requestFocus()
        }
        binding.btnClearHistory.setOnClickListener { searchViewModel.clearHistory() }

        searchViewModel.state.observe(viewLifecycleOwner) { renderSearch(it) }
    }

    private fun renderSearch(state: SearchUiState) {
        val b = _binding ?: return
        val hasContent = state.items.isNotEmpty() || state.isLoading || state.message != null
        b.searchResultsPanel.visibility =
            if (state.mode != SearchUiState.Mode.HIDDEN && hasContent) View.VISIBLE else View.GONE

        b.historyHeader.visibility =
            if (state.mode == SearchUiState.Mode.HISTORY && state.items.isNotEmpty()) View.VISIBLE else View.GONE
        b.searchProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        b.tvSearchMessage.visibility = if (state.message != null) View.VISIBLE else View.GONE
        state.message?.let { b.tvSearchMessage.setText(it) }

        searchAdapter.iconRes =
            if (state.mode == SearchUiState.Mode.HISTORY) R.drawable.ic_history else R.drawable.ic_place
        searchAdapter.submitList(state.items)

        b.rvSearchResults.layoutParams = b.rvSearchResults.layoutParams.apply {
            height = if (state.items.size > 5) dp(300) else ViewGroup.LayoutParams.WRAP_CONTENT
        }
    }

    private fun onSearchResultClicked(place: Place) {
        searchViewModel.onPlaceSelected(place)
        closeSearch()
        binding.etSearch.setText(place.name)
        showPlace(place)
    }

    private fun closeSearch() {
        val b = _binding ?: return
        searchViewModel.setActive(false)
        b.etSearch.hideKeyboard()
    }

    private fun showPlace(place: Place) {
        viewModel.selectPlace(place)
        val map = maplibreMap ?: return
        map.locationComponent.takeIf { it.isLocationComponentActivated }?.cameraMode = CameraMode.NONE
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(place.latitude, place.longitude), 16.0), 800
        )
        addSelectedMarker(place)
        showPlaceSheet(place)
    }

    private fun addSelectedMarker(place: Place) {
        val map = maplibreMap ?: return
        if (map.style?.isFullyLoaded != true) return
        selectedMarker?.let { runCatching { map.removeMarker(it) } }
        val options = MarkerOptions()
            .position(LatLng(place.latitude, place.longitude))
            .title(place.name)
            .snippet(place.address)
        markerIconFactory?.forSelectedPlace()?.let { options.icon(it) }
        selectedMarker = runCatching { map.addMarker(options) }.getOrNull()
    }

    private fun showPlaceSheet(place: Place) {
        if (!isAdded) return
        placeSheet?.dismiss()
        val sheetBinding = BottomSheetPlaceBinding.inflate(layoutInflater)
        val dialog = BottomSheetDialog(requireContext())
        dialog.setContentView(sheetBinding.root)

        sheetBinding.tvPlaceName.text = place.name
        sheetBinding.tvPlaceAddress.text = place.address
        sheetBinding.tvPlaceAddress.visibility = if (place.address.isBlank()) View.GONE else View.VISIBLE
        sheetBinding.tvPlaceCoordinates.text =
            String.format(Locale.US, "%.5f, %.5f", place.latitude, place.longitude)

        val observer = Observer<Boolean> { saved ->
            sheetBinding.btnSave.setText(if (saved) R.string.place_saved else R.string.place_save)
            sheetBinding.btnSave.setIconResource(if (saved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark)
        }
        savedStateObserver?.let { viewModel.isSelectedPlaceSaved.removeObserver(it) }
        savedStateObserver = observer
        viewModel.isSelectedPlaceSaved.observe(viewLifecycleOwner, observer)

        sheetBinding.btnSave.setOnClickListener {
            val wasSaved = viewModel.isSelectedPlaceSaved.value == true
            if (viewModel.toggleSaveSelectedPlace()) {
                showMessage(getString(if (wasSaved) R.string.place_removed_toast else R.string.place_saved_toast))
            } else {
                showMessage(getString(R.string.place_login_required))
            }
        }

        sheetBinding.btnRoute.setOnClickListener {
            dialog.dismiss()
            startRouteTo(
                destination = Coordinates(place.latitude, place.longitude),
                destinationName = place.name
            )
        }

        dialog.setOnDismissListener {
            viewModel.isSelectedPlaceSaved.removeObserver(observer)
            if (savedStateObserver === observer) savedStateObserver = null
            if (placeSheet === dialog) placeSheet = null
        }
        placeSheet = dialog
        dialog.show()
    }

    private fun startRouteTo(destination: Coordinates, destinationName: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (!isAdded) return@launch
            val gpsLoc = currentUserLocation() ?: locationService.getCurrentLocation()?.coordinates
            val fallbackStart = Coordinates(cities.first().center.latitude, cities.first().center.longitude)
            val start = gpsLoc ?: fallbackStart
            val startLabel = if (gpsLoc != null) "Моє місцезнаходження" else "Київ (КПІ)"

            routingViewModel.calculateRoutes(
                start = start,
                end = destination,
                startName = startLabel,
                endName = destinationName
            )
        }
    }

    private fun showLayersDialog() {
        if (!isAdded) return
        val layers = MapLayer.entries
        val titles = layers.map { getString(it.titleRes) }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.layers)
            .setSingleChoiceItems(titles, layers.indexOf(currentLayer)) { dialog, which ->
                dialog.dismiss()
                applyLayer(layers[which])
            }
            .show()
    }

    private fun applyLayer(layer: MapLayer) {
        if (layer == currentLayer) return
        val map = maplibreMap ?: return
        currentLayer = layer
        lastRenderedPoiIds = null
        lastRenderedAlertsSnapshot = null
        markerIconFactory?.clear()
        map.setStyle(Style.Builder().fromUri(ApiConfig.styleUrl(layer.styleId))) { _ ->
            if (!isAdded || _binding == null || maplibreMap == null) return@setStyle
            if (hasLocationPermission()) enableLocationComponent()
            viewModel.selectedPlace.value?.let { addSelectedMarker(it) }
            refreshDisplayedPoiMarkers()
            showAlertMarkers(alertViewModel.uiState.value.alerts)
        }
    }

    private fun showCityDialog() {
        if (!isAdded) return
        val names = cities.map { it.name }.toTypedArray()
        val current = cities.indexOfFirst { it.name == binding.tvCity.text.toString() }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.choose_city)
            .setSingleChoiceItems(names, current) { dialog, which ->
                dialog.dismiss()
                val city = cities[which]
                binding.tvCity.text = city.name
                maplibreMap?.locationComponent?.takeIf { it.isLocationComponentActivated }
                    ?.cameraMode = CameraMode.NONE
                maplibreMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(city.center, 13.0), 800)
            }
            .show()
    }

    private fun requestLocationPermission() {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        locationPermissionLauncher.launch(perms.toTypedArray())
    }

    private fun hasLocationPermission(): Boolean {
        val ctx = context ?: return false
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    private fun enableLocationComponent() {
        val map = maplibreMap ?: return
        val style = map.style ?: return
        if (!style.isFullyLoaded || !hasLocationPermission()) return

        val component = map.locationComponent
        if (!component.isLocationComponentActivated) {
            component.activateLocationComponent(
                LocationComponentActivationOptions.builder(requireContext(), style)
                    .useDefaultLocationEngine(true)
                    .build()
            )
        }
        component.isLocationComponentEnabled = true
        component.renderMode = RenderMode.COMPASS
    }

    @SuppressLint("MissingPermission")
    private fun currentUserLocation(): Coordinates? {
        val component = maplibreMap?.locationComponent ?: return null
        if (!component.isLocationComponentActivated) return null
        return component.lastKnownLocation?.let { Coordinates(it.latitude, it.longitude) }
    }

    @SuppressLint("MissingPermission")
    private fun centerOnUserLocation() {
        val map = maplibreMap ?: return
        val component = map.locationComponent
        if (!component.isLocationComponentActivated) return

        val location = component.lastKnownLocation
        if (location != null) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(location.latitude, location.longitude), 16.0),
                800
            )
        } else {
            showMessage(getString(R.string.location_unknown))
        }
        component.cameraMode = CameraMode.TRACKING
    }

    private fun showMessage(text: String) {
        if (!isAdded) return
        val b = _binding ?: return
        Snackbar.make(b.mapRoot, text, Snackbar.LENGTH_SHORT)
            .setAnchorView(b.bottomCard)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun observePoiAndAlerts() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    poiViewModel.uiState.collect { state ->
                        if (state.pois.isNotEmpty()) {
                            for (poi in state.pois) {
                                accumulatedPoisById[poi.id] = poi
                            }
                            refreshDisplayedPoiMarkers()
                        }
                        state.errorMessage?.let { msg ->
                            showMessage(msg)
                            poiViewModel.clearErrorMessage()
                        }
                    }
                }
                launch {
                    poiViewModel.statusMessage.collect { msg ->
                        if (!msg.isNullOrBlank()) {
                            showMessage(msg)
                            poiViewModel.clearStatusMessage()
                        }
                    }
                }
                launch {
                    alertViewModel.uiState.collect { state ->
                        routingViewModel.updateRoadAlerts(state.alerts)
                        showAlertMarkers(state.alerts)
                        state.errorMessage?.let { msg ->
                            showMessage(msg)
                            alertViewModel.clearErrorMessage()
                        }
                    }
                }
            }
        }
    }

    private fun schedulePoiRequest(force: Boolean, debounceMs: Long) {
        cameraRequestJob?.cancel()
        cameraRequestJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(debounceMs)
            if (!isAdded || _binding == null) return@launch
            requestPoisForCurrentCamera(force = force)
        }
    }

    private fun requestPoisForCurrentCamera(force: Boolean) {
        val map = maplibreMap ?: return
        if (map.style?.isFullyLoaded != true) return
        val target = map.cameraPosition.target ?: cities.first().center
        val prevCenter = lastFetchedCenter
        val movedEnough = prevCenter == null ||
                hypot(target.latitude - prevCenter.latitude, target.longitude - prevCenter.longitude) >= 0.008
        val categoryChanged = activePoiCategory != lastFetchedCategory

        if (!force && !movedEnough && !categoryChanged) {
            refreshDisplayedPoiMarkers()
            return
        }

        lastFetchedCenter = target
        lastFetchedCategory = activePoiCategory

        val delta = 0.025
        val bounds = MapBounds(
            minLat = target.latitude - delta,
            minLon = target.longitude - delta,
            maxLat = target.latitude + delta,
            maxLon = target.longitude + delta
        )
        poiViewModel.loadPois(bounds, activePoiCategory)
    }

    private fun refreshDisplayedPoiMarkers() {
        val center = maplibreMap?.cameraPosition?.target ?: cities.first().center
        val filtered = accumulatedPoisById.values
            .filter { activePoiCategory == null || it.type == activePoiCategory }
            .sortedWith(
                compareBy<POI> { hypot(it.latitude - center.latitude, it.longitude - center.longitude) }
                    .thenBy { it.id }
            )
            .take(25)
        showPoiMarkers(filtered)
    }

    private fun openPoiBottomSheet(poi: POI) {
        if (!isAdded) return
        PoiBottomSheet.newInstance(poi).show(childFragmentManager, PoiBottomSheet.TAG)
    }

    private fun showAlertDetailsDialog(alert: Alert) {
        if (!isAdded) return
        val currentUid = AuthRepository.getInstance(requireContext()).currentUserId?.toString()
        val isOwner = !currentUid.isNullOrBlank() && currentUid == alert.authorId

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Дорожнє попередження: ${alert.type.displayName}")
            .setMessage(alert.description.ifBlank { "Без додаткового опису" })
            .setPositiveButton("Закрити", null)

        if (isOwner) {
            builder.setNeutralButton("Видалити попередження") { _, _ ->
                if (alertViewModel.removeAlert(alert, currentUid)) {
                    showMessage("Дорожнє попередження видалено")
                }
            }
        }
        builder.show()
    }

    private fun showPoiMarkers(pois: List<POI>) {
        val map = maplibreMap ?: return
        if (map.style?.isFullyLoaded != true) return

        val nextIds = pois.map { it.id }
        if (nextIds == lastRenderedPoiIds) return
        lastRenderedPoiIds = nextIds

        poiMarkers.forEach { marker ->
            runCatching { map.removeMarker(marker) }
        }
        poiMarkers.clear()

        val mapped = mutableMapOf<Long, POI>()
        for (poi in pois) {
            val options = MarkerOptions()
                .position(LatLng(poi.latitude, poi.longitude))
                .title(poi.name)
                .snippet(poi.description)
            markerIconFactory?.forPoi(poi.type)?.let { options.icon(it) }
            runCatching { map.addMarker(options) }.getOrNull()?.let { marker ->
                poiMarkers.add(marker)
                mapped[marker.id] = poi
            }
        }
        poiByMarkerId = mapped
    }

    private fun showAlertMarkers(alerts: List<Alert>) {
        val map = maplibreMap ?: return
        if (map.style?.isFullyLoaded != true) return

        if (alerts == lastRenderedAlertsSnapshot) return
        lastRenderedAlertsSnapshot = alerts

        alertMarkers.forEach { marker ->
            runCatching { map.removeMarker(marker) }
        }
        alertMarkers.clear()

        val mapped = mutableMapOf<Long, Alert>()
        for (alert in alerts) {
            val options = MarkerOptions()
                .position(LatLng(alert.latitude, alert.longitude))
                .title("⚠ ${alert.type.displayName}")
                .snippet(alert.description)
            markerIconFactory?.forAlert(alert.type)?.let { options.icon(it) }
            runCatching { map.addMarker(options) }.getOrNull()?.let { marker ->
                alertMarkers.add(marker)
                mapped[marker.id] = alert
            }
        }
        alertByMarkerId = mapped
    }

    override fun getMapLibreMap(): MapLibreMap? = maplibreMap

    override fun centerCameraOn(latitude: Double, longitude: Double) {
        maplibreMap?.animateCamera(
            CameraUpdateFactory.newLatLng(LatLng(latitude, longitude))
        )
    }

    override fun renderNavigationPanel(state: NavigationState) {
        _binding?.navigationPanel?.render(state)
    }

    override fun onStart() { super.onStart(); _binding?.mapView?.onStart() }
    override fun onResume() { super.onResume(); _binding?.mapView?.onResume() }
    override fun onPause() {
        cameraRequestJob?.cancel()
        super.onPause()
        _binding?.mapView?.onPause()
    }
    override fun onStop() { super.onStop(); _binding?.mapView?.onStop() }
    override fun onLowMemory() { super.onLowMemory(); _binding?.mapView?.onLowMemory() }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        _binding?.mapView?.onSaveInstanceState(outState)
    }
    override fun onDestroyView() {
        cameraRequestJob?.cancel()
        cameraRequestJob = null
        super.onDestroyView()
        placeSheet?.dismiss()
        placeSheet = null
        selectedMarker = null
        poiMarkers.clear()
        alertMarkers.clear()
        poiByMarkerId = emptyMap()
        alertByMarkerId = emptyMap()
        lastRenderedPoiIds = null
        lastRenderedAlertsSnapshot = null
        _binding?.rvSearchResults?.adapter = null
        _binding?.mapView?.onDestroy()
        markerIconFactory?.clear()
        markerIconFactory = null
        maplibreMap = null
        _binding = null
    }
}
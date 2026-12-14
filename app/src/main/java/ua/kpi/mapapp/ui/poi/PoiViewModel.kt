package ua.kpi.mapapp.ui.poi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.models.PoiUiState
import ua.kpi.mapapp.data.repository.PoiRepository
import ua.kpi.mapapp.data.repository.SavedPlacesRepository

class PoiViewModel : ViewModel() {
    val uiState: StateFlow<PoiUiState> = MutableStateFlow(PoiUiState())
    val statusMessage: StateFlow<String?> = MutableStateFlow(null)

    fun loadPois(bounds: MapBounds, category: PoiType?) {}
    fun selectCategory(category: PoiType?) {}
    fun selectPoi(poi: POI?) {}
    fun clearErrorMessage() {}
    fun clearStatusMessage() {}
}

class PoiViewModelFactory(
    repository: PoiRepository,
    savedPlacesRepository: SavedPlacesRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = PoiViewModel() as T
}

package ua.kpi.mapapp.ui.poi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.models.POI
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.models.PoiUiState
import ua.kpi.mapapp.data.repository.PoiRepository
import ua.kpi.mapapp.data.repository.SavedPlacesRepository

class PoiViewModel(
    private val poiRepository: PoiRepository,
    private val savedPlacesRepository: SavedPlacesRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(PoiUiState())
    val uiState: StateFlow<PoiUiState> = _uiState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var loadPoisJob: Job? = null

    init {
        viewModelScope.launch {
            poiRepository.observeAllPois().collect { cached ->
                val category = _uiState.value.selectedCategory
                val filtered = if (category != null) {
                    cached.filter { it.type == category }
                } else {
                    cached
                }
                if (filtered.isNotEmpty() && _uiState.value.pois.isEmpty()) {
                    _uiState.update { state -> state.copy(pois = filtered) }
                }
            }
        }
    }

    fun loadPois(bounds: MapBounds, category: PoiType? = _uiState.value.selectedCategory) {
        if (bounds.minLat !in -90.0..90.0 || bounds.maxLat !in -90.0..90.0 ||
            bounds.minLon !in -180.0..180.0 || bounds.maxLon !in -180.0..180.0
        ) {
            return
        }

        loadPoisJob?.cancel()
        loadPoisJob = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(isLoading = true, errorMessage = null, selectedCategory = category)
            }
            val result = poiRepository.fetchPois(bounds, category)
            result.fold(
                onSuccess = { items ->
                    _uiState.update { state ->
                        state.copy(
                            pois = items,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { throwable ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = throwable.message ?: "Не вдалося завантажити точки інтересу"
                        )
                    }
                }
            )
        }
    }

    fun createPoi(
        name: String,
        type: PoiType,
        latitude: Double,
        longitude: Double,
        address: String,
        description: String,
        userId: Long?,
        onSaved: (POI) -> Unit = {}
    ) {
        if (userId == null) {
            _statusMessage.value = "Увійдіть в акаунт, щоб додавати точки інтересу"
            return
        }
        viewModelScope.launch {
            poiRepository.createPoi(name, type, latitude, longitude, address, description).fold(
                onSuccess = { created ->
                    _uiState.update { state ->
                        state.copy(pois = listOf(created) + state.pois.filterNot { it.id == created.id })
                    }
                    _statusMessage.value = "Точку інтересу додано"
                    onSaved(created)
                },
                onFailure = { err ->
                    _statusMessage.value = err.message ?: "Не вдалося додати точку інтересу"
                }
            )
        }
    }

    fun updatePoi(
        poiId: String,
        name: String,
        type: PoiType,
        address: String,
        description: String,
        userId: Long?,
        onSaved: (POI) -> Unit = {}
    ) {
        if (userId == null) {
            _statusMessage.value = "Увійдіть в акаунт, щоб редагувати точки інтересу"
            return
        }
        viewModelScope.launch {
            poiRepository.updatePoi(poiId, name, type, address, description).fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(pois = listOf(updated) + state.pois.filterNot { it.id == updated.id })
                    }
                    _statusMessage.value = "Точку інтересу оновлено"
                    onSaved(updated)
                },
                onFailure = { err ->
                    _statusMessage.value = err.message ?: "Не вдалося оновити точку інтересу"
                }
            )
        }
    }

    fun deletePoi(poi: POI, userId: Long?, onDeleted: (String) -> Unit = {}) {
        if (userId == null || poi.authorId != userId.toString()) {
            _statusMessage.value = "Видаляти можна лише власні точки інтересу"
            return
        }
        viewModelScope.launch {
            poiRepository.deletePoi(poi.id).fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(pois = state.pois.filterNot { it.id == poi.id })
                    }
                    _statusMessage.value = "Точку інтересу видалено"
                    onDeleted(poi.id)
                },
                onFailure = { err ->
                    _statusMessage.value = err.message ?: "Не вдалося видалити точку інтересу"
                }
            )
        }
    }

    fun selectCategory(category: PoiType?) {
        _uiState.update { state -> state.copy(selectedCategory = category) }
    }

    fun selectPoi(poi: POI?) {
        _uiState.update { state -> state.copy(selectedPoi = poi) }
    }

    fun observeIsPoiSaved(poi: POI, userId: Long?): Flow<Boolean> {
        val repo = savedPlacesRepository ?: return flowOf(false)
        return repo.observeIsSaved(userId, poi.toPlace())
    }

    fun toggleSavePoi(poi: POI, userId: Long?) {
        val repo = savedPlacesRepository
        if (repo == null) {
            _statusMessage.value = "Не вдалося відкрити збережені місця"
            return
        }
        if (userId == null) {
            _statusMessage.value = "Увійдіть в акаунт, щоб зберігати місця"
            return
        }
        viewModelScope.launch {
            try {
                val place = poi.toPlace()
                val alreadySaved = repo.observeIsSaved(userId, place).first()
                if (alreadySaved) {
                    repo.remove(userId, place)
                    _statusMessage.value = "Місце видалено зі «Збережених»"
                } else {
                    repo.save(userId, place)
                    _statusMessage.value = "Місце додано до «Збережених»"
                }
            } catch (err: Exception) {
                _statusMessage.value = err.message ?: "Не вдалося зберегти місце"
            }
        }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun POI.toPlace(): Place = Place(
        id = id,
        name = name,
        address = address.ifBlank { description },
        latitude = latitude,
        longitude = longitude,
        category = type
    )
}

class PoiViewModelFactory(
    private val poiRepository: PoiRepository,
    private val savedPlacesRepository: SavedPlacesRepository? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PoiViewModel::class.java)) {
            return PoiViewModel(poiRepository, savedPlacesRepository) as T
        }
        throw IllegalArgumentException("Невідомий клас ViewModel: ${modelClass.name}")
    }
}
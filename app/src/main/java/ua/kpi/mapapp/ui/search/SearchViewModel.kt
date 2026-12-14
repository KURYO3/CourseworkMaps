package ua.kpi.mapapp.ui.search

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ua.kpi.mapapp.R
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.repository.SearchRepository

data class SearchUiState(
    val mode: Mode = Mode.HIDDEN,
    val items: List<Place> = emptyList(),
    val isLoading: Boolean = false,
    @StringRes val message: Int? = null
) {
    enum class Mode { HIDDEN, HISTORY, RESULTS }
}

// Після зміни пошукового тексту чекаємо 350 мс. flatMapLatest скасовує попередній пошук.
// Для запитів коротших за два символи відразу показуємо історію з Room.
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SearchRepository(application)
    private val auth = AuthRepository.getInstance(application)

    private val query = MutableStateFlow("")
    private val isActive = MutableStateFlow(false)

    // Центр карти задає область, у якій шукаємо насамперед.
    @Volatile
    var focusPoint: Coordinates? = null

    val state: LiveData<SearchUiState> =
        combine(
            query.debounce { if (it.trim().length < MIN_QUERY_LENGTH) 0L else DEBOUNCE_MS },
            isActive
        ) { text, active -> text.trim() to active }
            .distinctUntilChanged()
            .flatMapLatest { (text, active) ->
                when {
                    !active -> flowOf(SearchUiState())
                    text.length < MIN_QUERY_LENGTH ->
                        repository.observeHistory(auth.currentUserId).map { history ->
                            SearchUiState(mode = SearchUiState.Mode.HISTORY, items = history)
                        }
                    else -> flow {
                        emit(SearchUiState(mode = SearchUiState.Mode.RESULTS, isLoading = true))
                        val result = repository.searchPlaces(text, focusPoint)
                        emit(
                            result.fold(
                                onSuccess = { places ->
                                    SearchUiState(
                                        mode = SearchUiState.Mode.RESULTS,
                                        items = places,
                                        message = if (places.isEmpty()) R.string.search_nothing_found else null
                                    )
                                },
                                onFailure = {
                                    SearchUiState(
                                        mode = SearchUiState.Mode.RESULTS,
                                        message = R.string.search_error
                                    )
                                }
                            )
                        )
                    }
                }
            }
            .asLiveData(viewModelScope.coroutineContext)

    fun onQueryChanged(text: String) {
        query.value = text
    }

    fun setActive(active: Boolean) {
        isActive.value = active
    }

    // Записуємо вибране місце в історію лише для користувачів, які увійшли.
    fun onPlaceSelected(place: Place) {
        isActive.value = false
        val userId = auth.currentUserId ?: return
        val text = query.value.trim().ifBlank { place.name }
        viewModelScope.launch { repository.addToHistory(userId, text, place) }
    }

    fun clearHistory() {
        val userId = auth.currentUserId ?: return
        viewModelScope.launch { repository.clearHistory(userId) }
    }

    companion object {
        private const val MIN_QUERY_LENGTH = 2
        private const val DEBOUNCE_MS = 350L
    }
}

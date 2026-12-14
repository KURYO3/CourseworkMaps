package ua.kpi.mapapp.ui.search

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.Place

data class SearchUiState(
    val mode: Mode = Mode.HIDDEN,
    val items: List<Place> = emptyList(),
    val isLoading: Boolean = false,
    @StringRes val message: Int? = null
) {
    enum class Mode { HIDDEN, HISTORY, RESULTS }
}

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    var focusPoint: Coordinates? = null
    val state: LiveData<SearchUiState> = MutableLiveData(SearchUiState())

    fun onQueryChanged(text: String) {}
    fun setActive(active: Boolean) {}
    fun onPlaceSelected(place: Place) {}
    fun clearHistory() {}
}

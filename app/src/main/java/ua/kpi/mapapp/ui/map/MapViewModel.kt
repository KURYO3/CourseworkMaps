package ua.kpi.mapapp.ui.map

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.models.PoiType
import ua.kpi.mapapp.data.repository.SavedPlacesRepository

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val auth = AuthRepository.getInstance(application)
    private val savedPlacesRepository = SavedPlacesRepository(application)

    val isLoggedIn: Boolean get() = auth.isLoggedIn
    val currentUserId: Long? get() = auth.currentUserId

    private val _selectedCategory = MutableLiveData<PoiType?>(null)
    val selectedCategory: LiveData<PoiType?> = _selectedCategory

    private val _selectedPlace = MutableLiveData<Place?>(null)
    val selectedPlace: LiveData<Place?> = _selectedPlace

    val isSelectedPlaceSaved: LiveData<Boolean> = _selectedPlace.switchMap { place ->
        if (place == null) MutableLiveData(false)
        else savedPlacesRepository.observeIsSaved(auth.currentUserId, place).asLiveData()
    }

    fun selectPlace(place: Place?) {
        _selectedPlace.value = place
    }

    fun toggleSaveSelectedPlace(): Boolean {
        val userId = auth.currentUserId ?: return false
        val place = _selectedPlace.value ?: return true
        val saved = isSelectedPlaceSaved.value == true
        viewModelScope.launch {
            if (saved) savedPlacesRepository.remove(userId, place)
            else savedPlacesRepository.save(userId, place)
        }
        return true
    }

    fun onCategorySelected(category: PoiType?) {
        _selectedCategory.value = category
    }
}
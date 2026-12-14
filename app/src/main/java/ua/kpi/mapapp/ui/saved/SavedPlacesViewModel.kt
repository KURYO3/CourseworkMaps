package ua.kpi.mapapp.ui.saved

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.Place
import ua.kpi.mapapp.data.repository.SavedPlacesRepository

// Room надсилає оновлений список збережених місць через Flow.
class SavedPlacesViewModel(application: Application) : AndroidViewModel(application) {

    private val auth = AuthRepository.getInstance(application)
    private val repository = SavedPlacesRepository(application)

    val isLoggedIn: Boolean get() = auth.isLoggedIn

    val places: LiveData<List<Place>> =
        repository.observePlaces(auth.currentUserId).asLiveData(viewModelScope.coroutineContext)

    fun remove(place: Place) {
        val userId = auth.currentUserId ?: return
        viewModelScope.launch { repository.remove(userId, place) }
    }

    fun restore(place: Place) {
        val userId = auth.currentUserId ?: return
        viewModelScope.launch { repository.save(userId, place) }
    }
}

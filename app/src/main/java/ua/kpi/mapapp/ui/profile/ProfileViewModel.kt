package ua.kpi.mapapp.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import ua.kpi.mapapp.data.auth.AuthRepository
import ua.kpi.mapapp.data.models.User
import ua.kpi.mapapp.data.repository.SavedPlacesRepository

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository.getInstance(application)
    private val savedPlacesRepository = SavedPlacesRepository(application)

    val currentUser: LiveData<User?> =
        authRepository.observeCurrentUser().asLiveData(viewModelScope.coroutineContext)

    val savedCount: LiveData<Int> =
        savedPlacesRepository.observeCount(authRepository.currentUserId)
            .asLiveData(viewModelScope.coroutineContext)

    fun logout() {
        authRepository.logout()
    }
}
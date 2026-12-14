package ua.kpi.mapapp.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.data.models.AlertUiState
import ua.kpi.mapapp.data.repository.AlertRepository
import java.util.UUID

class AlertViewModel(
    private val alertRepository: AlertRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AlertUiState(isLoading = true))
    val uiState: StateFlow<AlertUiState> = _uiState.asStateFlow()

    init {
        observeAlerts()
    }

    fun observeAlerts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            alertRepository.observeAlerts()
                .catch { throwable ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = throwable.message ?: "Не вдалося завантажити дорожні попередження"
                        )
                    }
                }
                .collect { alerts ->
                    _uiState.update {
                        it.copy(
                            alerts = alerts,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    fun publishAlert(
        type: AlertType,
        latitude: Double,
        longitude: Double,
        description: String,
        authorId: String
    ): Boolean {
        val cleaned = description.trim()
        if (authorId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Увійдіть в акаунт, щоб додавати дорожні попередження") }
            return false
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            _uiState.update { it.copy(errorMessage = "Некоректні координати події") }
            return false
        }
        if (cleaned.length !in 3..250) {
            _uiState.update { it.copy(errorMessage = "Опис має містити від 3 до 250 символів") }
            return false
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPublishing = true, errorMessage = null) }
            val newAlert = Alert(
                id = "alert_${UUID.randomUUID()}",
                type = type,
                latitude = latitude,
                longitude = longitude,
                description = cleaned,
                timestamp = System.currentTimeMillis(),
                authorId = authorId
            )
            val result = alertRepository.publishAlert(newAlert)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isPublishing = false, errorMessage = null) }
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(
                            isPublishing = false,
                            errorMessage = throwable.message ?: "Не вдалося додати дорожнє попередження"
                        )
                    }
                }
            )
        }
        return true
    }

    fun removeAlert(alert: Alert, currentUserId: String?): Boolean {
        if (currentUserId.isNullOrBlank() || alert.authorId != currentUserId) {
            _uiState.update { it.copy(errorMessage = "Видаляти можна лише власні попередження") }
            return false
        }
        viewModelScope.launch {
            alertRepository.removeAlert(alert.id).onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Не вдалося видалити дорожнє попередження")
                }
            }
        }
        return true
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
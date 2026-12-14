package ua.kpi.mapapp.ui.alerts

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.data.models.AlertUiState
import ua.kpi.mapapp.data.repository.AlertRepository

class AlertViewModel(repository: AlertRepository) : ViewModel() {
    val uiState: StateFlow<AlertUiState> = MutableStateFlow(AlertUiState())

    fun publishAlert(
        type: AlertType,
        latitude: Double,
        longitude: Double,
        description: String,
        authorId: String
    ): Boolean = false

    fun removeAlert(alert: Alert, currentUserId: String?): Boolean = false
    fun clearErrorMessage() {}
}

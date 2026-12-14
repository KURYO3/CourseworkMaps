package ua.kpi.mapapp.ui.alerts

import androidx.fragment.app.DialogFragment
import ua.kpi.mapapp.data.models.AlertType

internal val AlertType.displayName: String
    get() = when (this) {
        AlertType.ACCIDENT -> "ДТП"
        AlertType.TRAFFIC_JAM -> "Затор"
        AlertType.ROADWORK -> "Дорожні роботи"
        AlertType.ROAD_CLOSED -> "Дорогу перекрито"
        AlertType.HAZARD -> "Небезпека на дорозі"
    }

interface AlertCreatorHost {
    fun onAlertFormSubmitted(
        type: AlertType,
        latitude: Double,
        longitude: Double,
        description: String
    )
}

class AlertCreatorDialog : DialogFragment() {
    companion object {
        const val TAG = "AlertCreatorDialog"
        fun newInstance(latitude: Double, longitude: Double) = AlertCreatorDialog()
    }
}

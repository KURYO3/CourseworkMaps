package ua.kpi.mapapp.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.MapBounds
import ua.kpi.mapapp.data.remote.alerts.RealtimeAlertsDataSource

class AlertRepository(
    private val dataSource: RealtimeAlertsDataSource = RealtimeAlertsDataSource()
) {

    fun observeAlerts(): Flow<List<Alert>> = dataSource.alertsFlow

    fun observeAlertsInBounds(bounds: MapBounds): Flow<List<Alert>> =
        dataSource.alertsFlow.map { alerts ->
            alerts.filter { alert -> bounds.contains(alert.latitude, alert.longitude) }
        }

    suspend fun publishAlert(alert: Alert): Result<Alert> =
        dataSource.publishAlert(alert)

    suspend fun removeAlert(alertId: String): Result<Unit> =
        dataSource.removeAlert(alertId)
}
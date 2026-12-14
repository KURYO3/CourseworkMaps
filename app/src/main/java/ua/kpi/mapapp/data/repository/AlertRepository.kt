package ua.kpi.mapapp.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.data.remote.ApiClient
import ua.kpi.mapapp.data.remote.alerts.RealtimeAlertsDataSource
import ua.kpi.mapapp.data.remote.backend.BackendAlertDto
import ua.kpi.mapapp.data.remote.backend.BackendApi
import ua.kpi.mapapp.data.remote.backend.CreateAlertRequestDto
import ua.kpi.mapapp.data.remote.backend.TokenManager

class AlertRepository(
    private val realtimeDataSource: RealtimeAlertsDataSource,
    private val backendApi: BackendApi = ApiClient.backendApi
) {

    private val backendAlerts = MutableStateFlow<List<Alert>>(emptyList())

    fun observeAlerts(): Flow<List<Alert>> {
        val firebaseStream = realtimeDataSource.alertsFlow.catch { emit(emptyList()) }
        return combine(firebaseStream, backendAlerts) { firebaseList, serverList ->
            val merged = LinkedHashMap<String, Alert>()
            firebaseList.forEach { merged[it.id] = it }
            serverList.forEach { merged.putIfAbsent(it.id, it) }
            merged.values.sortedByDescending { it.timestamp }
        }.onStart {
            refreshFromBackend()
        }
    }

    suspend fun refreshFromBackend() = withContext(Dispatchers.IO) {
        runCatching {
            backendApi.getAlerts().map { it.toDomain() }
        }.onSuccess { list ->
            backendAlerts.value = list
        }
    }

    suspend fun publishAlert(alert: Alert): Result<Alert> = withContext(Dispatchers.IO) {
        try {
            var lastError: Throwable? = null
            var savedAlert: Alert? = null

            if (TokenManager.hasToken()) {
                runCatching {
                    backendApi.createAlert(
                        CreateAlertRequestDto(
                            id = alert.id,
                            type = alert.type.name,
                            latitude = alert.latitude,
                            longitude = alert.longitude,
                            description = alert.description
                        )
                    ).toDomain()
                }.onSuccess { created ->
                    savedAlert = created
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    lastError = err
                }
            }

            val target = savedAlert ?: alert
            val firebaseResult = realtimeDataSource.publishAlert(target)
            firebaseResult.onSuccess { published ->
                if (savedAlert == null) savedAlert = published
            }.onFailure { err ->
                if (err is CancellationException) throw err
                if (lastError == null) lastError = err
            }

            val finalAlert = savedAlert
            if (finalAlert != null) {
                backendAlerts.update { current ->
                    listOf(finalAlert) + current.filterNot { it.id == finalAlert.id }
                }
                Result.success(finalAlert)
            } else {
                Result.failure(lastError ?: IllegalStateException("Не вдалося додати дорожнє попередження"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeAlert(alertId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            var removedAnywhere = false
            var lastError: Throwable? = null

            if (TokenManager.hasToken()) {
                runCatching { backendApi.deleteAlert(alertId) }
                    .onSuccess { removedAnywhere = true }
                    .onFailure { err ->
                        if (err is CancellationException) throw err
                        lastError = err
                    }
            }

            realtimeDataSource.removeAlert(alertId)
                .onSuccess { removedAnywhere = true }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    if (lastError == null) lastError = err
                }

            if (removedAnywhere) {
                backendAlerts.update { current -> current.filterNot { it.id == alertId } }
                Result.success(Unit)
            } else {
                Result.failure(lastError ?: IllegalStateException("Не вдалося видалити дорожнє попередження"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun BackendAlertDto.toDomain(): Alert = Alert(
        id = id,
        type = runCatching { AlertType.valueOf(type) }.getOrDefault(AlertType.HAZARD),
        latitude = latitude,
        longitude = longitude,
        description = description,
        timestamp = timestamp,
        authorId = authorId
    )
}
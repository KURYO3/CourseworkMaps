package ua.kpi.mapapp.data.remote.alerts

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import ua.kpi.mapapp.data.models.Alert
import ua.kpi.mapapp.data.models.AlertType
import java.util.UUID

class RealtimeAlertsDataSource(
    private val databaseProvider: () -> FirebaseDatabase? = {
        runCatching { FirebaseDatabase.getInstance() }.getOrNull()
    }
) {
    private val alertsRef: DatabaseReference?
        get() = databaseProvider()?.getReference("alerts")

    val alertsFlow: Flow<List<Alert>> = callbackFlow {
        val ref = alertsRef
        if (ref == null) {
            trySend(emptyList())
            close(IllegalStateException("Firebase не налаштовано. Перевірте google-services.json"))
            return@callbackFlow
        }

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    val id = child.child("id").getValue(String::class.java)
                        ?: child.key
                        ?: return@mapNotNull null
                    val rawType = child.child("type").getValue(String::class.java)
                    val type = rawType?.let {
                        runCatching { AlertType.valueOf(it) }.getOrNull()
                    } ?: AlertType.HAZARD
                    val lat = child.child("latitude").getValue(Double::class.java)
                        ?: return@mapNotNull null
                    val lon = child.child("longitude").getValue(Double::class.java)
                        ?: return@mapNotNull null
                    val description = child.child("description")
                        .getValue(String::class.java)
                        .orEmpty()
                    val timestamp = child.child("timestamp")
                        .getValue(Long::class.java)
                        ?: System.currentTimeMillis()
                    val authorId = child.child("authorId")
                        .getValue(String::class.java)
                        .orEmpty()

                    Alert(
                        id = id,
                        type = type,
                        latitude = lat,
                        longitude = lon,
                        description = description,
                        timestamp = timestamp,
                        authorId = authorId
                    )
                }.sortedByDescending { it.timestamp }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }

        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun publishAlert(alert: Alert): Result<Alert> {
        val ref = alertsRef
            ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        return try {
            val id = alert.id.ifBlank { "alert_${UUID.randomUUID()}" }
            val normalized = alert.copy(
                id = id,
                timestamp = if (alert.timestamp > 0L) alert.timestamp else System.currentTimeMillis()
            )
            val payload = mapOf(
                "id" to normalized.id,
                "type" to normalized.type.name,
                "latitude" to normalized.latitude,
                "longitude" to normalized.longitude,
                "description" to normalized.description,
                "timestamp" to normalized.timestamp,
                "authorId" to normalized.authorId
            )
            ref.child(id).setValue(payload).await()
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeAlert(alertId: String): Result<Unit> {
        val ref = alertsRef
            ?: return Result.failure(IllegalStateException("Firebase не підключено"))
        return try {
            ref.child(alertId).removeValue().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
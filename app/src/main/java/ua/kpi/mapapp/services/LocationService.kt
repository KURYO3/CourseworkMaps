package ua.kpi.mapapp.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import ua.kpi.mapapp.data.models.Coordinates
import ua.kpi.mapapp.data.models.LocationData

class LocationService(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context.applicationContext)

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): LocationData? {
        if (!hasLocationPermission()) return null
        val tokenSource = CancellationTokenSource()
        return try {
            val location = withTimeoutOrNull(3_000L) {
                fusedClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    tokenSource.token
                ).await()
            } ?: withTimeoutOrNull(1_500L) {
                fusedClient.lastLocation.await()
            }

            location?.let {
                LocationData(
                    coordinates = Coordinates(it.latitude, it.longitude),
                    speedMetersPerSecond = it.speed,
                    bearingDegrees = it.bearing,
                    accuracyMeters = it.accuracy,
                    timestamp = it.time
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            tokenSource.cancel()
        }
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(
        intervalMs: Long = 2_000L,
        minDistanceMeters: Float = 3f
    ): Flow<LocationData> = callbackFlow {
        if (!hasLocationPermission()) {
            close(SecurityException("Немає дозволу на доступ до місцезнаходження"))
            return@callbackFlow
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .setMinUpdateDistanceMeters(minDistanceMeters)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    LocationData(
                        coordinates = Coordinates(loc.latitude, loc.longitude),
                        speedMetersPerSecond = loc.speed,
                        bearingDegrees = loc.bearing,
                        accuracyMeters = loc.accuracy,
                        timestamp = loc.time
                    )
                )
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            .addOnFailureListener { error ->
                close(error)
            }

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
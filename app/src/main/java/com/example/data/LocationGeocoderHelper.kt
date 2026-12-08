package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Looper
import com.example.routing.MapPoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class GeocodedLocation(
  val latLng: MapPoint,
  val formattedAddress: String,
  val neighborhood: String,
)

class LocationGeocoderHelper(private val context: Context) {
  private val fusedLocationClient by lazy {
    LocationServices.getFusedLocationProviderClient(context.applicationContext)
  }

  @SuppressLint("MissingPermission")
  suspend fun getCurrentLocation(): MapPoint? =
    withContext(Dispatchers.IO) {
      try {
        val last = fusedLocationClient.lastLocation.await()
        if (last != null) return@withContext MapPoint(last.latitude, last.longitude)
        val tokenSource = CancellationTokenSource()
        val fresh =
          fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
            .await()
        fresh?.let { MapPoint(it.latitude, it.longitude) }
      } catch (_: Exception) {
        null
      }
    }

  @SuppressLint("MissingPermission")
  fun observeLocationUpdates(
    intervalMs: Long = 3500L,
    minDistanceMeters: Float = 12f,
  ): Flow<MapPoint> =
    callbackFlow {
      val request =
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
          .setMinUpdateIntervalMillis(2000L)
          .setMinUpdateDistanceMeters(minDistanceMeters)
          .build()

      val callback =
        object : LocationCallback() {
          override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            trySend(MapPoint(loc.latitude, loc.longitude))
          }
        }

      try {
        fusedLocationClient.lastLocation.addOnSuccessListener { last ->
          if (last != null) {
            trySend(MapPoint(last.latitude, last.longitude))
          }
        }
        fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
      } catch (e: Exception) {
        close(e)
      }

      awaitClose {
        try {
          fusedLocationClient.removeLocationUpdates(callback)
        } catch (_: Exception) {
          // Ignore teardown race
        }
      }
    }

  suspend fun geocodeAddress(query: String): GeocodedLocation? =
    withContext(Dispatchers.IO) {
      if (query.isBlank() || !Geocoder.isPresent()) return@withContext null
      try {
        val geocoder = Geocoder(context.applicationContext, Locale.getDefault())
        val address =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<Address?> { cont ->
              geocoder.getFromLocationName(query, 1) { addresses ->
                if (cont.isActive) cont.resume(addresses.firstOrNull())
              }
            }
          } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(query, 1)?.firstOrNull()
          }
        address?.toGeocodedLocation()
      } catch (_: Exception) {
        null
      }
    }

  suspend fun reverseGeocode(latLng: MapPoint): GeocodedLocation? =
    withContext(Dispatchers.IO) {
      if (!Geocoder.isPresent()) return@withContext null
      try {
        val geocoder = Geocoder(context.applicationContext, Locale.getDefault())
        val address =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<Address?> { cont ->
              geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1) { addresses ->
                if (cont.isActive) cont.resume(addresses.firstOrNull())
              }
            }
          } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)?.firstOrNull()
          }
        address?.toGeocodedLocation()
      } catch (_: Exception) {
        null
      }
    }

  private fun Address.toGeocodedLocation(): GeocodedLocation {
    val line0 = getAddressLine(0)
    val shortAddress =
      line0
        ?: listOfNotNull(subThoroughfare, thoroughfare, locality, adminArea)
          .joinToString(" ")
          .ifBlank { String.format(Locale.US, "%.4f, %.4f", latitude, longitude) }
    val area =
      subLocality?.takeIf { it.isNotBlank() }
        ?: locality?.takeIf { it.isNotBlank() }
        ?: adminArea?.takeIf { it.isNotBlank() }
        ?: "Holiday District"
    return GeocodedLocation(
      latLng = MapPoint(latitude, longitude),
      formattedAddress = shortAddress.take(160),
      neighborhood = area.take(60),
    )
  }
}

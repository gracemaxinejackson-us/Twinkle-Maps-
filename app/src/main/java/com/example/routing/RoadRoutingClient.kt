package com.example.routing

import android.util.Log
import com.example.model.LightDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Zero-key road-snapping routing client backed by [RouteOptimizer] + OpenStreetMap OSRM.
 * Computes the optimal sequential stop order on-device via Held-Karp / 2-Opt, then fetches
 * street-snapped driving geometry and travel times from OSRM without requiring any API key.
 */
class RoadRoutingClient(
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build(),
) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun computeOptimizedRoute(
    stops: List<LightDisplay>,
    origin: RouteOrigin,
    autoOptimize: Boolean,
    roundTrip: Boolean,
    dwellMinutesPerStop: Int,
    departureHour24: Double,
  ): OptimizedRouteResult =
    withContext(Dispatchers.IO) {
      val localResult =
        RouteOptimizer.optimizeLocal(
          stops = stops,
          origin = origin,
          autoOptimize = autoOptimize,
          roundTrip = roundTrip,
          dwellMinutesPerStop = dwellMinutesPerStop,
          departureHour24 = departureHour24,
        )

      if (localResult.orderedStops.size < 2) {
        return@withContext localResult
      }

      val waypoints = buildList {
        if (origin is RouteOrigin.CurrentLocation) {
          add(origin.latLng)
        }
        localResult.orderedStops.forEach { stop ->
          add(MapPoint(stop.latitude, stop.longitude))
        }
        if (roundTrip) {
          val returnTarget =
            (origin as? RouteOrigin.CurrentLocation)?.latLng
              ?: MapPoint(
                localResult.orderedStops.first().latitude,
                localResult.orderedStops.first().longitude,
              )
          add(returnTarget)
        }
      }

      if (waypoints.size < 2) return@withContext localResult

      try {
        val coordPath =
          waypoints.joinToString(";") { pt ->
            String.format(Locale.US, "%.6f,%.6f", pt.longitude, pt.latitude)
          }
        val url =
          "https://router.project-osrm.org/route/v1/driving/$coordPath?overview=full&geometries=polyline"
        val request =
          Request.Builder()
            .url(url)
            .header("User-Agent", "TwinkleMap-Android/1.0")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "OSRM returned HTTP ${response.code}; using local optimizer path.")
            return@withContext localResult
          }
          val bodyStr = response.body?.string().orEmpty()
          val parsed = json.decodeFromString<OsrmRouteResponse>(bodyStr)
          val route = parsed.routes.firstOrNull() ?: return@withContext localResult
          val encoded = route.geometry ?: return@withContext localResult
          val decoded = decodePolyline(encoded)
          if (decoded.size < 2) return@withContext localResult

          return@withContext RouteOptimizer.buildResult(
            orderedStops = localResult.orderedStops,
            origin = origin,
            roundTrip = roundTrip,
            dwellMinutesPerStop = dwellMinutesPerStop,
            departureHour24 = departureHour24,
            baselineDistanceMiles = localResult.baselineDistanceMiles,
            baselineDriveMinutes = localResult.totalDriveMinutes + localResult.minutesSaved,
            algorithmLabel =
              if (autoOptimize) "${localResult.algorithmLabel} • Street-Snapped"
              else "Manual Order • Street-Snapped",
            overrideTotalMeters = route.distance?.roundToInt(),
            overrideTotalSeconds = route.duration?.roundToInt(),
            overridePolyline = decoded,
            encodedPolyline = encoded,
            usedRoadRouting = true,
          )
        }
      } catch (e: Exception) {
        Log.w(TAG, "OSRM fallback to local optimizer: ${e.message}")
        return@withContext localResult
      }
    }

  companion object {
    private const val TAG = "RoadRoutingClient"

    fun decodePolyline(encoded: String): List<MapPoint> {
      val poly = ArrayList<MapPoint>()
      var index = 0
      val len = encoded.length
      var lat = 0
      var lng = 0

      while (index < len) {
        var b: Int
        var shift = 0
        var result = 0
        do {
          if (index >= len) break
          b = encoded[index++].code - 63
          result = result or ((b and 0x1f) shl shift)
          shift += 5
        } while (b >= 0x20)
        val dlat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        lat += dlat

        shift = 0
        result = 0
        do {
          if (index >= len) break
          b = encoded[index++].code - 63
          result = result or ((b and 0x1f) shl shift)
          shift += 5
        } while (b >= 0x20)
        val dlng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        lng += dlng

        poly.add(MapPoint(lat / 1E5, lng / 1E5))
      }
      return poly
    }
  }
}

@Serializable
private data class OsrmRouteResponse(
  val code: String? = null,
  val routes: List<OsrmRoute> = emptyList(),
)

@Serializable
private data class OsrmRoute(
  val distance: Double? = null,
  val duration: Double? = null,
  val geometry: String? = null,
)

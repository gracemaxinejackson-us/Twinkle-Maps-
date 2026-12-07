package com.example.routing

import android.net.Uri
import com.example.model.LightDisplay
import java.util.Locale
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sequential Christmas Light Route Optimization Engine.
 *
 * Uses Held-Karp exact dynamic programming for N <= 9 stops (guaranteed mathematically optimal
 * sequence in < 2ms) and Nearest-Neighbor + 2-Opt local search for N > 9 stops. Also evaluates
 * evening viewing hours to warn families if a stop will be reached after lights-out.
 */
object RouteOptimizer {
  private const val EARTH_RADIUS_MILES = 3958.8
  private const val SUBURBAN_ROAD_FACTOR = 1.28
  private const val EVENING_SPEED_MPH = 22.0

  fun haversineMiles(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val rLat1 = Math.toRadians(lat1)
    val rLat2 = Math.toRadians(lat2)
    val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
    val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    return EARTH_RADIUS_MILES * c
  }

  fun estimatedRoadMiles(a: MapPoint, b: MapPoint): Double =
    haversineMiles(a.latitude, a.longitude, b.latitude, b.longitude) * SUBURBAN_ROAD_FACTOR

  fun estimatedDriveMinutes(roadMiles: Double): Int {
    if (roadMiles <= 0.02) return 1
    return max(1, ceil((roadMiles / EVENING_SPEED_MPH) * 60.0 + 0.6).toInt())
  }

  fun optimizeLocal(
    stops: List<LightDisplay>,
    origin: RouteOrigin,
    autoOptimize: Boolean,
    roundTrip: Boolean,
    dwellMinutesPerStop: Int,
    departureHour24: Double,
  ): OptimizedRouteResult {
    if (stops.isEmpty()) {
      return OptimizedRouteResult(
        orderedStops = emptyList(),
        legs = emptyList(),
        totalDistanceMiles = 0.0,
        totalDriveMinutes = 0,
        totalDwellMinutes = 0,
        totalTourMinutes = 0,
        baselineDistanceMiles = 0.0,
        distanceSavedMiles = 0.0,
        minutesSaved = 0,
        polylinePoints = emptyList(),
        encodedPolyline = null,
        usedRoadRouting = false,
        algorithmLabel = "No Stops Selected",
        warnings = emptyList(),
      )
    }

    val originLatLng = (origin as? RouteOrigin.CurrentLocation)?.latLng
    val baselineDist = computeTotalDistanceMiles(stops, originLatLng, roundTrip)
    val baselineDriveMin = computeTotalDriveMinutes(stops, originLatLng, roundTrip)

    val (orderedStops, algorithmLabel) =
      if (!autoOptimize || stops.size <= 1) {
        stops to "Manual Stop Order"
      } else if (stops.size <= 9) {
        val optimal = solveHeldKarp(stops, originLatLng, roundTrip)
        optimal to "Held-Karp Exact Solver"
      } else {
        val approx = solveNearestNeighborTwoOpt(stops, originLatLng, roundTrip)
        approx to "Nearest-Neighbor + 2-Opt"
      }

    return buildResult(
      orderedStops = orderedStops,
      origin = origin,
      roundTrip = roundTrip,
      dwellMinutesPerStop = dwellMinutesPerStop,
      departureHour24 = departureHour24,
      baselineDistanceMiles = baselineDist,
      baselineDriveMinutes = baselineDriveMin,
      algorithmLabel = algorithmLabel,
      overrideTotalMeters = null,
      overrideTotalSeconds = null,
      overridePolyline = null,
      encodedPolyline = null,
      usedRoadRouting = false,
    )
  }

  fun buildResult(
    orderedStops: List<LightDisplay>,
    origin: RouteOrigin,
    roundTrip: Boolean,
    dwellMinutesPerStop: Int,
    departureHour24: Double,
    baselineDistanceMiles: Double,
    baselineDriveMinutes: Int,
    algorithmLabel: String,
    overrideTotalMeters: Int?,
    overrideTotalSeconds: Int?,
    overridePolyline: List<MapPoint>?,
    encodedPolyline: String?,
    usedRoadRouting: Boolean,
  ): OptimizedRouteResult {
    val originLatLng = (origin as? RouteOrigin.CurrentLocation)?.latLng
    val originLabel = (origin as? RouteOrigin.CurrentLocation)?.label ?: "Start"

    val rawLegs = mutableListOf<RouteLeg>()
    val polyline = mutableListOf<MapPoint>()

    var currentHour = departureHour24
    var prevLatLng: MapPoint? = originLatLng
    var prevTitle = originLabel

    if (originLatLng != null) {
      polyline.add(originLatLng)
    }

    var localTotalDist = 0.0
    var localTotalDriveMin = 0
    val warnings = mutableListOf<String>()

    orderedStops.forEachIndexed { index, stop ->
      val stopPoint = MapPoint(stop.latitude, stop.longitude)
      polyline.add(stopPoint)

      val legMiles: Double
      val legMin: Int
      val currentPrev = prevLatLng
      if (currentPrev != null) {
        legMiles = estimatedRoadMiles(currentPrev, stopPoint)
        legMin = estimatedDriveMinutes(legMiles)
      } else {
        legMiles = 0.0
        legMin = 0
      }

      localTotalDist += legMiles
      localTotalDriveMin += legMin
      currentHour += legMin / 60.0

      val afterLightsOut =
        !stop.activeTonight ||
          (currentHour >= stop.endHour24.toDouble() && stop.endHour24 > stop.startHour24)
      if (!stop.activeTonight) {
        warnings.add("${stop.title} is marked lights-off tonight.")
      } else if (afterLightsOut) {
        warnings.add(
          "${stop.title} closes around ${formatHour24(stop.endHour24.toDouble())} (ETA ${formatHour24(currentHour)})."
        )
      }

      rawLegs.add(
        RouteLeg(
          legIndex = index + 1,
          fromTitle = prevTitle,
          toTitle = stop.title,
          toDisplayId = stop.id,
          distanceMiles = round1(legMiles),
          driveMinutes = legMin,
          arrivalHour24 = currentHour,
          arrivalTimeLabel = formatHour24(currentHour),
          arrivesAfterLightsOut = afterLightsOut,
        )
      )

      currentHour += dwellMinutesPerStop / 60.0
      prevLatLng = stopPoint
      prevTitle = stop.title
    }

    if (roundTrip && orderedStops.isNotEmpty()) {
      val returnTarget = originLatLng ?: MapPoint(orderedStops.first().latitude, orderedStops.first().longitude)
      val returnTitle = if (originLatLng != null) originLabel else "${orderedStops.first().title} (Return)"
      val finalPrev = prevLatLng
      if (finalPrev != null && (orderedStops.size > 1 || originLatLng != null)) {
        polyline.add(returnTarget)
        val returnMiles = estimatedRoadMiles(finalPrev, returnTarget)
        val returnMin = estimatedDriveMinutes(returnMiles)
        localTotalDist += returnMiles
        localTotalDriveMin += returnMin
        currentHour += returnMin / 60.0
        rawLegs.add(
          RouteLeg(
            legIndex = orderedStops.size + 1,
            fromTitle = prevTitle,
            toTitle = returnTitle,
            toDisplayId = null,
            distanceMiles = round1(returnMiles),
            driveMinutes = returnMin,
            arrivalHour24 = currentHour,
            arrivalTimeLabel = formatHour24(currentHour),
            arrivesAfterLightsOut = false,
          )
        )
      }
    }

    val totalMiles =
      if (overrideTotalMeters != null && overrideTotalMeters > 0) {
        overrideTotalMeters / 1609.344
      } else {
        localTotalDist
      }

    val totalDriveMin =
      if (overrideTotalSeconds != null && overrideTotalSeconds > 0) {
        max(1, (overrideTotalSeconds / 60.0).roundToInt())
      } else {
        localTotalDriveMin
      }

    val totalDwell = orderedStops.size * dwellMinutesPerStop
    val savedMiles = max(0.0, baselineDistanceMiles - totalMiles)
    val savedMin = max(0, baselineDriveMinutes - totalDriveMin)

    return OptimizedRouteResult(
      orderedStops = orderedStops,
      legs = rawLegs,
      totalDistanceMiles = round1(totalMiles),
      totalDriveMinutes = totalDriveMin,
      totalDwellMinutes = totalDwell,
      totalTourMinutes = totalDriveMin + totalDwell,
      baselineDistanceMiles = round1(baselineDistanceMiles),
      distanceSavedMiles = round1(savedMiles),
      minutesSaved = savedMin,
      polylinePoints = overridePolyline?.takeIf { it.isNotEmpty() } ?: polyline,
      encodedPolyline = encodedPolyline,
      usedRoadRouting = usedRoadRouting,
      algorithmLabel = algorithmLabel,
      warnings = warnings.distinct(),
    )
  }

  private fun solveHeldKarp(
    stops: List<LightDisplay>,
    origin: MapPoint?,
    roundTrip: Boolean,
  ): List<LightDisplay> {
    val n = stops.size
    if (n <= 1) return stops

    val points = stops.map { MapPoint(it.latitude, it.longitude) }
    val dist = Array(n) { i -> DoubleArray(n) { j -> estimatedRoadMiles(points[i], points[j]) } }
    val originDist =
      if (origin != null) DoubleArray(n) { i -> estimatedRoadMiles(origin, points[i]) }
      else DoubleArray(n) { 0.0 }

    val fullMask = (1 shl n) - 1
    val dp = Array(1 shl n) { DoubleArray(n) { Double.POSITIVE_INFINITY } }
    val parent = Array(1 shl n) { IntArray(n) { -1 } }

    for (i in 0 until n) {
      dp[1 shl i][i] = originDist[i]
    }

    for (mask in 1..fullMask) {
      for (last in 0 until n) {
        if ((mask and (1 shl last)) == 0) continue
        val currentCost = dp[mask][last]
        if (currentCost.isInfinite()) continue
        for (next in 0 until n) {
          if ((mask and (1 shl next)) != 0) continue
          val nextMask = mask or (1 shl next)
          val newCost = currentCost + dist[last][next]
          if (newCost < dp[nextMask][next]) {
            dp[nextMask][next] = newCost
            parent[nextMask][next] = last
          }
        }
      }
    }

    var bestLast = 0
    var bestTotal = Double.POSITIVE_INFINITY
    for (last in 0 until n) {
      val returnCost =
        if (!roundTrip) {
          0.0
        } else if (origin != null) {
          originDist[last]
        } else {
          var s = last
          var m = fullMask
          while (parent[m][s] != -1) {
            val prev = parent[m][s]
            m = m xor (1 shl s)
            s = prev
          }
          dist[last][s]
        }
      val total = dp[fullMask][last] + returnCost
      if (total < bestTotal) {
        bestTotal = total
        bestLast = last
      }
    }

    val orderIndices = IntArray(n)
    var mask = fullMask
    var curr = bestLast
    for (pos in n - 1 downTo 0) {
      orderIndices[pos] = curr
      val prev = parent[mask][curr]
      mask = mask xor (1 shl curr)
      curr = prev
    }

    return orderIndices.map { stops[it] }
  }

  private fun solveNearestNeighborTwoOpt(
    stops: List<LightDisplay>,
    origin: MapPoint?,
    roundTrip: Boolean,
  ): List<LightDisplay> {
    val n = stops.size
    if (n <= 2) return stops
    val points = stops.map { MapPoint(it.latitude, it.longitude) }

    val candidateStarts = if (origin != null) listOf(nearestIndexTo(origin, points)) else (0 until n).toList()
    var bestTour = (0 until n).toList()
    var bestCost = Double.POSITIVE_INFINITY

    for (start in candidateStarts) {
      val visited = BooleanArray(n)
      val tour = ArrayList<Int>(n)
      var current = start
      tour.add(current)
      visited[current] = true
      while (tour.size < n) {
        var nextBest = -1
        var nextDist = Double.POSITIVE_INFINITY
        for (i in 0 until n) {
          if (!visited[i]) {
            val d = estimatedRoadMiles(points[current], points[i])
            if (d < nextDist) {
              nextDist = d
              nextBest = i
            }
          }
        }
        if (nextBest == -1) break
        visited[nextBest] = true
        tour.add(nextBest)
        current = nextBest
      }

      var improved = true
      while (improved) {
        improved = false
        for (i in 0 until n - 1) {
          for (j in i + 1 until n) {
            if (i == 0 && origin != null) continue
            val candidate = tour.toMutableList()
            candidate.subList(i, j + 1).reverse()
            val candidateCost = tourCost(candidate, points, origin, roundTrip)
            val currentCost = tourCost(tour, points, origin, roundTrip)
            if (candidateCost + 1e-6 < currentCost) {
              tour.clear()
              tour.addAll(candidate)
              improved = true
            }
          }
        }
      }

      val finalCost = tourCost(tour, points, origin, roundTrip)
      if (finalCost < bestCost) {
        bestCost = finalCost
        bestTour = tour.toList()
      }
    }

    return bestTour.map { stops[it] }
  }

  private fun nearestIndexTo(origin: MapPoint, points: List<MapPoint>): Int {
    var bestIdx = 0
    var bestDist = Double.POSITIVE_INFINITY
    points.forEachIndexed { idx, p ->
      val d = estimatedRoadMiles(origin, p)
      if (d < bestDist) {
        bestDist = d
        bestIdx = idx
      }
    }
    return bestIdx
  }

  private fun tourCost(
    indices: List<Int>,
    points: List<MapPoint>,
    origin: MapPoint?,
    roundTrip: Boolean,
  ): Double {
    if (indices.isEmpty()) return 0.0
    var total = 0.0
    if (origin != null) {
      total += estimatedRoadMiles(origin, points[indices.first()])
    }
    for (k in 0 until indices.size - 1) {
      total += estimatedRoadMiles(points[indices[k]], points[indices[k + 1]])
    }
    if (roundTrip) {
      val back = origin ?: points[indices.first()]
      total += estimatedRoadMiles(points[indices.last()], back)
    }
    return total
  }

  private fun computeTotalDistanceMiles(
    stops: List<LightDisplay>,
    origin: MapPoint?,
    roundTrip: Boolean,
  ): Double {
    if (stops.isEmpty()) return 0.0
    var total = 0.0
    var prev = origin
    stops.forEach { stop ->
      val curr = MapPoint(stop.latitude, stop.longitude)
      val currentPrev = prev
      if (currentPrev != null) total += estimatedRoadMiles(currentPrev, curr)
      prev = curr
    }
    if (roundTrip && (stops.size > 1 || origin != null)) {
      val endTarget = origin ?: MapPoint(stops.first().latitude, stops.first().longitude)
      val finalPrev = prev
      if (finalPrev != null) total += estimatedRoadMiles(finalPrev, endTarget)
    }
    return total
  }

  private fun computeTotalDriveMinutes(
    stops: List<LightDisplay>,
    origin: MapPoint?,
    roundTrip: Boolean,
  ): Int {
    if (stops.isEmpty()) return 0
    var total = 0
    var prev = origin
    stops.forEach { stop ->
      val curr = MapPoint(stop.latitude, stop.longitude)
      val currentPrev = prev
      if (currentPrev != null) total += estimatedDriveMinutes(estimatedRoadMiles(currentPrev, curr))
      prev = curr
    }
    if (roundTrip && (stops.size > 1 || origin != null)) {
      val endTarget = origin ?: MapPoint(stops.first().latitude, stops.first().longitude)
      val finalPrev = prev
      if (finalPrev != null) total += estimatedDriveMinutes(estimatedRoadMiles(finalPrev, endTarget))
    }
    return total
  }

  fun buildGoogleMapsDirectionsUri(
    origin: RouteOrigin,
    orderedStops: List<LightDisplay>,
    roundTrip: Boolean,
  ): Uri? {
    if (orderedStops.isEmpty()) return null
    val originCoord =
      when (origin) {
        is RouteOrigin.CurrentLocation -> "${origin.latLng.latitude},${origin.latLng.longitude}"
        RouteOrigin.BestStartingStop ->
          "${orderedStops.first().latitude},${orderedStops.first().longitude}"
      }

    val destinationStop =
      if (roundTrip && origin is RouteOrigin.CurrentLocation) {
        "${origin.latLng.latitude},${origin.latLng.longitude}"
      } else if (roundTrip && orderedStops.size > 1) {
        "${orderedStops.first().latitude},${orderedStops.first().longitude}"
      } else {
        "${orderedStops.last().latitude},${orderedStops.last().longitude}"
      }

    val waypointStops =
      when {
        origin is RouteOrigin.CurrentLocation && roundTrip -> orderedStops
        origin is RouteOrigin.CurrentLocation && !roundTrip -> orderedStops.dropLast(1)
        origin is RouteOrigin.BestStartingStop && roundTrip && orderedStops.size > 1 ->
          orderedStops.drop(1)
        orderedStops.size > 2 -> orderedStops.drop(1).dropLast(1)
        else -> emptyList()
      }

    val builder =
      Uri.parse("https://www.google.com/maps/dir/?api=1")
        .buildUpon()
        .appendQueryParameter("origin", originCoord)
        .appendQueryParameter("destination", destinationStop)
        .appendQueryParameter("travelmode", "driving")

    if (waypointStops.isNotEmpty()) {
      val waypoints = waypointStops.joinToString("|") { "${it.latitude},${it.longitude}" }
      builder.appendQueryParameter("waypoints", waypoints)
    }

    return builder.build()
  }

  fun formatHour24(hour24: Double): String {
    val totalMinutes = (hour24 * 60.0).roundToInt() % (24 * 60)
    val h24 = (totalMinutes / 60) % 24
    val m = totalMinutes % 60
    val amPm = if (h24 >= 12) "PM" else "AM"
    val h12 =
      when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
      }
    return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
  }

  private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
}

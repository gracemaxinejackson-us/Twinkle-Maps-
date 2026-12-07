package com.example.routing

import com.example.model.LightDisplay

data class MapPoint(
  val latitude: Double,
  val longitude: Double,
)

sealed interface RouteOrigin {
  data object BestStartingStop : RouteOrigin

  data class CurrentLocation(val latLng: MapPoint, val label: String = "My Location") : RouteOrigin
}

data class RouteLeg(
  val legIndex: Int,
  val fromTitle: String,
  val toTitle: String,
  val toDisplayId: String?,
  val distanceMiles: Double,
  val driveMinutes: Int,
  val arrivalHour24: Double,
  val arrivalTimeLabel: String,
  val arrivesAfterLightsOut: Boolean,
)

data class OptimizedRouteResult(
  val orderedStops: List<LightDisplay>,
  val legs: List<RouteLeg>,
  val totalDistanceMiles: Double,
  val totalDriveMinutes: Int,
  val totalDwellMinutes: Int,
  val totalTourMinutes: Int,
  val baselineDistanceMiles: Double,
  val distanceSavedMiles: Double,
  val minutesSaved: Int,
  val polylinePoints: List<MapPoint>,
  val encodedPolyline: String?,
  val usedRoadRouting: Boolean,
  val algorithmLabel: String,
  val warnings: List<String>,
)

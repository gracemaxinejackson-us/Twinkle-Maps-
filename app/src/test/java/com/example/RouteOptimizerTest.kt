package com.example

import com.example.model.LightDisplay
import com.example.routing.MapPoint
import com.example.routing.RoadRoutingClient
import com.example.routing.RouteOrigin
import com.example.routing.RouteOptimizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteOptimizerTest {
  private fun display(
    id: String,
    lat: Double,
    lng: Double,
    endHour: Long = 22L,
    activeTonight: Boolean = true,
  ) =
    LightDisplay(
      id = id,
      title = "House $id",
      addressLabel = "100 Main St",
      neighborhood = "Oak",
      latitude = lat,
      longitude = lng,
      endHour24 = endHour,
      activeTonight = activeTonight,
    )

  @Test
  fun heldKarpFindsOptimalSequentialOrderAndSavesDistance() {
    val a = display("A", 47.600, -122.200)
    val b = display("B", 47.610, -122.200)
    val c = display("C", 47.620, -122.200)
    val d = display("D", 47.630, -122.200)

    val origin = RouteOrigin.CurrentLocation(MapPoint(47.595, -122.200))
    val result =
      RouteOptimizer.optimizeLocal(
        stops = listOf(c, a, d, b),
        origin = origin,
        autoOptimize = true,
        roundTrip = false,
        dwellMinutesPerStop = 8,
        departureHour24 = 18.5,
      )

    assertEquals(listOf("A", "B", "C", "D"), result.orderedStops.map { it.id })
    assertTrue(result.distanceSavedMiles > 0.5)
    assertEquals("Held-Karp Exact Solver", result.algorithmLabel)
  }

  @Test
  fun twoOptOptimizesLargeStopListWithoutCrossing() {
    val stops =
      (0 until 11).map { i ->
        val scrambled = if (i % 2 == 0) i else 10 - i
        display("S$scrambled", 47.60 + scrambled * 0.005, -122.20)
      }
    val result =
      RouteOptimizer.optimizeLocal(
        stops = stops,
        origin = RouteOrigin.CurrentLocation(MapPoint(47.595, -122.20)),
        autoOptimize = true,
        roundTrip = true,
        dwellMinutesPerStop = 5,
        departureHour24 = 18.0,
      )

    assertEquals(11, result.orderedStops.size)
    assertEquals("Nearest-Neighbor + 2-Opt", result.algorithmLabel)
    assertTrue(result.totalDistanceMiles <= result.baselineDistanceMiles)
    assertEquals(12, result.legs.size)
  }

  @Test
  fun flagsLateArrivalAfterLightsOut() {
    val earlyClose = display("Early", 47.62, -122.20, endHour = 19L)
    val lateStart =
      RouteOptimizer.optimizeLocal(
        stops = listOf(earlyClose),
        origin = RouteOrigin.CurrentLocation(MapPoint(47.60, -122.20)),
        autoOptimize = true,
        roundTrip = false,
        dwellMinutesPerStop = 10,
        departureHour24 = 19.5,
      )
    assertTrue(lateStart.legs.first().arrivesAfterLightsOut)
    assertTrue(lateStart.warnings.isNotEmpty())
  }

  @Test
  fun decodesEncodedPolylineAccurately() {
    val pts = RoadRoutingClient.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
    assertEquals(3, pts.size)
    assertEquals(38.5, pts[0].latitude, 0.001)
    assertEquals(-120.2, pts[0].longitude, 0.001)
    assertEquals(43.252, pts[2].latitude, 0.001)
  }
}

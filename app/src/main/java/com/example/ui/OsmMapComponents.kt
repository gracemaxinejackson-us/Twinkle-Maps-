package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.AdmissionType
import com.example.model.AreaCheerZone
import com.example.model.CheerTier
import com.example.model.CruisePin
import com.example.model.LightDisplay
import com.example.model.ListingCategory
import com.example.model.computeAreaCheerZones
import com.example.routing.MapPoint
import kotlin.math.cos
import kotlin.math.sin
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.util.SimpleInvalidationHandler
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File

data class MapCameraCommand(
  val target: MapPoint,
  val zoom: Double,
  val commandId: Long,
)

private class ArcGisTileSource(
  name: String,
  baseUrl: String,
  copyright: String,
) : OnlineTileSourceBase(name, 0, 16, 256, "", arrayOf(baseUrl), copyright) {
  override fun getTileURLString(pMapTileIndex: Long): String {
    val z = MapTileIndex.getZoom(pMapTileIndex)
    val x = MapTileIndex.getX(pMapTileIndex)
    val y = MapTileIndex.getY(pMapTileIndex)
    return "$baseUrl$z/$y/$x"
  }
}

private val ESRI_LIGHT_BASE: OnlineTileSourceBase by lazy {
  ArcGisTileSource(
    name = "EsriGrayLightBaseV1",
    baseUrl =
      "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/",
    copyright = "Tiles © Esri — Esri, HERE, Garmin",
  )
}

private val ESRI_LIGHT_REF: OnlineTileSourceBase by lazy {
  ArcGisTileSource(
    name = "EsriGrayLightRefV1",
    baseUrl =
      "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Reference/MapServer/tile/",
    copyright = "Labels © Esri",
  )
}

private val ESRI_DARK_BASE: OnlineTileSourceBase by lazy {
  ArcGisTileSource(
    name = "EsriGrayDarkBaseV1",
    baseUrl =
      "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/",
    copyright = "Tiles © Esri — Esri, HERE, Garmin",
  )
}

private val ESRI_DARK_REF: OnlineTileSourceBase by lazy {
  ArcGisTileSource(
    name = "EsriGrayDarkRefV1",
    baseUrl =
      "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/",
    copyright = "Labels © Esri",
  )
}

private fun applySmoothMapStyle(
  view: MapView,
  refTileProvider: MapTileProviderBasic,
  nightMapStyle: Boolean,
) {
  val targetBase = if (nightMapStyle) ESRI_DARK_BASE else ESRI_LIGHT_BASE
  if (view.tileProvider.tileSource.name() != targetBase.name()) {
    view.setTileSource(targetBase)
  }
  val targetRef = if (nightMapStyle) ESRI_DARK_REF else ESRI_LIGHT_REF
  if (refTileProvider.tileSource.name() != targetRef.name()) {
    refTileProvider.tileSource = targetRef
  }
  val bgColor = if (nightMapStyle) 0xFF212121.toInt() else 0xFFEAEAEA.toInt()
  view.setBackgroundColor(bgColor)
  view.overlayManager.tilesOverlay.apply {
    setColorFilter(null)
    loadingBackgroundColor = bgColor
    loadingLineColor = bgColor
  }
}

fun initOsmDroidConfig(context: Context) {
  val appCtx = context.applicationContext
  val cfg = Configuration.getInstance()
  val baseDir = File(appCtx.cacheDir, "osmdroid").apply { mkdirs() }
  val tileDir = File(baseDir, "tiles").apply { mkdirs() }
  cfg.osmdroidBasePath = baseDir
  cfg.osmdroidTileCache = tileDir
  cfg.userAgentValue = appCtx.packageName
}

@Composable
fun TwinkleOsmMap(
  displays: List<LightDisplay>,
  orderedStopIndexMap: Map<String, Int>,
  polylinePoints: List<MapPoint>,
  currentLocation: MapPoint?,
  nightMapStyle: Boolean,
  cameraCommand: MapCameraCommand?,
  initialCenter: MapPoint,
  currentUserId: String = "",
  cruiseTrailPoints: List<MapPoint> = emptyList(),
  cruisePins: List<CruisePin> = emptyList(),
  highlightedDisplayIds: Set<String> = emptySet(),
  visitedDisplayIds: Set<String> = emptySet(),
  onAreaZoneTap: (AreaCheerZone) -> Unit = {},
  onCruisePinTap: (CruisePin) -> Unit = {},
  onMarkerTap: (LightDisplay) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnMarkerTap by rememberUpdatedState(onMarkerTap)
  val currentOnCruisePinTap by rememberUpdatedState(onCruisePinTap)
  val currentOnAreaZoneTap by rememberUpdatedState(onAreaZoneTap)
  val areaZones = remember(displays) { computeAreaCheerZones(displays) }

  val refTileProvider = remember {
    initOsmDroidConfig(context)
    MapTileProviderBasic(context, if (nightMapStyle) ESRI_DARK_REF else ESRI_LIGHT_REF)
  }
  val refTilesOverlay = remember(refTileProvider) {
    TilesOverlay(refTileProvider, context).apply {
      loadingBackgroundColor = Color.TRANSPARENT
      loadingLineColor = Color.TRANSPARENT
    }
  }

  val mapView = remember {
    initOsmDroidConfig(context)
    MapView(context).apply {
      setTileSource(if (nightMapStyle) ESRI_DARK_BASE else ESRI_LIGHT_BASE)
      setMultiTouchControls(true)
      zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
      isTilesScaledToDpi = true
      minZoomLevel = 3.0
      maxZoomLevel = 18.0
      controller.setZoom(10.7)
      controller.setCenter(GeoPoint(initialCenter.latitude, initialCenter.longitude))
      refTileProvider.setTileRequestCompleteHandler(SimpleInvalidationHandler(this))
    }
  }

  DisposableEffect(lifecycleOwner, mapView, refTileProvider) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> mapView.onResume()
        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      refTileProvider.detach()
      mapView.onDetach()
    }
  }

  LaunchedEffect(cameraCommand?.commandId) {
    if (cameraCommand != null) {
      mapView.controller.animateTo(
        GeoPoint(cameraCommand.target.latitude, cameraCommand.target.longitude),
        cameraCommand.zoom,
        450L,
      )
    }
  }

  LaunchedEffect(polylinePoints) {
    if (polylinePoints.size >= 2) {
      try {
        val box = BoundingBox.fromGeoPoints(polylinePoints.map { GeoPoint(it.latitude, it.longitude) })
        mapView.post {
          try {
            mapView.zoomToBoundingBox(box, true, 120)
          } catch (_: Exception) {
            // Map might still be measuring on initial frame
          }
        }
      } catch (_: Exception) {
        // Ignore degenerate bounding box
      }
    }
  }

  AndroidView(
    factory = { mapView },
    modifier = modifier,
    update = { view ->
      applySmoothMapStyle(view, refTileProvider, nightMapStyle)

      view.overlays.clear()
      view.overlays.add(refTilesOverlay)

      if (polylinePoints.size >= 2) {
        val geoPoints = polylinePoints.map { GeoPoint(it.latitude, it.longitude) }
        val casingLine =
          Polyline(view).apply {
            setPoints(geoPoints)
            outlinePaint.color = 0xFF0E291F.toInt()
            outlinePaint.strokeWidth = 15f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        val goldLine =
          Polyline(view).apply {
            setPoints(geoPoints)
            outlinePaint.color = 0xFFF6C453.toInt()
            outlinePaint.strokeWidth = 8.5f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        view.overlays.add(casingLine)
        view.overlays.add(goldLine)
      }

      if (cruiseTrailPoints.size >= 2) {
        val trailGeoPoints = cruiseTrailPoints.map { GeoPoint(it.latitude, it.longitude) }
        val trailCasing =
          Polyline(view).apply {
            setPoints(trailGeoPoints)
            outlinePaint.color = 0xFF0C4A6E.toInt()
            outlinePaint.strokeWidth = 12f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        val trailCore =
          Polyline(view).apply {
            setPoints(trailGeoPoints)
            outlinePaint.color = 0xFF38BDF8.toInt()
            outlinePaint.strokeWidth = 6.5f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        view.overlays.add(trailCasing)
        view.overlays.add(trailCore)
      }

      if (currentLocation != null) {
        val myLocMarker =
          Marker(view).apply {
            position = GeoPoint(currentLocation.latitude, currentLocation.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            icon = createCurrentLocationDrawable(context)
            title = "My Location"
          }
        view.overlays.add(myLocMarker)
      }

      // Area Cheer Zones (glowing Coral blocks -> Golden Star neighborhoods)
      areaZones.forEach { zone ->
        val center = GeoPoint(zone.latitude, zone.longitude)
        val halo =
          Polygon(view).apply {
            points = Polygon.pointsAsCircle(center, zone.radiusMeters)
            fillPaint.color = if (zone.isStarArea) 0x26FACC15 else 0x1AF97316
            outlinePaint.color = if (zone.isStarArea) 0xB8F6C453.toInt() else 0x80F97316.toInt()
            outlinePaint.strokeWidth = if (zone.isStarArea) 4.0f else 2.5f
          }
        view.overlays.add(halo)

        if (zone.isStarArea) {
          val starHub =
            Marker(view).apply {
              position = center
              setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
              infoWindow = null
              title = "${zone.name} (${zone.totalCheers} cheers)"
              icon = createAreaStarBadgeDrawable(context, zone)
              setOnMarkerClickListener { _, _ ->
                currentOnAreaZoneTap(zone)
                true
              }
            }
          view.overlays.add(starHub)
        }
      }

      displays.forEach { display ->
        val routeOrder = orderedStopIndexMap[display.id]
        val tier = display.cheerTier
        val baseColor =
          when {
            !display.activeTonight -> 0xFF6B7280.toInt()
            routeOrder != null -> 0xFFF6C453.toInt()
            tier == CheerTier.STAR -> CheerTier.STAR.pinHexColor
            tier == CheerTier.RADIANT -> CheerTier.RADIANT.pinHexColor
            tier == CheerTier.WARM -> CheerTier.WARM.pinHexColor
            display.resolvedCategory == ListingCategory.DRIVE_BY_CHEER -> 0xFF0284C7.toInt()
            display.resolvedCategory == ListingCategory.SANTA_ACTIVITY ||
              display.resolvedAdmission == AdmissionType.PAID -> 0xFFD64550.toInt()
            else -> 0xFF2B8A5E.toInt()
          }

        val marker =
          Marker(view).apply {
            position = GeoPoint(display.latitude, display.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            title = display.title
            icon =
              createFestivePinDrawable(
                context = context,
                fillColor = baseColor,
                stopNumber = routeOrder,
                activeTonight = display.activeTonight,
                showBell = display.showsPinBellFor(currentUserId),
                isStar = display.activeTonight && tier.isStar,
                hasLivePulse = display.id in highlightedDisplayIds,
                isVisited = display.id in visitedDisplayIds,
              )
            setOnMarkerClickListener { _, _ ->
              currentOnMarkerTap(display)
              true
            }
          }
        view.overlays.add(marker)
      }

      cruisePins.forEachIndexed { idx, pin ->
        val pinMarker =
          Marker(view).apply {
            position = GeoPoint(pin.latitude, pin.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            title = pin.title
            icon =
              createCruisePinDrawable(
                context = context,
                pinNumber = idx + 1,
                isPublished = !pin.publishedDisplayId.isNullOrBlank(),
              )
            setOnMarkerClickListener { _, _ ->
              currentOnCruisePinTap(pin)
              true
            }
          }
        view.overlays.add(pinMarker)
      }

      view.invalidate()
    },
  )
}

@Composable
fun OsmPinPickerMap(
  pinPoint: MapPoint,
  pinTitle: String,
  nightMapStyle: Boolean,
  cameraCommand: MapCameraCommand?,
  onMapTap: (MapPoint) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnMapTap by rememberUpdatedState(onMapTap)

  val refTileProvider = remember {
    initOsmDroidConfig(context)
    MapTileProviderBasic(context, if (nightMapStyle) ESRI_DARK_REF else ESRI_LIGHT_REF)
  }
  val refTilesOverlay = remember(refTileProvider) {
    TilesOverlay(refTileProvider, context).apply {
      loadingBackgroundColor = Color.TRANSPARENT
      loadingLineColor = Color.TRANSPARENT
    }
  }

  val mapView = remember {
    initOsmDroidConfig(context)
    MapView(context).apply {
      setTileSource(if (nightMapStyle) ESRI_DARK_BASE else ESRI_LIGHT_BASE)
      setMultiTouchControls(true)
      zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
      isTilesScaledToDpi = true
      minZoomLevel = 4.0
      maxZoomLevel = 18.0
      controller.setZoom(14.8)
      controller.setCenter(GeoPoint(pinPoint.latitude, pinPoint.longitude))
      refTileProvider.setTileRequestCompleteHandler(SimpleInvalidationHandler(this))
    }
  }

  DisposableEffect(lifecycleOwner, mapView, refTileProvider) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> mapView.onResume()
        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      refTileProvider.detach()
      mapView.onDetach()
    }
  }

  LaunchedEffect(cameraCommand?.commandId) {
    if (cameraCommand != null) {
      mapView.controller.animateTo(
        GeoPoint(cameraCommand.target.latitude, cameraCommand.target.longitude),
        cameraCommand.zoom,
        400L,
      )
    }
  }

  AndroidView(
    factory = { mapView },
    modifier = modifier,
    update = { view ->
      applySmoothMapStyle(view, refTileProvider, nightMapStyle)

      view.overlays.clear()
      view.overlays.add(refTilesOverlay)

      val eventsOverlay =
        MapEventsOverlay(
          object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
              if (p != null) {
                currentOnMapTap(MapPoint(p.latitude, p.longitude))
              }
              return true
            }

            override fun longPressHelper(p: GeoPoint?): Boolean = false
          }
        )
      view.overlays.add(eventsOverlay)

      val pinMarker =
        Marker(view).apply {
          position = GeoPoint(pinPoint.latitude, pinPoint.longitude)
          setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          infoWindow = null
          title = pinTitle
          icon =
            createFestivePinDrawable(
              context = context,
              fillColor = 0xFFF6C453.toInt(),
              stopNumber = null,
              activeTonight = true,
            )
        }
      view.overlays.add(pinMarker)

      view.invalidate()
    },
  )
}

private fun buildStarPath(
  cx: Float,
  cy: Float,
  outerRadius: Float,
  innerRadius: Float,
): Path {
  val path = Path()
  var angle = -Math.PI / 2.0
  val step = Math.PI / 5.0
  for (i in 0 until 10) {
    val r = if (i % 2 == 0) outerRadius else innerRadius
    val px = cx + (r * cos(angle)).toFloat()
    val py = cy + (r * sin(angle)).toFloat()
    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    angle += step
  }
  path.close()
  return path
}

private fun createAreaStarBadgeDrawable(
  context: Context,
  zone: AreaCheerZone,
): BitmapDrawable {
  val density = context.resources.displayMetrics.density
  val sizePx = (44f * density).toInt().coerceAtLeast(44)
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = sizePx / 2f
  val cy = sizePx / 2f

  canvas.drawCircle(
    cx,
    cy,
    20f * density,
    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FACC15 },
  )
  val starPath = buildStarPath(cx, cy, 16f * density, 7.2f * density)
  canvas.drawPath(
    starPath,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFFACC15.toInt()
      style = Paint.Style.FILL
    },
  )
  canvas.drawPath(
    starPath,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFB45309.toInt()
      style = Paint.Style.STROKE
      strokeWidth = 2.0f * density
    },
  )
  val badgePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFF1E1400.toInt()
      textSize = 9.5f * density
      typeface = Typeface.DEFAULT_BOLD
      textAlign = Paint.Align.CENTER
    }
  val textY = cy - (badgePaint.descent() + badgePaint.ascent()) / 2f
  canvas.drawText(zone.displayCount.toString(), cx, textY, badgePaint)
  return BitmapDrawable(context.resources, bitmap)
}

private fun createFestivePinDrawable(
  context: Context,
  fillColor: Int,
  stopNumber: Int?,
  activeTonight: Boolean,
  showBell: Boolean = false,
  isStar: Boolean = false,
  hasLivePulse: Boolean = false,
  isVisited: Boolean = false,
): BitmapDrawable {
  val density = context.resources.displayMetrics.density
  val baseDp = if (isStar) 46f else if (stopNumber != null) 44f else 38f
  val diameterPx = (baseDp * density).toInt().coerceAtLeast(38)
  val bitmap = Bitmap.createBitmap(diameterPx, diameterPx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = diameterPx / 2f
  val cy = diameterPx / 2f
  val radius = diameterPx / 2f - 4.5f * density

  if (hasLivePulse) {
    canvas.drawCircle(
      cx,
      cy,
      radius + 3.8f * density,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x8838BDF8.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
      },
    )
  }

  if (activeTonight) {
    val glowPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (fillColor and 0x00FFFFFF) or if (isStar) 0x66000000 else 0x44000000
      }
    canvas.drawCircle(cx, cy, radius + 2.5f * density, glowPaint)
  }

  if (isStar) {
    val starPath = buildStarPath(cx, cy, radius + 1.5f * density, (radius + 1.5f * density) * 0.46f)
    canvas.drawPath(
      starPath,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
      },
    )
    canvas.drawPath(
      starPath,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
      },
    )
  } else {
    val fillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
      }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
      }
    canvas.drawCircle(cx, cy, radius, borderPaint)
  }

  if (stopNumber != null) {
    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1E1400.toInt()
        textSize = if (isStar) 12.5f * density else 14f * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
      }
    val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(stopNumber.toString(), cx, textY, textPaint)
  } else if (!isStar) {
    val centerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
      }
    canvas.drawCircle(cx, cy, 4.2f * density, centerPaint)
  } else {
    val innerGem =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF92400E.toInt()
        style = Paint.Style.FILL
      }
    canvas.drawCircle(cx, cy, 2.6f * density, innerGem)
  }

  if (showBell) {
    val bx = diameterPx - 8.5f * density
    val by = 8.5f * density
    val br = 7.2f * density
    val badgeBg =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF6C453.toInt()
        style = Paint.Style.FILL
      }
    val badgeStroke =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
      }
    canvas.drawCircle(bx, by, br, badgeBg)
    canvas.drawCircle(bx, by, br, badgeStroke)

    val bellPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1E1400.toInt()
        style = Paint.Style.FILL
      }
    // Crisp small bell silhouette inside top-right badge
    canvas.drawCircle(bx, by - 1.2f * density, 2.5f * density, bellPaint)
    canvas.drawRect(
      bx - 3.0f * density,
      by - 0.8f * density,
      bx + 3.0f * density,
      by + 2.2f * density,
      bellPaint,
    )
    canvas.drawCircle(bx, by + 3.0f * density, 1.1f * density, bellPaint)
  }

  if (isVisited) {
    val vx = diameterPx - 8.0f * density
    val vy = diameterPx - 8.0f * density
    val vr = 6.8f * density
    canvas.drawCircle(
      vx,
      vy,
      vr,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF16A34A.toInt()
        style = Paint.Style.FILL
      },
    )
    canvas.drawCircle(
      vx,
      vy,
      vr,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
      },
    )
    val checkPath =
      Path().apply {
        moveTo(vx - 3.0f * density, vy + 0.1f * density)
        lineTo(vx - 0.8f * density, vy + 2.4f * density)
        lineTo(vx + 3.2f * density, vy - 2.3f * density)
      }
    canvas.drawPath(
      checkPath,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      },
    )
  }

  return BitmapDrawable(context.resources, bitmap)
}

private fun createCurrentLocationDrawable(context: Context): BitmapDrawable {
  val density = context.resources.displayMetrics.density
  val sizePx = (28f * density).toInt().coerceAtLeast(28)
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = sizePx / 2f
  val cy = sizePx / 2f

  canvas.drawCircle(cx, cy, 12f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x443B82F6 })
  canvas.drawCircle(cx, cy, 7f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
  canvas.drawCircle(cx, cy, 5f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() })

  return BitmapDrawable(context.resources, bitmap)
}

private fun createCruisePinDrawable(
  context: Context,
  pinNumber: Int,
  isPublished: Boolean,
): BitmapDrawable {
  val density = context.resources.displayMetrics.density
  val sizePx = (36f * density).toInt().coerceAtLeast(36)
  val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  val cx = sizePx / 2f
  val cy = sizePx / 2f
  val radius = sizePx / 2f - 4f * density

  val fillColor = if (isPublished) 0xFF0284C7.toInt() else 0xFFC026D3.toInt()
  canvas.drawCircle(
    cx,
    cy,
    radius + 2.5f * density,
    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (fillColor and 0x00FFFFFF) or 0x44000000 },
  )
  canvas.drawCircle(
    cx,
    cy,
    radius,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = fillColor
      style = Paint.Style.FILL
    },
  )
  canvas.drawCircle(
    cx,
    cy,
    radius,
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFFFFFFF.toInt()
      style = Paint.Style.STROKE
      strokeWidth = 2.2f * density
    },
  )

  val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0xFFFFFFFF.toInt()
      textSize = 12f * density
      typeface = Typeface.DEFAULT_BOLD
      textAlign = Paint.Align.CENTER
    }
  val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
  canvas.drawText("P$pinNumber", cx, textY, textPaint)

  return BitmapDrawable(context.resources, bitmap)
}

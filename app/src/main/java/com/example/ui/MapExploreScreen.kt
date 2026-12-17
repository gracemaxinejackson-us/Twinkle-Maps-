package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocationGeocoderHelper
import com.example.model.CommunityTag
import com.example.model.CruisePin
import com.example.model.LightDisplay
import com.example.model.StarterDisplays
import com.example.model.distanceMetersBetweenCoords
import com.example.routing.MapPoint
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapExploreScreen(
  viewModel: TwinkleViewModel,
  isWideScreen: Boolean,
  initialPanelTab: Int,
  onNavigateToRegisterHome: () -> Unit,
  onNavigateToRouteTab: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val locationHelper = remember(context) { LocationGeocoderHelper(context) }
  val authUser = Firebase.auth.currentUser
  val isGuest = viewModel.isGuest
  val userName = if (isGuest) "Guest Explorer" else (authUser?.displayName ?: "Twinkle Family")
  val userEmail = if (isGuest) "Browse-only mode" else authUser?.email.orEmpty()

  val displays by viewModel.filteredDisplays.collectAsStateWithLifecycle()
  val allDisplays by viewModel.allDisplays.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
  val dayFilter by viewModel.dayFilter.collectAsStateWithLifecycle()
  val selectedTagFilters by viewModel.selectedTagFilters.collectAsStateWithLifecycle()
  val dismissedInstallBanner by viewModel.dismissedInstallBanner.collectAsStateWithLifecycle()
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
  val visitedDisplayIds by viewModel.visitedDisplayIds.collectAsStateWithLifecycle()
  val selectedDisplayId by viewModel.selectedDisplayId.collectAsStateWithLifecycle()
  val selectedDisplayPhotos by viewModel.selectedDisplayPhotos.collectAsStateWithLifecycle()
  val isUploadingPhoto by viewModel.isUploadingPhoto.collectAsStateWithLifecycle()
  val multiSelectMode by viewModel.multiSelectMode.collectAsStateWithLifecycle()
  val selectedStopIds by viewModel.selectedStopIds.collectAsStateWithLifecycle()
  val optimizedRoute by viewModel.optimizedRoute.collectAsStateWithLifecycle()
  val isComputingRoute by viewModel.isComputingRoute.collectAsStateWithLifecycle()
  val autoOptimize by viewModel.autoOptimize.collectAsStateWithLifecycle()
  val roundTrip by viewModel.roundTrip.collectAsStateWithLifecycle()
  val useCurrentLocationStart by viewModel.useCurrentLocationStart.collectAsStateWithLifecycle()
  val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
  val dwellMinutes by viewModel.dwellMinutes.collectAsStateWithLifecycle()
  val departureHour24 by viewModel.departureHour24.collectAsStateWithLifecycle()
  val driveModeActive by viewModel.driveModeActive.collectAsStateWithLifecycle()
  val visitedStopIds by viewModel.visitedStopIds.collectAsStateWithLifecycle()
  val nightMapStyle by viewModel.nightMapStyle.collectAsStateWithLifecycle()
  val aiTourState by viewModel.aiTourState.collectAsStateWithLifecycle()
  val cruiseModeActive by viewModel.cruiseModeActive.collectAsStateWithLifecycle()
  val cruiseTrailPoints by viewModel.cruiseTrailPoints.collectAsStateWithLifecycle()
  val cruisePins by viewModel.cruisePins.collectAsStateWithLifecycle()
  val selectedCruisePinId by viewModel.selectedCruisePinId.collectAsStateWithLifecycle()
  val isPublishingCruisePin by viewModel.isPublishingCruisePin.collectAsStateWithLifecycle()
  val liveUpdatedDisplayIds by viewModel.liveUpdatedDisplayIds.collectAsStateWithLifecycle()

  var showListOnCompact by remember { mutableStateOf(false) }
  var showAiTourSheet by remember { mutableStateOf(false) }
  var widePanelTab by remember(initialPanelTab) { mutableIntStateOf(initialPanelTab) }
  var cameraCommand by remember { mutableStateOf<MapCameraCommand?>(null) }
  var pendingStartCruise by remember { mutableStateOf(false) }
  var isVerifyingCarolersLocation by remember { mutableStateOf(false) }
  var pendingVerifyCarolersDisplay by remember { mutableStateOf<LightDisplay?>(null) }
  var isGeocodingSearch by remember { mutableStateOf(false) }
  val focusManager = LocalFocusManager.current

  var hasLocationPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
          PackageManager.PERMISSION_GRANTED
    )
  }

  val issueCameraFocus: (MapPoint, Double) -> Unit = { pt, zoom ->
    cameraCommand = MapCameraCommand(target = pt, zoom = zoom, commandId = System.nanoTime())
  }

  val runVerifyExactLocation: (LightDisplay) -> Unit = { targetDisplay ->
    scope.launch {
      isVerifyingCarolersLocation = true
      val loc = locationHelper.getCurrentLocation()
      isVerifyingCarolersLocation = false
      if (loc != null) {
        viewModel.updateCurrentLocation(loc)
        val dist =
          distanceMetersBetweenCoords(
            loc.latitude,
            loc.longitude,
            targetDisplay.latitude,
            targetDisplay.longitude,
          )
        if (dist <= 75.0) {
          viewModel.showSnackbar("Verified at exact location — Accepting Carolers toggle unlocked!")
        } else {
          viewModel.showSnackbar(
            "You are ~${dist.toInt()}m away. Move within 75m of ${targetDisplay.title} to toggle carolers."
          )
        }
      } else {
        viewModel.showSnackbar("Couldn't read live GPS right now. Try moving outdoors.")
      }
    }
  }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      hasLocationPermission = granted
      val startCruiseNow = pendingStartCruise
      pendingStartCruise = false
      val verifyDisplayNow = pendingVerifyCarolersDisplay
      pendingVerifyCarolersDisplay = null
      if (granted) {
        if (startCruiseNow) {
          viewModel.setCruiseModeActive(true)
        }
        if (verifyDisplayNow != null) {
          runVerifyExactLocation(verifyDisplayNow)
        } else {
          scope.launch {
            val loc = locationHelper.getCurrentLocation()
            if (loc != null) {
              viewModel.updateCurrentLocation(loc)
              if (startCruiseNow) {
                viewModel.onLiveLocationTick(loc)
                issueCameraFocus(loc, 15.2)
              } else {
                viewModel.setUseCurrentLocationStart(true)
                issueCameraFocus(loc, 14.0)
              }
            }
          }
        }
      } else if (startCruiseNow) {
        viewModel.showSnackbar("Location permission is needed for live Cruise & Drop Pins tracking.")
      } else if (verifyDisplayNow != null) {
        viewModel.showSnackbar("Location permission is required to verify you're at the exact address.")
      }
    }

  val onToggleCruiseMode: () -> Unit = {
    if (cruiseModeActive) {
      viewModel.setCruiseModeActive(false)
    } else if (hasLocationPermission) {
      viewModel.setCruiseModeActive(true)
      scope.launch {
        val loc = locationHelper.getCurrentLocation()
        if (loc != null) {
          viewModel.onLiveLocationTick(loc)
          issueCameraFocus(loc, 15.2)
        }
      }
    } else {
      pendingStartCruise = true
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_COARSE_LOCATION,
          Manifest.permission.ACCESS_FINE_LOCATION,
        )
      )
    }
  }

  LaunchedEffect(cruiseModeActive, hasLocationPermission) {
    if (cruiseModeActive && hasLocationPermission) {
      var focusedOnCruise = false
      locationHelper.observeLocationUpdates().collect { point ->
        viewModel.onLiveLocationTick(point)
        if (!focusedOnCruise) {
          focusedOnCruise = true
          issueCameraFocus(point, 15.2)
        }
      }
    }
  }

  val orderedStopIndexMap =
    remember(optimizedRoute, selectedStopIds) {
      val ordered = optimizedRoute?.orderedStops
      if (!ordered.isNullOrEmpty()) {
        ordered.mapIndexed { idx, d -> d.id to (idx + 1) }.toMap()
      } else {
        selectedStopIds.mapIndexed { idx, id -> id to (idx + 1) }.toMap()
      }
    }

  val selectedDisplay =
    remember(selectedDisplayId, allDisplays) { allDisplays.firstOrNull { it.id == selectedDisplayId } }
  val selectedCruisePin =
    remember(selectedCruisePinId, cruisePins) { cruisePins.firstOrNull { it.id == selectedCruisePinId } }

  val focusStopOnMap: (LightDisplay) -> Unit = { display ->
    issueCameraFocus(MapPoint(display.latitude, display.longitude), 15.5)
  }

  val latestDisplays by rememberUpdatedState(displays)

  LaunchedEffect(searchQuery) {
    val trimmed = searchQuery.trim()
    if (trimmed.length >= 2) {
      delay(350L)
      val currentMatches = latestDisplays
      val match = currentMatches.firstOrNull()
      if (match != null) {
        val zoom = if (currentMatches.size == 1) 14.5 else 11.5
        issueCameraFocus(MapPoint(match.latitude, match.longitude), zoom)
      }
    }
  }

  if (selectedDisplay != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { viewModel.selectDisplay(null) },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      DisplayDetailSheetContent(
        display = selectedDisplay,
        photos = selectedDisplayPhotos,
        currentUserId = viewModel.currentUserId,
        isGuest = isGuest,
        canAdminModerate = !isGuest && authUser?.email?.lowercase() in ADMIN_EMAIL_ALLOWLIST,
        currentLocation = currentLocation,
        isVerifyingLocation = isVerifyingCarolersLocation,
        isUploadingPhoto = isUploadingPhoto,
        routeOrderNumber = orderedStopIndexMap[selectedDisplay.id],
        isFavorite = selectedDisplay.id in favoriteIds,
        isVisited = selectedDisplay.id in visitedDisplayIds,
        onToggleCarolers = { accepting ->
          viewModel.toggleAcceptingCarolers(selectedDisplay, accepting)
        },
        onVerifyExactLocation = {
          if (hasLocationPermission) {
            runVerifyExactLocation(selectedDisplay)
          } else {
            pendingVerifyCarolersDisplay = selectedDisplay
            locationPermissionLauncher.launch(
              arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
              )
            )
          }
        },
        onUploadPhoto = { uri, caption ->
          viewModel.uploadPhotoToAddress(
            context = context,
            displayId = selectedDisplay.id,
            photoUri = uri,
            caption = caption,
          )
        },
        onDeletePhoto = { photoId ->
          viewModel.deleteAddressPhoto(selectedDisplay.id, photoId)
        },
        onToggleRoute = { viewModel.toggleStopInRoute(selectedDisplay.id) },
        onToggleFavorite = { viewModel.toggleFavorite(selectedDisplay.id) },
        onCheer = { viewModel.cheerDisplay(selectedDisplay) },
        onToggleVisited = { viewModel.toggleVisitedDisplay(selectedDisplay.id, selectedDisplay.title) },
        onReport = { reason, details ->
          viewModel.reportDisplay(selectedDisplay.id, reason, details)
        },
        onBlock = { viewModel.blockDisplay(selectedDisplay.id, selectedDisplay.title) },
        onRequireSignIn = viewModel::requestGuestSignInPrompt,
        onDismiss = { viewModel.selectDisplay(null) },
      )
    }
  }

  if (selectedCruisePin != null) {
    val pinSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { viewModel.selectCruisePin(null) },
      sheetState = pinSheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      CruisePinDetailSheetContent(
        pin = selectedCruisePin,
        isPublishing = isPublishingCruisePin,
        onPublishAsDriveByCheer = { titleInput, noteInput, publicOptIn ->
          viewModel.publishCruisePinAsDriveByCheer(
            pin = selectedCruisePin,
            titleInput = titleInput,
            noteInput = noteInput,
            showLocationPublicly = publicOptIn,
          )
        },
        onOpenFullEditor = { titleInput, noteInput ->
          viewModel.updateCruisePin(selectedCruisePin.id, titleInput, noteInput)
          viewModel.startDriveByCheerFromCruisePin(
            selectedCruisePin.copy(
              title = titleInput.trim().take(80).ifBlank { selectedCruisePin.title },
              note = noteInput.trim().take(140),
            )
          )
          if (!isGuest) {
            onNavigateToRegisterHome()
          }
        },
        onSaveNote = { titleInput, noteInput ->
          viewModel.updateCruisePin(selectedCruisePin.id, titleInput, noteInput)
          viewModel.selectCruisePin(null)
        },
        onRemovePin = { viewModel.removeCruisePin(selectedCruisePin.id) },
        onViewPublished = { displayId ->
          viewModel.selectCruisePin(null)
          viewModel.selectDisplay(displayId)
        },
        onDismiss = { viewModel.selectCruisePin(null) },
      )
    }
  }

  if (showAiTourSheet) {
    val aiSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showAiTourSheet = false },
      sheetState = aiSheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      AiTourSheetContent(
        uiState = aiTourState,
        onAskGemini = viewModel::requestAiTourPlan,
        onApplyRecommendedStops = { stops ->
          viewModel.applyAiTourStops(stops)
          showAiTourSheet = false
          if (isWideScreen) {
            widePanelTab = 1
          } else {
            onNavigateToRouteTab()
          }
        },
        onDismiss = { showAiTourSheet = false },
      )
    }
  }

  val initialCenter =
    remember { MapPoint(StarterDisplays.defaultCenterLat, StarterDisplays.defaultCenterLng) }

  if (isWideScreen) {
    Row(modifier = modifier.fillMaxSize()) {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.width(410.dp).fillMaxHeight(),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "TwinkleMap",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            SingleChoiceSegmentedButtonRow {
              SegmentedButton(
                selected = widePanelTab == 0,
                onClick = { widePanelTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("wide_tab_displays"),
              ) {
                Text("Displays")
              }
              SegmentedButton(
                selected = widePanelTab == 1,
                onClick = { widePanelTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("wide_tab_route"),
              ) {
                val count = selectedStopIds.size
                Text(if (count > 0) "Route ($count)" else "Route")
              }
            }
          }

          if (widePanelTab == 0) {
            SearchAndFilterHeader(
              searchQuery = searchQuery,
              activeFilter = activeFilter,
              dayFilter = dayFilter,
              selectedTagFilters = selectedTagFilters,
              dismissedInstallBanner = dismissedInstallBanner,
              multiSelectMode = multiSelectMode,
              selectedCount = selectedStopIds.size,
              isGuest = isGuest,
              userName = userName,
              userEmail = userEmail,
              onSearchChange = viewModel::updateSearchQuery,
              onFilterSelect = viewModel::setFilter,
              onDayFilterSelect = viewModel::setDayFilter,
              onTagToggle = viewModel::toggleTagFilter,
              onDismissInstallBanner = viewModel::dismissInstallBanner,
              onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
              cruiseModeActive = cruiseModeActive,
              cruisePinCount = cruisePins.size,
              onToggleCruiseMode = onToggleCruiseMode,
              onOpenAiGuide = { showAiTourSheet = true },
              onShareApp = {
                if (!ShareHelper.shareTwinkleMapApp(context)) {
                  viewModel.showSnackbar("Invite & link copied to clipboard!")
                }
              },
              onCopyAppLink = {
                ShareHelper.copyAppLink(context)
                viewModel.showSnackbar("App link copied to clipboard!")
              },
              onSignOut = onSignOut,
            )
            LazyColumn(
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              items(displays, key = { it.id }) { display ->
                DisplayCard(
                  display = display,
                  routeOrderNumber = orderedStopIndexMap[display.id],
                  isFavorite = display.id in favoriteIds,
                  isVisited = display.id in visitedDisplayIds,
                  currentUserId = viewModel.currentUserId,
                  onCardClick = {
                    focusStopOnMap(display)
                    viewModel.selectDisplay(display.id)
                  },
                  onToggleRoute = { viewModel.toggleStopInRoute(display.id) },
                  onToggleFavorite = { viewModel.toggleFavorite(display.id) },
                  onCheer = { viewModel.cheerDisplay(display) },
                  onToggleVisited = { viewModel.toggleVisitedDisplay(display.id, display.title) },
                  onReport = { reason, details ->
                    viewModel.reportDisplay(display.id, reason, details)
                  },
                  onBlock = { viewModel.blockDisplay(display.id, display.title) },
                )
              }
            }
          } else {
            RoutePlannerPanel(
              optimizedRoute = optimizedRoute,
              selectedStopIds = selectedStopIds,
              isComputingRoute = isComputingRoute,
              autoOptimize = autoOptimize,
              roundTrip = roundTrip,
              useCurrentLocationStart = useCurrentLocationStart,
              currentLocation = currentLocation,
              dwellMinutes = dwellMinutes,
              departureHour24 = departureHour24,
              driveModeActive = driveModeActive,
              visitedStopIds = visitedStopIds,
              onToggleAutoOptimize = viewModel::setAutoOptimize,
              onToggleRoundTrip = viewModel::setRoundTrip,
              onRequestLocationOrigin = { enable ->
                if (!enable) {
                  viewModel.setUseCurrentLocationStart(false)
                } else if (hasLocationPermission) {
                  scope.launch {
                    val loc = locationHelper.getCurrentLocation()
                    if (loc != null) {
                      viewModel.updateCurrentLocation(loc)
                      viewModel.setUseCurrentLocationStart(true)
                    }
                  }
                } else {
                  locationPermissionLauncher.launch(
                    arrayOf(
                      Manifest.permission.ACCESS_COARSE_LOCATION,
                      Manifest.permission.ACCESS_FINE_LOCATION,
                    )
                  )
                }
              },
              onDwellMinutesChange = viewModel::setDwellMinutes,
              onDepartureHourChange = viewModel::setDepartureHour24,
              onMoveStop = viewModel::moveStop,
              onRemoveStop = viewModel::toggleStopInRoute,
              onClearAll = viewModel::clearRouteStops,
              onQuickTour = viewModel::addQuickTourStops,
              onSaveRoute = viewModel::saveCurrentRoute,
              onSetDriveMode = viewModel::setDriveModeActive,
              onToggleStopVisited = viewModel::toggleStopVisited,
              onFocusStopOnMap = focusStopOnMap,
              currentUserId = viewModel.currentUserId,
              isGuest = isGuest,
              onRequireSignIn = viewModel::requestGuestSignInPrompt,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
        TwinkleOsmMap(
          displays = displays,
          orderedStopIndexMap = orderedStopIndexMap,
          polylinePoints = optimizedRoute?.polylinePoints.orEmpty(),
          currentLocation = currentLocation,
          nightMapStyle = nightMapStyle,
          cameraCommand = cameraCommand,
          initialCenter = initialCenter,
          currentUserId = viewModel.currentUserId,
          cruiseTrailPoints = cruiseTrailPoints,
          cruisePins = cruisePins,
          highlightedDisplayIds = liveUpdatedDisplayIds,
          visitedDisplayIds = visitedDisplayIds,
          onAreaZoneTap = { zone ->
            issueCameraFocus(MapPoint(zone.latitude, zone.longitude), 12.8)
            viewModel.onAreaZoneTapped(zone)
          },
          onCruisePinTap = { pin -> viewModel.selectCruisePin(pin.id) },
          onMarkerTap = { display ->
            if (multiSelectMode) {
              viewModel.toggleStopInRoute(display.id)
            } else {
              viewModel.selectDisplay(display.id)
            }
          },
          modifier = Modifier.fillMaxSize().testTag("twinkle_osm_map"),
        )

        MapTopOverlayBadges(
          multiSelectMode = multiSelectMode,
          nightMapStyle = nightMapStyle,
          onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
          onToggleNightStyle = viewModel::toggleNightMapStyle,
          onRequestMyLocation = {
            if (hasLocationPermission) {
              scope.launch {
                val loc = locationHelper.getCurrentLocation()
                if (loc != null) {
                  viewModel.updateCurrentLocation(loc)
                  issueCameraFocus(loc, 14.2)
                }
              }
            } else {
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                  Manifest.permission.ACCESS_FINE_LOCATION,
                )
              )
            }
          },
          modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
        )

        androidx.compose.animation.AnimatedVisibility(
          visible = cruiseModeActive,
          modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).widthIn(max = 540.dp),
        ) {
          CruiseFloatingBar(
            pinCount = cruisePins.size,
            hasTrail = cruiseTrailPoints.size >= 2,
            onDropPin = { viewModel.dropCruisePin(locationHelper) },
            onClearTrail = viewModel::clearCruiseTrail,
            onStopCruise = { viewModel.setCruiseModeActive(false) },
          )
        }
      }
    }
  } else {
    // Compact Phone Layout
    Box(modifier = modifier.fillMaxSize()) {
      if (showListOnCompact) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
          SearchAndFilterHeader(
            searchQuery = searchQuery,
            activeFilter = activeFilter,
            dayFilter = dayFilter,
            selectedTagFilters = selectedTagFilters,
            dismissedInstallBanner = dismissedInstallBanner,
            multiSelectMode = multiSelectMode,
            selectedCount = selectedStopIds.size,
            isGuest = isGuest,
            userName = userName,
            userEmail = userEmail,
            onSearchChange = viewModel::updateSearchQuery,
            onFilterSelect = viewModel::setFilter,
            onDayFilterSelect = viewModel::setDayFilter,
            onTagToggle = viewModel::toggleTagFilter,
            onDismissInstallBanner = viewModel::dismissInstallBanner,
            onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
            cruiseModeActive = cruiseModeActive,
            cruisePinCount = cruisePins.size,
            onToggleCruiseMode = onToggleCruiseMode,
            onOpenAiGuide = { showAiTourSheet = true },
            onShareApp = {
              if (!ShareHelper.shareTwinkleMapApp(context)) {
                viewModel.showSnackbar("Invite & link copied to clipboard!")
              }
            },
            onCopyAppLink = {
              ShareHelper.copyAppLink(context)
              viewModel.showSnackbar("App link copied to clipboard!")
            },
            onSignOut = onSignOut,
          )
          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
          ) {
            items(displays, key = { it.id }) { display ->
              DisplayCard(
                display = display,
                routeOrderNumber = orderedStopIndexMap[display.id],
                isFavorite = display.id in favoriteIds,
                isVisited = display.id in visitedDisplayIds,
                currentUserId = viewModel.currentUserId,
                onCardClick = {
                  focusStopOnMap(display)
                  viewModel.selectDisplay(display.id)
                },
                onToggleRoute = { viewModel.toggleStopInRoute(display.id) },
                onToggleFavorite = { viewModel.toggleFavorite(display.id) },
                onCheer = { viewModel.cheerDisplay(display) },
                onToggleVisited = { viewModel.toggleVisitedDisplay(display.id, display.title) },
                onReport = { reason, details ->
                  viewModel.reportDisplay(display.id, reason, details)
                },
                onBlock = { viewModel.blockDisplay(display.id, display.title) },
              )
            }
          }
        }
      } else {
        TwinkleOsmMap(
          displays = displays,
          orderedStopIndexMap = orderedStopIndexMap,
          polylinePoints = optimizedRoute?.polylinePoints.orEmpty(),
          currentLocation = currentLocation,
          nightMapStyle = nightMapStyle,
          cameraCommand = cameraCommand,
          initialCenter = initialCenter,
          currentUserId = viewModel.currentUserId,
          cruiseTrailPoints = cruiseTrailPoints,
          cruisePins = cruisePins,
          highlightedDisplayIds = liveUpdatedDisplayIds,
          visitedDisplayIds = visitedDisplayIds,
          onAreaZoneTap = { zone ->
            issueCameraFocus(MapPoint(zone.latitude, zone.longitude), 12.8)
            viewModel.onAreaZoneTapped(zone)
          },
          onCruisePinTap = { pin -> viewModel.selectCruisePin(pin.id) },
          onMarkerTap = { display ->
            if (multiSelectMode) {
              viewModel.toggleStopInRoute(display.id)
            } else {
              viewModel.selectDisplay(display.id)
            }
          },
          modifier = Modifier.fillMaxSize().testTag("twinkle_osm_map"),
        )

        Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 8.dp)) {
          SearchAndFilterHeader(
            searchQuery = searchQuery,
            activeFilter = activeFilter,
            dayFilter = dayFilter,
            selectedTagFilters = selectedTagFilters,
            dismissedInstallBanner = dismissedInstallBanner,
            multiSelectMode = multiSelectMode,
            selectedCount = selectedStopIds.size,
            isGuest = isGuest,
            userName = userName,
            userEmail = userEmail,
            onSearchChange = viewModel::updateSearchQuery,
            onFilterSelect = viewModel::setFilter,
            onDayFilterSelect = viewModel::setDayFilter,
            onTagToggle = viewModel::toggleTagFilter,
            onDismissInstallBanner = viewModel::dismissInstallBanner,
            onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
            cruiseModeActive = cruiseModeActive,
            cruisePinCount = cruisePins.size,
            onToggleCruiseMode = onToggleCruiseMode,
            onOpenAiGuide = { showAiTourSheet = true },
            onShareApp = {
              if (!ShareHelper.shareTwinkleMapApp(context)) {
                viewModel.showSnackbar("Invite & link copied to clipboard!")
              }
            },
            onCopyAppLink = {
              ShareHelper.copyAppLink(context)
              viewModel.showSnackbar("App link copied to clipboard!")
            },
            onSignOut = onSignOut,
            translucent = true,
          )

          if (searchQuery.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
              tonalElevation = 4.dp,
              shadowElevation = 4.dp,
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 2.dp)
                  .testTag("map_search_results_card"),
            ) {
              val trimmedQuery = searchQuery.trim()
              if (displays.isNotEmpty()) {
                val previewMatches = displays.take(5)
                Column(modifier = Modifier.fillMaxWidth()) {
                  previewMatches.forEachIndexed { idx, item ->
                    val addressText =
                      if (item.isLocationPublicFor(viewModel.currentUserId)) {
                        item.addressLabel
                      } else {
                        "Address hidden by host"
                      }
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier =
                        Modifier.fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .clickable {
                            focusManager.clearFocus()
                            issueCameraFocus(MapPoint(item.latitude, item.longitude), 15.8)
                            viewModel.selectDisplay(item.id)
                          }
                          .padding(horizontal = 14.dp, vertical = 10.dp)
                          .testTag("map_search_result_${item.id}"),
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = item.title,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = "${item.neighborhood} • $addressText",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Text(
                        text = "View",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                    if (idx < previewMatches.lastIndex) {
                      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                  }
                  if (displays.size > 5) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                      text = "Showing top 5 of ${displays.size} matches",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                  }
                }
              } else {
                Column(
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                ) {
                  Text(
                    text = "No displays on TwinkleMap match \"$trimmedQuery\" yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Button(
                      onClick = {
                        focusManager.clearFocus()
                        scope.launch {
                          isGeocodingSearch = true
                          val hit = locationHelper.geocodeAddress(trimmedQuery)
                          isGeocodingSearch = false
                          if (hit != null) {
                            viewModel.updateSearchQuery("")
                            issueCameraFocus(hit.latLng, 16.0)
                            viewModel.showSnackbar("Centered map on $trimmedQuery")
                          } else {
                            viewModel.showSnackbar("Address not found — try adding city & state.")
                          }
                        }
                      },
                      enabled = !isGeocodingSearch,
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("map_search_geocode_btn"),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = if (isGeocodingSearch) "Searching..." else "Jump map here",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    OutlinedButton(
                      onClick = {
                        focusManager.clearFocus()
                        viewModel.updateSearchQuery("")
                      },
                      modifier = Modifier.heightIn(min = 48.dp).testTag("map_search_clear_btn"),
                    ) {
                      Text("Clear")
                    }
                  }
                }
              }
            }
          }
        }
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(
              end = 16.dp,
              bottom =
                when {
                  selectedStopIds.isNotEmpty() && cruiseModeActive -> 182.dp
                  selectedStopIds.isNotEmpty() || cruiseModeActive -> 98.dp
                  else -> 16.dp
                },
            ),
      ) {
        FilledTonalIconButton(
          onClick = viewModel::toggleNightMapStyle,
          modifier = Modifier.size(48.dp).testTag("toggle_night_style_btn"),
        ) {
          Icon(
            imageVector = if (nightMapStyle) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = "Toggle map lighting style",
          )
        }

        if (!showListOnCompact) {
          FilledTonalIconButton(
            onClick = {
              if (hasLocationPermission) {
                scope.launch {
                  val loc = locationHelper.getCurrentLocation()
                  if (loc != null) {
                    viewModel.updateCurrentLocation(loc)
                    issueCameraFocus(loc, 14.2)
                  }
                }
              } else {
                locationPermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                  )
                )
              }
            },
            modifier = Modifier.size(48.dp).testTag("center_gps_btn"),
          ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
          }
        }

        FilledTonalIconButton(
          onClick = { showListOnCompact = !showListOnCompact },
          modifier = Modifier.size(48.dp).testTag("toggle_map_list_btn"),
        ) {
          Icon(
            imageVector = if (showListOnCompact) Icons.Default.Map else Icons.AutoMirrored.Filled.FormatListBulleted,
            contentDescription = if (showListOnCompact) "Show map" else "Show list",
          )
        }

        FloatingActionButton(
          onClick = {
            if (isGuest) {
              viewModel.requestGuestSignInPrompt("Sign in with Google to add a light display.")
            } else {
              onNavigateToRegisterHome()
            }
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("fab_add_home"),
        ) {
          Icon(Icons.Default.AddLocationAlt, contentDescription = "Register your home")
        }
      }

      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp),
      ) {
        AnimatedVisibility(visible = cruiseModeActive) {
          CruiseFloatingBar(
            pinCount = cruisePins.size,
            hasTrail = cruiseTrailPoints.size >= 2,
            onDropPin = { viewModel.dropCruisePin(locationHelper) },
            onClearTrail = viewModel::clearCruiseTrail,
            onStopCruise = { viewModel.setCruiseModeActive(false) },
          )
        }

        AnimatedVisibility(visible = selectedStopIds.isNotEmpty()) {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            onClick = onNavigateToRouteTab,
            modifier = Modifier.fillMaxWidth().testTag("floating_route_bar"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = Icons.Default.Route,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  val route = optimizedRoute
                  Text(
                    text = "${selectedStopIds.size} stops in Evening Route",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Text(
                    text =
                      if (route != null && route.orderedStops.size >= 2) {
                        "${route.totalDistanceMiles} mi • ${route.totalDriveMinutes} min drive (Saved ${route.distanceSavedMiles} mi)"
                      } else {
                        "Add 1 more stop to optimize"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Button(
                onClick = onNavigateToRouteTab,
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                Text("Optimize")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchAndFilterHeader(
  searchQuery: String,
  activeFilter: DisplayFilter,
  dayFilter: DayFilter,
  selectedTagFilters: Set<CommunityTag>,
  dismissedInstallBanner: Boolean,
  multiSelectMode: Boolean,
  selectedCount: Int,
  isGuest: Boolean,
  userName: String,
  userEmail: String,
  onSearchChange: (String) -> Unit,
  onFilterSelect: (DisplayFilter) -> Unit,
  onDayFilterSelect: (DayFilter) -> Unit,
  onTagToggle: (CommunityTag) -> Unit,
  onDismissInstallBanner: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  cruiseModeActive: Boolean,
  cruisePinCount: Int,
  onToggleCruiseMode: () -> Unit,
  onOpenAiGuide: () -> Unit,
  onShareApp: () -> Unit,
  onCopyAppLink: () -> Unit,
  onSignOut: () -> Unit,
  translucent: Boolean = false,
) {
  var accountMenuExpanded by remember { mutableStateOf(false) }
  var shareMenuExpanded by remember { mutableStateOf(false) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 4.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = {
          Text(
            text = "Search lights...",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(Icons.Default.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor =
              MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.94f else 1f),
            unfocusedContainerColor =
              MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.92f else 1f),
          ),
        modifier = Modifier.weight(1f).testTag("search_displays_input"),
      )

      Box {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.92f else 1f),
          tonalElevation = 2.dp,
        ) {
          IconButton(
            onClick = { shareMenuExpanded = true },
            modifier = Modifier.size(48.dp).testTag("explore_share_btn"),
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = "Share TwinkleMap link",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        DropdownMenu(
          expanded = shareMenuExpanded,
          onDismissRequest = { shareMenuExpanded = false },
        ) {
          DropdownMenuItem(
            text = { Text("Share TwinkleMap Link") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
            },
            onClick = {
              shareMenuExpanded = false
              onShareApp()
            },
            modifier = Modifier.testTag("explore_share_app_item"),
          )
          DropdownMenuItem(
            text = { Text("Copy App Link") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = null,
              )
            },
            onClick = {
              shareMenuExpanded = false
              onCopyAppLink()
            },
            modifier = Modifier.testTag("explore_copy_link_item"),
          )
        }
      }

      Box {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.92f else 1f),
          tonalElevation = 2.dp,
        ) {
          IconButton(
            onClick = { accountMenuExpanded = true },
            modifier = Modifier.size(48.dp).testTag("explore_account_btn"),
          ) {
            Icon(
              imageVector = Icons.Default.AccountCircle,
              contentDescription = "Account and sign out",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        DropdownMenu(
          expanded = accountMenuExpanded,
          onDismissRequest = { accountMenuExpanded = false },
        ) {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
              text = userName,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            if (userEmail.isNotEmpty()) {
              Text(
                text = userEmail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(if (isGuest) "Sign in with Google" else "Sign out") },
            leadingIcon = {
              Icon(
                imageVector =
                  if (isGuest) Icons.Default.AccountCircle
                  else Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint =
                  if (isGuest) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.tertiary,
              )
            },
            onClick = {
              accountMenuExpanded = false
              onSignOut()
            },
            modifier = Modifier.testTag("explore_sign_out_item"),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilterChip(
        selected = true,
        onClick = onOpenAiGuide,
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text("AI Guide") },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
          ),
        modifier = Modifier.testTag("open_ai_guide_chip"),
      )

      FilterChip(
        selected = multiSelectMode,
        onClick = onToggleMultiSelect,
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.TouchApp,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            if (multiSelectMode) "Picking Stops ($selectedCount)"
            else "Select Route Stops"
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.testTag("multi_select_chip"),
      )

      FilterChip(
        selected = cruiseModeActive,
        onClick = onToggleCruiseMode,
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.DirectionsCar,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            if (cruiseModeActive) "Cruising ($cruisePinCount pins)"
            else "Cruise & Drop Pins"
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.tertiary,
            selectedLabelColor = MaterialTheme.colorScheme.onTertiary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiary,
          ),
        modifier = Modifier.testTag("cruise_mode_chip"),
      )

      DisplayFilter.entries.forEach { filter ->
        FilterChip(
          selected = activeFilter == filter,
          onClick = { onFilterSelect(filter) },
          label = { Text(filter.label) },
          modifier = Modifier.testTag("filter_chip_${filter.name}"),
        )
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = "● Warm (5+)  ● Favorite (15+)  ★ Star Spot (30+)  ★ Area (60+)",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(modifier = Modifier.height(4.dp))

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DayFilter.entries
        .filter { it != DayFilter.ALL }
        .forEach { day ->
          FilterChip(
            selected = dayFilter == day,
            onClick = { onDayFilterSelect(day) },
            label = { Text(day.label) },
            modifier = Modifier.testTag("day_chip_${day.name}"),
          )
        }

      CommunityTag.entries.forEach { tag ->
        FilterChip(
          selected = tag in selectedTagFilters,
          onClick = { onTagToggle(tag) },
          label = { Text(tag.shortLabel) },
          modifier = Modifier.testTag("tag_chip_${tag.name}"),
        )
      }
    }

    AnimatedVisibility(visible = !dismissedInstallBanner) {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors =
          CardDefaults.cardColors(
            containerColor =
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (translucent) 0.94f else 1f)
          ),
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("install_share_banner"),
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = Icons.Default.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Pin to Home Screen & Share TwinkleMap",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            IconButton(
              onClick = onDismissInstallBanner,
              modifier = Modifier.size(40.dp).testTag("dismiss_install_banner_btn"),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss banner",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          Text(
            text =
              "Android: long-press icon → Add to Home. Browser link (iOS Safari): Share → Add to Home Screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            TextButton(
              onClick = onCopyAppLink,
              modifier = Modifier.testTag("banner_copy_link_btn"),
            ) {
              Text("Copy Link")
            }
            TextButton(
              onClick = onDismissInstallBanner,
              modifier = Modifier.testTag("banner_dismiss_text_btn"),
            ) {
              Text("Got it")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MapTopOverlayBadges(
  multiSelectMode: Boolean,
  nightMapStyle: Boolean,
  onToggleMultiSelect: () -> Unit,
  onToggleNightStyle: () -> Unit,
  onRequestMyLocation: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color =
        if (multiSelectMode) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
      modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onToggleMultiSelect),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Default.TouchApp,
          contentDescription = null,
          tint =
            if (multiSelectMode) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (multiSelectMode) "Tap Pins to Add/Remove" else "Pin Multi-Select",
          style = MaterialTheme.typography.labelLarge,
          color =
            if (multiSelectMode) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    FilledTonalIconButton(onClick = onToggleNightStyle, modifier = Modifier.size(48.dp)) {
      Icon(
        imageVector = if (nightMapStyle) Icons.Default.LightMode else Icons.Default.DarkMode,
        contentDescription = "Toggle map style",
      )
    }

    FilledTonalIconButton(onClick = onRequestMyLocation, modifier = Modifier.size(48.dp)) {
      Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
    }
  }
}

@Composable
private fun CruiseFloatingBar(
  pinCount: Int,
  hasTrail: Boolean,
  onDropPin: () -> Unit,
  onClearTrail: () -> Unit,
  onStopCruise: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    modifier = modifier.fillMaxWidth().testTag("cruise_floating_bar"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Default.DirectionsCar,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onTertiaryContainer,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Cruising Live • $pinCount ${if (pinCount == 1) "pin" else "pins"}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Text(
          text = "In-app GPS only • Passengers tap Drop Pin",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (hasTrail) {
        TextButton(
          onClick = onClearTrail,
          modifier = Modifier.testTag("cruise_clear_trail_btn"),
        ) {
          Text("Clear")
        }
      }
      Button(
        onClick = onDropPin,
        shape = RoundedCornerShape(12.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.testTag("cruise_drop_pin_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.PushPin,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Drop Pin")
      }
      IconButton(
        onClick = onStopCruise,
        modifier = Modifier.size(48.dp).testTag("cruise_stop_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.StopCircle,
          contentDescription = "Stop Cruise tracking",
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
    }
  }
}

@Composable
private fun CruisePinDetailSheetContent(
  pin: CruisePin,
  isPublishing: Boolean,
  onPublishAsDriveByCheer: (title: String, note: String, showLocationPublicly: Boolean) -> Unit,
  onOpenFullEditor: (title: String, note: String) -> Unit,
  onSaveNote: (title: String, note: String) -> Unit,
  onRemovePin: () -> Unit,
  onViewPublished: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var titleDraft by remember(pin.id, pin.title) { mutableStateOf(pin.title) }
  var noteDraft by remember(pin.id, pin.note) { mutableStateOf(pin.note) }
  var showPublicOptIn by remember(pin.id) { mutableStateOf(false) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          imageVector = Icons.Default.PushPin,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Dropped Cruise Pin",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }
      IconButton(
        onClick = onDismiss,
        modifier =
          Modifier.size(48.dp)
            .background(MaterialTheme.colorScheme.error, CircleShape)
            .testTag("cruise_pin_close_btn"),
      ) {
        Icon(
          Icons.Default.Close,
          contentDescription = "Close pin sheet",
          tint = MaterialTheme.colorScheme.onError,
        )
      }
    }

    Card(
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = pin.addressLabel.ifBlank { "Captured along cruise" },
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            "${pin.neighborhood.ifBlank { "Neighborhood" }} • " +
              String.format(Locale.US, "%.4f, %.4f", pin.latitude, pin.longitude),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!pin.publishedDisplayId.isNullOrBlank()) {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Shared as a Drive-By Cheer on TwinkleMap!",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = { onViewPublished(pin.publishedDisplayId) }) {
            Text("View Listing")
          }
        }
      }
    }

    OutlinedTextField(
      value = titleDraft,
      onValueChange = { titleDraft = it.take(80) },
      label = { Text("Spot Name") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("cruise_pin_title_input"),
    )

    OutlinedTextField(
      value = noteDraft,
      onValueChange = { noteDraft = it.take(140) },
      label = { Text("Drive-By Note (optional, max 140 chars)") },
      supportingText = { Text("${noteDraft.length}/140") },
      maxLines = 3,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("cruise_pin_note_input"),
    )

    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
    ) {
      Text(
        text =
          "Drive-By Cheers highlight homes spotted from public streets. Please admire from your car and respect neighbors' private property.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.padding(10.dp),
      )
    }

    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { showPublicOptIn = !showPublicOptIn }
          .padding(vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Checkbox(
        checked = showPublicOptIn,
        onCheckedChange = { showPublicOptIn = it },
        modifier = Modifier.testTag("cruise_pin_public_checkbox"),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "I agree to show this location publicly as a street-view Drive-By Cheer.",
        style = MaterialTheme.typography.bodyMedium,
      )
    }

    Button(
      onClick = { onPublishAsDriveByCheer(titleDraft, noteDraft, showPublicOptIn) },
      enabled = !isPublishing,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cruise_pin_publish_btn"),
    ) {
      Icon(
        imageVector = Icons.Default.DirectionsCar,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(if (isPublishing) "Sharing..." else "Share as Drive-By Cheer")
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedButton(
        onClick = { onOpenFullEditor(titleDraft, noteDraft) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).testTag("cruise_pin_full_editor_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Edit,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Full Editor")
      }
      TextButton(
        onClick = { onSaveNote(titleDraft, noteDraft) },
        modifier = Modifier.testTag("cruise_pin_save_note_btn"),
      ) {
        Text("Save Note")
      }
      IconButton(
        onClick = onRemovePin,
        modifier = Modifier.size(48.dp).testTag("cruise_pin_remove_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Delete,
          contentDescription = "Remove Cruise Pin",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

// Add a second admin email on a new line here (and in firestore.rules + web/app.js)
private val ADMIN_EMAIL_ALLOWLIST =
  setOf(
    "gracemaxinejackson@gmail.com",
  )

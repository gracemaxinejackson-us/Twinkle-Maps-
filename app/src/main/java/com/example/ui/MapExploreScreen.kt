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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocationGeocoderHelper
import com.example.model.LightDisplay
import com.example.model.StarterDisplays
import com.example.routing.MapPoint
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
  val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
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

  var showListOnCompact by remember { mutableStateOf(false) }
  var showAiTourSheet by remember { mutableStateOf(false) }
  var widePanelTab by remember(initialPanelTab) { mutableIntStateOf(initialPanelTab) }
  var cameraCommand by remember { mutableStateOf<MapCameraCommand?>(null) }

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

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      hasLocationPermission = granted
      if (granted) {
        scope.launch {
          val loc = locationHelper.getCurrentLocation()
          if (loc != null) {
            viewModel.updateCurrentLocation(loc)
            viewModel.setUseCurrentLocationStart(true)
            issueCameraFocus(loc, 14.0)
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
        isUploadingPhoto = isUploadingPhoto,
        routeOrderNumber = orderedStopIndexMap[selectedDisplay.id],
        isFavorite = selectedDisplay.id in favoriteIds,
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
        onRequireSignIn = viewModel::requestGuestSignInPrompt,
        onDismiss = { viewModel.selectDisplay(null) },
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
              multiSelectMode = multiSelectMode,
              selectedCount = selectedStopIds.size,
              isGuest = isGuest,
              userName = userName,
              userEmail = userEmail,
              onSearchChange = viewModel::updateSearchQuery,
              onFilterSelect = viewModel::setFilter,
              onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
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
                  onCardClick = {
                    focusStopOnMap(display)
                    viewModel.selectDisplay(display.id)
                  },
                  onToggleRoute = { viewModel.toggleStopInRoute(display.id) },
                  onToggleFavorite = { viewModel.toggleFavorite(display.id) },
                  onCheer = { viewModel.cheerDisplay(display) },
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
            multiSelectMode = multiSelectMode,
            selectedCount = selectedStopIds.size,
            isGuest = isGuest,
            userName = userName,
            userEmail = userEmail,
            onSearchChange = viewModel::updateSearchQuery,
            onFilterSelect = viewModel::setFilter,
            onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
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
                onCardClick = {
                  focusStopOnMap(display)
                  viewModel.selectDisplay(display.id)
                },
                onToggleRoute = { viewModel.toggleStopInRoute(display.id) },
                onToggleFavorite = { viewModel.toggleFavorite(display.id) },
                onCheer = { viewModel.cheerDisplay(display) },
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
            multiSelectMode = multiSelectMode,
            selectedCount = selectedStopIds.size,
            isGuest = isGuest,
            userName = userName,
            userEmail = userEmail,
            onSearchChange = viewModel::updateSearchQuery,
            onFilterSelect = viewModel::setFilter,
            onToggleMultiSelect = { viewModel.setMultiSelectMode(!multiSelectMode) },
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
        }
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(
              end = 16.dp,
              bottom = if (selectedStopIds.isNotEmpty()) 94.dp else 16.dp,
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

      AnimatedVisibility(
        visible = selectedStopIds.isNotEmpty(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp),
      ) {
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

@Composable
private fun SearchAndFilterHeader(
  searchQuery: String,
  activeFilter: DisplayFilter,
  multiSelectMode: Boolean,
  selectedCount: Int,
  isGuest: Boolean,
  userName: String,
  userEmail: String,
  onSearchChange: (String) -> Unit,
  onFilterSelect: (DisplayFilter) -> Unit,
  onToggleMultiSelect: () -> Unit,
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

      DisplayFilter.entries.forEach { filter ->
        FilterChip(
          selected = activeFilter == filter,
          onClick = { onFilterSelect(filter) },
          label = { Text(filter.label) },
          modifier = Modifier.testTag("filter_chip_${filter.name}"),
        )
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

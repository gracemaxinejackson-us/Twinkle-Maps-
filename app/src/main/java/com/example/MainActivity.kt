package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.outlined.AddHome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.LocationGeocoderHelper
import com.example.data.PreferencesRepository
import com.example.data.TwinkleRepository
import com.example.routing.RoadRoutingClient
import com.example.ui.AuthScreen
import com.example.ui.GoogleSignInButton
import com.example.ui.MapExploreScreen
import com.example.ui.RegisterHomeScreen
import com.example.ui.RoutePlannerPanel
import com.example.ui.SavedAndMyHomesScreen
import com.example.ui.TwinkleViewModel
import com.example.ui.signOut
import com.example.ui.theme.TwinkleMapTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object ExploreRoute

@Serializable data object RoutePlannerRoute

@Serializable data object RegisterHomeRoute

@Serializable data object SavedLightsRoute

class MainActivity : ComponentActivity() {
  private var deepLinkDisplayId by mutableStateOf<String?>(null)

  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    deepLinkDisplayId = extractDisplayId(intent)
    enableEdgeToEdge()
    setContent {
      val windowSizeClass = calculateWindowSizeClass(this)
      val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
      TwinkleMapTheme(darkTheme = true) {
        AppRoot(
          isWideScreen = isWideScreen,
          deepLinkDisplayId = deepLinkDisplayId,
          onConsumeDeepLink = { deepLinkDisplayId = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractDisplayId(intent)?.let { deepLinkDisplayId = it }
  }

  private fun extractDisplayId(intent: Intent?): String? {
    val data = intent?.data ?: return null
    val queryId = data.getQueryParameter("display")?.trim()
    if (!queryId.isNullOrEmpty()) return queryId
    if (data.scheme == "twinklemap" && data.host == "display") {
      return data.lastPathSegment?.trim()?.takeIf { it.isNotEmpty() }
    }
    return null
  }
}

@Composable
private fun AppRoot(
  isWideScreen: Boolean,
  deepLinkDisplayId: String?,
  onConsumeDeepLink: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var justSignedOut by remember { mutableStateOf(false) }
  var isGuestMode by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
      if (auth.currentUser != null) {
        isGuestMode = false
      }
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null && !isGuestMode) {
    AuthScreen(
      skipAutoSignIn = justSignedOut,
      onAuthSuccess = {
        justSignedOut = false
        isGuestMode = false
        currentUser = Firebase.auth.currentUser
      },
      onContinueAsGuest = {
        isGuestMode = true
      },
    )
  } else {
    val uid = user?.uid.orEmpty()
    val sessionKey = if (uid.isNotEmpty()) uid else "guest_session"
    key(sessionKey) {
      val viewModel: TwinkleViewModel =
        viewModel(
          key = sessionKey,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TwinkleViewModel(
                  repository = TwinkleRepository(db),
                  routesClient = RoadRoutingClient(),
                  preferences = PreferencesRepository(app),
                  currentUserId = uid,
                  currentUserDisplayName = user?.displayName ?: if (uid.isEmpty()) "Guest Visitor" else "Twinkle Family",
                )
              }
            },
        )
      TwinkleMainScaffold(
        viewModel = viewModel,
        isWideScreen = isWideScreen,
        deepLinkDisplayId = deepLinkDisplayId,
        onConsumeDeepLink = onConsumeDeepLink,
        onSignOut = {
          if (user == null) {
            isGuestMode = false
            justSignedOut = true
          } else {
            justSignedOut = true
            isGuestMode = false
            signOut(credentialManager, scope)
          }
        },
        onReturnToAuth = {
          isGuestMode = false
          justSignedOut = true
        },
      )
    }
  }
}

@Composable
private fun TwinkleMainScaffold(
  viewModel: TwinkleViewModel,
  isWideScreen: Boolean,
  deepLinkDisplayId: String?,
  onConsumeDeepLink: () -> Unit,
  onSignOut: () -> Unit,
  onReturnToAuth: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val locationHelper = remember(context) { LocationGeocoderHelper(context) }

  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  val guestPromptReason by viewModel.guestPromptReason.collectAsStateWithLifecycle()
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

  val locationLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        scope.launch {
          val loc = locationHelper.getCurrentLocation()
          if (loc != null) {
            viewModel.updateCurrentLocation(loc)
            viewModel.setUseCurrentLocationStart(true)
          }
        }
      }
    }

  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSnackbar()
    }
  }

  if (guestPromptReason != null) {
    AlertDialog(
      onDismissRequest = viewModel::dismissGuestSignInPrompt,
      title = { Text("Sign In Required") },
      text = {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = guestPromptReason.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(16.dp))
          GoogleSignInButton(
            onAuthSuccess = { viewModel.dismissGuestSignInPrompt() },
            onAuthError = { msg -> viewModel.showSnackbar(msg) },
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.dismissGuestSignInPrompt()
            onReturnToAuth()
          }
        ) {
          Text("Sign-In Screen")
        }
      },
      dismissButton = {
        TextButton(onClick = viewModel::dismissGuestSignInPrompt) {
          Text("Keep Browsing")
        }
      },
    )
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = navBackStackEntry?.destination

  val navigateSingleTop: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(ExploreRoute) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LaunchedEffect(deepLinkDisplayId) {
    if (!deepLinkDisplayId.isNullOrBlank()) {
      viewModel.selectDisplay(deepLinkDisplayId)
      navigateSingleTop(ExploreRoute)
      onConsumeDeepLink()
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    contentWindowInsets = WindowInsets.safeDrawing,
    bottomBar = {
      if (!isWideScreen) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          val onExplore = currentDest?.hasRoute<ExploreRoute>() == true
          val onRoute = currentDest?.hasRoute<RoutePlannerRoute>() == true
          val onRegister = currentDest?.hasRoute<RegisterHomeRoute>() == true
          val onSaved = currentDest?.hasRoute<SavedLightsRoute>() == true

          NavigationBarItem(
            selected = onExplore,
            onClick = { navigateSingleTop(ExploreRoute) },
            icon = {
              Icon(
                imageVector = if (onExplore) Icons.Filled.Explore else Icons.Outlined.Explore,
                contentDescription = "Explore Map",
              )
            },
            label = { Text("Explore") },
            modifier = Modifier.testTag("nav_explore"),
          )

          NavigationBarItem(
            selected = onRoute,
            onClick = { navigateSingleTop(RoutePlannerRoute) },
            icon = {
              BadgedBox(
                badge = {
                  if (selectedStopIds.isNotEmpty()) {
                    Badge { Text("${selectedStopIds.size}") }
                  }
                }
              ) {
                Icon(
                  imageVector = if (onRoute) Icons.Filled.Route else Icons.Outlined.Route,
                  contentDescription = "Evening Route",
                )
              }
            },
            label = { Text("Route") },
            modifier = Modifier.testTag("nav_route"),
          )

          NavigationBarItem(
            selected = onRegister,
            onClick = { navigateSingleTop(RegisterHomeRoute) },
            icon = {
              Icon(
                imageVector = if (onRegister) Icons.Filled.AddHome else Icons.Outlined.AddHome,
                contentDescription = "Add Home",
              )
            },
            label = { Text("Add Home") },
            modifier = Modifier.testTag("nav_register"),
          )

          NavigationBarItem(
            selected = onSaved,
            onClick = { navigateSingleTop(SavedLightsRoute) },
            icon = {
              Icon(
                imageVector = if (onSaved) Icons.Filled.Bookmarks else Icons.Outlined.Bookmarks,
                contentDescription = "My Lights",
              )
            },
            label = { Text("My Lights") },
            modifier = Modifier.testTag("nav_saved"),
          )
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (isWideScreen) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
          val onExplore = currentDest?.hasRoute<ExploreRoute>() == true
          val onRegister = currentDest?.hasRoute<RegisterHomeRoute>() == true
          val onSaved = currentDest?.hasRoute<SavedLightsRoute>() == true

          NavigationRailItem(
            selected = onExplore,
            onClick = { navigateSingleTop(ExploreRoute) },
            icon = {
              BadgedBox(
                badge = {
                  if (selectedStopIds.isNotEmpty()) {
                    Badge { Text("${selectedStopIds.size}") }
                  }
                }
              ) {
                Icon(
                  imageVector = if (onExplore) Icons.Filled.Explore else Icons.Outlined.Explore,
                  contentDescription = "Explore & Route",
                )
              }
            },
            label = { Text("Map & Route") },
            modifier = Modifier.testTag("rail_explore"),
          )

          NavigationRailItem(
            selected = onRegister,
            onClick = { navigateSingleTop(RegisterHomeRoute) },
            icon = {
              Icon(
                imageVector = if (onRegister) Icons.Filled.AddHome else Icons.Outlined.AddHome,
                contentDescription = "Add Home",
              )
            },
            label = { Text("Add Home") },
            modifier = Modifier.testTag("rail_register"),
          )

          NavigationRailItem(
            selected = onSaved,
            onClick = { navigateSingleTop(SavedLightsRoute) },
            icon = {
              Icon(
                imageVector = if (onSaved) Icons.Filled.Bookmarks else Icons.Outlined.Bookmarks,
                contentDescription = "My Lights",
              )
            },
            label = { Text("My Lights") },
            modifier = Modifier.testTag("rail_saved"),
          )

          Spacer(modifier = Modifier.weight(1f))

          NavigationRailItem(
            selected = false,
            onClick = onSignOut,
            icon = {
              Icon(
                imageVector =
                  if (viewModel.isGuest) Icons.Default.AccountCircle
                  else Icons.AutoMirrored.Filled.Logout,
                contentDescription = if (viewModel.isGuest) "Sign in" else "Sign out",
              )
            },
            label = { Text(if (viewModel.isGuest) "Sign in" else "Sign out") },
            modifier = Modifier.testTag("rail_sign_out"),
          )
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxSize()) {
        NavHost(
          navController = navController,
          startDestination = ExploreRoute,
          modifier = Modifier.fillMaxSize(),
        ) {
          composable<ExploreRoute> {
            MapExploreScreen(
              viewModel = viewModel,
              isWideScreen = isWideScreen,
              initialPanelTab = 0,
              onNavigateToRegisterHome = { navigateSingleTop(RegisterHomeRoute) },
              onNavigateToRouteTab = { navigateSingleTop(RoutePlannerRoute) },
              onSignOut = onSignOut,
            )
          }

          composable<RoutePlannerRoute> {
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
                } else {
                  val hasPerm =
                    ContextCompat.checkSelfPermission(
                      context,
                      Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                  if (hasPerm) {
                    scope.launch {
                      val loc = locationHelper.getCurrentLocation()
                      if (loc != null) {
                        viewModel.updateCurrentLocation(loc)
                        viewModel.setUseCurrentLocationStart(true)
                      }
                    }
                  } else {
                    locationLauncher.launch(
                      arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                      )
                    )
                  }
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
              onFocusStopOnMap = { stop ->
                viewModel.selectDisplay(stop.id)
                navigateSingleTop(ExploreRoute)
              },
              currentUserId = viewModel.currentUserId,
              isGuest = viewModel.isGuest,
              onRequireSignIn = viewModel::requestGuestSignInPrompt,
            )
          }

          composable<RegisterHomeRoute> {
            RegisterHomeScreen(
              viewModel = viewModel,
              isWideScreen = isWideScreen,
              onSavedSuccess = { navigateSingleTop(ExploreRoute) },
            )
          }

          composable<SavedLightsRoute> {
            SavedAndMyHomesScreen(
              viewModel = viewModel,
              isWideScreen = isWideScreen,
              onEditHome = { home ->
                viewModel.startEditingDisplay(home)
                navigateSingleTop(RegisterHomeRoute)
              },
              onAddNewHome = {
                viewModel.resetHomeDraft()
                navigateSingleTop(RegisterHomeRoute)
              },
              onLoadSavedRoute = { saved ->
                viewModel.loadSavedRoute(saved)
                if (isWideScreen) {
                  navigateSingleTop(ExploreRoute)
                } else {
                  navigateSingleTop(RoutePlannerRoute)
                }
              },
              onSignOut = onSignOut,
            )
          }
        }
      }
    }
  }
}

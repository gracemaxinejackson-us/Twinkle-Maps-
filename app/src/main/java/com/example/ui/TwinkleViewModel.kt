package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTourUiState
import com.example.data.HolidayAiService
import com.example.data.ImageCompressionHelper
import com.example.data.LocationGeocoderHelper
import com.example.data.PreferencesRepository
import com.example.data.TwinkleRepository
import com.example.model.AdmissionType
import com.example.model.ApproachOption
import com.example.model.AreaCheerZone
import com.example.model.CheerTier
import com.example.model.CommunityTag
import com.example.model.CruisePin
import com.example.model.DisplayPhoto
import com.example.model.DisplayStyle
import com.example.model.LightDisplay
import com.example.model.ListingCategory
import com.example.model.PhotoPreset
import com.example.model.SavedRoute
import com.example.model.StarterDisplays
import com.example.model.isWithinExactLocation
import com.example.routing.MapPoint
import com.example.routing.OptimizedRouteResult
import com.example.routing.RoadRoutingClient
import com.example.routing.RouteOrigin
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

enum class DisplayFilter(val label: String) {
  ALL("All Spots"),
  FREE_LIGHTS("Free Lights"),
  DRIVE_BY_CHEERS("Drive-By Cheers"),
  PAID_EVENTS("Paid / Tickets"),
  BIG_DISPLAYS("Big Displays"),
  SANTA_ACTIVITIES("Santa & Activities"),
  OPEN_NOW("Open Now"),
  MUSIC_SYNC("Music & Radio"),
  FAVORITES("Favorites"),
}

enum class DayFilter(val label: String) {
  ALL("All Days"),
  CHRISTMAS_EVE("🌙 Christmas Eve"),
  CHRISTMAS_DAY("🎄 Christmas Day"),
}

data class HomeFormDraft(
  val editingId: String? = null,
  val title: String = "",
  val addressLabel: String = "",
  val neighborhood: String = "",
  val latitude: Double = StarterDisplays.defaultCenterLat,
  val longitude: Double = StarterDisplays.defaultCenterLng,
  val description: String = "",
  val style: DisplayStyle = DisplayStyle.CLASSIC_WARM,
  val category: ListingCategory = ListingCategory.NEIGHBORHOOD_HOME,
  val admissionType: AdmissionType = AdmissionType.FREE,
  val ticketPriceLabel: String = "",
  val bookingUrl: String = "",
  val radioFrequency: String = "",
  val whatToExpect: String = "",
  val parkingTip: String = "",
  val startHour24: Int = 17,
  val endHour24: Int = 22,
  val kidFriendly: Boolean = true,
  val walkThrough: Boolean = false,
  val activeTonight: Boolean = true,
  val photoPreset: PhotoPreset = PhotoPreset.CLASSIC,
  val pickedPhotoUri: Uri? = null,
  val showLocationPublicly: Boolean = false,
  val approachOptions: Set<ApproachOption> = emptySet(),
  val openChristmasEve: Boolean = false,
  val openChristmasDay: Boolean = false,
  val communityTags: Set<CommunityTag> = emptySet(),
  val hostNote: String = "",
  val featuredRequested: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TwinkleViewModel(
  private val repository: TwinkleRepository,
  private val routesClient: RoadRoutingClient,
  private val preferences: PreferencesRepository,
  val currentUserId: String,
  val currentUserDisplayName: String,
  private val aiService: HolidayAiService = HolidayAiService(),
) : ViewModel() {

  val isGuest: Boolean = currentUserId.isBlank()

  private val _guestPromptReason = MutableStateFlow<String?>(null)
  val guestPromptReason: StateFlow<String?> = _guestPromptReason.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _activeFilter = MutableStateFlow(DisplayFilter.ALL)
  val activeFilter: StateFlow<DisplayFilter> = _activeFilter.asStateFlow()

  private val _dayFilter = MutableStateFlow(DayFilter.ALL)
  val dayFilter: StateFlow<DayFilter> = _dayFilter.asStateFlow()

  private val _selectedTagFilters = MutableStateFlow<Set<CommunityTag>>(emptySet())
  val selectedTagFilters: StateFlow<Set<CommunityTag>> = _selectedTagFilters.asStateFlow()

  private val _selectedDisplayId = MutableStateFlow<String?>(null)
  val selectedDisplayId: StateFlow<String?> = _selectedDisplayId.asStateFlow()

  private val _multiSelectMode = MutableStateFlow(false)
  val multiSelectMode: StateFlow<Boolean> = _multiSelectMode.asStateFlow()

  private val _selectedStopIds = MutableStateFlow<List<String>>(emptyList())
  val selectedStopIds: StateFlow<List<String>> = _selectedStopIds.asStateFlow()

  private val _autoOptimize = MutableStateFlow(true)
  val autoOptimize: StateFlow<Boolean> = _autoOptimize.asStateFlow()

  private val _roundTrip = MutableStateFlow(false)
  val roundTrip: StateFlow<Boolean> = _roundTrip.asStateFlow()

  private val _useCurrentLocationStart = MutableStateFlow(false)
  val useCurrentLocationStart: StateFlow<Boolean> = _useCurrentLocationStart.asStateFlow()

  private val _currentLocation = MutableStateFlow<MapPoint?>(null)
  val currentLocation: StateFlow<MapPoint?> = _currentLocation.asStateFlow()

  private val _departureHour24 = MutableStateFlow(18.5)
  val departureHour24: StateFlow<Double> = _departureHour24.asStateFlow()

  private val _optimizedRoute = MutableStateFlow<OptimizedRouteResult?>(null)
  val optimizedRoute: StateFlow<OptimizedRouteResult?> = _optimizedRoute.asStateFlow()

  private val _isComputingRoute = MutableStateFlow(false)
  val isComputingRoute: StateFlow<Boolean> = _isComputingRoute.asStateFlow()

  private val _driveModeActive = MutableStateFlow(false)
  val driveModeActive: StateFlow<Boolean> = _driveModeActive.asStateFlow()

  private val _visitedStopIds = MutableStateFlow<Set<String>>(emptySet())
  val visitedStopIds: StateFlow<Set<String>> = _visitedStopIds.asStateFlow()

  private val _showcaseCheerOffsets = MutableStateFlow<Map<String, Long>>(emptyMap())

  private val _homeDraft = MutableStateFlow(HomeFormDraft())
  val homeDraft: StateFlow<HomeFormDraft> = _homeDraft.asStateFlow()

  private val _isSavingHome = MutableStateFlow(false)
  val isSavingHome: StateFlow<Boolean> = _isSavingHome.asStateFlow()

  private val _isUploadingPhoto = MutableStateFlow(false)
  val isUploadingPhoto: StateFlow<Boolean> = _isUploadingPhoto.asStateFlow()

  private val _aiTourState = MutableStateFlow<AiTourUiState>(AiTourUiState.Idle)
  val aiTourState: StateFlow<AiTourUiState> = _aiTourState.asStateFlow()

  private val _isPolishingDescription = MutableStateFlow(false)
  val isPolishingDescription: StateFlow<Boolean> = _isPolishingDescription.asStateFlow()

  private val _cruiseModeActive = MutableStateFlow(false)
  val cruiseModeActive: StateFlow<Boolean> = _cruiseModeActive.asStateFlow()

  private val _cruiseTrailPoints = MutableStateFlow<List<MapPoint>>(emptyList())
  val cruiseTrailPoints: StateFlow<List<MapPoint>> = _cruiseTrailPoints.asStateFlow()

  private val _selectedCruisePinId = MutableStateFlow<String?>(null)
  val selectedCruisePinId: StateFlow<String?> = _selectedCruisePinId.asStateFlow()

  private val _isPublishingCruisePin = MutableStateFlow(false)
  val isPublishingCruisePin: StateFlow<Boolean> = _isPublishingCruisePin.asStateFlow()

  private val _liveUpdatedDisplayIds = MutableStateFlow<Set<String>>(emptySet())
  val liveUpdatedDisplayIds: StateFlow<Set<String>> = _liveUpdatedDisplayIds.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  val nightMapStyle: StateFlow<Boolean> =
    preferences.nightMapStyle.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = true,
    )

  val dwellMinutes: StateFlow<Int> =
    preferences.dwellMinutes.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = 8,
    )

  val blockedDisplayIds: StateFlow<Set<String>> =
    preferences.blockedDisplayIds.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = emptySet(),
    )

  val visitedDisplayIds: StateFlow<Set<String>> =
    preferences.visitedDisplayIds.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = emptySet(),
    )

  val dismissedInstallBanner: StateFlow<Boolean> =
    preferences.dismissedInstallBanner.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = false,
    )

  val cruisePins: StateFlow<List<CruisePin>> =
    preferences.cruisePins.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = emptyList(),
    )

  val selectedDisplayPhotos: StateFlow<List<DisplayPhoto>> =
    _selectedDisplayId
      .flatMapLatest { displayId ->
        if (isGuest || displayId.isNullOrBlank()) {
          flowOf(emptyList())
        } else {
          repository.observeDisplayPhotos(displayId).catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing photos for $displayId", error)
            emit(emptyList())
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  private val publicDisplaysState: StateFlow<UiState<List<LightDisplay>>> =
    if (isGuest) {
      MutableStateFlow(UiState.Success(emptyList()))
    } else {
      repository
        .observePublicDisplays(currentUserId)
        .map<List<LightDisplay>, UiState<List<LightDisplay>>> { UiState.Success(it) }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          Log.w(TAG, "Error observing public displays", rootError)
          emit(UiState.Error(rootError.message ?: "Failed to load light displays"))
        }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
          initialValue = UiState.Loading,
        )
    }

  val myDisplaysState: StateFlow<UiState<List<LightDisplay>>> =
    if (isGuest) {
      MutableStateFlow(UiState.Success(emptyList()))
    } else {
      repository
        .observeMyDisplays(currentUserId)
        .map<List<LightDisplay>, UiState<List<LightDisplay>>> { UiState.Success(it) }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          Log.w(TAG, "Error observing my displays", rootError)
          emit(UiState.Error(rootError.message ?: "Failed to load your homes"))
        }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
          initialValue = UiState.Loading,
        )
    }

  val savedRoutesState: StateFlow<UiState<List<SavedRoute>>> =
    if (isGuest) {
      MutableStateFlow(UiState.Success(emptyList()))
    } else {
      repository
        .observeSavedRoutes(currentUserId)
        .map<List<SavedRoute>, UiState<List<SavedRoute>>> { routes ->
          UiState.Success(routes.sortedByDescending { it.updatedAt ?: it.createdAt })
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          Log.w(TAG, "Error observing saved routes", rootError)
          emit(UiState.Error(rootError.message ?: "Failed to load saved routes"))
        }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
          initialValue = UiState.Loading,
        )
    }

  val favoriteIds: StateFlow<Set<String>> =
    if (isGuest) {
      MutableStateFlow(emptySet())
    } else {
      repository
        .observeFavoriteIds(currentUserId)
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          Log.w(TAG, "Error observing favorites", firestoreError ?: error)
          emit(emptySet())
        }
        .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
          initialValue = emptySet(),
        )
    }

  private val showcaseDisplaysState: StateFlow<List<LightDisplay>> =
    repository
      .observeShowcaseDisplays()
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(
          TAG,
          "Error observing showcase_displays; keeping bundled StarterDisplays fallback",
          firestoreError ?: error,
        )
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val allDisplays: StateFlow<List<LightDisplay>> =
    combine(
        publicDisplaysState,
        myDisplaysState,
        showcaseDisplaysState,
        preferences.localPhotosMap,
        _showcaseCheerOffsets,
        preferences.carolersOverridesMap,
      ) { args ->
        @Suppress("UNCHECKED_CAST")
        val pubState = args[0] as UiState<List<LightDisplay>>
        @Suppress("UNCHECKED_CAST")
        val myState = args[1] as UiState<List<LightDisplay>>
        @Suppress("UNCHECKED_CAST")
        val cloudShowcase = args[2] as List<LightDisplay>
        @Suppress("UNCHECKED_CAST")
        val localPhotos = args[3] as Map<String, String>
        @Suppress("UNCHECKED_CAST")
        val cheerOffsets = args[4] as Map<String, Long>
        @Suppress("UNCHECKED_CAST")
        val carolersOverrides = args[5] as Map<String, Boolean>

        val curatedById = LinkedHashMap<String, LightDisplay>()
        StarterDisplays.showcaseDisplays.forEach { curatedById[it.id] = it.sanitizedForCuratedGuard() }
        cloudShowcase.forEach { curatedById[it.id] = it.sanitizedForCuratedGuard() }

        val userDisplaysById = LinkedHashMap<String, LightDisplay>()
        (pubState as? UiState.Success)?.data.orEmpty().forEach { userDisplaysById[it.id] = it }
        (myState as? UiState.Success)?.data.orEmpty().forEach { userDisplaysById[it.id] = it }

        val merged = LinkedHashMap<String, LightDisplay>()
        userDisplaysById.values.forEach { merged[it.id] = it }
        curatedById.values.forEach { merged.putIfAbsent(it.id, it) }

        merged.values.map { display ->
          val withShowcaseOps =
            if (display.showcaseSeed) {
              display.copy(
                cheerCount = display.cheerCount + (cheerOffsets[display.id] ?: 0L),
                carolersOverride = carolersOverrides[display.id] ?: display.carolersOverride,
              )
            } else {
              display
            }
          val localUri = localPhotos[withShowcaseOps.id]
          if (localUri != null) withShowcaseOps.copy(localPhotoUri = localUri) else withShowcaseOps
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StarterDisplays.showcaseDisplays,
      )

  val filteredDisplays: StateFlow<List<LightDisplay>> =
    combine(
        allDisplays,
        _searchQuery,
        _activeFilter,
        favoriteIds,
        blockedDisplayIds,
        _dayFilter,
        _selectedTagFilters,
      ) { args ->
        @Suppress("UNCHECKED_CAST")
        val displays = args[0] as List<LightDisplay>
        val query = args[1] as String
        val filter = args[2] as DisplayFilter
        @Suppress("UNCHECKED_CAST")
        val favs = args[3] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val blocked = args[4] as Set<String>
        val day = args[5] as DayFilter
        @Suppress("UNCHECKED_CAST")
        val tags = args[6] as Set<CommunityTag>

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val trimmed = query.trim().lowercase()
        val normalizedQuery = normalizeSearchQueryText(trimmed)
        displays.filter { item ->
          if (item.id in blocked) return@filter false
          val publicLoc = item.isLocationPublicFor(currentUserId)
          val rawHaystack =
            buildString {
              append(item.title).append(' ')
              append(item.neighborhood).append(' ')
              if (publicLoc) append(item.addressLabel).append(' ')
              append(item.displayStyle.label).append(' ')
              append(item.resolvedCategory.label).append(' ')
              append(item.ticketPriceLabel.orEmpty()).append(' ')
              item.effectiveCommunityTags().forEach { append(it.label).append(' ') }
            }.lowercase()
          val matchesQuery =
            trimmed.isEmpty() ||
              rawHaystack.contains(trimmed) ||
              (normalizedQuery.isNotEmpty() && normalizeSearchQueryText(rawHaystack).contains(normalizedQuery))
          val matchesFilter =
            when (filter) {
              DisplayFilter.ALL -> true
              DisplayFilter.FREE_LIGHTS -> !item.isPaidEvent
              DisplayFilter.DRIVE_BY_CHEERS ->
                item.resolvedCategory == ListingCategory.DRIVE_BY_CHEER
              DisplayFilter.PAID_EVENTS -> item.isPaidEvent
              DisplayFilter.BIG_DISPLAYS ->
                item.resolvedCategory == ListingCategory.BIG_DISPLAY ||
                  item.resolvedCategory == ListingCategory.TICKETED_ATTRACTION
              DisplayFilter.SANTA_ACTIVITIES ->
                item.resolvedCategory == ListingCategory.SANTA_ACTIVITY
              DisplayFilter.OPEN_NOW -> item.isOpenAtHour(currentHour)
              DisplayFilter.MUSIC_SYNC ->
                item.displayStyle == DisplayStyle.MUSIC_SYNC || !item.radioFrequency.isNullOrBlank()
              DisplayFilter.FAVORITES -> item.id in favs
            }
          val matchesDay =
            when (day) {
              DayFilter.ALL -> true
              DayFilter.CHRISTMAS_EVE -> item.openChristmasEve
              DayFilter.CHRISTMAS_DAY -> item.openChristmasDay
            }
          val itemTags = item.effectiveCommunityTags().toSet()
          val matchesTags = tags.isEmpty() || tags.all { it in itemTags }
          matchesQuery && matchesFilter && matchesDay && matchesTags
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StarterDisplays.showcaseDisplays,
      )

  private var routeJob: Job? = null

  init {
    if (!isGuest) {
      viewModelScope.launch {
        repository.ensureUserProfile(currentUserId, currentUserDisplayName)
      }
      viewModelScope.launch {
        var initialized = false
        var previousSnapshot = emptyMap<String, LightDisplay>()
        publicDisplaysState.collect { state ->
          if (state is UiState.Success) {
            val currentMap = state.data.associateBy { it.id }
            if (initialized) {
              val added = state.data.filter { it.id !in previousSnapshot }
              val promotedToStar =
                state.data.filter { item ->
                  val prev = previousSnapshot[item.id]
                  prev != null && !prev.cheerTier.isStar && item.cheerTier.isStar
                }
              val cheered =
                state.data.filter { item ->
                  val prev = previousSnapshot[item.id]
                  prev != null && item.cheerCount > prev.cheerCount
                }
              val highlightIds = (added + promotedToStar + cheered).map { it.id }.toSet()
              if (highlightIds.isNotEmpty()) {
                pulseLiveDisplays(highlightIds)
                when {
                  added.isNotEmpty() -> {
                    val first = added.first()
                    _snackbarMessage.value = "Live update: ${first.title} added to the map!"
                  }
                  promotedToStar.isNotEmpty() -> {
                    val first = promotedToStar.first()
                    _snackbarMessage.value = "★ ${first.title} just became a Twinkle Star!"
                  }
                }
              }
            }
            initialized = true
            previousSnapshot = currentMap
          }
        }
      }
    }
    viewModelScope.launch {
      combine(
          allDisplays,
          _selectedStopIds,
          _autoOptimize,
          _roundTrip,
          _useCurrentLocationStart,
          _currentLocation,
          dwellMinutes,
          _departureHour24,
        ) { args ->
          @Suppress("UNCHECKED_CAST")
          val displays = args[0] as List<LightDisplay>
          @Suppress("UNCHECKED_CAST")
          val stopIds = args[1] as List<String>
          val autoOpt = args[2] as Boolean
          val roundTrip = args[3] as Boolean
          val useLoc = args[4] as Boolean
          val loc = args[5] as MapPoint?
          val dwell = args[6] as Int
          val depart = args[7] as Double

          val byId = displays.associateBy { it.id }
          val orderedSelection = stopIds.mapNotNull { byId[it] }
          val origin =
            if (useLoc && loc != null) RouteOrigin.CurrentLocation(loc)
            else RouteOrigin.BestStartingStop

          RouteInputSnapshot(orderedSelection, origin, autoOpt, roundTrip, dwell, depart)
        }
        .collect { snap ->
          routeJob?.cancel()
          if (snap.stops.isEmpty()) {
            _optimizedRoute.value = null
            _isComputingRoute.value = false
          } else {
            _isComputingRoute.value = true
            routeJob =
              viewModelScope.launch {
                val result =
                  routesClient.computeOptimizedRoute(
                    stops = snap.stops,
                    origin = snap.origin,
                    autoOptimize = snap.autoOptimize,
                    roundTrip = snap.roundTrip,
                    dwellMinutesPerStop = snap.dwell,
                    departureHour24 = snap.depart,
                  )
                _optimizedRoute.value = result
                _isComputingRoute.value = false
              }
          }
        }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun setFilter(filter: DisplayFilter) {
    _activeFilter.value = filter
  }

  fun setDayFilter(day: DayFilter) {
    _dayFilter.value = if (_dayFilter.value == day) DayFilter.ALL else day
  }

  fun toggleTagFilter(tag: CommunityTag) {
    val next = _selectedTagFilters.value.toMutableSet()
    if (tag in next) next.remove(tag) else next.add(tag)
    _selectedTagFilters.value = next
  }

  fun toggleVisitedDisplay(displayId: String, displayTitle: String) {
    viewModelScope.launch {
      val nowVisited = preferences.toggleVisitedDisplayId(displayId)
      _snackbarMessage.value =
        if (nowVisited) "✓ Marked \"$displayTitle\" as visited!"
        else "Cleared visited checkmark on \"$displayTitle\"."
    }
  }

  fun blockDisplay(displayId: String, displayTitle: String) {
    viewModelScope.launch {
      preferences.blockDisplayId(displayId)
      _selectedStopIds.value = _selectedStopIds.value.filterNot { it == displayId }
      if (_selectedDisplayId.value == displayId) _selectedDisplayId.value = null
      _snackbarMessage.value = "Hid \"$displayTitle\" from your map. Show again anytime in My Lights."
    }
  }

  fun unblockDisplay(displayId: String) {
    viewModelScope.launch {
      preferences.unblockDisplayId(displayId)
      _snackbarMessage.value = "Spot restored to your map."
    }
  }

  fun reportDisplay(displayId: String, reason: String, details: String) {
    if (isGuest) {
      _guestPromptReason.value =
        "Sign in with Google to submit a report to moderators, or tap Hide from map to remove it locally."
      return
    }
    viewModelScope.launch {
      repository
        .submitReport(displayId = displayId, reason = reason, details = details)
        .onSuccess {
          _snackbarMessage.value = "Thank you — report submitted for review."
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not submit report."
        }
    }
  }

  fun dismissInstallBanner() {
    viewModelScope.launch { preferences.setDismissedInstallBanner(true) }
  }

  fun setCruiseModeActive(enabled: Boolean) {
    _cruiseModeActive.value = enabled
    if (enabled) {
      val seed = _currentLocation.value
      if (seed != null && _cruiseTrailPoints.value.isEmpty()) {
        _cruiseTrailPoints.value = listOf(seed)
      }
      _snackbarMessage.value =
        "Cruise tracking started (in-app only). Tap Drop Pin when you pass pretty lights!"
    } else {
      _snackbarMessage.value = "Cruise tracking paused. Your dropped pins are saved on the map."
    }
  }

  fun onLiveLocationTick(point: MapPoint) {
    _currentLocation.value = point
    if (!_cruiseModeActive.value) return
    val currentTrail = _cruiseTrailPoints.value
    val last = currentTrail.lastOrNull()
    if (last == null || distanceMetersBetween(last, point) >= 12.0) {
      _cruiseTrailPoints.value = (currentTrail + point).takeLast(500)
    }
  }

  fun selectCruisePin(pinId: String?) {
    _selectedCruisePinId.value = pinId
  }

  fun dropCruisePin(
    locationHelper: LocationGeocoderHelper,
    explicitPoint: MapPoint? = null,
  ) {
    viewModelScope.launch {
      val loc = explicitPoint ?: _currentLocation.value ?: locationHelper.getCurrentLocation()
      if (loc == null) {
        _snackbarMessage.value = "Waiting for GPS fix — or tap Drop Pin again in a moment."
        return@launch
      }
      _currentLocation.value = loc
      val pinId = "pin_${UUID.randomUUID().toString().take(8)}"
      val fallbackAddr = String.format(Locale.US, "%.4f, %.4f", loc.latitude, loc.longitude)
      val nextNumber = cruisePins.value.size + 1
      val initialPin =
        CruisePin(
          id = pinId,
          latitude = loc.latitude,
          longitude = loc.longitude,
          title = "Pretty Lights #$nextNumber",
          addressLabel = fallbackAddr,
          neighborhood = "Along Cruise",
        )
      val currentList = cruisePins.value + initialPin
      preferences.saveCruisePins(currentList)
      _snackbarMessage.value = "Dropped Cruise Pin #$nextNumber! Tap pin to save or share as Drive-By Cheer."

      val rev = locationHelper.reverseGeocode(loc)
      if (rev != null) {
        val streetShort = rev.formattedAddress.substringBefore(",").trim().take(40)
        val autoTitle =
          if (streetShort.length >= 3) "Drive-By Cheer: $streetShort".take(80)
          else initialPin.title
        val updated =
          cruisePins.value.map { existing ->
            if (existing.id == pinId) {
              existing.copy(
                title = autoTitle,
                addressLabel = rev.formattedAddress,
                neighborhood = rev.neighborhood,
              )
            } else existing
          }
        preferences.saveCruisePins(updated)
      }
    }
  }

  fun updateCruisePin(pinId: String, title: String, note: String) {
    viewModelScope.launch {
      val cleanTitle = title.trim().take(80).ifBlank { "Spotted Holiday Lights" }
      val cleanNote = note.trim().take(140)
      val updated =
        cruisePins.value.map { pin ->
          if (pin.id == pinId) pin.copy(title = cleanTitle, note = cleanNote) else pin
        }
      preferences.saveCruisePins(updated)
    }
  }

  fun removeCruisePin(pinId: String) {
    viewModelScope.launch {
      preferences.saveCruisePins(cruisePins.value.filterNot { it.id == pinId })
      if (_selectedCruisePinId.value == pinId) _selectedCruisePinId.value = null
      _snackbarMessage.value = "Cruise pin removed."
    }
  }

  fun clearCruiseTrail() {
    _cruiseTrailPoints.value = emptyList()
  }

  fun publishCruisePinAsDriveByCheer(
    pin: CruisePin,
    titleInput: String,
    noteInput: String,
    showLocationPublicly: Boolean,
  ) {
    if (!requireSignedInForAction("Sign in with Google to publish a Drive-By Cheer to TwinkleMap.")) {
      return
    }
    if (!showLocationPublicly) {
      _snackbarMessage.value =
        "Check \"I agree to show this location publicly\" before publishing a street-view spot."
      return
    }
    val cleanTitle = titleInput.trim().take(80)
    if (cleanTitle.length < 3) {
      _snackbarMessage.value = "Enter a name of at least 3 characters."
      return
    }
    val cleanAddr =
      pin.addressLabel.trim().take(160).ifBlank {
        String.format(Locale.US, "%.4f, %.4f", pin.latitude, pin.longitude)
      }
    val cleanArea = pin.neighborhood.trim().take(60).ifBlank { "Spotted Route" }
    val cleanNote = noteInput.trim().take(140)

    viewModelScope.launch {
      _isPublishingCruisePin.value = true
      val model =
        LightDisplay(
          ownerId = currentUserId,
          visibility = "PUBLIC",
          title = cleanTitle,
          addressLabel = cleanAddr,
          neighborhood = cleanArea,
          latitude = pin.latitude,
          longitude = pin.longitude,
          description =
            cleanNote.ifBlank {
              "Community Drive-By Cheer spotted from the street! Enjoy from your car and respect private property."
            },
          styleTag = DisplayStyle.CLASSIC_WARM.wireValue,
          listingCategory = ListingCategory.DRIVE_BY_CHEER.wireValue,
          admissionType = AdmissionType.FREE.wireValue,
          viewingHours = "5:30 PM – 10:00 PM",
          startHour24 = 17L,
          endHour24 = 22L,
          kidFriendly = true,
          walkThrough = false,
          activeTonight = true,
          photoPreset = PhotoPreset.CLASSIC.wireValue,
          showLocationPublicly = true,
          approachOptions = listOf(ApproachOption.VIEW_FROM_CAR.wireValue),
          communityTags = emptyList(),
          hostNote = cleanNote.ifBlank { null },
        )
      repository
        .registerDisplay(model)
        .onSuccess { newId ->
          val updatedPins =
            cruisePins.value.map { existing ->
              if (existing.id == pin.id) {
                existing.copy(
                  title = cleanTitle,
                  note = cleanNote,
                  publishedDisplayId = newId,
                )
              } else existing
            }
          preferences.saveCruisePins(updatedPins)
          _isPublishingCruisePin.value = false
          _selectedCruisePinId.value = null
          _selectedDisplayId.value = newId
          _snackbarMessage.value = "Shared \"$cleanTitle\" as a Drive-By Cheer on TwinkleMap!"
        }
        .onFailure { err ->
          _isPublishingCruisePin.value = false
          _snackbarMessage.value = err.localizedMessage ?: "Failed to publish Drive-By Cheer."
        }
    }
  }

  fun startDriveByCheerFromCruisePin(pin: CruisePin) {
    if (!requireSignedInForAction("Sign in with Google to add a Drive-By Cheer spot.")) return
    val cleanAddr =
      pin.addressLabel.trim().ifBlank {
        String.format(Locale.US, "%.4f, %.4f", pin.latitude, pin.longitude)
      }
    _homeDraft.value =
      HomeFormDraft(
        title = pin.title.take(80),
        addressLabel = cleanAddr.take(160),
        neighborhood = pin.neighborhood.ifBlank { "Neighborhood" }.take(60),
        latitude = pin.latitude,
        longitude = pin.longitude,
        description =
          pin.note.trim().ifBlank {
            "Community-spotted Drive-By Cheer! Admire slowly from the street."
          },
        category = ListingCategory.DRIVE_BY_CHEER,
        admissionType = AdmissionType.FREE,
        walkThrough = false,
        showLocationPublicly = true,
        approachOptions = setOf(ApproachOption.VIEW_FROM_CAR),
        communityTags = emptySet(),
        hostNote = pin.note.trim().take(140),
      )
    _selectedCruisePinId.value = null
  }

  fun startNewDriveByCheerDraft() {
    val cur = _homeDraft.value
    _homeDraft.value =
      cur.copy(
        editingId = null,
        category = ListingCategory.DRIVE_BY_CHEER,
        admissionType = AdmissionType.FREE,
        walkThrough = false,
        approachOptions = setOf(ApproachOption.VIEW_FROM_CAR),
        communityTags = cur.communityTags - CommunityTag.EXTRA_WELCOME_DRIVE_BY,
      )
  }

  private fun distanceMetersBetween(a: MapPoint, b: MapPoint): Double {
    val r = 6371000.0
    val dLat = Math.toRadians(b.latitude - a.latitude)
    val dLon = Math.toRadians(b.longitude - a.longitude)
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val h =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(h), sqrt(1 - h))
  }

  fun selectDisplay(displayId: String?) {
    _selectedDisplayId.value = displayId
  }

  fun setMultiSelectMode(enabled: Boolean) {
    _multiSelectMode.value = enabled
  }

  fun toggleStopInRoute(displayId: String) {
    val current = _selectedStopIds.value.toMutableList()
    if (displayId in current) {
      current.remove(displayId)
    } else {
      if (current.size >= 15) {
        _snackbarMessage.value = "You can plan up to 15 stops per evening route."
        return
      }
      current.add(displayId)
    }
    _selectedStopIds.value = current
  }

  fun addQuickTourStops() {
    val anchor =
      _currentLocation.value
        ?: MapPoint(StarterDisplays.defaultCenterLat, StarterDisplays.defaultCenterLng)
    val blocked = blockedDisplayIds.value
    val active =
      allDisplays.value
        .filter { it.activeTonight && it.id !in blocked }
        .sortedBy { display ->
          val dLat = display.latitude - anchor.latitude
          val dLng = display.longitude - anchor.longitude
          dLat * dLat + dLng * dLng
        }
        .take(4)
        .map { it.id }
    _selectedStopIds.value = active
    _autoOptimize.value = true
    _snackbarMessage.value = "Selected ${active.size} nearby stops and optimized your tour!"
  }

  fun requestAiTourPlan(userRequest: String) {
    val trimmed = userRequest.trim()
    if (trimmed.length < 3) {
      _aiTourState.value = AiTourUiState.Error("Please enter a short description of the tour you want.")
      return
    }
    val catalog = allDisplays.value
    if (catalog.isEmpty()) {
      _aiTourState.value = AiTourUiState.Error("Still loading displays — please try again in a moment.")
      return
    }
    _aiTourState.value = AiTourUiState.Loading
    viewModelScope.launch {
      try {
        val result =
          aiService.planEveningTour(
            userRequest = trimmed,
            displays = catalog,
            onProgress = { status -> _aiTourState.value = AiTourUiState.Streaming(status) },
          )
        _aiTourState.value = AiTourUiState.Success(result)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI tour plan timed out", e)
        _aiTourState.value = AiTourUiState.Error("Gemini timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI tour plan failed", e)
        _aiTourState.value =
          AiTourUiState.Error(e.localizedMessage ?: "Failed to generate Gemini tour plan.")
      }
    }
  }

  fun applyAiTourStops(stops: List<LightDisplay>) {
    if (stops.isEmpty()) return
    _selectedStopIds.value = stops.take(15).map { it.id }
    _autoOptimize.value = true
    _snackbarMessage.value = "Loaded ${stops.size} Gemini stops into your optimized route!"
  }

  fun requestGuestSignInPrompt(reason: String) {
    _guestPromptReason.value = reason
  }

  fun dismissGuestSignInPrompt() {
    _guestPromptReason.value = null
  }

  private fun requireSignedInForAction(reason: String): Boolean {
    if (!isGuest) return true
    _guestPromptReason.value = reason
    return false
  }

  fun polishHomeDescriptionWithAi() {
    if (!requireSignedInForAction("Sign in with Google to add or edit displays.")) return
    val draft = _homeDraft.value
    if (draft.title.trim().length < 2) {
      _snackbarMessage.value = "Enter a display or event name first so Gemini can write notes."
      return
    }
    if (_isPolishingDescription.value) return
    _isPolishingDescription.value = true
    val prompt = buildString {
      appendLine("Write a warm, concise 2-sentence TwinkleMap listing description for a family holiday guide.")
      appendLine("Name: ${draft.title.trim()}")
      appendLine("Neighborhood/Area: ${draft.neighborhood.ifBlank { "Jacksonville" }}")
      appendLine("Type: ${draft.category.label}, Admission: ${draft.admissionType.label} ${draft.ticketPriceLabel}")
      appendLine("Style: ${draft.style.label}, Walk-through: ${draft.walkThrough}, Kid-friendly: ${draft.kidFriendly}")
      if (draft.radioFrequency.isNotBlank()) appendLine("FM Radio: ${draft.radioFrequency}")
      if (draft.description.isNotBlank()) appendLine("User's rough notes: ${draft.description}")
    }
    viewModelScope.launch {
      try {
        val polished =
          aiService.polishDisplayDescriptionStream(prompt) { partial ->
            _homeDraft.value = _homeDraft.value.copy(description = partial)
          }
        _homeDraft.value = _homeDraft.value.copy(description = polished)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI description helper timed out", e)
        _snackbarMessage.value = "Gemini timed out writing notes. Please try again."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI description helper failed", e)
        _snackbarMessage.value = e.localizedMessage ?: "Could not generate description with Gemini."
      } finally {
        _isPolishingDescription.value = false
      }
    }
  }

  fun moveStop(fromIndex: Int, toIndex: Int) {
    val currentStops = _optimizedRoute.value?.orderedStops?.map { it.id } ?: _selectedStopIds.value
    if (fromIndex !in currentStops.indices || toIndex !in currentStops.indices) return
    val mutable = currentStops.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    _autoOptimize.value = false
    _selectedStopIds.value = mutable
  }

  fun clearRouteStops() {
    _selectedStopIds.value = emptyList()
    _visitedStopIds.value = emptySet()
    _driveModeActive.value = false
  }

  fun setAutoOptimize(enabled: Boolean) {
    _autoOptimize.value = enabled
  }

  fun setRoundTrip(enabled: Boolean) {
    _roundTrip.value = enabled
  }

  fun setUseCurrentLocationStart(enabled: Boolean) {
    _useCurrentLocationStart.value = enabled
  }

  fun updateCurrentLocation(latLng: MapPoint) {
    _currentLocation.value = latLng
  }

  fun setDepartureHour24(hour24: Double) {
    _departureHour24.value = hour24
  }

  fun setDwellMinutes(minutes: Int) {
    viewModelScope.launch { preferences.setDwellMinutes(minutes) }
  }

  fun toggleNightMapStyle() {
    viewModelScope.launch { preferences.setNightMapStyle(!nightMapStyle.value) }
  }

  fun setDriveModeActive(active: Boolean) {
    _driveModeActive.value = active
    if (!active) _visitedStopIds.value = emptySet()
  }

  fun toggleStopVisited(displayId: String) {
    val current = _visitedStopIds.value.toMutableSet()
    if (displayId in current) current.remove(displayId) else current.add(displayId)
    _visitedStopIds.value = current
  }

  fun loadSavedRoute(route: SavedRoute) {
    val availableIds = allDisplays.value.map { it.id }.toSet()
    val validStops = route.stopIds.filter { it in availableIds }
    if (validStops.size < 2) {
      _snackbarMessage.value = "Some displays on this route are no longer listed."
      return
    }
    _autoOptimize.value = false
    _roundTrip.value = route.roundTrip
    _selectedStopIds.value = validStops
    setDwellMinutes(route.dwellMinutesPerStop.toInt())
    _snackbarMessage.value = "Loaded \"${route.name}\" onto the map."
  }

  fun saveCurrentRoute(routeName: String) {
    if (!requireSignedInForAction("Sign in with Google to save routes to My Lights.")) return
    val route = _optimizedRoute.value ?: return
    if (route.orderedStops.size < 2) {
      _snackbarMessage.value = "Select at least 2 displays to save an evening route."
      return
    }
    val trimmed = routeName.trim()
    if (trimmed.length < 2) {
      _snackbarMessage.value = "Please enter a route name (at least 2 characters)."
      return
    }
    viewModelScope.launch {
      val model =
        SavedRoute(
          userId = currentUserId,
          name = trimmed.take(80),
          stopIds = route.orderedStops.map { it.id },
          stopTitles = route.orderedStops.map { it.title },
          roundTrip = _roundTrip.value,
          totalDistanceMiles = route.totalDistanceMiles,
          totalDriveMinutes = route.totalDriveMinutes.toLong(),
          dwellMinutesPerStop = dwellMinutes.value.toLong(),
          encodedPolyline = route.encodedPolyline,
        )
      repository
        .saveRoute(currentUserId, model)
        .onSuccess { _snackbarMessage.value = "Saved \"$trimmed\" to My Lights." }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not save route."
        }
    }
  }

  fun deleteSavedRoute(routeId: String) {
    if (!requireSignedInForAction("Sign in with Google to manage saved routes.")) return
    viewModelScope.launch {
      repository
        .deleteSavedRoute(currentUserId, routeId)
        .onSuccess { _snackbarMessage.value = "Route deleted." }
        .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "Failed to delete." }
    }
  }

  fun toggleFavorite(displayId: String) {
    if (!requireSignedInForAction("Sign in with Google to save favorite spots.")) return
    val currentlyFav = displayId in favoriteIds.value
    viewModelScope.launch {
      repository
        .toggleFavorite(currentUserId, displayId, currentlyFav)
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Couldn't update favorite."
        }
    }
  }

  fun cheerDisplay(display: LightDisplay) {
    if (!requireSignedInForAction("Sign in with Google to cheer or review displays.")) return
    val nextCount = display.cheerCount + 1L
    val justReachedStar = !display.cheerTier.isStar && CheerTier.fromCheers(nextCount).isStar
    pulseLiveDisplays(setOf(display.id))
    if (display.showcaseSeed) {
      val current = _showcaseCheerOffsets.value.toMutableMap()
      current[display.id] = (current[display.id] ?: 0L) + 1L
      _showcaseCheerOffsets.value = current
      _snackbarMessage.value =
        if (justReachedStar) "★ ${display.title} reached ${CheerTier.STAR_THRESHOLD} cheers & turned into a Star!"
        else "Sent holiday cheer to ${display.title}!"
      return
    }
    viewModelScope.launch {
      repository
        .cheerDisplay(display.id)
        .onSuccess {
          _snackbarMessage.value =
            if (justReachedStar) "★ ${display.title} reached ${CheerTier.STAR_THRESHOLD} cheers & turned into a Star!"
            else "Sent holiday cheer!"
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not send cheer."
        }
    }
  }

  fun toggleAcceptingCarolers(display: LightDisplay, accepting: Boolean) {
    if (!requireSignedInForAction("Sign in with Google to update Accepting Carolers at a location.")) {
      return
    }
    val userPt = _currentLocation.value
    if (!display.canToggleCarolers(currentUserId, userPt?.latitude, userPt?.longitude)) {
      _snackbarMessage.value =
        if (display.resolvedCategory == ListingCategory.DRIVE_BY_CHEER) {
          "Verify your live GPS at this exact location (within 75m) to toggle carolers."
        } else {
          "Only the homeowner or someone verified at the exact location can toggle accepting carolers."
        }
      return
    }
    pulseLiveDisplays(setOf(display.id))
    val statusMsg =
      if (accepting) "Accepting carolers enabled for ${display.title}!"
      else "Accepting carolers turned off for ${display.title}."
    if (display.showcaseSeed) {
      viewModelScope.launch {
        preferences.saveLocalCarolersOverride(display.id, accepting)
        _snackbarMessage.value = statusMsg
      }
      return
    }
    viewModelScope.launch {
      repository
        .toggleAcceptingCarolers(display, accepting)
        .onSuccess { _snackbarMessage.value = statusMsg }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not update caroler status."
        }
    }
  }

  fun onAreaZoneTapped(zone: AreaCheerZone) {
    _snackbarMessage.value =
      if (zone.isStarArea) {
        "★ Star Neighborhood: ${zone.name} (${zone.totalCheers} cheers across ${zone.displayCount} spots)"
      } else {
        "${zone.name}: ${zone.totalCheers} cheers across ${zone.displayCount} spots"
      }
  }

  private fun pulseLiveDisplays(ids: Set<String>) {
    if (ids.isEmpty()) return
    viewModelScope.launch {
      _liveUpdatedDisplayIds.value = _liveUpdatedDisplayIds.value + ids
      delay(4500L)
      _liveUpdatedDisplayIds.value = _liveUpdatedDisplayIds.value - ids
    }
  }

  fun uploadPhotoToAddress(
    context: Context,
    displayId: String,
    photoUri: Uri,
    caption: String,
  ) {
    if (!requireSignedInForAction("Sign in with Google to upload photos or reviews.")) return
    viewModelScope.launch {
      _isUploadingPhoto.value = true
      val base64 = ImageCompressionHelper.compressUriToBase64(context, photoUri)
      if (base64 == null) {
        _isUploadingPhoto.value = false
        _snackbarMessage.value = "Couldn't read that photo. Please try another image."
        return@launch
      }
      repository
        .uploadDisplayPhoto(
          displayId = displayId,
          uploaderName = currentUserDisplayName,
          caption = caption,
          imageBase64 = base64,
        )
        .onSuccess {
          preferences.saveLocalPhotoForDisplay(displayId, photoUri)
          _isUploadingPhoto.value = false
          _snackbarMessage.value = "Photo uploaded to this address!"
        }
        .onFailure { err ->
          _isUploadingPhoto.value = false
          _snackbarMessage.value = err.localizedMessage ?: "Could not upload photo."
        }
    }
  }

  fun deleteAddressPhoto(displayId: String, photoId: String) {
    if (!requireSignedInForAction("Sign in with Google to remove uploaded photos.")) return
    viewModelScope.launch {
      repository
        .deleteDisplayPhoto(displayId, photoId)
        .onSuccess { _snackbarMessage.value = "Photo removed." }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not remove photo."
        }
    }
  }

  fun toggleActiveTonight(displayId: String, activeTonight: Boolean) {
    if (!requireSignedInForAction("Sign in with Google to update display hours.")) return
    viewModelScope.launch {
      repository
        .toggleActiveTonight(displayId, activeTonight)
        .onSuccess {
          _snackbarMessage.value =
            if (activeTonight) "Lights marked ON tonight!" else "Lights paused for tonight."
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not update lights status."
        }
    }
  }

  fun deleteMyDisplay(displayId: String) {
    if (!requireSignedInForAction("Sign in with Google to delete a listing.")) return
    viewModelScope.launch {
      repository
        .deleteDisplay(displayId)
        .onSuccess {
          _selectedStopIds.value = _selectedStopIds.value.filterNot { it == displayId }
          if (_selectedDisplayId.value == displayId) _selectedDisplayId.value = null
          _snackbarMessage.value = "Display removed from TwinkleMap."
        }
        .onFailure { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Could not delete display."
        }
    }
  }

  fun updateHomeDraft(transform: (HomeFormDraft) -> HomeFormDraft) {
    _homeDraft.value = transform(_homeDraft.value)
  }

  fun startEditingDisplay(display: LightDisplay) {
    if (!requireSignedInForAction("Sign in with Google to edit displays.")) return
    _homeDraft.value =
      HomeFormDraft(
        editingId = display.id,
        title = display.title,
        addressLabel = display.addressLabel,
        neighborhood = display.neighborhood,
        latitude = display.latitude,
        longitude = display.longitude,
        description = display.description,
        style = display.displayStyle,
        category = display.resolvedCategory,
        admissionType = display.resolvedAdmission,
        ticketPriceLabel = display.ticketPriceLabel.orEmpty(),
        bookingUrl = display.bookingUrl.orEmpty(),
        radioFrequency = display.radioFrequency.orEmpty(),
        whatToExpect = display.whatToExpect.orEmpty(),
        parkingTip = display.parkingTip.orEmpty(),
        startHour24 = display.startHour24.toInt(),
        endHour24 = display.endHour24.toInt(),
        kidFriendly = display.kidFriendly,
        walkThrough = display.walkThrough,
        activeTonight = display.activeTonight,
        photoPreset = display.resolvedPhotoPreset,
        showLocationPublicly = display.showLocationPublicly,
        approachOptions = display.effectiveApproachOptions().toSet(),
        openChristmasEve = display.openChristmasEve,
        openChristmasDay = display.openChristmasDay,
        communityTags = display.effectiveCommunityTags().toSet(),
        hostNote = display.hostNote.orEmpty(),
        featuredRequested = display.featuredRequested,
      )
  }

  fun resetHomeDraft() {
    _homeDraft.value = HomeFormDraft()
  }

  fun submitHomeDraft(context: Context, onSaved: (String) -> Unit) {
    if (!requireSignedInForAction("Sign in with Google to add or edit displays.")) return
    val draft = _homeDraft.value
    val title = draft.title.trim()
    val address = draft.addressLabel.trim()
    val neighborhood = draft.neighborhood.trim()
    val rawBooking = draft.bookingUrl.trim()
    val cleanHostNote = draft.hostNote.trim().take(140)
    if (title.length < 3) {
      _snackbarMessage.value = "Please enter a display or event name (at least 3 characters)."
      return
    }
    if (address.length < 3) {
      _snackbarMessage.value = "Please enter or pin a street address."
      return
    }
    if (neighborhood.length < 2) {
      _snackbarMessage.value = "Please enter a neighborhood or area name."
      return
    }
    if (rawBooking.isNotEmpty() && !rawBooking.startsWith("https://")) {
      _snackbarMessage.value = "Tickets / info link must start with https://"
      return
    }

    val startStr = formatSimpleHour(draft.startHour24)
    val endStr = formatSimpleHour(draft.endHour24)
    val viewingHours = "$startStr – $endStr"
    val userLoc = _currentLocation.value
    val canIncludeCarolers =
      draft.category != ListingCategory.DRIVE_BY_CHEER ||
        isWithinExactLocation(
          userLat = userLoc?.latitude,
          userLng = userLoc?.longitude,
          targetLat = draft.latitude,
          targetLng = draft.longitude,
        )
    val sanitizedApproaches =
      if (canIncludeCarolers) draft.approachOptions
      else draft.approachOptions - ApproachOption.ACCEPTING_CAROLERS
    val sanitizedTags =
      if (canIncludeCarolers) draft.communityTags
      else draft.communityTags - CommunityTag.CAROLERS_WELCOME
    val syncedWalkThrough =
      draft.walkThrough || ApproachOption.PARK_AND_WALK in sanitizedApproaches
    val explicitCarolers =
      if (canIncludeCarolers) {
        ApproachOption.ACCEPTING_CAROLERS in sanitizedApproaches ||
          CommunityTag.CAROLERS_WELCOME in sanitizedTags
      } else {
        null
      }

    val model =
      LightDisplay(
        id = draft.editingId.orEmpty(),
        ownerId = currentUserId,
        visibility = "PUBLIC",
        title = title,
        addressLabel = address,
        neighborhood = neighborhood,
        latitude = draft.latitude,
        longitude = draft.longitude,
        description = draft.description.trim(),
        styleTag = draft.style.wireValue,
        listingCategory = draft.category.wireValue,
        admissionType = draft.admissionType.wireValue,
        ticketPriceLabel = draft.ticketPriceLabel.trim().ifBlank { null },
        bookingUrl = rawBooking.ifBlank { null },
        radioFrequency = draft.radioFrequency.trim().ifBlank { null },
        whatToExpect = draft.whatToExpect.trim().ifBlank { null },
        parkingTip = draft.parkingTip.trim().ifBlank { null },
        viewingHours = viewingHours,
        startHour24 = draft.startHour24.toLong(),
        endHour24 = draft.endHour24.toLong(),
        kidFriendly = draft.kidFriendly,
        walkThrough = syncedWalkThrough,
        activeTonight = draft.activeTonight,
        photoPreset = draft.photoPreset.wireValue,
        showLocationPublicly = draft.showLocationPublicly,
        approachOptions = sanitizedApproaches.map { it.wireValue },
        openChristmasEve = draft.openChristmasEve,
        openChristmasDay = draft.openChristmasDay,
        communityTags = sanitizedTags.map { it.wireValue },
        hostNote = cleanHostNote.ifBlank { null },
        featuredRequested = draft.featuredRequested,
        carolersOverride = explicitCarolers,
      )

    viewModelScope.launch {
      _isSavingHome.value = true
      if (draft.editingId == null) {
        repository
          .registerDisplay(model)
          .onSuccess { newId ->
            draft.pickedPhotoUri?.let { uri ->
              preferences.saveLocalPhotoForDisplay(newId, uri)
              val base64 = ImageCompressionHelper.compressUriToBase64(context, uri)
              if (base64 != null) {
                repository.uploadDisplayPhoto(
                  displayId = newId,
                  uploaderName = currentUserDisplayName,
                  caption = "Homeowner photo",
                  imageBase64 = base64,
                )
              }
            }
            _isSavingHome.value = false
            _homeDraft.value = HomeFormDraft()
            _selectedDisplayId.value = newId
            _snackbarMessage.value = "Your Christmas light display is live on TwinkleMap!"
            onSaved(newId)
          }
          .onFailure { err ->
            _isSavingHome.value = false
            _snackbarMessage.value = err.localizedMessage ?: "Failed to register home."
          }
      } else {
        repository
          .updateDisplay(model)
          .onSuccess {
            draft.pickedPhotoUri?.let { uri ->
              preferences.saveLocalPhotoForDisplay(draft.editingId, uri)
              val base64 = ImageCompressionHelper.compressUriToBase64(context, uri)
              if (base64 != null) {
                repository.uploadDisplayPhoto(
                  displayId = draft.editingId,
                  uploaderName = currentUserDisplayName,
                  caption = "Updated home photo",
                  imageBase64 = base64,
                )
              }
            }
            _isSavingHome.value = false
            _homeDraft.value = HomeFormDraft()
            _snackbarMessage.value = "Updated your display details!"
            onSaved(draft.editingId)
          }
          .onFailure { err ->
            _isSavingHome.value = false
            _snackbarMessage.value = err.localizedMessage ?: "Failed to update display."
          }
      }
    }
  }

  fun showSnackbar(message: String) {
    _snackbarMessage.value = message
  }

  fun consumeSnackbar() {
    _snackbarMessage.value = null
  }

  private fun formatSimpleHour(hour24: Int): String {
    val h = ((hour24 % 24) + 24) % 24
    val amPm = if (h >= 12) "PM" else "AM"
    val h12 =
      when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
      }
    return "$h12:00 $amPm"
  }

  private fun normalizeSearchQueryText(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
      .lowercase()
      .replace(NON_ALNUM_REGEX, " ")
      .trim()
      .split(WHITESPACE_REGEX)
      .filter { it.isNotEmpty() }
      .joinToString(" ") { token -> SEARCH_SUFFIX_MAP[token] ?: token }
  }

  private data class RouteInputSnapshot(
    val stops: List<LightDisplay>,
    val origin: RouteOrigin,
    val autoOptimize: Boolean,
    val roundTrip: Boolean,
    val dwell: Int,
    val depart: Double,
  )

  private companion object {
    const val TAG = "TwinkleVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
    val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    val WHITESPACE_REGEX = Regex("\\s+")
    val SEARCH_SUFFIX_MAP =
      mapOf(
        "road" to "rd",
        "street" to "st",
        "avenue" to "ave",
        "drive" to "dr",
        "lane" to "ln",
        "boulevard" to "blvd",
        "court" to "ct",
        "circle" to "cir",
        "place" to "pl",
        "parkway" to "pkwy",
        "highway" to "hwy",
        "terrace" to "ter",
        "trail" to "trl",
        "way" to "wy",
        "north" to "n",
        "south" to "s",
        "east" to "e",
        "west" to "w",
      )
  }
}

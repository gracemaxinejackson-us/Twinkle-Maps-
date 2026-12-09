package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LocationGeocoderHelper
import com.example.model.AdmissionType
import com.example.model.ApproachOption
import com.example.model.CommunityTag
import com.example.model.DisplayStyle
import com.example.model.ListingCategory
import com.example.model.PhotoPreset
import com.example.model.distanceMetersBetweenCoords
import com.example.model.isWithinExactLocation
import com.example.routing.MapPoint
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterHomeScreen(
  viewModel: TwinkleViewModel,
  isWideScreen: Boolean,
  onSavedSuccess: () -> Unit,
  onRequestSignIn: () -> Unit = {
    viewModel.requestGuestSignInPrompt("Sign in with Google to add or edit displays.")
  },
  modifier: Modifier = Modifier,
) {
  if (viewModel.isGuest) {
    Surface(
      color = MaterialTheme.colorScheme.background,
      modifier = modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Card(
          shape = RoundedCornerShape(24.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().testTag("guest_register_gate"),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Sign in to Add or Edit Spots",
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "You're browsing TwinkleMap as a guest. Sign in with Google to pin your home, edit listings, upload photos, or review displays.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = onRequestSignIn,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("guest_gate_sign_in_btn"),
            ) {
              Text("Sign in with Google")
            }
          }
        }
      }
    }
    return
  }

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  val locationHelper = remember(context) { LocationGeocoderHelper(context) }

  val draft by viewModel.homeDraft.collectAsStateWithLifecycle()
  val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
  val isSaving by viewModel.isSavingHome.collectAsStateWithLifecycle()
  val isPolishingDesc by viewModel.isPolishingDescription.collectAsStateWithLifecycle()
  val nightMapStyle by viewModel.nightMapStyle.collectAsStateWithLifecycle()

  var isGeocoding by remember { mutableStateOf(false) }
  var geocodeStatus by remember { mutableStateOf<String?>(null) }
  var cameraCommand by remember { mutableStateOf<MapCameraCommand?>(null) }
  var pendingGpsVerifyOnly by remember { mutableStateOf(false) }

  val pinPoint = MapPoint(draft.latitude, draft.longitude)
  val isAtExactPin =
    isWithinExactLocation(
      userLat = currentLocation?.latitude,
      userLng = currentLocation?.longitude,
      targetLat = draft.latitude,
      targetLng = draft.longitude,
    )
  val canToggleCarolersInForm =
    draft.category != ListingCategory.DRIVE_BY_CHEER || isAtExactPin

  val photoPickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        viewModel.updateHomeDraft { it.copy(pickedPhotoUri = uri) }
      }
    }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      val verifyOnly = pendingGpsVerifyOnly
      pendingGpsVerifyOnly = false
      if (granted) {
        scope.launch {
          isGeocoding = true
          val loc = locationHelper.getCurrentLocation()
          if (loc != null) {
            viewModel.updateCurrentLocation(loc)
            if (verifyOnly) {
              val dist = distanceMetersBetweenCoords(loc.latitude, loc.longitude, draft.latitude, draft.longitude)
              geocodeStatus =
                if (dist <= 75.0) "Verified at this exact location — carolers toggle unlocked!"
                else "You are ~${dist.toInt()}m away; must be within 75m of the pinned spot."
            } else {
              val rev = locationHelper.reverseGeocode(loc)
              viewModel.updateHomeDraft {
                it.copy(
                  latitude = loc.latitude,
                  longitude = loc.longitude,
                  addressLabel = rev?.formattedAddress ?: it.addressLabel,
                  neighborhood = rev?.neighborhood ?: it.neighborhood,
                )
              }
              cameraCommand = MapCameraCommand(loc, 15.8, System.nanoTime())
              geocodeStatus = "Pinned your current location!"
            }
          } else {
            geocodeStatus = "Couldn't get GPS fix; tap the map to place your pin."
          }
          isGeocoding = false
        }
      }
    }

  val verifyExactGpsForForm: () -> Unit = {
    val hasPerm =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (hasPerm) {
      scope.launch {
        isGeocoding = true
        val loc = locationHelper.getCurrentLocation()
        if (loc != null) {
          viewModel.updateCurrentLocation(loc)
          val dist = distanceMetersBetweenCoords(loc.latitude, loc.longitude, draft.latitude, draft.longitude)
          geocodeStatus =
            if (dist <= 75.0) "Verified at this exact location — carolers toggle unlocked!"
            else "You are ~${dist.toInt()}m away; must be within 75m of the pinned spot."
        } else {
          geocodeStatus = "Couldn't get GPS fix right now."
        }
        isGeocoding = false
      }
    } else {
      pendingGpsVerifyOnly = true
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_COARSE_LOCATION,
          Manifest.permission.ACCESS_FINE_LOCATION,
        )
      )
    }
  }

  val mapPinPicker: @Composable (Modifier) -> Unit = { mapMod ->
    Column(modifier = mapMod) {
      Text(
        text = "1. Pin the Location on the Map",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = "Tap anywhere on the map to drop your pin for a home, festival, or Santa event, or search the address.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(10.dp))

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(if (isWideScreen) 360.dp else 230.dp)
            .clip(RoundedCornerShape(20.dp))
      ) {
        OsmPinPickerMap(
          pinPoint = pinPoint,
          pinTitle = draft.title.ifBlank { "Your Light Display" },
          nightMapStyle = nightMapStyle,
          cameraCommand = cameraCommand,
          onMapTap = { tapped ->
            scope.launch {
              isGeocoding = true
              val atTapped =
                isWithinExactLocation(
                  userLat = currentLocation?.latitude,
                  userLng = currentLocation?.longitude,
                  targetLat = tapped.latitude,
                  targetLng = tapped.longitude,
                )
              viewModel.updateHomeDraft {
                val strip = it.category == ListingCategory.DRIVE_BY_CHEER && !atTapped
                it.copy(
                  latitude = tapped.latitude,
                  longitude = tapped.longitude,
                  approachOptions =
                    if (strip) it.approachOptions - ApproachOption.ACCEPTING_CAROLERS
                    else it.approachOptions,
                  communityTags =
                    if (strip) it.communityTags - CommunityTag.CAROLERS_WELCOME
                    else it.communityTags,
                )
              }
              val rev = locationHelper.reverseGeocode(tapped)
              if (rev != null) {
                viewModel.updateHomeDraft {
                  it.copy(addressLabel = rev.formattedAddress, neighborhood = rev.neighborhood)
                }
                geocodeStatus = "Address updated from map pin."
              } else {
                geocodeStatus =
                  String.format(
                    Locale.US,
                    "Pinned %.4f, %.4f",
                    tapped.latitude,
                    tapped.longitude,
                  )
              }
              isGeocoding = false
            }
          },
          modifier = Modifier.fillMaxSize().testTag("register_home_map"),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        FilledTonalButton(
          onClick = {
            val hasPerm =
              ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
              ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
              scope.launch {
                isGeocoding = true
                val loc = locationHelper.getCurrentLocation()
                if (loc != null) {
                  viewModel.updateCurrentLocation(loc)
                  val rev = locationHelper.reverseGeocode(loc)
                  viewModel.updateHomeDraft {
                    it.copy(
                      latitude = loc.latitude,
                      longitude = loc.longitude,
                      addressLabel = rev?.formattedAddress ?: it.addressLabel,
                      neighborhood = rev?.neighborhood ?: it.neighborhood,
                    )
                  }
                  cameraCommand = MapCameraCommand(loc, 15.8, System.nanoTime())
                  geocodeStatus = "Pinned your current location!"
                }
                isGeocoding = false
              }
            } else {
              pendingGpsVerifyOnly = false
              locationPermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                  Manifest.permission.ACCESS_FINE_LOCATION,
                )
              )
            }
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("use_gps_btn"),
        ) {
          Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Use My GPS")
        }

        OutlinedButton(
          onClick = {
            if (draft.addressLabel.isNotBlank()) {
              scope.launch {
                isGeocoding = true
                val found = locationHelper.geocodeAddress(draft.addressLabel)
                if (found != null) {
                  viewModel.updateHomeDraft {
                    it.copy(
                      latitude = found.latLng.latitude,
                      longitude = found.latLng.longitude,
                      addressLabel = found.formattedAddress,
                      neighborhood = found.neighborhood,
                    )
                  }
                  cameraCommand = MapCameraCommand(found.latLng, 15.8, System.nanoTime())
                  geocodeStatus = "Found address on map!"
                } else {
                  geocodeStatus = "Address not found — tap the map directly to place your pin."
                }
                isGeocoding = false
              }
            }
          },
          enabled = draft.addressLabel.isNotBlank() && !isGeocoding,
          modifier = Modifier.weight(1f).height(48.dp).testTag("geocode_address_btn"),
        ) {
          Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Find Address")
        }
      }

      if (geocodeStatus != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = geocodeStatus.orEmpty(),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
  }

  val formFields: @Composable (Modifier) -> Unit = { formMod ->
    Column(modifier = formMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = "2. Display, Event & Ticket Details",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )

      Text("Who Are You Adding This For?", style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = draft.category != ListingCategory.DRIVE_BY_CHEER,
          onClick = {
            if (draft.category == ListingCategory.DRIVE_BY_CHEER) {
              viewModel.updateHomeDraft {
                it.copy(category = ListingCategory.NEIGHBORHOOD_HOME)
              }
            }
          },
          label = { Text("Host / Event Organizer") },
          modifier = Modifier.testTag("mode_host_chip"),
        )
        FilterChip(
          selected = draft.category == ListingCategory.DRIVE_BY_CHEER,
          onClick = {
            viewModel.updateHomeDraft {
              val nextApproaches =
                if (isAtExactPin) setOf(ApproachOption.VIEW_FROM_CAR)
                else setOf(ApproachOption.VIEW_FROM_CAR)
              val nextTags =
                (if (isAtExactPin) it.communityTags else it.communityTags - CommunityTag.CAROLERS_WELCOME) +
                  CommunityTag.EXTRA_WELCOME_DRIVE_BY
              it.copy(
                category = ListingCategory.DRIVE_BY_CHEER,
                admissionType = AdmissionType.FREE,
                walkThrough = false,
                approachOptions = nextApproaches,
                communityTags = nextTags,
              )
            }
          },
          label = { Text("Drive-By Cheer (Not My House)") },
          modifier = Modifier.testTag("mode_drive_by_cheer_chip"),
        )
      }

      if (draft.category == ListingCategory.DRIVE_BY_CHEER) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth().testTag("drive_by_cheer_banner"),
        ) {
          Text(
            text =
              "Loved someone else's lights? Pin it as a Drive-By Cheer so families can admire it from the public street (curbside view only — please respect private property).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Text("Spot Type", style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ListingCategory.entries.forEach { cat ->
          FilterChip(
            selected = draft.category == cat,
            onClick = {
              val autoAdmission =
                when (cat) {
                  ListingCategory.TICKETED_ATTRACTION -> AdmissionType.PAID
                  ListingCategory.DRIVE_BY_CHEER -> AdmissionType.FREE
                  else -> draft.admissionType
                }
              val autoWalk =
                when (cat) {
                  ListingCategory.DRIVE_BY_CHEER -> false
                  ListingCategory.NEIGHBORHOOD_HOME -> draft.walkThrough
                  else -> true
                }
              val autoApproaches =
                if (cat == ListingCategory.DRIVE_BY_CHEER) setOf(ApproachOption.VIEW_FROM_CAR)
                else draft.approachOptions
              val autoTags =
                if (cat == ListingCategory.DRIVE_BY_CHEER) {
                  (if (isAtExactPin) draft.communityTags else draft.communityTags - CommunityTag.CAROLERS_WELCOME) +
                    CommunityTag.EXTRA_WELCOME_DRIVE_BY
                } else {
                  draft.communityTags
                }
              viewModel.updateHomeDraft {
                it.copy(
                  category = cat,
                  admissionType = autoAdmission,
                  walkThrough = autoWalk,
                  approachOptions = autoApproaches,
                  communityTags = autoTags,
                )
              }
            },
            label = { Text(cat.shortLabel) },
          )
        }
      }

      Text("Admission & Tickets", style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AdmissionType.entries.forEach { adm ->
          FilterChip(
            selected = draft.admissionType == adm,
            onClick = { viewModel.updateHomeDraft { it.copy(admissionType = adm) } },
            label = { Text(adm.label) },
          )
        }
      }

      if (draft.admissionType != AdmissionType.FREE || draft.category != ListingCategory.NEIGHBORHOOD_HOME) {
        OutlinedTextField(
          value = draft.ticketPriceLabel,
          onValueChange = { v ->
            if (v.length <= 40) viewModel.updateHomeDraft { it.copy(ticketPriceLabel = v) }
          },
          label = { Text("Price / Pass Note (optional)") },
          placeholder = { Text("e.g., $18–$28 Timed Entry or Free Santa Photo") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("home_price_input"),
        )

        OutlinedTextField(
          value = draft.bookingUrl,
          onValueChange = { v ->
            if (v.length <= 200) viewModel.updateHomeDraft { it.copy(bookingUrl = v) }
          },
          label = { Text("Tickets / Info Link (https://, optional)") },
          placeholder = { Text("https://...") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("home_booking_url_input"),
        )
      }

      OutlinedTextField(
        value = draft.title,
        onValueChange = { v -> if (v.length <= 80) viewModel.updateHomeDraft { it.copy(title = v) } },
        label = { Text("Display or Event Name *") },
        placeholder = { Text("e.g., Deck The Chairs or The Miller Lights") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("home_title_input"),
      )

      OutlinedTextField(
        value = draft.addressLabel,
        onValueChange = { v ->
          if (v.length <= 160) viewModel.updateHomeDraft { it.copy(addressLabel = v) }
        },
        label = { Text("Street Address *") },
        placeholder = { Text("e.g., 1420 Pinecrest Ave") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("home_address_input"),
      )

      OutlinedTextField(
        value = draft.neighborhood,
        onValueChange = { v ->
          if (v.length <= 60) viewModel.updateHomeDraft { it.copy(neighborhood = v) }
        },
        label = { Text("Neighborhood *") },
        placeholder = { Text("e.g., Maplewood") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("home_neighborhood_input"),
      )

      Text("Display Style", style = MaterialTheme.typography.titleSmall)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DisplayStyle.entries.forEach { style ->
          FilterChip(
            selected = draft.style == style,
            onClick = {
              val preset =
                when (style) {
                  DisplayStyle.MUSIC_SYNC,
                  DisplayStyle.INFLATABLES -> PhotoPreset.MUSIC
                  DisplayStyle.WONDERLAND,
                  DisplayStyle.INTERACTIVE -> PhotoPreset.WONDERLAND
                  DisplayStyle.CLASSIC_WARM -> PhotoPreset.CLASSIC
                }
              viewModel.updateHomeDraft { it.copy(style = style, photoPreset = preset) }
            },
            label = { Text(style.shortLabel) },
          )
        }
      }

      OutlinedTextField(
        value = draft.radioFrequency,
        onValueChange = { v ->
          if (v.length <= 20) viewModel.updateHomeDraft { it.copy(radioFrequency = v) }
        },
        label = { Text("FM Radio Station (optional)") },
        placeholder = { Text("e.g., 88.5 FM") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("home_radio_input"),
      )

      Column {
        Text("Evening Viewing Hours", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
              Triple(17, 21, "5 PM – 9 PM"),
              Triple(17, 22, "5 PM – 10 PM"),
              Triple(17, 23, "5 PM – 11 PM"),
              Triple(18, 22, "6 PM – 10 PM"),
            )
            .forEach { (start, end, label) ->
              FilterChip(
                selected = draft.startHour24 == start && draft.endHour24 == end,
                onClick = {
                  viewModel.updateHomeDraft { it.copy(startHour24 = start, endHour24 = end) }
                },
                label = { Text(label) },
              )
            }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Family Notes & Highlights", style = MaterialTheme.typography.titleSmall)
        FilledTonalButton(
          onClick = viewModel::polishHomeDescriptionWithAi,
          enabled = !isPolishingDesc && draft.title.trim().length >= 2,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(40.dp).testTag("ai_write_desc_btn"),
        ) {
          if (isPolishingDesc) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isPolishingDesc) "Writing..." else "Write with AI")
        }
      }

      OutlinedTextField(
        value = draft.description,
        onValueChange = { v ->
          if (v.length <= 400) viewModel.updateHomeDraft { it.copy(description = v) }
        },
        label = { Text("Description & Visitor Tips") },
        placeholder = { Text("Parking tips, best side to view, cocoa stand nights...") },
        minLines = 2,
        maxLines = 4,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().testTag("home_description_input"),
      )

      Text("What Visitors Can Expect", style = MaterialTheme.typography.titleSmall)
      OutlinedTextField(
        value = draft.whatToExpect,
        onValueChange = { v ->
          if (v.length <= 260) viewModel.updateHomeDraft { it.copy(whatToExpect = v) }
        },
        label = { Text("What to Expect Highlights (optional)") },
        placeholder = { Text("e.g., 20-min walk-through light tunnel, hot cocoa, giant inflatables") },
        minLines = 2,
        maxLines = 3,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("home_what_to_expect_input"),
      )

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "Curbside drive-by • keep driveways clear",
            "Street parking nearby • watch for walkers",
            "Free lot parking on-site",
            "Timed entry • arrive 15 min early",
          )
          .forEach { presetTip ->
            FilterChip(
              selected = draft.parkingTip == presetTip,
              onClick = { viewModel.updateHomeDraft { it.copy(parkingTip = presetTip) } },
              label = { Text(presetTip) },
            )
          }
      }

      OutlinedTextField(
        value = draft.parkingTip,
        onValueChange = { v ->
          if (v.length <= 160) viewModel.updateHomeDraft { it.copy(parkingTip = v) }
        },
        label = { Text("Parking & Crowd Tip (optional)") },
        placeholder = { Text("e.g., Best before 7 PM on weekends; dim headlights curbside") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().testTag("home_parking_tip_input"),
      )

      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Lights On Tonight", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = draft.activeTonight,
              onCheckedChange = { c -> viewModel.updateHomeDraft { it.copy(activeTonight = c) } },
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Kid-Friendly Yard", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = draft.kidFriendly,
              onCheckedChange = { c -> viewModel.updateHomeDraft { it.copy(kidFriendly = c) } },
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Walk-Through Sidewalk / Yard", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = draft.walkThrough,
              onCheckedChange = { c -> viewModel.updateHomeDraft { it.copy(walkThrough = c) } },
            )
          }
        }
      }

      // 1. Public Location Consent
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Location & Approach Privacy",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                  viewModel.updateHomeDraft {
                    it.copy(showLocationPublicly = !it.showLocationPublicly)
                  }
                }
                .padding(vertical = 4.dp)
                .testTag("agree_show_location_row"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = draft.showLocationPublicly,
              onCheckedChange = { checked ->
                viewModel.updateHomeDraft { it.copy(showLocationPublicly = checked) }
              },
              modifier = Modifier.testTag("agree_show_location_checkbox"),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "I agree to show my location publicly.",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text =
              if (draft.category == ListingCategory.DRIVE_BY_CHEER) {
                "Address and approach status stay hidden unless you check this box. For Drive-By Cheer spots, only pin displays clearly visible from the public street."
              } else {
                "Address and approach status stay hidden unless you check this box. Hosts can edit or remove their listing anytime."
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 3. Approach Options
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Approach Options (pick any)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          ApproachOption.entries.forEach { option ->
            val checked = option in draft.approachOptions
            val optionEnabled = option != ApproachOption.ACCEPTING_CAROLERS || canToggleCarolersInForm
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .alpha(if (optionEnabled) 1f else 0.55f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = optionEnabled) {
                    viewModel.updateHomeDraft { current ->
                      val next = current.approachOptions.toMutableSet()
                      if (option in next) next.remove(option) else next.add(option)
                      current.copy(approachOptions = next)
                    }
                  }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                enabled = optionEnabled,
                onCheckedChange = { isChecked ->
                  if (!optionEnabled) return@Checkbox
                  viewModel.updateHomeDraft { current ->
                    val next = current.approachOptions.toMutableSet()
                    if (isChecked) next.add(option) else next.remove(option)
                    current.copy(approachOptions = next)
                  }
                },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(text = option.label, style = MaterialTheme.typography.bodyMedium)
                  if (option == ApproachOption.ACCEPTING_CAROLERS) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                      imageVector = Icons.Default.NotificationsActive,
                      contentDescription = "Bell icon shown on map pin",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
                if (option.note != null) {
                  Text(
                    text = option.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
              }
            }
          }
          if (!canToggleCarolersInForm) {
            Text(
              text =
                "Accepting carolers can only be toggled by the homeowner or someone verified via live GPS at the exact location (within 75m).",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = verifyExactGpsForForm,
              enabled = !isGeocoding,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(44.dp).testTag("verify_caroler_gps_btn"),
            ) {
              Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Verify My GPS Here")
            }
          }
          if (ApproachOption.ACCEPTING_CAROLERS in draft.approachOptions) {
            Text(
              text = "Shown on listing & bell pin: \"Groups with an adult, please.\"",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      // 4. Day Badges
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Holiday Day Badges (pick one, both, or neither)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = draft.openChristmasEve,
              onClick = {
                viewModel.updateHomeDraft { it.copy(openChristmasEve = !it.openChristmasEve) }
              },
              label = { Text("🌙 Christmas Eve") },
            )
            FilterChip(
              selected = draft.openChristmasDay,
              onClick = {
                viewModel.updateHomeDraft { it.copy(openChristmasDay = !it.openChristmasDay) }
              },
              label = { Text("🎄 Christmas Day") },
            )
          }
        }
      }

      // 5. Community Tags
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Community Tags",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          CommunityTag.entries.forEach { tag ->
            val checked = tag in draft.communityTags
            val tagEnabled = tag != CommunityTag.CAROLERS_WELCOME || canToggleCarolersInForm
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .alpha(if (tagEnabled) 1f else 0.55f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = tagEnabled) {
                    viewModel.updateHomeDraft { current ->
                      val next = current.communityTags.toMutableSet()
                      if (tag in next) next.remove(tag) else next.add(tag)
                      current.copy(communityTags = next)
                    }
                  }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                enabled = tagEnabled,
                onCheckedChange = { isChecked ->
                  if (!tagEnabled) return@Checkbox
                  viewModel.updateHomeDraft { current ->
                    val next = current.communityTags.toMutableSet()
                    if (isChecked) next.add(tag) else next.remove(tag)
                    current.copy(communityTags = next)
                  }
                },
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = tag.label, style = MaterialTheme.typography.bodyMedium)
            }
          }
          if (!canToggleCarolersInForm) {
            Text(
              text =
                "Carolers Welcome is locked for Drive-By Cheers unless verified via live GPS at the exact spot.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Original wording and art only, no copyrighted characters or song lyrics.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // 6. Optional Note Field (max 140 characters)
      OutlinedTextField(
        value = draft.hostNote,
        onValueChange = { v ->
          if (v.length <= 140) viewModel.updateHomeDraft { it.copy(hostNote = v) }
        },
        label = { Text("Short Note to Visitors (optional, max 140 chars)") },
        placeholder = { Text("e.g., Pantry shelf by mailbox, original hand-painted cutouts") },
        supportingText = {
          Text("${draft.hostNote.length}/140 • Original wording & art only")
        },
        minLines = 2,
        maxLines = 3,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = Modifier.fillMaxWidth().testTag("home_host_note_input"),
      )

      // Structure-Only: Featured Listing Preview (No Payments)
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
              text = "Featured Listing (Preview • Coming Soon)",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Structure only — no payment required or collected.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = draft.featuredRequested,
            onCheckedChange = { c -> viewModel.updateHomeDraft { it.copy(featuredRequested = c) } },
          )
        }
      }

      // Photo Picker (Zero-Permission Android Photo Picker — uploaded to Firestore for all families)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp))) {
          if (draft.pickedPhotoUri != null) {
            AsyncImage(
              model = draft.pickedPhotoUri,
              contentDescription = "Selected home lights photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            val res =
              when (draft.photoPreset) {
                PhotoPreset.MUSIC -> R.drawable.img_house_music
                PhotoPreset.CLASSIC -> R.drawable.img_house_classic
                PhotoPreset.WONDERLAND -> R.drawable.img_house_wonderland
                PhotoPreset.NONE -> R.drawable.img_festive_hero_1796662867386
              }
            Image(
              painter = painterResource(id = res),
              contentDescription = "Preview holiday style photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_photo_btn"),
          ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              if (draft.pickedPhotoUri != null) "Change Photo" else "Attach Home Photo"
            )
          }
          Text(
            text = "Safety rule: No photos of children. Street View is attached only if location is public.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            "Hosts are responsible for following local laws and rules for any food or goods they share or sell.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(12.dp),
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (draft.editingId != null) {
          OutlinedButton(
            onClick = viewModel::resetHomeDraft,
            modifier = Modifier.height(52.dp),
          ) {
            Text("Cancel Edit")
          }
        }
        Button(
          onClick = { viewModel.submitHomeDraft(context) { onSavedSuccess() } },
          enabled = !isSaving,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f).height(52.dp).testTag("submit_home_btn"),
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              if (draft.editingId != null) "Update Spot" else "Publish Spot to TwinkleMap"
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize(),
  ) {
    if (isWideScreen) {
      Row(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 1120.dp)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
      ) {
        mapPinPicker(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
        formFields(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
      }
    } else {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = if (draft.editingId != null) "Edit Spot Details" else "Add Lights or Holiday Event",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        mapPinPicker(Modifier.fillMaxWidth())
        formFields(Modifier.fillMaxWidth())
      }
    }
  }
}

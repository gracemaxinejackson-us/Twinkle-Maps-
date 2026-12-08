package com.example.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LightDisplay
import com.example.routing.MapPoint
import com.example.routing.OptimizedRouteResult
import com.example.routing.RouteOrigin
import com.example.routing.RouteOptimizer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutePlannerPanel(
  optimizedRoute: OptimizedRouteResult?,
  selectedStopIds: List<String>,
  isComputingRoute: Boolean,
  autoOptimize: Boolean,
  roundTrip: Boolean,
  useCurrentLocationStart: Boolean,
  currentLocation: MapPoint?,
  dwellMinutes: Int,
  departureHour24: Double,
  driveModeActive: Boolean,
  visitedStopIds: Set<String>,
  onToggleAutoOptimize: (Boolean) -> Unit,
  onToggleRoundTrip: (Boolean) -> Unit,
  onRequestLocationOrigin: (Boolean) -> Unit,
  onDwellMinutesChange: (Int) -> Unit,
  onDepartureHourChange: (Double) -> Unit,
  onMoveStop: (Int, Int) -> Unit,
  onRemoveStop: (String) -> Unit,
  onClearAll: () -> Unit,
  onQuickTour: () -> Unit,
  onSaveRoute: (String) -> Unit,
  onSetDriveMode: (Boolean) -> Unit,
  onToggleStopVisited: (String) -> Unit,
  onFocusStopOnMap: (LightDisplay) -> Unit,
  currentUserId: String = "",
  isGuest: Boolean = false,
  onRequireSignIn: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showSaveDialog by remember { mutableStateOf(false) }
  var routeNameInput by remember { mutableStateOf("") }
  var showSponsoredInfoDialog by remember { mutableStateOf(false) }

  if (showSponsoredInfoDialog) {
    AlertDialog(
      onDismissRequest = { showSponsoredInfoDialog = false },
      title = { Text("Sponsored Route Slot (Preview)") },
      text = {
        Text(
          "This slot is reserved in the layout for future curated community routes. No paid sponsorships, ads, or payments are active."
        )
      },
      confirmButton = {
        TextButton(onClick = { showSponsoredInfoDialog = false }) { Text("Got it") }
      },
    )
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      title = { Text("Save Evening Route") },
      text = {
        Column {
          Text(
            "Give this ${optimizedRoute?.orderedStops?.size ?: 0}-stop holiday tour a name to save it for future drives.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(12.dp))
          OutlinedTextField(
            value = routeNameInput,
            onValueChange = { if (it.length <= 80) routeNameInput = it },
            label = { Text("Route Name") },
            placeholder = { Text("e.g., Friday Cocoa Cruise") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("save_route_name_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSaveRoute(routeNameInput)
            routeNameInput = ""
            showSaveDialog = false
          },
          enabled = routeNameInput.trim().length >= 2,
          modifier = Modifier.testTag("confirm_save_route_btn"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (selectedStopIds.isEmpty()) {
    Box(
      modifier = modifier.fillMaxSize().padding(20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier =
              Modifier.size(58.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.Route,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(30.dp),
            )
          }
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = "Build an Evening Light Route",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text =
              "Tap light displays on the map (or turn on Multi-Select Mode) to add houses. TwinkleMap automatically calculates the shortest sequential driving order.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(18.dp))
          Button(
            onClick = onQuickTour,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quick_tour_button"),
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Try Quick 4-Stop Tour")
          }
        }
      }
    }
    return
  }

  if (driveModeActive && optimizedRoute != null) {
    EveningDriveModePanel(
      route = optimizedRoute,
      currentUserId = currentUserId,
      visitedStopIds = visitedStopIds,
      onToggleVisited = onToggleStopVisited,
      onExitDriveMode = { onSetDriveMode(false) },
      onFocusStop = onFocusStopOnMap,
      modifier = modifier,
    )
    return
  }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(6.dp))
      if (isComputingRoute) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
      }

      if (optimizedRoute != null) {
        RouteSummaryCard(
          route = optimizedRoute,
          onClearAll = onClearAll,
          onLaunchDriveMode = { onSetDriveMode(true) },
          onSaveClick = {
            if (isGuest) {
              onRequireSignIn("Sign in with Google to save routes to My Lights.")
            } else {
              showSaveDialog = true
            }
          },
          onShareClick = {
            ShareHelper.shareOptimizedRoute(context, optimizedRoute, currentUserId)
          },
          onLaunchGoogleMaps = {
            val publicStops = optimizedRoute.orderedStops.filter { it.isLocationPublicFor(currentUserId) }
            val origin =
              if (useCurrentLocationStart && currentLocation != null) {
                RouteOrigin.CurrentLocation(currentLocation)
              } else {
                RouteOrigin.BestStartingStop
              }
            val uri =
              RouteOptimizer.buildGoogleMapsDirectionsUri(
                origin = origin,
                orderedStops = publicStops,
                roundTrip = roundTrip,
              )
            if (uri != null) {
              context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }
          },
        )
      }
    }

    item {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
          ),
        onClick = { showSponsoredInfoDialog = true },
        modifier = Modifier.fillMaxWidth().testTag("sponsored_route_slot_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.StarOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Sponsored Route Slot • Structure Only",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = "Reserved placement for local holiday routes (no payments active)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            )
          }
        }
      }
    }

    if (optimizedRoute != null && optimizedRoute.warnings.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Schedule Heads-Up",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
            optimizedRoute.warnings.forEach { warn ->
              Text(
                text = "• $warn",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }
          }
        }
      }
    }

    item {
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Route Optimizer Settings",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Auto-Optimize Stop Order", style = MaterialTheme.typography.bodyMedium)
              Text(
                "Calculates the shortest sequential driving path",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = autoOptimize,
              onCheckedChange = onToggleAutoOptimize,
              modifier = Modifier.testTag("switch_auto_optimize"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Round-Trip Loop", style = MaterialTheme.typography.bodyMedium)
              Text(
                "Return to starting point after the final house",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = roundTrip,
              onCheckedChange = onToggleRoundTrip,
              modifier = Modifier.testTag("switch_round_trip"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Start From My Location", style = MaterialTheme.typography.bodyMedium)
              Text(
                if (currentLocation != null && useCurrentLocationStart) "Using current GPS location"
                else "Starts from optimal first display",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = useCurrentLocationStart,
              onCheckedChange = onRequestLocationOrigin,
              modifier = Modifier.testTag("switch_gps_origin"),
            )
          }

          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("Viewing Time per Stop", style = MaterialTheme.typography.bodyMedium)
              Text(
                "$dwellMinutes min",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = dwellMinutes.toFloat(),
              onValueChange = { onDwellMinutesChange(it.roundToInt()) },
              valueRange = 3f..20f,
              steps = 16,
            )
          }

          Column {
            Text("Evening Departure Time", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(17.5 to "5:30 PM", 18.5 to "6:30 PM", 19.5 to "7:30 PM", 20.5 to "8:30 PM")
                .forEach { (hour, label) ->
                  FilterChip(
                    selected = kotlin.math.abs(departureHour24 - hour) < 0.2,
                    onClick = { onDepartureHourChange(hour) },
                    label = { Text(label) },
                  )
                }
            }
          }
        }
      }
    }

    item {
      Text(
        text = "Sequential Stops (${optimizedRoute?.orderedStops?.size ?: selectedStopIds.size})",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    val orderedStops = optimizedRoute?.orderedStops.orEmpty()
    val legs = optimizedRoute?.legs.orEmpty()

    itemsIndexed(orderedStops, key = { _, item -> item.id }) { index, stop ->
      val leg = legs.getOrNull(index)
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        onClick = { onFocusStopOnMap(stop) },
        modifier = Modifier.fillMaxWidth().testTag("route_stop_row_${stop.id}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier.size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "${index + 1}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stop.title,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stop.visibleAddressFor(currentUserId),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (leg != null) {
              val legText =
                if (leg.distanceMiles > 0.0) {
                  "Drive ${leg.distanceMiles} mi (${leg.driveMinutes} min) • ETA ${leg.arrivalTimeLabel}"
                } else {
                  "Start here • ${leg.arrivalTimeLabel}"
                }
              Text(
                text = legText,
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (leg.arrivesAfterLightsOut) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.secondary,
              )
            }
            if (!stop.radioFrequency.isNullOrBlank()) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.Radio,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "Tune ${stop.radioFrequency}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
              IconButton(
                onClick = { onMoveStop(index, index - 1) },
                enabled = index > 0,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.ArrowUpward,
                  contentDescription = "Move stop up",
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onMoveStop(index, index + 1) },
                enabled = index < orderedStops.lastIndex,
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.ArrowDownward,
                  contentDescription = "Move stop down",
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onRemoveStop(stop.id) },
                modifier = Modifier.size(40.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "Remove stop",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(24.dp)) }
  }
}

@Composable
private fun RouteSummaryCard(
  route: OptimizedRouteResult,
  onClearAll: () -> Unit,
  onLaunchDriveMode: () -> Unit,
  onSaveClick: () -> Unit,
  onShareClick: () -> Unit,
  onLaunchGoogleMaps: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    modifier = Modifier.fillMaxWidth().testTag("route_summary_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
        ) {
          Text(
            text = route.algorithmLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        IconButton(onClick = onClearAll, modifier = Modifier.size(40.dp)) {
          Icon(
            imageVector = Icons.Default.DeleteSweep,
            contentDescription = "Clear route stops",
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        SummaryStat("${route.orderedStops.size}", "Stops")
        SummaryStat("${route.totalDistanceMiles} mi", "Drive Distance")
        SummaryStat("${route.totalDriveMinutes} min", "Driving")
        SummaryStat("${route.totalTourMinutes} min", "Total Tour")
      }

      if (route.distanceSavedMiles >= 0.1 || route.minutesSaved > 0) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              "Optimized route saves ${route.distanceSavedMiles} mi (${route.minutesSaved} min) compared to selection order",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onLaunchDriveMode,
          enabled = route.orderedStops.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("start_drive_mode_btn"),
        ) {
          Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Drive Mode")
        }

        FilledTonalButton(
          onClick = onLaunchGoogleMaps,
          enabled = route.orderedStops.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("open_google_maps_btn"),
        ) {
          Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Navigate")
        }

        FilledTonalButton(
          onClick = onSaveClick,
          enabled = route.orderedStops.size >= 2,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(48.dp).testTag("save_route_btn"),
        ) {
          Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Route")
        }

        FilledTonalButton(
          onClick = onShareClick,
          enabled = route.orderedStops.isNotEmpty(),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(48.dp).testTag("share_route_btn"),
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share Route")
        }
      }
    }
  }
}

@Composable
private fun SummaryStat(value: String, label: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
    )
  }
}

@Composable
private fun EveningDriveModePanel(
  route: OptimizedRouteResult,
  currentUserId: String,
  visitedStopIds: Set<String>,
  onToggleVisited: (String) -> Unit,
  onExitDriveMode: () -> Unit,
  onFocusStop: (LightDisplay) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val nextUnvisited = route.orderedStops.firstOrNull { it.id !in visitedStopIds }
  val visitedCount = route.orderedStops.count { it.id in visitedStopIds }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.DirectionsCar, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Evening Co-Pilot ($visitedCount/${route.orderedStops.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            TextButton(onClick = onExitDriveMode) { Text("Exit") }
          }

          if (nextUnvisited != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Next Up: ${nextUnvisited.title}",
              style = MaterialTheme.typography.headlineSmall,
            )
            Text(
              text = nextUnvisited.visibleAddressFor(currentUserId),
              style = MaterialTheme.typography.bodySmall,
            )
            val nextPublic = nextUnvisited.isLocationPublicFor(currentUserId)
            val nextExpect = remember(nextUnvisited.id, nextPublic) {
              nextUnvisited.buildExpectationInfo(includeLocationAndApproach = nextPublic)
            }
            Text(
              text = "${nextExpect.viewingFormat} • ${nextExpect.parkingAndCrowds}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 4.dp),
            )
            if (!nextUnvisited.radioFrequency.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(6.dp))
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
              ) {
                Text(
                  text = "Tune Car Radio to ${nextUnvisited.radioFrequency}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { onToggleVisited(nextUnvisited.id) },
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mark Visited")
              }
              OutlinedButton(
                onClick = {
                  if (!nextPublic) return@OutlinedButton
                  val uri =
                    android.net.Uri.parse(
                      "google.navigation:q=${nextUnvisited.latitude},${nextUnvisited.longitude}"
                    )
                  val intent = Intent(Intent.ACTION_VIEW, uri)
                  if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                  } else {
                    val webUri =
                      android.net.Uri.parse(
                        "https://www.google.com/maps/dir/?api=1&destination=${nextUnvisited.latitude},${nextUnvisited.longitude}"
                      )
                    context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                  }
                },
                enabled = nextPublic,
                modifier = Modifier.height(48.dp),
              ) {
                Icon(Icons.Default.MyLocation, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Go")
              }
            }
          } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Tour Complete! Hope your family had a magical evening!",
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      }
    }

    itemsIndexed(route.orderedStops, key = { _, stop -> stop.id }) { idx, stop ->
      val visited = stop.id in visitedStopIds
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        onClick = { onFocusStop(stop) },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { onToggleVisited(stop.id) },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector =
                if (visited) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
              contentDescription = if (visited) "Visited" else "Mark visited",
              tint =
                if (visited) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primary,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${idx + 1}. ${stop.title}",
              style = MaterialTheme.typography.titleSmall,
              textDecoration = if (visited) TextDecoration.LineThrough else null,
            )
            Text(
              text = stop.visibleAddressFor(currentUserId),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

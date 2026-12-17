package com.example.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LightDisplay
import com.example.model.SavedRoute
import com.example.routing.RouteOrigin
import com.example.routing.RouteOptimizer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun SavedAndMyHomesScreen(
  viewModel: TwinkleViewModel,
  isWideScreen: Boolean,
  onEditHome: (LightDisplay) -> Unit,
  onAddNewHome: () -> Unit,
  onLoadSavedRoute: (SavedRoute) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val myDisplaysState by viewModel.myDisplaysState.collectAsStateWithLifecycle()
  val savedRoutesState by viewModel.savedRoutesState.collectAsStateWithLifecycle()
  val allDisplays by viewModel.allDisplays.collectAsStateWithLifecycle()
  val blockedIds by viewModel.blockedDisplayIds.collectAsStateWithLifecycle()

  var showSupportDialog by remember { mutableStateOf(false) }

  if (showSupportDialog) {
    AlertDialog(
      onDismissRequest = { showSupportDialog = false },
      title = { Text("Support the Map (Structure Only)") },
      text = {
        Text(
          "Community tips are not enabled yet. This button is a layout preview only — TwinkleMap is free to use with no payments or ads."
        )
      },
      confirmButton = {
        TextButton(onClick = { showSupportDialog = false }) { Text("Close") }
      },
    )
  }

  val isGuest = viewModel.isGuest
  val user = Firebase.auth.currentUser
  val displayName = if (isGuest) "Guest Explorer" else (user?.displayName ?: "Twinkle Family")
  val email =
    if (isGuest) "Browse-only mode • Sign in to add, edit, or save" else user?.email.orEmpty()

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.widthIn(max = 920.dp).fillMaxSize(),
    ) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              if (email.isNotEmpty()) {
                Text(
                  text = email,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (isGuest) {
              Button(
                onClick = {
                  viewModel.requestGuestSignInPrompt(
                    "Sign in with Google to add displays, upload photos, or save routes."
                  )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("guest_sign_in_button"),
              ) {
                Text("Sign in")
              }
            } else {
              OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("sign_out_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign out")
              }
            }
          }
        }
      }

      item {
        val sharedUrl = ShareHelper.getSharedAppUrl(context)
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          modifier = Modifier.fillMaxWidth().testTag("share_app_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Share TwinkleMap",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text =
                "Sharing free Christmas lights across Jacksonville, major U.S. cities, Canada, and Ontario? Send friends the TwinkleMap link so they can browse spots and build a route.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = sharedUrl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              FilledTonalButton(
                onClick = {
                  ShareHelper.copyAppLink(context)
                  viewModel.showSnackbar("App link copied to clipboard!")
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("copy_app_link_btn"),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Link")
              }
              Button(
                onClick = {
                  if (!ShareHelper.shareTwinkleMapApp(context)) {
                    viewModel.showSnackbar("Invite & link copied to clipboard!")
                  }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("share_app_btn"),
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share App")
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
          modifier = Modifier.fillMaxWidth().testTag("support_map_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Support the Map (Preview)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Tip slot structure only — no payments active",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
              onClick = { showSupportDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("support_map_btn"),
            ) {
              Icon(
                imageVector = Icons.Default.FavoriteBorder,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Support the Map")
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "My Registered Homes",
            style = MaterialTheme.typography.headlineSmall,
          )
          FilledTonalButton(
            onClick = {
              if (isGuest) {
                viewModel.requestGuestSignInPrompt("Sign in with Google to register a home display.")
              } else {
                onAddNewHome()
              }
            },
            modifier = Modifier.height(48.dp).testTag("my_homes_add_btn"),
          ) {
            Icon(Icons.Default.AddHome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Register Home")
          }
        }
      }

      when (val state = myDisplaysState) {
        UiState.Loading -> {
          item { CircularProgressIndicator(modifier = Modifier.padding(12.dp)) }
        }
        is UiState.Error -> {
          item {
            Text(
              text = state.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          if (state.data.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text =
                    if (isGuest) {
                      "Sign in with Google to register, edit, or manage your own Christmas light display."
                    } else {
                      "You haven't registered your home yet. Tap Register Home to pin your Christmas lights on the family map!"
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(state.data, key = { it.id }) { home ->
              Card(
                shape = RoundedCornerShape(18.dp),
                colors =
                  CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth().testTag("my_home_card_${home.id}"),
              ) {
                Column(modifier = Modifier.padding(16.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(home.title, style = MaterialTheme.typography.titleMedium)
                      Text(
                        "${home.neighborhood} • ${home.addressLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Row {
                      IconButton(
                        onClick = { onEditHome(home) },
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit home display")
                      }
                      IconButton(
                        onClick = { viewModel.deleteMyDisplay(home.id) },
                        modifier = Modifier.size(48.dp),
                      ) {
                        Icon(
                          Icons.Default.Delete,
                          contentDescription = "Delete home display",
                          tint = MaterialTheme.colorScheme.tertiary,
                        )
                      }
                    }
                  }

                  Spacer(modifier = Modifier.height(8.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = if (home.activeTonight) "Lights are ON tonight" else "Paused tonight",
                      style = MaterialTheme.typography.bodyMedium,
                      color =
                        if (home.activeTonight) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Switch(
                      checked = home.activeTonight,
                      onCheckedChange = { active -> viewModel.toggleActiveTonight(home.id, active) },
                    )
                  }
                }
              }
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Saved Evening Routes",
          style = MaterialTheme.typography.headlineSmall,
        )
      }

      when (val routeState = savedRoutesState) {
        UiState.Loading -> {
          item { CircularProgressIndicator(modifier = Modifier.padding(12.dp)) }
        }
        is UiState.Error -> {
          item {
            Text(
              text = routeState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          if (routeState.data.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text =
                    if (isGuest) {
                      "Sign in with Google to save evening routes across visits. Guests can still build and navigate routes on the Explore and Route tabs!"
                    } else {
                      "No saved routes yet. Select 2 or more displays on the map and save your optimized driving tour!"
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(routeState.data, key = { it.id }) { route ->
              Card(
                shape = RoundedCornerShape(18.dp),
                colors =
                  CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth().testTag("saved_route_card_${route.id}"),
              ) {
                Column(modifier = Modifier.padding(16.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(route.name, style = MaterialTheme.typography.titleMedium)
                      Text(
                        "${route.stopIds.size} stops • ${route.totalDistanceMiles} mi • ${route.totalDriveMinutes} min drive" +
                          if (route.roundTrip) " • Loop" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                      )
                    }
                    IconButton(
                      onClick = { viewModel.deleteSavedRoute(route.id) },
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete saved route",
                        tint = MaterialTheme.colorScheme.tertiary,
                      )
                    }
                  }

                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = route.stopTitles.joinToString(" → "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )

                  Spacer(modifier = Modifier.height(12.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                      onClick = { onLoadSavedRoute(route) },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                      Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Open on Map")
                    }
                    FilledTonalButton(
                      onClick = {
                        val byId = allDisplays.associateBy { it.id }
                        val stops = route.stopIds.mapNotNull { byId[it] }
                        val uri =
                          RouteOptimizer.buildGoogleMapsDirectionsUri(
                            origin = RouteOrigin.BestStartingStop,
                            orderedStops = stops,
                            roundTrip = route.roundTrip,
                          )
                        if (uri != null) {
                          context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                      },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.height(48.dp),
                    ) {
                      Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Drive")
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (blockedIds.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Hidden from Map (${blockedIds.size})",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        items(blockedIds.toList(), key = { "blocked_$it" }) { blockedId ->
          val title = allDisplays.firstOrNull { it.id == blockedId }?.title ?: blockedId
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = { viewModel.unblockDisplay(blockedId) },
                modifier = Modifier.height(48.dp).testTag("unblock_btn_$blockedId"),
              ) {
                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Show on Map")
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(24.dp)) }
    }
  }
}

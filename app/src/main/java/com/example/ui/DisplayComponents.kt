package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AdmissionType
import com.example.model.DisplayPhoto
import com.example.model.LightDisplay
import com.example.model.ListingCategory
import com.example.model.PhotoPreset
import java.io.File
import java.util.Locale

@Composable
fun DisplayPhotoBanner(
  display: LightDisplay,
  latestCommunityPhoto: DisplayPhoto? = null,
  modifier: Modifier = Modifier,
) {
  val communityBytes = remember(latestCommunityPhoto?.id, latestCommunityPhoto?.imageBase64) {
    latestCommunityPhoto?.decodedBytes
  }
  val localPath = display.localPhotoUri
  val fallbackRes =
    when (display.resolvedPhotoPreset) {
      PhotoPreset.MUSIC -> R.drawable.img_house_music
      PhotoPreset.CLASSIC -> R.drawable.img_house_classic
      PhotoPreset.WONDERLAND -> R.drawable.img_house_wonderland
      PhotoPreset.NONE -> R.drawable.img_festive_hero_1796662867386
    }
  when {
    communityBytes != null -> {
      AsyncImage(
        model = communityBytes,
        contentDescription = "${display.title} community photo",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
    !localPath.isNullOrBlank() && File(localPath).exists() -> {
      AsyncImage(
        model = File(localPath),
        contentDescription = "${display.title} photo",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
    else -> {
      Image(
        painter = painterResource(id = fallbackRes),
        contentDescription = "${display.title} holiday display",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayCard(
  display: LightDisplay,
  routeOrderNumber: Int?,
  isFavorite: Boolean,
  onCardClick: () -> Unit,
  onToggleRoute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onCheer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val expectation = remember(display) { display.buildExpectationInfo() }
  Card(
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (routeOrderNumber != null) MaterialTheme.colorScheme.surfaceContainerHigh
          else MaterialTheme.colorScheme.surfaceVariant
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onCardClick)
        .testTag("display_card_${display.id}"),
  ) {
    Column {
      Box(modifier = Modifier.fillMaxWidth().height(126.dp)) {
        DisplayPhotoBanner(
          display = display,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(listOf(Color(0x220B1324), Color(0xCC0B1324)))
              )
        )

        Row(
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color =
              if (display.activeTonight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
              else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
          ) {
            Text(
              text = if (display.activeTonight) "Open Tonight" else "Paused Tonight",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (display.activeTonight) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }

          val admissionPillColor =
            when (display.resolvedAdmission) {
              AdmissionType.PAID -> Color(0xFF7B2CBF).copy(alpha = 0.92f)
              AdmissionType.DONATION -> Color(0xFF1D6F5F).copy(alpha = 0.92f)
              AdmissionType.FREE -> Color(0xFF2B6CB0).copy(alpha = 0.90f)
            }
          val admissionText =
            display.ticketPriceLabel?.takeIf { it.isNotBlank() } ?: display.resolvedAdmission.label
          Surface(
            shape = RoundedCornerShape(50),
            color = admissionPillColor,
          ) {
            Text(
              text = admissionText,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Row(
          modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (routeOrderNumber != null) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(30.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "#$routeOrderNumber",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
            Spacer(modifier = Modifier.width(4.dp))
          }
          IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.size(48.dp).testTag("fav_btn_${display.id}"),
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
              contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
              tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else Color.White,
            )
          }
        }

        Column(
          modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
          Text(
            text = display.title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${display.neighborhood} • ${display.addressLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFDCE6F5),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Column(modifier = Modifier.padding(14.dp)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FeaturePill(
            icon =
              if (display.resolvedCategory != ListingCategory.NEIGHBORHOOD_HOME)
                Icons.Default.Celebration
              else null,
            text = display.resolvedCategory.shortLabel,
          )
          FeaturePill(icon = null, text = display.displayStyle.shortLabel)
          FeaturePill(icon = Icons.Default.Schedule, text = display.viewingHours)
          if (!display.radioFrequency.isNullOrBlank()) {
            FeaturePill(icon = Icons.Default.Radio, text = display.radioFrequency)
          }
          if (display.walkThrough) {
            FeaturePill(icon = Icons.AutoMirrored.Filled.DirectionsWalk, text = "Walk-Through")
          }
        }

        if (display.description.isNotBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = display.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "What to Expect • ${expectation.viewingFormat}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = expectation.estimatedDuration,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            Text(
              text = expectation.highlights,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onCheer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp).testTag("cheer_btn_${display.id}"),
          ) {
            Icon(
              imageVector = Icons.Default.LocalFireDepartment,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "${display.cheerCount} Cheers", style = MaterialTheme.typography.labelMedium)
          }

          Spacer(modifier = Modifier.width(10.dp))

          if (routeOrderNumber != null) {
            FilledTonalButton(
              onClick = onToggleRoute,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(48.dp).testTag("route_toggle_${display.id}"),
            ) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("In Route #$routeOrderNumber", style = MaterialTheme.typography.labelLarge)
            }
          } else {
            Button(
              onClick = onToggleRoute,
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.height(48.dp).testTag("route_toggle_${display.id}"),
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Add Stop", style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FeaturePill(
  icon: androidx.compose.ui.graphics.vector.ImageVector?,
  text: String,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayDetailSheetContent(
  display: LightDisplay,
  photos: List<DisplayPhoto>,
  currentUserId: String,
  isGuest: Boolean = false,
  isUploadingPhoto: Boolean,
  routeOrderNumber: Int?,
  isFavorite: Boolean,
  onUploadPhoto: (Uri, String) -> Unit,
  onDeletePhoto: (String) -> Unit,
  onToggleRoute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onCheer: () -> Unit,
  onRequireSignIn: (String) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val expectation = remember(display) { display.buildExpectationInfo() }
  val streetViewUrl =
    remember(display.latitude, display.longitude) {
      String.format(
        Locale.US,
        "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=%.6f,%.6f",
        display.latitude,
        display.longitude,
      )
    }
  var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var captionDraft by remember { mutableStateOf("") }
  var previewPhoto by remember { mutableStateOf<DisplayPhoto?>(null) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        pendingPhotoUri = uri
        captionDraft = ""
      }
    }

  val uriToConfirm = pendingPhotoUri
  if (uriToConfirm != null) {
    AlertDialog(
      onDismissRequest = { pendingPhotoUri = null },
      title = { Text("Upload Photo to Address") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          AsyncImage(
            model = uriToConfirm,
            contentDescription = "Selected photo preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp)),
          )
          OutlinedTextField(
            value = captionDraft,
            onValueChange = { if (it.length <= 120) captionDraft = it },
            label = { Text("Photo Caption (optional)") },
            placeholder = { Text("e.g., Amazing snowflake light show!") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("photo_caption_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUploadPhoto(uriToConfirm, captionDraft)
            pendingPhotoUri = null
            captionDraft = ""
          },
          modifier = Modifier.testTag("confirm_upload_photo_btn"),
        ) {
          Text("Upload Photo")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancel") }
      },
    )
  }

  val viewingPhoto = previewPhoto
  if (viewingPhoto != null) {
    val bytes = remember(viewingPhoto.id, viewingPhoto.imageBase64) { viewingPhoto.decodedBytes }
    val canDelete =
      viewingPhoto.uploaderId == currentUserId || display.ownerId == currentUserId
    Dialog(onDismissRequest = { previewPhoto = null }) {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Box(modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(16.dp))) {
            if (bytes != null) {
              AsyncImage(
                model = bytes,
                contentDescription = viewingPhoto.caption.ifBlank { display.title },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
            IconButton(
              onClick = { previewPhoto = null },
              modifier =
                Modifier.align(Alignment.TopEnd)
                  .padding(6.dp)
                  .background(Color(0x990B1324), CircleShape),
            ) {
              Icon(Icons.Default.Close, contentDescription = "Close photo", tint = Color.White)
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          if (viewingPhoto.caption.isNotBlank()) {
            Text(text = viewingPhoto.caption, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(4.dp))
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Shared by ${viewingPhoto.uploaderName}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canDelete) {
              TextButton(
                onClick = {
                  onDeletePhoto(viewingPhoto.id)
                  previewPhoto = null
                }
              ) {
                Icon(
                  Icons.Default.Delete,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Remove", color = MaterialTheme.colorScheme.tertiary)
              }
            }
          }
        }
      }
    }
  }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp)
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().height(175.dp).clip(RoundedCornerShape(20.dp))
    ) {
      DisplayPhotoBanner(
        display = display,
        latestCommunityPhoto = photos.firstOrNull(),
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B1324))))
      )
      IconButton(
        onClick = onDismiss,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(10.dp)
            .size(48.dp)
            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            .testTag("detail_top_close_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Close location details",
          tint = MaterialTheme.colorScheme.onTertiary,
        )
      }

      Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
        Text(
          text = display.title,
          style = MaterialTheme.typography.headlineSmall,
          color = Color.White,
        )
        Text(
          text = "${display.neighborhood} • ${display.addressLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFE0E8F5),
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FeaturePill(icon = Icons.Default.Celebration, text = display.resolvedCategory.label)
      FeaturePill(
        icon = Icons.Default.ConfirmationNumber,
        text = display.ticketPriceLabel?.takeIf { it.isNotBlank() } ?: display.resolvedAdmission.label,
      )
      FeaturePill(icon = Icons.Default.MusicNote, text = display.displayStyle.label)
      FeaturePill(icon = Icons.Default.Schedule, text = display.viewingHours)
      if (!display.radioFrequency.isNullOrBlank()) {
        FeaturePill(icon = Icons.Default.Radio, text = "Tune ${display.radioFrequency}")
      }
      if (display.kidFriendly) {
        FeaturePill(icon = Icons.Default.ChildCare, text = "Kid-Friendly")
      }
      if (display.walkThrough) {
        FeaturePill(icon = Icons.AutoMirrored.Filled.DirectionsWalk, text = "Walk-Through")
      }
    }

    if (display.description.isNotBlank()) {
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = display.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // What to Expect Card
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      modifier = Modifier.fillMaxWidth().testTag("what_to_expect_card"),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "What to Expect",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = expectation.estimatedDuration,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        ExpectationRow(
          icon =
            if (display.walkThrough) Icons.AutoMirrored.Filled.DirectionsWalk
            else Icons.Default.DirectionsCar,
          label = "Viewing Format",
          detail = expectation.viewingFormat,
        )

        ExpectationRow(
          icon = Icons.Default.Celebration,
          label = "Highlights",
          detail = expectation.highlights,
        )

        ExpectationRow(
          icon = Icons.Default.LocalParking,
          label = "Parking & Timing",
          detail = expectation.parkingAndCrowds,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          expectation.familyTips.forEach { tip ->
            FeaturePill(icon = null, text = tip)
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Address & Google Maps Photos Gallery + Upload Trigger
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(
          imageVector = Icons.Default.PhotoLibrary,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (photos.isEmpty()) "Location Photos" else "Location Photos (${photos.size})",
          style = MaterialTheme.typography.titleSmall,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = { openExternalUrl(context, streetViewUrl) },
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          modifier = Modifier.height(42.dp).testTag("open_street_view_btn"),
        ) {
          Icon(Icons.Default.Streetview, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Street View", style = MaterialTheme.typography.labelMedium)
        }

        FilledTonalButton(
          onClick = {
            if (isGuest) {
              onRequireSignIn("Sign in with Google to upload photos or reviews.")
            } else {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
          },
          enabled = !isUploadingPhoto,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
          modifier = Modifier.height(42.dp).testTag("upload_address_photo_btn"),
        ) {
          if (isUploadingPhoto) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isUploadingPhoto) "Uploading..." else "Add Photo")
        }
      }
    }

    if (photos.isEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            if (isGuest) {
              "Tap Street View above to preview this location on Google Maps. Sign in with Google to upload photos, cheer spots, or save favorites."
            } else {
              "Tap Street View above to preview this location on Google Maps, or upload a nighttime lights photo to help families!"
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(12.dp),
        )
      }
    } else {
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(end = 6.dp),
      ) {
        items(photos, key = { it.id }) { photo ->
          val bytes = remember(photo.id, photo.imageBase64) { photo.decodedBytes }
          Card(
            shape = RoundedCornerShape(14.dp),
            onClick = { previewPhoto = photo },
            modifier = Modifier.width(120.dp).height(94.dp).testTag("address_photo_${photo.id}"),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              if (bytes != null) {
                AsyncImage(
                  model = bytes,
                  contentDescription = photo.caption.ifBlank { "Uploaded display photo" },
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              if (photo.caption.isNotBlank()) {
                Box(
                  modifier =
                    Modifier.fillMaxWidth()
                      .align(Alignment.BottomCenter)
                      .background(Color(0x990B1324))
                      .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                  Text(
                    text = photo.caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onToggleRoute,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_toggle_route"),
      ) {
        Icon(
          imageVector = if (routeOrderNumber != null) Icons.Default.Check else Icons.Default.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text =
            if (routeOrderNumber != null) "Stop #$routeOrderNumber (Remove)"
            else "Add to Evening Route",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      FilledTonalButton(
        onClick = {
          val uri =
            Uri.parse(
              "https://www.google.com/maps/dir/?api=1&destination=${display.latitude},${display.longitude}&travelmode=driving"
            )
          context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.height(48.dp).testTag("detail_directions_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Directions,
          contentDescription = "Navigate in Google Maps",
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Navigate")
      }
    }

    val bookingLink = display.safeBookingUrl
    if (bookingLink != null) {
      Spacer(modifier = Modifier.height(10.dp))
      FilledTonalButton(
        onClick = {
          val uri = Uri.parse(bookingLink)
          if (uri.scheme == "https") {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_booking_btn"),
      ) {
        Icon(Icons.Default.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          if (display.isPaidEvent) "Tickets & Event Info" else "Reservations & Event Info"
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = onCheer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(Icons.Default.LocalFireDepartment, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Cheer (${display.cheerCount})")
      }
      OutlinedButton(
        onClick = onToggleFavorite,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
          contentDescription = null,
          tint =
            if (isFavorite) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(if (isFavorite) "Saved" else "Favorite")
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FilledTonalButton(
        onClick = { ShareHelper.shareDisplay(context, display) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_share_btn"),
      ) {
        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Share Spot")
      }
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
          ),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_close_btn"),
      ) {
        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Close")
      }
    }
    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun ExpectationRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  detail: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.secondary,
      modifier = Modifier.padding(top = 2.dp).size(16.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
  if (intent.resolveActivity(context.packageManager) != null) {
    try {
      context.startActivity(intent)
    } catch (_: Exception) {
      // Ignored on environments without browser/Maps handlers
    }
  }
}

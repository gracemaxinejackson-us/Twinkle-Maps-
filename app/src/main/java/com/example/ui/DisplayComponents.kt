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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.example.model.ApproachOption
import com.example.model.CheerTier
import com.example.model.CommunityTag
import com.example.model.DisplayPhoto
import com.example.model.LightDisplay
import com.example.model.ListingCategory
import com.example.model.PhotoPreset
import com.example.routing.MapPoint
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
    !display.photoUrl.isNullOrBlank() -> {
      AsyncImage(
        model = display.photoUrl,
        contentDescription = "${display.title} landmark photo",
        placeholder = painterResource(id = fallbackRes),
        error = painterResource(id = fallbackRes),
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
  isVisited: Boolean = false,
  currentUserId: String = "",
  onCardClick: () -> Unit,
  onToggleRoute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onCheer: () -> Unit,
  onToggleVisited: () -> Unit = {},
  onReport: (String, String) -> Unit = { _, _ -> },
  onBlock: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val cardContext = LocalContext.current
  val locationPublic = display.isLocationPublicFor(currentUserId)
  val expectation = remember(display, locationPublic) {
    display.buildExpectationInfo(includeLocationAndApproach = locationPublic)
  }
  var showReportDialog by remember { mutableStateOf(false) }

  if (showReportDialog) {
    ReportListingDialog(
      displayTitle = display.title,
      onDismiss = { showReportDialog = false },
      onSubmitReport = { reason, details ->
        onReport(reason, details)
        showReportDialog = false
      },
      onBlock = {
        onBlock()
        showReportDialog = false
      },
    )
  }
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

          val cheerTier = display.cheerTier
          if (cheerTier != CheerTier.BASE) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color(cheerTier.pinHexColor).copy(alpha = 0.94f),
            ) {
              Text(
                text = if (cheerTier.isStar) "★ Twinkle Star" else cheerTier.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (cheerTier == CheerTier.STAR || cheerTier == CheerTier.RADIANT) Color(0xFF1E1400) else Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              )
            }
          }

          if (isVisited) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color(0xFF16A34A).copy(alpha = 0.94f),
            ) {
              Text(
                text = "✓ Visited",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              )
            }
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
            text = "${display.neighborhood} • ${display.visibleAddressFor(currentUserId)}",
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
              when (display.resolvedCategory) {
                ListingCategory.DRIVE_BY_CHEER -> Icons.Default.DirectionsCar
                ListingCategory.NEIGHBORHOOD_HOME -> null
                else -> Icons.Default.Celebration
              },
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
          if (display.openChristmasEve) {
            FeaturePill(icon = null, text = "🌙 Christmas Eve")
          }
          if (display.openChristmasDay) {
            FeaturePill(icon = null, text = "🎄 Christmas Day")
          }
          if (display.showsCarolersBadgeFor(currentUserId)) {
            FeaturePill(
              icon =
                if (display.acceptsCarolers()) Icons.Default.NotificationsActive
                else Icons.AutoMirrored.Filled.DirectionsWalk,
              text =
                if (display.acceptsCarolers()) "Accepting carolers (with adult)"
                else "Walk-through • Carolers welcome",
            )
          }
          display.effectiveCommunityTags().forEach { tag ->
            FeaturePill(icon = null, text = tag.shortLabel)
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
          val cardTier = display.cheerTier
          val cheerAccentColor =
            if (cardTier == CheerTier.BASE) MaterialTheme.colorScheme.primary
            else Color(cardTier.pinHexColor)
          OutlinedButton(
            onClick = onCheer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(48.dp).testTag("cheer_btn_${display.id}"),
          ) {
            Icon(
              imageVector = if (cardTier.isStar) Icons.Default.Star else Icons.Default.LocalFireDepartment,
              contentDescription = null,
              tint = cheerAccentColor,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (cardTier.isStar) "★ ${display.cheerCount}" else "${display.cheerCount} Cheers",
              style = MaterialTheme.typography.labelMedium,
            )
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

        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = { showReportDialog = true },
            modifier = Modifier.height(48.dp).testTag("report_card_btn_${display.id}"),
          ) {
            Icon(
              imageVector = Icons.Default.Flag,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              "Report",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val cardWebsiteUrl = display.safeBookingUrl
          if (cardWebsiteUrl != null) {
            TextButton(
              onClick = {
                val uri = Uri.parse(cardWebsiteUrl)
                if (uri.scheme == "https" || uri.scheme == "http") {
                  cardContext.startActivity(Intent(Intent.ACTION_VIEW, uri))
                }
              },
              modifier = Modifier.height(48.dp).testTag("website_card_btn_${display.id}"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                if (display.isPaidEvent) "Tickets" else "Website",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          TextButton(
            onClick = onToggleVisited,
            modifier = Modifier.height(48.dp).testTag("visited_card_btn_${display.id}"),
          ) {
            Icon(
              imageVector = if (isVisited) Icons.Default.CheckCircle else Icons.Default.Check,
              contentDescription = null,
              tint = if (isVisited) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = if (isVisited) "Visited" else "Already Visited",
              style = MaterialTheme.typography.labelMedium,
              color = if (isVisited) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary,
            )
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
  canAdminModerate: Boolean = false,
  currentLocation: MapPoint? = null,
  isVerifyingLocation: Boolean = false,
  isUploadingPhoto: Boolean,
  routeOrderNumber: Int?,
  isFavorite: Boolean,
  isVisited: Boolean = false,
  onToggleCarolers: (Boolean) -> Unit = {},
  onVerifyExactLocation: () -> Unit = {},
  onUploadPhoto: (Uri, String) -> Unit,
  onDeletePhoto: (String) -> Unit,
  onToggleRoute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onCheer: () -> Unit,
  onToggleVisited: () -> Unit = {},
  onReport: (String, String) -> Unit = { _, _ -> },
  onBlock: () -> Unit = {},
  onRequireSignIn: (String) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val locationPublic = display.isLocationPublicFor(currentUserId)
  val expectation = remember(display, locationPublic) {
    display.buildExpectationInfo(includeLocationAndApproach = locationPublic)
  }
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
  var showReportDialog by remember { mutableStateOf(false) }

  if (showReportDialog) {
    ReportListingDialog(
      displayTitle = display.title,
      onDismiss = { showReportDialog = false },
      onSubmitReport = { reason, details ->
        onReport(reason, details)
        showReportDialog = false
      },
      onBlock = {
        onBlock()
        showReportDialog = false
      },
    )
  }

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
          Text(
            text = "Safety rule: No photos of children. Upload light displays only.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary,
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
      canAdminModerate ||
        viewingPhoto.uploaderId == currentUserId ||
        display.ownerId == currentUserId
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
                  .size(48.dp)
                  .background(MaterialTheme.colorScheme.error, CircleShape)
                  .testTag("photo_preview_close_btn"),
            ) {
              Icon(
                Icons.Default.Close,
                contentDescription = "Close photo",
                tint = MaterialTheme.colorScheme.onError,
              )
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
              modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              TextButton(
                onClick = {
                  previewPhoto = null
                  showReportDialog = true
                },
                modifier = Modifier.testTag("photo_preview_report_btn"),
              ) {
                Text("Report")
              }
              if (canDelete) {
                TextButton(
                  onClick = {
                    onDeletePhoto(viewingPhoto.id)
                    previewPhoto = null
                  },
                  modifier = Modifier.testTag("photo_preview_delete_btn"),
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
            .background(MaterialTheme.colorScheme.error, CircleShape)
            .testTag("detail_top_close_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Close location details",
          tint = MaterialTheme.colorScheme.onError,
        )
      }

      Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
        Text(
          text = display.title,
          style = MaterialTheme.typography.headlineSmall,
          color = Color.White,
        )
        Text(
          text = "${display.neighborhood} • ${display.visibleAddressFor(currentUserId)}",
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
      if (display.openChristmasEve) {
        FeaturePill(icon = null, text = "🌙 Christmas Eve")
      }
      if (display.openChristmasDay) {
        FeaturePill(icon = null, text = "🎄 Christmas Day")
      }
      val detailTier = display.cheerTier
      FeaturePill(
        icon = if (detailTier.isStar) Icons.Default.Star else Icons.Default.LocalFireDepartment,
        text = display.cheerProgressLabel(),
      )
    }

    if (display.resolvedCategory == ListingCategory.DRIVE_BY_CHEER) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            "Drive-By Cheer Spot: Pinned by an admiring passerby. Enjoy slowly from the public street and respect private property.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    if (!locationPublic) {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            "Host privacy active: exact street address and approach status stay hidden until the host agrees to show their location publicly.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.padding(12.dp),
        )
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

    // Community Details Card (Pantry & community info always free; full details unlocked by Google Sign-In)
    val freeCommunityTags =
      display.effectiveCommunityTags().filter {
        it == CommunityTag.PANTRY_STOCKED || it == CommunityTag.LITTLE_FREE_LIBRARY
      }
    val isHomeOwner = display.isHomeOwner(currentUserId)
    val isOnSiteForCarolers =
      display.isUserAtExactLocation(currentLocation?.latitude, currentLocation?.longitude)
    val canToggleCarolers = isHomeOwner || isOnSiteForCarolers
    val currentlyAcceptingCarolers = display.acceptsCarolers()
    val hasCuratedCommunityContent =
      freeCommunityTags.isNotEmpty() ||
        display.effectiveCommunityTags().isNotEmpty() ||
        !display.hostNote.isNullOrBlank() ||
        canToggleCarolers ||
        display.showsCarolersBadgeFor(currentUserId) ||
        (!isGuest && locationPublic && display.effectiveApproachOptions().isNotEmpty())

    if (!display.isCuratedShowcase || hasCuratedCommunityContent) {
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().testTag("community_details_card"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Community Details",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            if (freeCommunityTags.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Text(
                  text = "Pantry & Community Free",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }

          if (freeCommunityTags.isNotEmpty()) {
            Text(
              text = "Pantry boxes and community resource info are always free to view for everyone.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              freeCommunityTags.forEach { tag ->
                FeaturePill(icon = null, text = tag.label)
              }
            }
          }

        if (isGuest) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Default.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Sign in with Google to unlock full Community Details (host notes, caroling details, approach badges, cheers & photos).",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Button(
                onClick = {
                  onRequireSignIn("Sign in with Google to unlock Community Details on every display.")
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("unlock_community_details_btn"),
              ) {
                Text("Sign in with Google to Unlock")
              }
            }
          }
        } else {
          if (locationPublic) {
            val approaches = display.effectiveApproachOptions()
            if (approaches.isNotEmpty()) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "Approach & Etiquette",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                approaches.forEach { option ->
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (option == ApproachOption.ACCEPTING_CAROLERS) {
                      Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                      text =
                        if (option.note != null) "${option.label} — ${option.note}"
                        else option.label,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }

          val showCarolersToggleCard =
            canToggleCarolers && display.resolvedCategory != com.example.model.ListingCategory.DRIVE_BY_CHEER
          val showPublicCarolersBanner =
            !showCarolersToggleCard && display.showsCarolersBadgeFor(currentUserId)

          if (showCarolersToggleCard) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.NotificationsActive,
                      contentDescription = null,
                      tint =
                        if (currentlyAcceptingCarolers) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                      Text(
                        text = "Accepting Carolers",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text =
                          if (currentlyAcceptingCarolers) {
                            "Park & walk welcome (or holiday treats!) • Groups with an adult, please."
                          } else {
                            "Off — toggle on if park & walk or treats are welcome"
                          },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Switch(
                    checked = currentlyAcceptingCarolers,
                    enabled = true,
                    onCheckedChange = { checked -> onToggleCarolers(checked) },
                    modifier = Modifier.testTag("detail_carolers_switch"),
                  )
                }

                Text(
                  text =
                    if (isHomeOwner) "You're the homeowner — toggle accepting carolers anytime."
                    else "Verified via live GPS at this location — you can toggle accepting carolers.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          } else if (showPublicCarolersBanner) {
            val hostOptedIn = display.acceptsCarolers()
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (hostOptedIn) Icons.Default.NotificationsActive
                    else Icons.AutoMirrored.Filled.DirectionsWalk,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text =
                      if (hostOptedIn) "Accepting Carolers"
                      else "Open Walk-Through • Accepting Carolers",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Text(
                    text =
                      if (hostOptedIn) {
                        "Host opted in • Park & walk friendly (groups with an adult, please)."
                      } else {
                        "Public walk-through display • Park & walk friendly (groups with an adult, please)."
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                  )
                }
              }
            }
          }

          val allTags = display.effectiveCommunityTags()
          if (allTags.isNotEmpty()) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              allTags.forEach { tag ->
                FeaturePill(icon = null, text = tag.label)
              }
            }
          }

          val note = display.hostNote?.trim().orEmpty()
          if (note.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text(
                  text = "Host Note",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          if (display.effectiveApproachOptions().isEmpty() && allTags.isEmpty() && note.isEmpty()) {
            Text(
              text = "Community Details unlocked! No extra tags or host notes were added for this stop yet.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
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
          onClick = { if (locationPublic) openExternalUrl(context, streetViewUrl) },
          enabled = locationPublic,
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
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilledTonalButton(
        onClick = {
          if (!locationPublic) return@FilledTonalButton
          val uri =
            Uri.parse(
              "https://www.google.com/maps/dir/?api=1&destination=${display.latitude},${display.longitude}&travelmode=driving"
            )
          context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        },
        enabled = locationPublic,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_directions_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Directions,
          contentDescription = "Navigate in Google Maps",
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Navigate", maxLines = 1, overflow = TextOverflow.Ellipsis)
      }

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
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text =
            if (routeOrderNumber != null) "Stop #$routeOrderNumber"
            else "Add to Route",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    val bookingLink = display.safeBookingUrl
    if (bookingLink != null) {
      val hostSuffix = display.websiteHostLabel?.let { " ($it)" }.orEmpty()
      Spacer(modifier = Modifier.height(10.dp))
      FilledTonalButton(
        onClick = {
          val uri = Uri.parse(bookingLink)
          if (uri.scheme == "https" || uri.scheme == "http") {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_booking_btn"),
      ) {
        Icon(
          if (display.isPaidEvent) Icons.Default.ConfirmationNumber
          else Icons.AutoMirrored.Filled.OpenInNew,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (display.isPaidEvent) "Tickets & Website$hostSuffix"
            else "Official Website$hostSuffix",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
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
      val sheetTier = display.cheerTier
      OutlinedButton(
        onClick = onCheer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Icon(
          imageVector = if (sheetTier.isStar) Icons.Default.Star else Icons.Default.LocalFireDepartment,
          contentDescription = null,
          tint =
            if (sheetTier == CheerTier.BASE) MaterialTheme.colorScheme.primary
            else Color(sheetTier.pinHexColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          if (sheetTier.isStar) "★ Star (${display.cheerCount})"
          else "Cheer (${display.cheerCount})",
        )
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
        onClick = { ShareHelper.shareDisplay(context, display, currentUserId) },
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
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_close_btn"),
      ) {
        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Close")
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(modifier = Modifier.height(12.dp))

    // Safety Actions & Terms
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = { showReportDialog = true },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_report_btn"),
      ) {
        Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Report")
      }
      OutlinedButton(
        onClick = onToggleVisited,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).height(48.dp).testTag("detail_visited_btn"),
      ) {
        Icon(
          imageVector = if (isVisited) Icons.Default.CheckCircle else Icons.Default.Check,
          contentDescription = null,
          tint = if (isVisited) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (isVisited) "Visited" else "Already Visited",
          color = if (isVisited) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = "No photos of children. No real-time tracking. Pantry and community info always free to view.",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = "Hosts are responsible for following local laws and rules for any food or goods they share or sell.",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(12.dp))
  }
}

@Composable
private fun ReportListingDialog(
  displayTitle: String,
  onDismiss: () -> Unit,
  onSubmitReport: (String, String) -> Unit,
  onBlock: () -> Unit,
) {
  val reasons =
    remember {
      listOf(
        "Wrong or unsafe address",
        "Photo safety concern (no photos of children)",
        "Copyrighted characters or lyrics",
        "Closed or no lights present",
        "Other community concern",
      )
    }
  var selectedReason by remember { mutableStateOf(reasons.first()) }
  var details by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Report or Hide Spot") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Report \"$displayTitle\" for review or hide it from your map:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        reasons.forEach { reason ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { selectedReason = reason }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = selectedReason == reason,
              onClick = { selectedReason = reason },
            )
            Text(
              text = reason,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
          }
        }
        OutlinedTextField(
          value = details,
          onValueChange = { if (it.length <= 300) details = it },
          label = { Text("Optional details") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("report_details_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmitReport(selectedReason, details) },
        modifier = Modifier.testTag("confirm_report_btn"),
      ) {
        Text("Submit Report")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onBlock) {
          Text("Hide from map", color = MaterialTheme.colorScheme.tertiary)
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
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

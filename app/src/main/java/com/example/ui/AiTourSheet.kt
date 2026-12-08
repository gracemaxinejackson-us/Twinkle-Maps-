package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiTourUiState
import com.example.model.LightDisplay

private val QUICK_PROMPTS =
  listOf(
    "Free family lights loop tonight",
    "Paid events & Santa photos",
    "Music-synced FM radio shows",
    "Beaches & Intracoastal displays",
  )

@Composable
fun AiTourSheetContent(
  uiState: AiTourUiState,
  onAskGemini: (String) -> Unit,
  onApplyRecommendedStops: (List<LightDisplay>) -> Unit,
  onDismiss: () -> Unit,
) {
  var promptInput by remember { mutableStateOf("") }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.AutoAwesome,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(26.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
          text = "Gemini Holiday Tour Guide",
          style = MaterialTheme.typography.headlineSmall,
        )
        Text(
          text = "Ask for a custom Jacksonville, U.S., or Canada/Ontario lights tour",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      QUICK_PROMPTS.forEach { suggestion ->
        FilterChip(
          selected = promptInput == suggestion,
          onClick = {
            promptInput = suggestion
            onAskGemini(suggestion)
          },
          label = { Text(suggestion) },
        )
      }
    }

    OutlinedTextField(
      value = promptInput,
      onValueChange = { if (it.length <= 240) promptInput = it },
      label = { Text("What kind of evening tour?") },
      placeholder = { Text("e.g., Free displays near Jax Beach + cocoa vibe") },
      minLines = 2,
      maxLines = 3,
      modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
    )

    Button(
      onClick = { onAskGemini(promptInput) },
      enabled =
        promptInput.trim().length >= 3 &&
          uiState !is AiTourUiState.Loading &&
          uiState !is AiTourUiState.Streaming,
      shape = RoundedCornerShape(14.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_ask_btn"),
    ) {
      Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text("Plan Tour with Gemini")
    }

    when (uiState) {
      AiTourUiState.Idle -> {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              "Pick a quick suggestion above or type what your family wants to see. Gemini will select matching displays and load them straight into your optimized route.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      }

      AiTourUiState.Loading -> {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          Text(
            text = "Asking Gemini to inspect Jacksonville displays...",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      is AiTourUiState.Streaming -> {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          Text(
            text = uiState.statusText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      is AiTourUiState.Error -> {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("ai_error_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Default.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = uiState.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
      }

      is AiTourUiState.Success -> {
        val rec = uiState.recommendation
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth().testTag("ai_result_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = rec.headline,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            if (rec.summary.isNotBlank()) {
              Text(
                text = rec.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            if (rec.recommendedStops.isNotEmpty()) {
              Text(
                text = "Suggested Stops (${rec.recommendedStops.size})",
                style = MaterialTheme.typography.titleSmall,
              )
              rec.recommendedStops.forEachIndexed { idx, stop ->
                val priceText =
                  stop.ticketPriceLabel?.takeIf { it.isNotBlank() } ?: stop.resolvedAdmission.label
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "${idx + 1}. ${stop.title} • ${stop.neighborhood} ($priceText)",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }

            if (rec.tips.isNotEmpty()) {
              Text(
                text = "Evening Tips",
                style = MaterialTheme.typography.titleSmall,
              )
              rec.tips.forEach { tip ->
                Text(
                  text = "• $tip",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (rec.recommendedStops.isNotEmpty()) {
              Button(
                onClick = { onApplyRecommendedStops(rec.recommendedStops) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_apply_route_btn"),
              ) {
                Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Load ${rec.recommendedStops.size} Stops into Route")
              }
            }
          }
        }
      }
    }

    OutlinedButton(
      onClick = onDismiss,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
      Text("Close")
    }
    Spacer(modifier = Modifier.height(10.dp))
  }
}

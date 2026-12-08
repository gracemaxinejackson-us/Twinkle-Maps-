package com.example.data

import android.util.Log
import com.example.model.LightDisplay
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HolidayAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class AiTourRecommendation(
  val headline: String,
  val summary: String,
  val tips: List<String>,
  val recommendedStops: List<LightDisplay>,
)

sealed interface AiTourUiState {
  data object Idle : AiTourUiState

  data object Loading : AiTourUiState

  data class Streaming(val statusText: String) : AiTourUiState

  data class Success(val recommendation: AiTourRecommendation) : AiTourUiState

  data class Error(val message: String) : AiTourUiState
}

class HolidayAiService {

  private val tourSchema =
    Schema.obj(
      properties =
        mapOf(
          "headline" to
            Schema.string(description = "Catchy 4-8 word title for the evening light tour"),
          "summary" to
            Schema.string(
              description =
                "Warm 2-sentence overview explaining why these Jacksonville spots fit the request"
            ),
          "tips" to
            Schema.array(
              items = Schema.string(),
              description = "2 to 3 practical family tips (tickets, timing, parking, radio stations)",
            ),
          "recommendedDisplayIds" to
            Schema.array(
              items = Schema.string(),
              description = "2 to 6 exact display IDs from the provided catalog in good tour order",
            ),
        )
    )

  private val tourSystemInstruction =
    content {
      text(
        "You are TwinkleMap's holiday tour planner covering Jacksonville, Florida landmarks (like Disney Springs), major U.S. cities, and Canada (especially Ontario). Pick only from the exact display IDs in the provided catalog. Keep suggested route stops in the same metro area unless the user asks for a multi-city road trip, and respect requests for free lights, paid/ticketed attractions, Santa photos, music-synced radio displays, or specific cities and neighborhoods."
      )
    }

  private fun tourConfig(level: ThinkingLevel) =
    generationConfig {
      responseMimeType = "application/json"
      responseSchema = tourSchema
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

  private val primaryTourModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = tourConfig(ThinkingLevel.LOW),
      systemInstruction = tourSystemInstruction,
    )
  }

  private val fallbackTourModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = tourConfig(ThinkingLevel.MINIMAL),
      systemInstruction = tourSystemInstruction,
    )
  }

  private val descriptionSystemInstruction =
    content {
      text(
        "You write short, warm, inviting descriptions for families visiting Christmas light displays and holiday events. Keep output under 280 characters, plain text only, 2 sentences max, no hashtags."
      )
    }

  private fun textConfig(level: ThinkingLevel) =
    generationConfig {
      maxOutputTokens = 1024
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

  private val primaryTextModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = textConfig(ThinkingLevel.LOW),
      systemInstruction = descriptionSystemInstruction,
    )
  }

  private val fallbackTextModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = textConfig(ThinkingLevel.MINIMAL),
      systemInstruction = descriptionSystemInstruction,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient failure; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun planEveningTour(
    userRequest: String,
    displays: List<LightDisplay>,
    onProgress: (String) -> Unit,
  ): AiTourRecommendation {
    val catalogPrompt = buildString {
      appendLine("User request: $userRequest")
      appendLine()
      appendLine("Available holiday displays across Jacksonville, Florida, major U.S. cities, and Canada:")
      displays.take(120).forEach { d ->
        val admission = d.ticketPriceLabel?.takeIf { it.isNotBlank() } ?: d.resolvedAdmission.label
        val radio = d.radioFrequency?.takeIf { it.isNotBlank() } ?: "none"
        appendLine(
          "- id=${d.id} | title=${d.title} | area=${d.neighborhood} | category=${d.resolvedCategory.shortLabel} | admission=$admission | style=${d.displayStyle.shortLabel} | hours=${d.viewingHours} | openTonight=${d.activeTonight} | radio=$radio | notes=${d.description}"
        )
      }
    }

    val jsonString =
      runWithFallback(primaryTourModel, fallbackTourModel) { model ->
        val buffer = StringBuilder()
        var notifiedFirstToken = false
        model.generateContentStream(catalogPrompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
            if (!notifiedFirstToken) {
              notifiedFirstToken = true
              onProgress("Curating matching stops & tips...")
            }
          }
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("Gemini returned an empty response.")
    }

    val json = JSONObject(jsonString)
    val headline = json.optString("headline", "Jacksonville Holiday Lights Tour")
    val summary = json.optString("summary", "")
    val tipsArray = json.optJSONArray("tips")
    val tips =
      if (tipsArray != null) {
        (0 until tipsArray.length()).mapNotNull { i ->
          tipsArray.optString(i).takeIf { it.isNotBlank() }
        }
      } else {
        emptyList()
      }
    val idsArray = json.optJSONArray("recommendedDisplayIds")
    val byId = displays.associateBy { it.id }
    val stops =
      if (idsArray != null) {
        (0 until idsArray.length())
          .mapNotNull { i -> byId[idsArray.optString(i)] }
          .distinctBy { it.id }
      } else {
        emptyList()
      }

    return AiTourRecommendation(
      headline = headline,
      summary = summary,
      tips = tips,
      recommendedStops = stops,
    )
  }

  suspend fun polishDisplayDescriptionStream(
    prompt: String,
    onStreamingText: (String) -> Unit,
  ): String {
    val fullText =
      runWithFallback(primaryTextModel, fallbackTextModel) { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            onStreamingText(accumulated.toString().take(400))
          }
        }
        accumulated.toString().trim().take(400)
      }
    if (fullText.isBlank()) {
      throw IllegalStateException("Gemini returned an empty description.")
    }
    return fullText
  }
}

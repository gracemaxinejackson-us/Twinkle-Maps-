package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CruisePin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.twinkleDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "twinkle_preferences")

class PreferencesRepository(private val context: Context) {
  private val appContext = context.applicationContext

  val nightMapStyle: Flow<Boolean> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_NIGHT_MAP_STYLE] ?: true }

  val dwellMinutes: Flow<Int> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_DWELL_MINUTES] ?: 8 }

  val blockedDisplayIds: Flow<Set<String>> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_BLOCKED_DISPLAYS] ?: emptySet() }

  val visitedDisplayIds: Flow<Set<String>> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_VISITED_DISPLAYS] ?: emptySet() }

  val dismissedInstallBanner: Flow<Boolean> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_DISMISSED_INSTALL_BANNER] ?: false }

  val cruisePins: Flow<List<CruisePin>> =
    appContext.twinkleDataStore.data.map { prefs ->
      val raw = prefs[KEY_CRUISE_PINS] ?: return@map emptyList()
      try {
        cruiseJson.decodeFromString<List<CruisePin>>(raw)
      } catch (_: Exception) {
        emptyList()
      }
    }

  val localPhotosMap: Flow<Map<String, String>> =
    appContext.twinkleDataStore.data.map { prefs ->
      prefs.asMap().entries.mapNotNull { (key, value) ->
        if (key.name.startsWith(PREFIX_PHOTO) && value is String) {
          key.name.removePrefix(PREFIX_PHOTO) to value
        } else null
      }.toMap()
    }

  val carolersOverridesMap: Flow<Map<String, Boolean>> =
    appContext.twinkleDataStore.data.map { prefs ->
      prefs.asMap().entries.mapNotNull { (key, value) ->
        if (key.name.startsWith(PREFIX_CAROLERS) && value is Boolean) {
          key.name.removePrefix(PREFIX_CAROLERS) to value
        } else null
      }.toMap()
    }

  suspend fun setNightMapStyle(enabled: Boolean) {
    appContext.twinkleDataStore.edit { it[KEY_NIGHT_MAP_STYLE] = enabled }
  }

  suspend fun setDwellMinutes(minutes: Int) {
    appContext.twinkleDataStore.edit { it[KEY_DWELL_MINUTES] = minutes.coerceIn(2, 30) }
  }

  suspend fun blockDisplayId(displayId: String) {
    if (displayId.isBlank()) return
    appContext.twinkleDataStore.edit { prefs ->
      val current = prefs[KEY_BLOCKED_DISPLAYS] ?: emptySet()
      prefs[KEY_BLOCKED_DISPLAYS] = current + displayId
    }
  }

  suspend fun unblockDisplayId(displayId: String) {
    appContext.twinkleDataStore.edit { prefs ->
      val current = prefs[KEY_BLOCKED_DISPLAYS] ?: emptySet()
      prefs[KEY_BLOCKED_DISPLAYS] = current - displayId
    }
  }

  suspend fun toggleVisitedDisplayId(displayId: String): Boolean {
    if (displayId.isBlank()) return false
    var nowVisited = false
    appContext.twinkleDataStore.edit { prefs ->
      val current = prefs[KEY_VISITED_DISPLAYS] ?: emptySet()
      if (displayId in current) {
        prefs[KEY_VISITED_DISPLAYS] = current - displayId
        nowVisited = false
      } else {
        prefs[KEY_VISITED_DISPLAYS] = current + displayId
        nowVisited = true
      }
    }
    return nowVisited
  }

  suspend fun setDismissedInstallBanner(dismissed: Boolean) {
    appContext.twinkleDataStore.edit { it[KEY_DISMISSED_INSTALL_BANNER] = dismissed }
  }

  suspend fun saveCruisePins(pins: List<CruisePin>) {
    val encoded = cruiseJson.encodeToString(pins.take(60))
    appContext.twinkleDataStore.edit { it[KEY_CRUISE_PINS] = encoded }
  }

  suspend fun saveLocalPhotoForDisplay(displayId: String, sourceUri: Uri): String? =
    withContext(Dispatchers.IO) {
      try {
        val dir = File(appContext.filesDir, "display_photos").apply { mkdirs() }
        val destFile = File(dir, "$displayId.jpg")
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
          destFile.outputStream().use { output -> input.copyTo(output) }
        }
        val path = destFile.absolutePath
        appContext.twinkleDataStore.edit {
          it[stringPreferencesKey("$PREFIX_PHOTO$displayId")] = path
        }
        path
      } catch (_: Exception) {
        null
      }
    }

  suspend fun saveLocalCarolersOverride(displayId: String, accepting: Boolean) {
    if (displayId.isBlank()) return
    appContext.twinkleDataStore.edit {
      it[booleanPreferencesKey("$PREFIX_CAROLERS$displayId")] = accepting
    }
  }

  private companion object {
    val cruiseJson = Json { ignoreUnknownKeys = true }
    val KEY_NIGHT_MAP_STYLE = booleanPreferencesKey("night_map_style")
    val KEY_DWELL_MINUTES = intPreferencesKey("dwell_minutes")
    val KEY_BLOCKED_DISPLAYS = stringSetPreferencesKey("blocked_display_ids")
    val KEY_VISITED_DISPLAYS = stringSetPreferencesKey("visited_display_ids")
    val KEY_DISMISSED_INSTALL_BANNER = booleanPreferencesKey("dismissed_install_banner")
    val KEY_CRUISE_PINS = stringPreferencesKey("cruise_pins_json")
    const val PREFIX_PHOTO = "photo_path_"
    const val PREFIX_CAROLERS = "carolers_override_"
  }
}

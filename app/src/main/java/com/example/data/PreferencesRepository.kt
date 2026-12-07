package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.twinkleDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "twinkle_preferences")

class PreferencesRepository(private val context: Context) {
  private val appContext = context.applicationContext

  val nightMapStyle: Flow<Boolean> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_NIGHT_MAP_STYLE] ?: true }

  val dwellMinutes: Flow<Int> =
    appContext.twinkleDataStore.data.map { prefs -> prefs[KEY_DWELL_MINUTES] ?: 8 }

  val localPhotosMap: Flow<Map<String, String>> =
    appContext.twinkleDataStore.data.map { prefs ->
      prefs.asMap().entries.mapNotNull { (key, value) ->
        if (key.name.startsWith(PREFIX_PHOTO) && value is String) {
          key.name.removePrefix(PREFIX_PHOTO) to value
        } else null
      }.toMap()
    }

  suspend fun setNightMapStyle(enabled: Boolean) {
    appContext.twinkleDataStore.edit { it[KEY_NIGHT_MAP_STYLE] = enabled }
  }

  suspend fun setDwellMinutes(minutes: Int) {
    appContext.twinkleDataStore.edit { it[KEY_DWELL_MINUTES] = minutes.coerceIn(2, 30) }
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

  private companion object {
    val KEY_NIGHT_MAP_STYLE = booleanPreferencesKey("night_map_style")
    val KEY_DWELL_MINUTES = intPreferencesKey("dwell_minutes")
    const val PREFIX_PHOTO = "photo_path_"
  }
}

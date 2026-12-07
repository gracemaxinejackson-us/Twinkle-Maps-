package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SavedRoute(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val stopIds: List<String> = emptyList(),
  val stopTitles: List<String> = emptyList(),
  val roundTrip: Boolean = false,
  val totalDistanceMiles: Double = 0.0,
  val totalDriveMinutes: Long = 0L,
  val dwellMinutesPerStop: Long = 8L,
  val encodedPolyline: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(uid: String): Map<String, Any> {
    val raw =
      mutableMapOf<String, Any?>(
        "userId" to uid,
        "name" to name.trim().take(80),
        "stopIds" to stopIds.take(20),
        "stopTitles" to stopTitles.take(20),
        "roundTrip" to roundTrip,
        "totalDistanceMiles" to totalDistanceMiles.coerceIn(0.0, 500.0),
        "totalDriveMinutes" to totalDriveMinutes.coerceIn(0L, 600L),
        "dwellMinutesPerStop" to dwellMinutesPerStop.coerceIn(0L, 60L),
        "encodedPolyline" to encodedPolyline?.takeIf { it.isNotBlank() }?.take(16000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
  }
}

@Keep
@IgnoreExtraProperties
data class FavoriteDisplay(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val homeNeighborhood: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

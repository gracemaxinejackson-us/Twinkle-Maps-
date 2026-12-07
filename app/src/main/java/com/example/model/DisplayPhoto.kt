package com.example.model

import android.util.Base64
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class DisplayPhoto(
  @DocumentId val id: String = "",
  val displayId: String = "",
  val uploaderId: String = "",
  val uploaderName: String = "",
  val caption: String = "",
  val imageBase64: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  @get:Exclude
  val decodedBytes: ByteArray?
    get() =
      if (imageBase64.isBlank()) null
      else
        try {
          Base64.decode(imageBase64, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
          null
        }

  fun toCreateMap(uid: String): Map<String, Any> =
    mapOf(
      "displayId" to displayId.trim(),
      "uploaderId" to uid,
      "uploaderName" to uploaderName.trim().ifEmpty { "Twinkle Family" }.take(60),
      "caption" to caption.trim().take(120),
      "imageBase64" to imageBase64,
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

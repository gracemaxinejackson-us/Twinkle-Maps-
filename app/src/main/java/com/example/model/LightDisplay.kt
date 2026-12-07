package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DisplayStyle(
  val wireValue: String,
  val label: String,
  val shortLabel: String,
) {
  MUSIC_SYNC("MUSIC_SYNC", "Music Synchronized", "Music Sync"),
  CLASSIC_WARM("CLASSIC_WARM", "Classic Warm Lights", "Classic"),
  WONDERLAND("WONDERLAND", "Winter Wonderland", "Wonderland"),
  INFLATABLES("INFLATABLES", "Inflatables & Lawn Art", "Inflatables"),
  INTERACTIVE("INTERACTIVE", "Interactive Walk-Through", "Walk-Through");

  companion object {
    fun fromWire(raw: String?): DisplayStyle =
      entries.firstOrNull { it.wireValue == raw } ?: CLASSIC_WARM
  }
}

enum class ListingCategory(
  val wireValue: String,
  val label: String,
  val shortLabel: String,
) {
  NEIGHBORHOOD_HOME("NEIGHBORHOOD_HOME", "Neighborhood Home", "Home Display"),
  BIG_DISPLAY("BIG_DISPLAY", "Big Civic / Beach Display", "Big Display"),
  TICKETED_ATTRACTION("TICKETED_ATTRACTION", "Paid / Ticketed Event", "Ticketed Event"),
  SANTA_ACTIVITY("SANTA_ACTIVITY", "Santa Photos & Activity", "Santa & Activity");

  companion object {
    fun fromWire(raw: String?): ListingCategory =
      entries.firstOrNull { it.wireValue == raw } ?: NEIGHBORHOOD_HOME
  }
}

enum class AdmissionType(
  val wireValue: String,
  val label: String,
) {
  FREE("FREE", "Free"),
  PAID("PAID", "Paid / Ticketed"),
  DONATION("DONATION", "Free • Donations"),
  ;

  companion object {
    fun fromWire(raw: String?): AdmissionType =
      entries.firstOrNull { it.wireValue == raw } ?: FREE
  }
}

enum class PhotoPreset(val wireValue: String, val label: String) {
  MUSIC("MUSIC", "Rainbow & Music Lights"),
  CLASSIC("CLASSIC", "Warm Classic Wreaths"),
  WONDERLAND("WONDERLAND", "Icicles & Reindeer"),
  NONE("NONE", "Custom / Minimal");

  companion object {
    fun fromWire(raw: String?): PhotoPreset =
      entries.firstOrNull { it.wireValue == raw } ?: CLASSIC
  }
}

@Keep
@IgnoreExtraProperties
data class LightDisplay(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val visibility: String = "PUBLIC",
  val title: String = "",
  val addressLabel: String = "",
  val neighborhood: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val description: String = "",
  val styleTag: String = DisplayStyle.CLASSIC_WARM.wireValue,
  val listingCategory: String = ListingCategory.NEIGHBORHOOD_HOME.wireValue,
  val admissionType: String = AdmissionType.FREE.wireValue,
  val ticketPriceLabel: String? = null,
  val bookingUrl: String? = null,
  val radioFrequency: String? = null,
  val viewingHours: String = "5:30 PM – 10:00 PM",
  val startHour24: Long = 17L,
  val endHour24: Long = 22L,
  val kidFriendly: Boolean = true,
  val walkThrough: Boolean = false,
  val activeTonight: Boolean = true,
  val photoPreset: String = PhotoPreset.CLASSIC.wireValue,
  val cheerCount: Long = 0L,
  val whatToExpect: String? = null,
  val parkingTip: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
  @get:Exclude val showcaseSeed: Boolean = false,
  @get:Exclude val localPhotoUri: String? = null,
) {
  @get:Exclude
  val displayStyle: DisplayStyle
    get() = DisplayStyle.fromWire(styleTag)

  @get:Exclude
  val resolvedCategory: ListingCategory
    get() = ListingCategory.fromWire(listingCategory)

  @get:Exclude
  val resolvedAdmission: AdmissionType
    get() = AdmissionType.fromWire(admissionType)

  @get:Exclude
  val resolvedPhotoPreset: PhotoPreset
    get() = PhotoPreset.fromWire(photoPreset)

  @get:Exclude
  val isPaidEvent: Boolean
    get() = resolvedAdmission == AdmissionType.PAID

  @get:Exclude
  val safeBookingUrl: String?
    get() = bookingUrl?.trim()?.takeIf { it.startsWith("https://") && it.length <= 200 }

  fun buildExpectationInfo(): DisplayExpectationInfo {
    val viewingFormat =
      when {
        resolvedCategory == ListingCategory.SANTA_ACTIVITY && walkThrough ->
          "Walk-Up Santa & Holiday Event"
        walkThrough -> "Park & Walk-Through"
        else -> "Stay in Car (Drive-By)"
      }

    val duration =
      when (resolvedCategory) {
        ListingCategory.TICKETED_ATTRACTION -> "Plan ~45–90 min"
        ListingCategory.BIG_DISPLAY -> if (walkThrough) "Plan ~25–45 min" else "Plan ~10–15 min"
        ListingCategory.SANTA_ACTIVITY -> "Plan ~20–45 min"
        ListingCategory.NEIGHBORHOOD_HOME -> if (walkThrough) "Plan ~15–25 min" else "Plan ~5–10 min"
      }

    val highlights =
      whatToExpect?.trim()?.takeIf { it.isNotEmpty() }
        ?: buildString {
          append(
            when (displayStyle) {
              DisplayStyle.MUSIC_SYNC ->
                if (!radioFrequency.isNullOrBlank())
                  "Lights choreographed to holiday music on $radioFrequency"
                else "Lights synchronized to festive holiday music"
              DisplayStyle.WONDERLAND ->
                "Immersive winter wonderland yard scenes, glowing arches, and photo spots"
              DisplayStyle.INFLATABLES ->
                "Oversized holiday inflatables, whimsical characters, and playful lawn scenes"
              DisplayStyle.INTERACTIVE ->
                "Interactive holiday zones and up-close photo ops along the path"
              DisplayStyle.CLASSIC_WARM ->
                "Warm classic white and colorful roofline lights, wreaths, and yard displays"
            }
          )
          if (walkThrough) append(" — open for strolling on foot.")
          else append(" — easy to enjoy right from your vehicle.")
        }

    val parkingAndCrowds =
      parkingTip?.trim()?.takeIf { it.isNotEmpty() }
        ?: when (resolvedCategory) {
          ListingCategory.TICKETED_ATTRACTION ->
            "On-site or event parking available. Reserve timed tickets early and arrive 15 min before entry."
          ListingCategory.SANTA_ACTIVITY ->
            "Retail or venue parking on-site. Check reservation passes ahead on weekend evenings."
          ListingCategory.BIG_DISPLAY ->
            if (walkThrough)
              "Nearby street or public lot parking; busiest Fri–Sun 6:30–9:00 PM."
            else "Slow-moving drive-by corridor; dim headlights when paused and keep driveways clear."
          ListingCategory.NEIGHBORHOOD_HOME ->
            if (walkThrough)
              "Neighborhood curb parking nearby; please watch for families walking and respect lawns."
            else "Drive slowly past the house; dim headlights if pausing curbside and avoid blocking driveways."
        }

    val familyTips = buildList {
      add(ticketPriceLabel?.takeIf { it.isNotBlank() } ?: resolvedAdmission.label)
      if (!radioFrequency.isNullOrBlank()) add("Tune $radioFrequency")
      if (kidFriendly) {
        add(if (walkThrough) "Kid & Stroller Friendly" else "Pajama Drive-By Friendly")
      }
      add("Hours: $viewingHours")
    }

    return DisplayExpectationInfo(
      viewingFormat = viewingFormat,
      estimatedDuration = duration,
      highlights = highlights,
      parkingAndCrowds = parkingAndCrowds,
      familyTips = familyTips,
    )
  }

  fun isOpenAtHour(currentHour24: Int): Boolean {
    if (!activeTonight) return false
    val start = startHour24.toInt()
    val end = endHour24.toInt()
    return if (end >= start) {
      currentHour24 in start until end
    } else {
      currentHour24 >= start || currentHour24 < end
    }
  }

  fun toCreateMap(uid: String): Map<String, Any> {
    val freq = radioFrequency?.trim()?.takeIf { it.isNotEmpty() }?.take(20)
    val price = ticketPriceLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
    val link = bookingUrl?.trim()?.takeIf { it.startsWith("https://") }?.take(200)
    val expectText = whatToExpect?.trim()?.takeIf { it.isNotEmpty() }?.take(260)
    val parkingText = parkingTip?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
    val raw =
      mutableMapOf<String, Any?>(
        "ownerId" to uid,
        "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
        "title" to title.trim().take(80),
        "addressLabel" to addressLabel.trim().take(160),
        "neighborhood" to neighborhood.trim().take(60),
        "latitude" to latitude.coerceIn(-90.0, 90.0),
        "longitude" to longitude.coerceIn(-180.0, 180.0),
        "description" to description.trim().take(400),
        "styleTag" to DisplayStyle.fromWire(styleTag).wireValue,
        "listingCategory" to ListingCategory.fromWire(listingCategory).wireValue,
        "admissionType" to AdmissionType.fromWire(admissionType).wireValue,
        "ticketPriceLabel" to price,
        "bookingUrl" to link,
        "radioFrequency" to freq,
        "whatToExpect" to expectText,
        "parkingTip" to parkingText,
        "viewingHours" to viewingHours.trim().take(50),
        "startHour24" to startHour24.coerceIn(0L, 23L),
        "endHour24" to endHour24.coerceIn(1L, 24L),
        "kidFriendly" to kidFriendly,
        "walkThrough" to walkThrough,
        "activeTonight" to activeTonight,
        "photoPreset" to PhotoPreset.fromWire(photoPreset).wireValue,
        "cheerCount" to 0L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
  }

  fun toUpdateMap(): Map<String, Any> {
    val freq = radioFrequency?.trim()?.takeIf { it.isNotEmpty() }?.take(20)
    val price = ticketPriceLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
    val link = bookingUrl?.trim()?.takeIf { it.startsWith("https://") }?.take(200)
    val expectText = whatToExpect?.trim()?.take(260) ?: ""
    val parkingText = parkingTip?.trim()?.take(160) ?: ""
    val raw =
      mutableMapOf<String, Any?>(
        "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
        "title" to title.trim().take(80),
        "addressLabel" to addressLabel.trim().take(160),
        "neighborhood" to neighborhood.trim().take(60),
        "latitude" to latitude.coerceIn(-90.0, 90.0),
        "longitude" to longitude.coerceIn(-180.0, 180.0),
        "description" to description.trim().take(400),
        "styleTag" to DisplayStyle.fromWire(styleTag).wireValue,
        "listingCategory" to ListingCategory.fromWire(listingCategory).wireValue,
        "admissionType" to AdmissionType.fromWire(admissionType).wireValue,
        "ticketPriceLabel" to price,
        "bookingUrl" to link,
        "radioFrequency" to freq,
        "whatToExpect" to expectText,
        "parkingTip" to parkingText,
        "viewingHours" to viewingHours.trim().take(50),
        "startHour24" to startHour24.coerceIn(0L, 23L),
        "endHour24" to endHour24.coerceIn(1L, 24L),
        "kidFriendly" to kidFriendly,
        "walkThrough" to walkThrough,
        "activeTonight" to activeTonight,
        "photoPreset" to PhotoPreset.fromWire(photoPreset).wireValue,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    @Suppress("UNCHECKED_CAST")
    return raw.filterValues { it != null } as Map<String, Any>
  }
}

data class DisplayExpectationInfo(
  val viewingFormat: String,
  val estimatedDuration: String,
  val highlights: String,
  val parkingAndCrowds: String,
  val familyTips: List<String>,
)

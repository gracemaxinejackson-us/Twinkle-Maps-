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
  DRIVE_BY_CHEER("DRIVE_BY_CHEER", "Drive-By Cheer Spot", "Drive-By Cheer"),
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

enum class ApproachOption(
  val wireValue: String,
  val label: String,
  val note: String? = null,
) {
  VIEW_FROM_CAR("VIEW_FROM_CAR", "View from the car"),
  PARK_AND_WALK("PARK_AND_WALK", "Park and walk the display"),
  ACCEPTING_CAROLERS(
    "ACCEPTING_CAROLERS",
    "Accepting carolers",
    "Groups with an adult, please.",
  );

  companion object {
    fun fromWireOrNull(raw: String?): ApproachOption? =
      entries.firstOrNull { it.wireValue == raw }
  }
}

enum class CommunityTag(
  val wireValue: String,
  val label: String,
  val shortLabel: String,
) {
  EXTRA_WELCOME_DRIVE_BY(
    "EXTRA_WELCOME_DRIVE_BY",
    "Extra welcome for drive-bys",
    "Drive-Bys Welcome",
  ),
  PANTRY_STOCKED(
    "PANTRY_STOCKED",
    "Pantry box stocked",
    "Pantry Box",
  ),
  LITTLE_FREE_LIBRARY(
    "LITTLE_FREE_LIBRARY",
    "Little free library",
    "Free Library",
  ),
  CAROLERS_WELCOME(
    "CAROLERS_WELCOME",
    "Carolers welcome",
    "Carolers Welcome",
  ),
  LOCAL_GOODS(
    "LOCAL_GOODS",
    "Local goods (cottage business)",
    "Local Goods",
  ),
  HALLOWEEN_ON_CHRISTMAS(
    "HALLOWEEN_ON_CHRISTMAS",
    "Halloween on Christmas",
    "Halloween on Christmas",
  );

  companion object {
    fun fromWireOrNull(raw: String?): CommunityTag? =
      entries.firstOrNull { it.wireValue == raw }

    fun isHostOptInOnly(raw: String?): Boolean {
      val upper = raw?.trim()?.uppercase().orEmpty()
      return upper == PANTRY_STOCKED.wireValue ||
        upper == CAROLERS_WELCOME.wireValue ||
        upper == LITTLE_FREE_LIBRARY.wireValue ||
        upper.startsWith("EXTRA_WELCOME")
    }
  }
}

enum class CheerTier(
  val label: String,
  val minCheers: Long,
  val pinHexColor: Int,
) {
  BASE("New Spark", 0L, 0xFF2B8A5E.toInt()),
  WARM("Warm Glow", 5L, 0xFFF97316.toInt()),
  RADIANT("Crowd Favorite", 15L, 0xFFF59E0B.toInt()),
  STAR("Twinkle Star", 30L, 0xFFFACC15.toInt());

  val isStar: Boolean
    get() = this == STAR

  companion object {
    const val WARM_THRESHOLD = 5L
    const val RADIANT_THRESHOLD = 15L
    const val STAR_THRESHOLD = 30L
    const val AREA_WARM_THRESHOLD = 25L
    const val AREA_STAR_THRESHOLD = 60L

    fun fromCheers(cheers: Long): CheerTier =
      when {
        cheers >= STAR_THRESHOLD -> STAR
        cheers >= RADIANT_THRESHOLD -> RADIANT
        cheers >= WARM_THRESHOLD -> WARM
        else -> BASE
      }
  }
}

data class AreaCheerZone(
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val displayCount: Int,
  val totalCheers: Long,
  val isStarArea: Boolean,
  val radiusMeters: Double,
)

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
  val eventUrl: String? = null,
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
  val showLocationPublicly: Boolean = false,
  val approachOptions: List<String> = emptyList(),
  val openChristmasEve: Boolean = false,
  val openChristmasDay: Boolean = false,
  val communityTags: List<String> = emptyList(),
  val hostNote: String? = null,
  val featuredRequested: Boolean = false,
  val carolersOverride: Boolean? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
  @get:Exclude val showcaseSeed: Boolean = false,
  @get:Exclude val hostClaimed: Boolean = false,
  @get:Exclude val hostOptIn: Boolean = false,
  @get:Exclude val localPhotoUri: String? = null,
  @get:Exclude val photoUrl: String? = null,
) {
  @get:Exclude
  val isCuratedShowcase: Boolean
    get() = showcaseSeed || ownerId == "community_showcase" || id.startsWith("showcase_")

  @get:Exclude
  val hasExplicitHostOptIn: Boolean
    get() = hostClaimed && hostOptIn

  fun sanitizedForCuratedGuard(): LightDisplay {
    if (!isCuratedShowcase || hasExplicitHostOptIn) return this
    val filteredTags = communityTags.filterNot { CommunityTag.isHostOptInOnly(it) }
    val filteredApproaches = approachOptions.filterNot { it == ApproachOption.ACCEPTING_CAROLERS.wireValue }
    val nextOverride = if (carolersOverride == true) null else carolersOverride
    return if (
      filteredTags.size == communityTags.size &&
        filteredApproaches.size == approachOptions.size &&
        nextOverride == carolersOverride
    ) {
      this
    } else {
      copy(
        communityTags = filteredTags,
        approachOptions = filteredApproaches,
        carolersOverride = nextOverride,
      )
    }
  }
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
    get() =
      listOfNotNull(bookingUrl, eventUrl)
        .map { it.trim() }
        .firstOrNull { (it.startsWith("https://") || it.startsWith("http://")) && it.length <= 350 }

  @get:Exclude
  val websiteHostLabel: String?
    get() =
      safeBookingUrl?.let { raw ->
        runCatching { java.net.URI(raw).host?.removePrefix("www.")?.takeIf { it.isNotBlank() } }
          .getOrNull()
      }

  fun isLocationPublicFor(viewerId: String): Boolean =
    showcaseSeed || showLocationPublicly || (viewerId.isNotBlank() && ownerId == viewerId)

  fun visibleAddressFor(viewerId: String): String =
    if (isLocationPublicFor(viewerId)) addressLabel else "Address hidden by host"

  fun isHomeOwner(viewerId: String): Boolean =
    !showcaseSeed &&
      viewerId.isNotBlank() &&
      ownerId == viewerId &&
      resolvedCategory != ListingCategory.DRIVE_BY_CHEER

  fun isUserAtExactLocation(userLat: Double?, userLng: Double?): Boolean =
    isWithinExactLocation(userLat, userLng, latitude, longitude)

  fun canToggleCarolers(viewerId: String, userLat: Double?, userLng: Double?): Boolean =
    isHomeOwner(viewerId) || isUserAtExactLocation(userLat, userLng)

  fun resolvedApproachOptions(): List<ApproachOption> {
    val parsed =
      approachOptions
        .filterNot { isCuratedShowcase && !hasExplicitHostOptIn && it == ApproachOption.ACCEPTING_CAROLERS.wireValue }
        .mapNotNull { ApproachOption.fromWireOrNull(it) }
        .distinct()
    if (parsed.isNotEmpty()) return parsed
    return if (showcaseSeed) {
      listOf(if (walkThrough) ApproachOption.PARK_AND_WALK else ApproachOption.VIEW_FROM_CAR)
    } else {
      emptyList()
    }
  }

  fun resolvedCommunityTags(): List<CommunityTag> =
    communityTags
      .filterNot { isCuratedShowcase && !hasExplicitHostOptIn && CommunityTag.isHostOptInOnly(it) }
      .mapNotNull { CommunityTag.fromWireOrNull(it) }
      .distinct()

  fun effectiveApproachOptions(): List<ApproachOption> {
    val base = resolvedApproachOptions().toMutableList()
    when (carolersOverride) {
      true ->
        if (ApproachOption.ACCEPTING_CAROLERS !in base) {
          base.add(ApproachOption.ACCEPTING_CAROLERS)
        }
      false -> base.remove(ApproachOption.ACCEPTING_CAROLERS)
      null -> Unit
    }
    return base
  }

  fun effectiveCommunityTags(): List<CommunityTag> {
    val base = resolvedCommunityTags().toMutableList()
    when (carolersOverride) {
      false -> base.remove(CommunityTag.CAROLERS_WELCOME)
      true, null -> Unit
    }
    return base
  }

  fun acceptsCarolers(): Boolean =
    carolersOverride
      ?: if (isCuratedShowcase && !hasExplicitHostOptIn) {
        false
      } else {
        ApproachOption.ACCEPTING_CAROLERS in resolvedApproachOptions() ||
          CommunityTag.CAROLERS_WELCOME in resolvedCommunityTags()
      }

  fun isPublicWalkThroughForCarolers(): Boolean {
    val cat = resolvedCategory
    if (cat == ListingCategory.DRIVE_BY_CHEER || cat == ListingCategory.TICKETED_ATTRACTION) {
      return false
    }
    if (resolvedAdmission == AdmissionType.PAID) return false
    val allowsWalkThrough =
      walkThrough || ApproachOption.PARK_AND_WALK in resolvedApproachOptions()
    return allowsWalkThrough &&
      (cat == ListingCategory.BIG_DISPLAY || cat == ListingCategory.NEIGHBORHOOD_HOME)
  }

  fun showsCarolersBadgeFor(viewerId: String): Boolean {
    if (!isLocationPublicFor(viewerId)) return false
    if (resolvedCategory == ListingCategory.DRIVE_BY_CHEER) return false
    if (carolersOverride == false) return false
    return acceptsCarolers()
  }

  fun showsPinBellFor(viewerId: String): Boolean =
    isLocationPublicFor(viewerId) &&
      resolvedCategory != ListingCategory.DRIVE_BY_CHEER &&
      (carolersOverride ?: (ApproachOption.ACCEPTING_CAROLERS in resolvedApproachOptions()))

  @get:Exclude
  val cheerTier: CheerTier
    get() = CheerTier.fromCheers(cheerCount)

  fun cheerProgressLabel(): String =
    when (cheerTier) {
      CheerTier.STAR -> "★ Twinkle Star ($cheerCount cheers)"
      CheerTier.RADIANT -> "Crowd Favorite • ${CheerTier.STAR_THRESHOLD - cheerCount} to ★ Star"
      CheerTier.WARM -> "Warm Glow • ${CheerTier.RADIANT_THRESHOLD - cheerCount} to Favorite"
      CheerTier.BASE -> "${CheerTier.WARM_THRESHOLD - cheerCount} more cheers to Warm Glow"
    }

  fun buildExpectationInfo(includeLocationAndApproach: Boolean = true): DisplayExpectationInfo {
    val approaches = effectiveApproachOptions()
    val viewingFormat =
      if (!includeLocationAndApproach) {
        "Approach hidden by host"
      } else if (approaches.isNotEmpty()) {
        approaches.joinToString(" • ") { it.label }
      } else {
        when {
          resolvedCategory == ListingCategory.SANTA_ACTIVITY && walkThrough ->
            "Walk-Up Santa & Holiday Event"
          walkThrough -> "Park and walk the display"
          else -> "View from the car"
        }
      }

    val duration =
      when (resolvedCategory) {
        ListingCategory.TICKETED_ATTRACTION -> "Plan ~45–90 min"
        ListingCategory.BIG_DISPLAY -> if (walkThrough) "Plan ~25–45 min" else "Plan ~10–15 min"
        ListingCategory.SANTA_ACTIVITY -> "Plan ~20–45 min"
        ListingCategory.DRIVE_BY_CHEER -> "Plan ~5 min drive-by"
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
          if (resolvedCategory == ListingCategory.DRIVE_BY_CHEER) {
            append(" — community Drive-By Cheer spotted from the public street.")
          } else if (walkThrough) {
            append(" — open for strolling on foot.")
          } else {
            append(" — easy to enjoy right from your vehicle.")
          }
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
          ListingCategory.DRIVE_BY_CHEER ->
            "Community-spotted drive-by display: view slowly from the public street, dim headlights, and respect private property."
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
    val noteText = hostNote?.trim()?.takeIf { it.isNotEmpty() }?.take(140)
    val validApproaches =
      approachOptions.mapNotNull { ApproachOption.fromWireOrNull(it)?.wireValue }.distinct().take(5)
    val validTags =
      communityTags.mapNotNull { CommunityTag.fromWireOrNull(it)?.wireValue }.distinct().take(8)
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
        "showLocationPublicly" to showLocationPublicly,
        "approachOptions" to validApproaches,
        "openChristmasEve" to openChristmasEve,
        "openChristmasDay" to openChristmasDay,
        "communityTags" to validTags,
        "hostNote" to noteText,
        "featuredRequested" to featuredRequested,
        "carolersOverride" to carolersOverride,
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
    val noteText = hostNote?.trim()?.take(140) ?: ""
    val validApproaches =
      approachOptions.mapNotNull { ApproachOption.fromWireOrNull(it)?.wireValue }.distinct().take(5)
    val validTags =
      communityTags.mapNotNull { CommunityTag.fromWireOrNull(it)?.wireValue }.distinct().take(8)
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
        "showLocationPublicly" to showLocationPublicly,
        "approachOptions" to validApproaches,
        "openChristmasEve" to openChristmasEve,
        "openChristmasDay" to openChristmasDay,
        "communityTags" to validTags,
        "hostNote" to noteText,
        "featuredRequested" to featuredRequested,
        "carolersOverride" to carolersOverride,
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

fun computeAreaCheerZones(
  displays: List<LightDisplay>,
  clusterRadiusMiles: Double = 3.8,
): List<AreaCheerZone> {
  if (displays.size < 2) return emptyList()
  val remaining = displays.filter { it.activeTonight }.sortedByDescending { it.cheerCount }.toMutableList()
  val zones = mutableListOf<AreaCheerZone>()

  while (remaining.isNotEmpty()) {
    val seed = remaining.removeAt(0)
    val members = mutableListOf(seed)
    val iter = remaining.iterator()
    while (iter.hasNext()) {
      val candidate = iter.next()
      if (areaDistanceMiles(seed.latitude, seed.longitude, candidate.latitude, candidate.longitude) <= clusterRadiusMiles) {
        members.add(candidate)
        iter.remove()
      }
    }
    if (members.size >= 2) {
      val totalCheers = members.sumOf { it.cheerCount }
      if (totalCheers >= CheerTier.AREA_WARM_THRESHOLD) {
        val avgLat = members.map { it.latitude }.average()
        val avgLng = members.map { it.longitude }.average()
        val maxDistMiles =
          members.maxOfOrNull { areaDistanceMiles(avgLat, avgLng, it.latitude, it.longitude) } ?: 0.5
        val radiusMeters = ((maxDistMiles + 0.45) * 1609.34).coerceIn(900.0, 5200.0)
        val primaryLabel =
          members.first().neighborhood.substringBefore("/").trim().ifBlank { "Holiday Area" }
        zones.add(
          AreaCheerZone(
            name = "$primaryLabel Area",
            latitude = avgLat,
            longitude = avgLng,
            displayCount = members.size,
            totalCheers = totalCheers,
            isStarArea = totalCheers >= CheerTier.AREA_STAR_THRESHOLD,
            radiusMeters = radiusMeters,
          )
        )
      }
    }
  }
  return zones.sortedByDescending { it.totalCheers }
}

private fun areaDistanceMiles(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val earthRadiusMiles = 3958.8
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
      Math.cos(Math.toRadians(lat1)) *
        Math.cos(Math.toRadians(lat2)) *
        Math.sin(dLon / 2) *
        Math.sin(dLon / 2)
  return 2.0 * earthRadiusMiles * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a))
}

const val EXACT_LOCATION_RADIUS_METERS = 75.0

fun distanceMetersBetweenCoords(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
  val earthRadiusMeters = 6_371_000.0
  val dLat = Math.toRadians(lat2 - lat1)
  val dLon = Math.toRadians(lon2 - lon1)
  val a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
      Math.cos(Math.toRadians(lat1)) *
        Math.cos(Math.toRadians(lat2)) *
        Math.sin(dLon / 2) *
        Math.sin(dLon / 2)
  return 2.0 * earthRadiusMeters * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a))
}

fun isWithinExactLocation(
  userLat: Double?,
  userLng: Double?,
  targetLat: Double,
  targetLng: Double,
  maxMeters: Double = EXACT_LOCATION_RADIUS_METERS,
): Boolean {
  if (userLat == null || userLng == null) return false
  return distanceMetersBetweenCoords(userLat, userLng, targetLat, targetLng) <= maxMeters
}

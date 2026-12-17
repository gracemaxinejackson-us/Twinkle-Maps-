package com.example

import com.example.model.ApproachOption
import com.example.model.CheerTier
import com.example.model.CommunityTag
import com.example.model.CruisePin
import com.example.model.LightDisplay
import com.example.model.ListingCategory
import com.example.model.computeAreaCheerZones
import com.example.model.isWithinExactLocation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun driveByCheer_categoryAndExpectationInfo() {
    assertEquals(
      ListingCategory.DRIVE_BY_CHEER,
      ListingCategory.fromWire("DRIVE_BY_CHEER"),
    )
    val display =
      LightDisplay(
        id = "d1",
        ownerId = "user1",
        title = "Candy Cane Curb",
        addressLabel = "123 Pine St",
        neighborhood = "Riverside",
        listingCategory = ListingCategory.DRIVE_BY_CHEER.wireValue,
        showLocationPublicly = true,
      )
    val info = display.buildExpectationInfo(includeLocationAndApproach = true)
    assertEquals("Plan ~5 min drive-by", info.estimatedDuration)
  }

  @Test
  fun cruisePin_jsonSerializationRoundTrip() {
    val pin =
      CruisePin(
        id = "pin_1",
        latitude = 30.31,
        longitude = -81.66,
        title = "Drive-By Cheer: Pine St",
        addressLabel = "123 Pine St",
        neighborhood = "Riverside",
        note = "Huge inflatable snowman",
        droppedAtMillis = 1700000000L,
      )
    val json = Json { ignoreUnknownKeys = true }
    val encoded = json.encodeToString(listOf(pin))
    val decoded = json.decodeFromString<List<CruisePin>>(encoded)
    assertEquals(listOf(pin), decoded)
  }

  @Test
  fun cheerTier_thresholdsAndProgressLabels() {
    assertEquals(CheerTier.BASE, CheerTier.fromCheers(0))
    assertEquals(CheerTier.BASE, CheerTier.fromCheers(4))
    assertEquals(CheerTier.WARM, CheerTier.fromCheers(5))
    assertEquals(CheerTier.RADIANT, CheerTier.fromCheers(15))
    assertEquals(CheerTier.STAR, CheerTier.fromCheers(30))
    assertTrue(CheerTier.STAR.isStar)
    assertFalse(CheerTier.RADIANT.isStar)

    val rising = LightDisplay(id = "r1", cheerCount = 18)
    assertEquals(CheerTier.RADIANT, rising.cheerTier)
    assertEquals("Crowd Favorite • 12 to ★ Star", rising.cheerProgressLabel())

    val starSpot = LightDisplay(id = "s1", cheerCount = 34)
    assertEquals("★ Twinkle Star (34 cheers)", starSpot.cheerProgressLabel())
  }

  @Test
  fun computeAreaCheerZones_groupsNearbyHighCheerClustersIntoStars() {
    val nearA =
      LightDisplay(
        id = "a",
        neighborhood = "Riverside / Avondale",
        latitude = 30.310,
        longitude = -81.680,
        cheerCount = 35,
      )
    val nearB =
      LightDisplay(
        id = "b",
        neighborhood = "Riverside",
        latitude = 30.320,
        longitude = -81.675,
        cheerCount = 28,
      )
    val warmC =
      LightDisplay(
        id = "c",
        neighborhood = "Beaches",
        latitude = 30.290,
        longitude = -81.390,
        cheerCount = 16,
      )
    val warmD =
      LightDisplay(
        id = "d",
        neighborhood = "Beaches",
        latitude = 30.295,
        longitude = -81.395,
        cheerCount = 14,
      )
    val farSolo =
      LightDisplay(
        id = "e",
        neighborhood = "Ottawa",
        latitude = 45.421,
        longitude = -75.697,
        cheerCount = 45,
      )

    val zones = computeAreaCheerZones(listOf(nearA, nearB, warmC, warmD, farSolo))
    assertEquals(2, zones.size)

    val riverside = zones.first { it.name == "Riverside Area" }
    assertEquals(63L, riverside.totalCheers)
    assertEquals(2, riverside.displayCount)
    assertTrue(riverside.isStarArea)

    val beaches = zones.first { it.name == "Beaches Area" }
    assertEquals(30L, beaches.totalCheers)
    assertFalse(beaches.isStarArea)
  }

  @Test
  fun carolerToggle_requiresHomeOwnerOrExactGpsLocation() {
    val houseLat = 30.3100
    val houseLng = -81.6800
    val homeListing =
      LightDisplay(
        id = "home1",
        ownerId = "owner_uid",
        listingCategory = ListingCategory.NEIGHBORHOOD_HOME.wireValue,
        latitude = houseLat,
        longitude = houseLng,
        showLocationPublicly = true,
      )
    val driveByListing =
      LightDisplay(
        id = "cheer1",
        ownerId = "spotter_uid",
        listingCategory = ListingCategory.DRIVE_BY_CHEER.wireValue,
        latitude = houseLat,
        longitude = houseLng,
        showLocationPublicly = true,
      )

    // Homeowner can toggle from anywhere; visitor needs GPS within 75m
    assertTrue(homeListing.isHomeOwner("owner_uid"))
    assertTrue(homeListing.canToggleCarolers("owner_uid", null, null))
    assertFalse(homeListing.canToggleCarolers("visitor_uid", null, null))
    assertFalse(homeListing.canToggleCarolers("visitor_uid", 30.3200, -81.6800))
    assertTrue(homeListing.canToggleCarolers("visitor_uid", 30.3102, -81.6801))

    // Creator of a Drive-By Cheer is NOT the homeowner — must be at exact GPS location
    assertFalse(driveByListing.isHomeOwner("spotter_uid"))
    assertFalse(driveByListing.canToggleCarolers("spotter_uid", null, null))
    assertFalse(driveByListing.canToggleCarolers("spotter_uid", 30.3150, -81.6800))
    assertTrue(driveByListing.canToggleCarolers("spotter_uid", houseLat, houseLng))
    assertTrue(isWithinExactLocation(houseLat, houseLng, houseLat, houseLng))
  }

  @Test
  fun carolersOverride_updatesEffectiveApproachesTagsAndPinBell() {
    val base =
      LightDisplay(
        id = "h1",
        ownerId = "owner_uid",
        showLocationPublicly = true,
        approachOptions = listOf(ApproachOption.VIEW_FROM_CAR.wireValue),
        communityTags = listOf(CommunityTag.PANTRY_STOCKED.wireValue, CommunityTag.CAROLERS_WELCOME.wireValue),
        carolersOverride = true,
      )
    assertTrue(base.acceptsCarolers())
    assertTrue(base.showsPinBellFor("anyone"))
    assertTrue(ApproachOption.ACCEPTING_CAROLERS in base.effectiveApproachOptions())

    val turnedOff = base.copy(carolersOverride = false)
    assertFalse(turnedOff.acceptsCarolers())
    assertFalse(turnedOff.showsPinBellFor("anyone"))
    assertFalse(ApproachOption.ACCEPTING_CAROLERS in turnedOff.effectiveApproachOptions())
    assertFalse(CommunityTag.CAROLERS_WELCOME in turnedOff.effectiveCommunityTags())
    assertTrue(CommunityTag.PANTRY_STOCKED in turnedOff.effectiveCommunityTags())
  }

  @Test
  fun showsCarolersBadgeAndPinBell_respectHostOptInAndPublicWalkThroughs() {
    val ordinaryHome =
      LightDisplay(
        id = "home_ordinary",
        ownerId = "owner_1",
        listingCategory = ListingCategory.NEIGHBORHOOD_HOME.wireValue,
        walkThrough = false,
        showLocationPublicly = true,
      )
    assertFalse(ordinaryHome.showsCarolersBadgeFor("visitor"))
    assertFalse(ordinaryHome.showsPinBellFor("visitor"))

    val walkThroughHome =
      ordinaryHome.copy(id = "home_walk", walkThrough = true)
    assertFalse(walkThroughHome.showsCarolersBadgeFor("visitor"))
    assertFalse(walkThroughHome.showsPinBellFor("visitor"))

    val driveThroughBig =
      LightDisplay(
        id = "big_drive",
        listingCategory = ListingCategory.BIG_DISPLAY.wireValue,
        walkThrough = false,
        showLocationPublicly = true,
      )
    assertFalse(driveThroughBig.showsCarolersBadgeFor("visitor"))
    assertFalse(driveThroughBig.showsPinBellFor("visitor"))

    val walkThroughBig = driveThroughBig.copy(id = "big_walk", walkThrough = true)
    assertFalse(walkThroughBig.showsCarolersBadgeFor("visitor"))
    assertFalse(walkThroughBig.showsPinBellFor("visitor"))

    val paidAttraction =
      LightDisplay(
        id = "paid_1",
        listingCategory = ListingCategory.TICKETED_ATTRACTION.wireValue,
        admissionType = com.example.model.AdmissionType.PAID.wireValue,
        walkThrough = true,
        showLocationPublicly = true,
      )
    assertFalse(paidAttraction.showsCarolersBadgeFor("visitor"))

    val optedInHome = ordinaryHome.copy(id = "home_opt", carolersOverride = true)
    assertTrue(optedInHome.showsCarolersBadgeFor("visitor"))
    assertTrue(optedInHome.showsPinBellFor("visitor"))

    val driveByCheer =
      LightDisplay(
        id = "cheer_1",
        listingCategory = ListingCategory.DRIVE_BY_CHEER.wireValue,
        walkThrough = true,
        carolersOverride = true,
        showLocationPublicly = true,
      )
    assertFalse(driveByCheer.showsCarolersBadgeFor("visitor"))
    assertFalse(driveByCheer.showsPinBellFor("visitor"))
  }

  @Test
  fun curatedPinsStripHostOptInTagsWhileUserPinsKeepThem() {
    val curated =
      LightDisplay(
        id = "showcase_edmonton_candy_cane",
        ownerId = "community_showcase",
        showcaseSeed = true,
        communityTags =
          listOf(
            CommunityTag.PANTRY_STOCKED.wireValue,
            CommunityTag.CAROLERS_WELCOME.wireValue,
            CommunityTag.LITTLE_FREE_LIBRARY.wireValue,
            CommunityTag.EXTRA_WELCOME_DRIVE_BY.wireValue,
            CommunityTag.LOCAL_GOODS.wireValue,
          ),
      ).sanitizedForCuratedGuard()

    assertEquals(listOf(CommunityTag.LOCAL_GOODS), curated.effectiveCommunityTags())
    assertFalse(curated.acceptsCarolers())

    val userPin =
      LightDisplay(
        id = "user_pin_123",
        ownerId = "real_host_uid",
        showcaseSeed = false,
        communityTags =
          listOf(
            CommunityTag.PANTRY_STOCKED.wireValue,
            CommunityTag.CAROLERS_WELCOME.wireValue,
          ),
      ).sanitizedForCuratedGuard()

    assertEquals(
      listOf(CommunityTag.PANTRY_STOCKED, CommunityTag.CAROLERS_WELCOME),
      userPin.effectiveCommunityTags(),
    )
    assertTrue(userPin.acceptsCarolers())
  }
}

package com.example

import com.example.model.CruisePin
import com.example.model.LightDisplay
import com.example.model.ListingCategory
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
}

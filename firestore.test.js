const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDisplayPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    visibility: "PUBLIC",
    title: "The Miller Winter Wonderland",
    addressLabel: "1420 Candy Cane Ln, Bellevue, WA",
    neighborhood: "Willow Creek",
    latitude: 47.6101,
    longitude: -122.2015,
    description: "Over 25,000 synchronized lights set to holiday classics!",
    styleTag: "MUSIC_SYNC",
    radioFrequency: "88.5 FM",
    viewingHours: "5:30 PM - 10:00 PM",
    startHour24: 17,
    endHour24: 22,
    kidFriendly: true,
    walkThrough: false,
    activeTonight: true,
    photoPreset: "MUSIC",
    cheerCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validSavedRoutePayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    name: "Friday Cocoa Cruise",
    stopIds: ["disp_1", "disp_2", "disp_3"],
    stopTitles: ["Miller Wonderland", "Candy Cane Cottage", "North Pole Corner"],
    roundTrip: true,
    totalDistanceMiles: 6.4,
    totalDriveMinutes: 18,
    dwellMinutesPerStop: 8,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write displays, routes, favorites, or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("displays").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("displays").doc("disp_1").set(validDisplayPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("saved_routes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Displays: owner create, partial update, community cheer, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create by Alice
  await assertSucceeds(aliceDb.collection("displays").doc("disp_1").set(validDisplayPayload(ALICE_UID)));

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("displays").doc("disp_2").set(validDisplayPayload(ALICE_UID, { id: "disp_2" }))
  );

  // Reject spoofing ownerId or starting cheerCount > 0
  await assertFails(
    aliceDb.collection("displays").doc("disp_3").set(validDisplayPayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("displays").doc("disp_4").set(validDisplayPayload(ALICE_UID, { cheerCount: 50 }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("displays").doc("disp_5").set(
      validDisplayPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Alice updates her own display (activeTonight toggle + title)
  await assertSucceeds(
    aliceDb.collection("displays").doc("disp_1").update({
      activeTonight: false,
      title: "The Miller Holiday Show",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT edit Alice's display title or delete it
  await assertFails(
    bobDb.collection("displays").doc("disp_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("displays").doc("disp_1").delete());

  // Bob CAN increment cheerCount by exactly +1 on PUBLIC display
  await assertSucceeds(
    bobDb.collection("displays").doc("disp_1").update({
      cheerCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob CANNOT jump cheerCount by +10
  await assertFails(
    bobDb.collection("displays").doc("disp_1").update({
      cheerCount: 11,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Bob CAN toggle carolersOverride on a PUBLIC display (when client verifies on-site location)
  await assertSucceeds(
    bobDb.collection("displays").doc("disp_1").update({
      carolersOverride: true,
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Bob CANNOT modify title alongside carolersOverride
  await assertFails(
    bobDb.collection("displays").doc("disp_1").update({
      carolersOverride: false,
      title: "Hijacked via carolers",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Client queries: filtered visibility == PUBLIC succeeds; unfiltered list fails
  await assertSucceeds(aliceDb.collection("displays").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("displays").where("ownerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("displays").get());

  // Owner can delete their own display
  await assertSucceeds(aliceDb.collection("displays").doc("disp_1").delete());
});

test("Private display visibility: only owner can read private display", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("displays").doc("priv_1").set(
      validDisplayPayload(ALICE_UID, { visibility: "PRIVATE" })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("displays").doc("priv_1").get());
  await assertSucceeds(aliceDb.collection("displays").where("ownerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("displays").doc("priv_1").get());
  await assertFails(bobDb.collection("displays").where("ownerId", "==", ALICE_UID).get());
});

test("Saved routes & favorites: strict per-user isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice creates a saved route
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_routes").doc("route_1")
      .set(validSavedRoutePayload(ALICE_UID))
  );

  // Reject route with fewer than 2 stops
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_routes").doc("route_bad")
      .set(validSavedRoutePayload(ALICE_UID, { stopIds: ["only_one"], stopTitles: ["One"] }))
  );

  // Alice lists her own routes
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_routes").get());

  // Alice updates route name
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_routes").doc("route_1")
      .update({ name: "Saturday Cocoa Loop", updatedAt: new Date(Date.now() - 200) })
  );

  // Bob cannot read or write Alice's routes
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_routes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_routes").doc("route_1").delete()
  );

  // Favorites
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("disp_1").set({
      userId: ALICE_UID,
      displayId: "disp_1",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("disp_1").delete()
  );
});

test("User profiles: strict owner-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "The Miller Family",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Address photos: community uploads on public/showcase addresses, private denial, and deletion", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const sampleB64 = "A".repeat(120);

  await assertSucceeds(aliceDb.collection("displays").doc("pub_1").set(validDisplayPayload(ALICE_UID)));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("displays").doc("priv_1").set(
      validDisplayPayload(ALICE_UID, { visibility: "PRIVATE" })
    );
  });

  // Unauthenticated cannot read or upload photos
  await assertFails(unauthDb.collection("displays").doc("pub_1").collection("photos").get());

  // Bob can upload a photo to Alice's public display
  await assertSucceeds(
    bobDb.collection("displays").doc("pub_1").collection("photos").doc("photo_1").set({
      displayId: "pub_1",
      uploaderId: BOB_UID,
      uploaderName: "Bob Family",
      caption: "Loved the glowing arches!",
      imageBase64: sampleB64,
      createdAt: now,
    })
  );

  // Any signed-in user can also upload a photo to a showcase seed address
  await assertSucceeds(
    bobDb.collection("displays").doc("showcase_candy_cane_court").collection("photos").doc("photo_sc1").set({
      displayId: "showcase_candy_cane_court",
      uploaderId: BOB_UID,
      uploaderName: "Bob Family",
      caption: "88.5 FM sounded crisp!",
      imageBase64: sampleB64,
      createdAt: now,
    })
  );

  // Bob CANNOT upload or read photos on Alice's PRIVATE display
  await assertFails(bobDb.collection("displays").doc("priv_1").collection("photos").get());
  await assertFails(
    bobDb.collection("displays").doc("priv_1").collection("photos").doc("photo_2").set({
      displayId: "priv_1",
      uploaderId: BOB_UID,
      uploaderName: "Bob",
      caption: "Sneaky",
      imageBase64: sampleB64,
      createdAt: now,
    })
  );

  // Reject oversized imageBase64 or spoofed uploaderId
  await assertFails(
    bobDb.collection("displays").doc("pub_1").collection("photos").doc("photo_big").set({
      displayId: "pub_1",
      uploaderId: BOB_UID,
      uploaderName: "Bob",
      caption: "Too large",
      imageBase64: "A".repeat(360000),
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("displays").doc("pub_1").collection("photos").doc("photo_spoof").set({
      displayId: "pub_1",
      uploaderId: ALICE_UID,
      uploaderName: "Alice",
      caption: "Spoofed",
      imageBase64: sampleB64,
      createdAt: now,
    })
  );

  // Unrelated signed-in user (Alice) CANNOT delete Bob's photo on showcase display,
  // while verified TwinkleMap admin/owner CAN delete ANY user's photo on ANY display
  await assertFails(
    aliceDb.collection("displays").doc("showcase_candy_cane_court").collection("photos").doc("photo_sc1").delete()
  );
  const adminModDb = testEnv
    .authenticatedContext("admin_uid", { email: "gracemaxinejackson@gmail.com", email_verified: true })
    .firestore();
  await assertSucceeds(
    adminModDb.collection("displays").doc("showcase_candy_cane_court").collection("photos").doc("photo_sc1").delete()
  );

  // Homeowner Alice can moderate/delete Bob's photo on her display
  await assertSucceeds(aliceDb.collection("displays").doc("pub_1").collection("photos").doc("photo_1").delete());
});

test("Paid attractions & Santa activities: category, ticket price, and HTTPS URL validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("displays").doc("paid_1").set(
      validDisplayPayload(ALICE_UID, {
        title: "Jacksonville Arboretum Lights",
        listingCategory: "TICKETED_ATTRACTION",
        admissionType: "PAID",
        ticketPriceLabel: "$18-$28 Timed Entry",
        bookingUrl: "https://www.jacksonvillearboretum.org",
      })
    )
  );

  // Reject non-HTTPS booking URLs
  await assertFails(
    aliceDb.collection("displays").doc("paid_bad_url").set(
      validDisplayPayload(ALICE_UID, {
        listingCategory: "SANTA_ACTIVITY",
        admissionType: "PAID",
        bookingUrl: "http://insecure.example.com",
      })
    )
  );
});

test("Host privacy opt-in, approach options, day badges, tags, and 140-char hostNote validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("displays").doc("host_opt_1").set(
      validDisplayPayload(ALICE_UID, {
        showLocationPublicly: true,
        approachOptions: ["VIEW_FROM_CAR", "ACCEPTING_CAROLERS"],
        openChristmasEve: true,
        openChristmasDay: true,
        communityTags: ["PANTRY_STOCKED", "LITTLE_FREE_LIBRARY", "LOCAL_GOODS"],
        hostNote: "Warm cider table open until 9 PM; bring a neighbor!",
        featuredRequested: true,
      })
    )
  );

  // Reject hostNote longer than 140 characters
  await assertFails(
    aliceDb.collection("displays").doc("host_opt_too_long").set(
      validDisplayPayload(ALICE_UID, {
        hostNote: "A".repeat(141),
      })
    )
  );

  // Update approach options & note cleanly
  await assertSucceeds(
    aliceDb.collection("displays").doc("host_opt_1").update({
      showLocationPublicly: false,
      hostNote: "",
      openChristmasDay: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Community-spotted Drive-By Cheer display
  await assertSucceeds(
    aliceDb.collection("displays").doc("drive_by_cheer_1").set(
      validDisplayPayload(ALICE_UID, {
        title: "Sparkling Corner House",
        listingCategory: "DRIVE_BY_CHEER",
        admissionType: "FREE",
        walkThrough: false,
        showLocationPublicly: true,
        approachOptions: ["VIEW_FROM_CAR"],
        communityTags: ["EXTRA_WELCOME_DRIVE_BY"],
      })
    )
  );
});

test("Safety reports: authenticated create, strict reporter isolation, immutable updates/deletes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Unauthenticated report denied
  await assertFails(
    unauthDb.collection("reports").doc("rep_unauth").set({
      reporterId: ALICE_UID,
      displayId: "pub_1",
      reason: "Safety concern",
      details: "Test",
      createdAt: now,
    })
  );

  // Spoofed reporterId denied
  await assertFails(
    aliceDb.collection("reports").doc("rep_spoof").set({
      reporterId: BOB_UID,
      displayId: "pub_1",
      reason: "Safety concern",
      details: "Test",
      createdAt: now,
    })
  );

  // Valid report by Alice succeeds
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      displayId: "pub_1",
      reason: "Inappropriate content",
      details: "Please review this listing.",
      createdAt: now,
    })
  );

  // Reporter can read own report; Bob cannot read/list/update/delete it
  await assertSucceeds(aliceDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(aliceDb.collection("reports").where("reporterId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(bobDb.collection("reports").get());
  await assertFails(aliceDb.collection("reports").doc("rep_1").update({ reason: "Changed" }));
  await assertFails(aliceDb.collection("reports").doc("rep_1").delete());
});

test("Showcase displays: public read for everyone, strict verified-admin-only writes, and idempotent overwrite", async () => {
  const ADMIN_EMAIL = "gracemaxinejackson@gmail.com";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  const showcasePayload = (id, overrides = {}) => ({
    id,
    ownerId: "community_showcase",
    visibility: "PUBLIC",
    title: "Downtown Jacksonville Christmas Tree",
    addressLabel: "135 W Monroe St, Jacksonville, FL 32202",
    neighborhood: "Downtown Jacksonville",
    latitude: 30.3292,
    longitude: -81.6591,
    description: "Official 56-foot City of Jacksonville Christmas tree with synchronized LED shows.",
    whatToExpect: "56-foot tree and evening light shows.",
    parkingTip: "Free evening street meter parking.",
    styleTag: "MUSIC_SYNC",
    listingCategory: "BIG_DISPLAY",
    admissionType: "FREE",
    ticketPriceLabel: "Free City Tree & Show",
    bookingUrl: "https://downtownjacksonville.org",
    radioFrequency: null,
    viewingHours: "5:30 PM – 11:00 PM",
    startHour24: 17,
    endHour24: 23,
    kidFriendly: true,
    walkThrough: true,
    activeTonight: true,
    photoPreset: "MUSIC",
    photoUrl: "https://thumb.wikimedia.org/wikipedia/commons/thumb/3/35/James_Weldon_Johnson_Park_1.jpg/960px-James_Weldon_Johnson_Park_1.jpg",
    cheerCount: 22,
    worthTheDriveCount: 14,
    listingType: "event",
    startDate: "2026-11-22",
    endDate: "2027-01-05",
    hoursText: "5:30 PM – 11:00 PM",
    isFree: true,
    eventUrl: "https://downtownjacksonville.org",
    showLocationPublicly: true,
    approachOptions: ["PARK_AND_WALK"],
    openChristmasEve: true,
    openChristmasDay: true,
    communityTags: [],
    showcaseSeed: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // Unauthenticated and non-admin signed-in users CANNOT create
  await assertFails(unauthDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").set(showcasePayload("showcase_jax_downtown_tree")));
  await assertFails(aliceDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").set(showcasePayload("showcase_jax_downtown_tree")));
  await assertFails(spoofAdminDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").set(showcasePayload("showcase_jax_downtown_tree")));

  // Verified admin CAN create with exact STARTER_DISPLAYS fields
  await assertSucceeds(adminDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").set(showcasePayload("showcase_jax_downtown_tree")));

  // Reject ghost field or mismatched id
  await assertFails(
    adminDb.collection("showcase_displays").doc("showcase_bad_id").set(showcasePayload("different_id"))
  );
  await assertFails(
    adminDb.collection("showcase_displays").doc("showcase_ghost").set(showcasePayload("showcase_ghost", { ghostField: true }))
  );

  // ANYONE (including unauthenticated and regular signed-in users) CAN get & list showcase_displays
  await assertSucceeds(unauthDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").get());
  await assertSucceeds(unauthDb.collection("showcase_displays").get());
  await assertSucceeds(aliceDb.collection("showcase_displays").get());

  // Non-admin CANNOT update or delete
  await assertFails(aliceDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 200) }));
  await assertFails(aliceDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").delete());

  // Verified admin CAN idempotently overwrite/update using same doc ID
  await assertSucceeds(
    adminDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").set(
      showcasePayload("showcase_jax_downtown_tree", {
        title: "Downtown Jacksonville Christmas Tree (Live Edited)",
        updatedAt: new Date(Date.now() - 100),
      }),
      { merge: true }
    )
  );

  // Verified admin CAN delete
  await assertSucceeds(adminDb.collection("showcase_displays").doc("showcase_jax_downtown_tree").delete());
});

test("Showcase displays: batch-importing all STARTER_DISPLAYS succeeds and re-importing overwrites idempotently", async () => {
  const { STARTER_DISPLAYS } = await import("./web/displays.js");
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "gracemaxinejackson@gmail.com", email_verified: true })
    .firestore();

  const now = new Date(Date.now() - 1000);
  const batch = adminDb.batch();
  for (const item of STARTER_DISPLAYS) {
    batch.set(adminDb.collection("showcase_displays").doc(item.id), {
      ...item,
      createdAt: now,
      updatedAt: now,
    });
  }
  await assertSucceeds(batch.commit());

  const snapAfterFirst = await adminDb.collection("showcase_displays").get();
  if (snapAfterFirst.size !== STARTER_DISPLAYS.length) {
    throw new Error(`Expected ${STARTER_DISPLAYS.length} docs, got ${snapAfterFirst.size}`);
  }

  // Re-import (overwrite via merge) without duplicating
  const batch2 = adminDb.batch();
  const later = new Date(Date.now() - 200);
  for (const item of STARTER_DISPLAYS) {
    batch2.set(
      adminDb.collection("showcase_displays").doc(item.id),
      { ...item, updatedAt: later },
      { merge: true }
    );
  }
  await assertSucceeds(batch2.commit());

  const snapAfterSecond = await adminDb.collection("showcase_displays").get();
  if (snapAfterSecond.size !== STARTER_DISPLAYS.length) {
    throw new Error(`Expected ${STARTER_DISPLAYS.length} docs after re-import, got ${snapAfterSecond.size}`);
  }

  // Test pin lifecycle: admin imports showcase_test_admin_import with updatedAt + updatedBy,
  // unauthenticated ("private/incognito") window reads it, admin deletes it, confirm gone.
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    adminDb.collection("showcase_displays").doc("showcase_test_admin_import").set({
      id: "showcase_test_admin_import",
      ownerId: "community_showcase",
      visibility: "PUBLIC",
      title: "Admin Import Verification Pin",
      addressLabel: "100 Twinkle Way, Jacksonville, FL",
      neighborhood: "Mandarin",
      latitude: 30.16,
      longitude: -81.63,
      description: "Temporary verification pin for live showcase_displays.",
      styleTag: "CLASSIC_WARM",
      listingCategory: "BIG_DISPLAY",
      admissionType: "FREE",
      viewingHours: "5:30 PM – 10:00 PM",
      startHour24: 17,
      endHour24: 22,
      kidFriendly: true,
      walkThrough: false,
      activeTonight: true,
      photoPreset: "CLASSIC",
      cheerCount: 0,
      showLocationPublicly: true,
      approachOptions: ["VIEW_FROM_CAR"],
      openChristmasEve: false,
      openChristmasDay: false,
      communityTags: [],
      showcaseSeed: true,
      createdAt: later,
      updatedAt: later,
      updatedBy: "admin_uid",
    })
  );

  const incognitoSnap = await assertSucceeds(
    unauthDb.collection("showcase_displays").doc("showcase_test_admin_import").get()
  );
  if (!incognitoSnap.exists || incognitoSnap.data().updatedBy !== "admin_uid") {
    throw new Error("Expected showcase_test_admin_import to be readable in unauthenticated window with updatedBy.");
  }

  await assertSucceeds(
    adminDb.collection("showcase_displays").doc("showcase_test_admin_import").delete()
  );

  const afterDeleteSnap = await assertSucceeds(
    unauthDb.collection("showcase_displays").doc("showcase_test_admin_import").get()
  );
  if (afterDeleteSnap.exists) {
    throw new Error("Expected showcase_test_admin_import to be deleted.");
  }
});


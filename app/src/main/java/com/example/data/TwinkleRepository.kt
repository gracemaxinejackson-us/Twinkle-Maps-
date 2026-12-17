package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ApproachOption
import com.example.model.CommunityTag
import com.example.model.DisplayPhoto
import com.example.model.LightDisplay
import com.example.model.SavedRoute
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class TwinkleRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun observeShowcaseDisplays(): Flow<List<LightDisplay>> = flow {
    val path = "showcase_displays"
    emitAll(
      db.collection(path)
        .snapshots()
        .map { snapshot ->
          snapshot.documents.mapNotNull { doc -> documentToShowcaseDisplay(doc) }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  private fun documentToShowcaseDisplay(doc: DocumentSnapshot): LightDisplay? {
    val title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: return null
    val lat = (doc.get("latitude") as? Number)?.toDouble() ?: return null
    val lng = (doc.get("longitude") as? Number)?.toDouble() ?: return null
    val approaches =
      (doc.get("approachOptions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    val tags =
      (doc.get("communityTags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return LightDisplay(
      id = doc.id,
      ownerId = doc.getString("ownerId") ?: "community_showcase",
      visibility = doc.getString("visibility") ?: "PUBLIC",
      title = title,
      addressLabel = doc.getString("addressLabel") ?: "Public Location",
      neighborhood = doc.getString("neighborhood") ?: "Neighborhood",
      latitude = lat,
      longitude = lng,
      description = doc.getString("description") ?: "",
      styleTag = doc.getString("styleTag") ?: "CLASSIC_WARM",
      listingCategory = doc.getString("listingCategory") ?: "BIG_DISPLAY",
      admissionType = doc.getString("admissionType") ?: "FREE",
      ticketPriceLabel = doc.getString("ticketPriceLabel"),
      bookingUrl = doc.getString("bookingUrl"),
      eventUrl = doc.getString("eventUrl"),
      radioFrequency = doc.getString("radioFrequency"),
      viewingHours = doc.getString("viewingHours") ?: "5:30 PM – 10:00 PM",
      startHour24 = (doc.get("startHour24") as? Number)?.toLong() ?: 17L,
      endHour24 = (doc.get("endHour24") as? Number)?.toLong() ?: 22L,
      kidFriendly = doc.getBoolean("kidFriendly") ?: true,
      walkThrough = doc.getBoolean("walkThrough") ?: false,
      activeTonight = doc.getBoolean("activeTonight") ?: true,
      photoPreset = doc.getString("photoPreset") ?: "CLASSIC",
      cheerCount = (doc.get("cheerCount") as? Number)?.toLong() ?: 0L,
      whatToExpect = doc.getString("whatToExpect"),
      parkingTip = doc.getString("parkingTip"),
      showLocationPublicly = doc.getBoolean("showLocationPublicly") ?: true,
      approachOptions = approaches,
      openChristmasEve = doc.getBoolean("openChristmasEve") ?: false,
      openChristmasDay = doc.getBoolean("openChristmasDay") ?: false,
      communityTags = tags,
      hostNote = doc.getString("hostNote"),
      featuredRequested = doc.getBoolean("featuredRequested") ?: false,
      carolersOverride = doc.getBoolean("carolersOverride"),
      createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
      showcaseSeed = doc.getBoolean("showcaseSeed") ?: true,
      hostClaimed = doc.getBoolean("hostClaimed") ?: false,
      hostOptIn = doc.getBoolean("hostOptIn") ?: false,
      photoUrl = doc.getString("photoUrl"),
    ).sanitizedForCuratedGuard()
  }

  fun observePublicDisplays(userId: String): Flow<List<LightDisplay>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank." }
    val path = "displays"
    emitAll(
      db.collection(path)
        .whereEqualTo("visibility", "PUBLIC")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            LightDisplay::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeMyDisplays(userId: String): Flow<List<LightDisplay>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank." }
    val path = "displays"
    emitAll(
      db.collection(path)
        .whereEqualTo("ownerId", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            LightDisplay::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeSavedRoutes(userId: String): Flow<List<SavedRoute>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank." }
    val path = "users/$userId/saved_routes"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("saved_routes")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SavedRoute::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeFavoriteIds(userId: String): Flow<Set<String>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank." }
    val path = "users/$userId/favorites"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("favorites")
        .snapshots()
        .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun registerDisplay(display: LightDisplay): Result<String> {
    var docPath = "displays"
    return try {
      val uid = requireUserId()
      validateDisplayFields(display)
      val docRef = db.collection("displays").document()
      docPath = docRef.path
      docRef.set(display.toCreateMap(uid)).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateDisplay(display: LightDisplay): Result<Unit> {
    val docPath = "displays/${display.id}"
    return try {
      val uid = requireUserId()
      require(display.id.isNotBlank()) { "Display ID must not be blank for update." }
      check(display.ownerId == uid) { "Only the homeowner can edit this display." }
      validateDisplayFields(display)
      db.collection("displays").document(display.id).update(display.toUpdateMap()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleActiveTonight(displayId: String, activeTonight: Boolean): Result<Unit> {
    val docPath = "displays/$displayId"
    return try {
      requireUserId()
      require(displayId.isNotBlank()) { "Display ID must not be blank." }
      db.collection("displays")
        .document(displayId)
        .update(
          mapOf(
            "activeTonight" to activeTonight,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun cheerDisplay(displayId: String): Result<Unit> {
    val docPath = "displays/$displayId"
    return try {
      requireUserId()
      require(displayId.isNotBlank()) { "Display ID must not be blank." }
      db.collection("displays")
        .document(displayId)
        .update(
          mapOf(
            "cheerCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleAcceptingCarolers(display: LightDisplay, accepting: Boolean): Result<Unit> {
    val docPath = "displays/${display.id}"
    return try {
      val uid = requireUserId()
      require(display.id.isNotBlank()) { "Display ID must not be blank." }
      val updates =
        if (display.ownerId == uid) {
          val nextApproaches =
            display.effectiveApproachOptions()
              .toMutableList()
              .apply {
                if (accepting && ApproachOption.ACCEPTING_CAROLERS !in this) {
                  add(ApproachOption.ACCEPTING_CAROLERS)
                } else if (!accepting) {
                  remove(ApproachOption.ACCEPTING_CAROLERS)
                }
              }
              .map { it.wireValue }
          val nextTags =
            display.effectiveCommunityTags()
              .toMutableList()
              .apply {
                if (!accepting) remove(CommunityTag.CAROLERS_WELCOME)
              }
              .map { it.wireValue }
          mapOf(
            "approachOptions" to nextApproaches,
            "communityTags" to nextTags,
            "carolersOverride" to accepting,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        } else {
          mapOf(
            "carolersOverride" to accepting,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        }
      db.collection("displays").document(display.id).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteDisplay(displayId: String): Result<Unit> {
    val docPath = "displays/$displayId"
    return try {
      requireUserId()
      require(displayId.isNotBlank()) { "Display ID must not be blank." }
      db.collection("displays").document(displayId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  fun observeDisplayPhotos(displayId: String): Flow<List<DisplayPhoto>> = flow {
    require(displayId.isNotBlank()) { "Display ID must not be blank." }
    val uid = requireUserId()
    val path = "displays/$displayId/photos"
    emitAll(
      db.collection("displays")
        .document(displayId)
        .collection("photos")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              DisplayPhoto::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun uploadDisplayPhoto(
    displayId: String,
    uploaderName: String,
    caption: String,
    imageBase64: String,
  ): Result<String> {
    var docPath = "displays/$displayId/photos"
    return try {
      val uid = requireUserId()
      require(displayId.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && displayId.length <= 128) {
        "Invalid display ID."
      }
      require(imageBase64.length in 64..350_000) {
        "Photo is too large to upload. Please pick a smaller image."
      }
      val docRef = db.collection("displays").document(displayId).collection("photos").document()
      docPath = docRef.path
      val photo =
        DisplayPhoto(
          displayId = displayId,
          uploaderId = uid,
          uploaderName = uploaderName.trim().ifEmpty { "Twinkle Family" }.take(60),
          caption = caption.trim().take(120),
          imageBase64 = imageBase64,
        )
      docRef.set(photo.toCreateMap(uid)).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteDisplayPhoto(displayId: String, photoId: String): Result<Unit> {
    val docPath = "displays/$displayId/photos/$photoId"
    return try {
      requireUserId()
      require(displayId.isNotBlank() && photoId.isNotBlank()) { "Invalid photo reference." }
      db.collection("displays")
        .document(displayId)
        .collection("photos")
        .document(photoId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun saveRoute(userId: String, route: SavedRoute): Result<String> {
    var docPath = "users/$userId/saved_routes"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(route.name.trim().length in 2..80) { "Route name must be 2–80 characters." }
      require(route.stopIds.size in 2..20) { "Saved route needs 2–20 stops." }
      require(route.stopTitles.size == route.stopIds.size) { "Stop metadata mismatch." }
      val docRef = db.collection("users").document(uid).collection("saved_routes").document()
      docPath = docRef.path
      docRef.set(route.toCreateMap(uid)).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteSavedRoute(userId: String, routeId: String): Result<Unit> {
    val docPath = "users/$userId/saved_routes/$routeId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(routeId.isNotBlank()) { "Route ID must not be blank." }
      db.collection("users").document(uid).collection("saved_routes").document(routeId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleFavorite(
    userId: String,
    displayId: String,
    currentlyFavorited: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId/favorites/$displayId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user favorite toggle." }
      require(displayId.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && displayId.length <= 128) {
        "Invalid display ID."
      }
      val docRef = db.collection("users").document(uid).collection("favorites").document(displayId)
      if (currentlyFavorited) {
        docRef.delete().await()
      } else {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "displayId" to displayId,
              "createdAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
    val docPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      val safeName = displayName.trim().ifEmpty { "Twinkle Family" }.take(60)
      if (!snap.exists()) {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "displayName" to safeName,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun submitReport(
    displayId: String,
    reason: String,
    details: String,
  ): Result<String> {
    var docPath = "reports"
    return try {
      val uid = requireUserId()
      require(displayId.matches(Regex("^[a-zA-Z0-9_\\-]+$")) && displayId.length <= 128) {
        "Invalid display ID."
      }
      val cleanReason = reason.trim().take(80)
      require(cleanReason.length in 3..80) { "Please select a report reason." }
      val cleanDetails = details.trim().take(300)
      val docRef = db.collection("reports").document()
      docPath = docRef.path
      docRef
        .set(
          mapOf(
            "reporterId" to uid,
            "displayId" to displayId,
            "reason" to cleanReason,
            "details" to cleanDetails,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  private fun validateDisplayFields(display: LightDisplay) {
    require(display.title.trim().length in 3..80) {
      "Display name must be between 3 and 80 characters."
    }
    require(display.addressLabel.trim().length in 3..160) {
      "Street address must be between 3 and 160 characters."
    }
    require(display.neighborhood.trim().length in 2..60) {
      "Neighborhood must be between 2 and 60 characters."
    }
    require(display.viewingHours.trim().length in 3..50) {
      "Viewing hours must be between 3 and 50 characters."
    }
    require(display.hostNote.orEmpty().trim().length <= 140) {
      "Host note must be 140 characters or fewer."
    }
    require(display.latitude in -90.0..90.0 && display.longitude in -180.0..180.0) {
      "Please pick a valid map location."
    }
  }
}

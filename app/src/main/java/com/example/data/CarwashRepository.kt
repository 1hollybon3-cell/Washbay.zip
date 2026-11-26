package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CarwashRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

  private fun currentUserEmailLower(): String =
    auth.currentUser?.email?.trim()?.lowercase().orEmpty()

  private fun currentUserDisplayName(): String =
    auth.currentUser?.displayName?.trim()?.take(80)?.ifBlank { null }
      ?: auth.currentUser?.email?.substringBefore("@")?.take(80)
      ?: "Team Member"

  private fun <T> Flow<T>.logFirestoreErrors(
    operationType: OperationType,
    path: String,
    expectedUid: String,
  ): Flow<T> = catch { error ->
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val toLog = firestoreError ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(toLog, operationType, path)
    }
    throw error
  }

  // --- USER LINK & WORKSPACE SETUP ---

  fun observeUserLink(uid: String): Flow<UserLink?> = flow {
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snap -> snap.toObject(UserLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .logFirestoreErrors(OperationType.GET, path, uid)
    )
  }

  suspend fun checkPendingInvite(): Result<StaffInvite?> {
    val emailLower = currentUserEmailLower()
    if (emailLower.isBlank()) return Result.success(null)
    val path = "staff_invites/$emailLower"
    return try {
      requireUserId()
      val snap = db.collection("staff_invites").document(emailLower).get().await()
      val invite = if (snap.exists()) {
        snap.toObject(StaffInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      } else null
      Result.success(invite)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun createShopWorkspace(shopName: String, managerPin: String): Result<UserLink> {
    val cleanName = shopName.trim().take(80)
    val cleanPin = managerPin.trim()
    require(cleanName.isNotBlank()) { "Shop name cannot be empty." }
    require(cleanPin.matches(Regex("^[0-9]{4}$"))) { "Manager PIN must be 4 digits." }
    val uid = requireUserId()
    val email = currentUserEmailLower()
    val displayName = currentUserDisplayName()
    val shopRef = db.collection("shops").document()
    val shopId = shopRef.id
    val joinCode = generateJoinCode(shopId)

    return try {
      val batch = db.batch()
      batch.set(
        shopRef,
        mapOf(
          "name" to cleanName,
          "joinCode" to joinCode,
          "ownerUid" to uid,
          "managerPin" to cleanPin,
          "currencyCode" to "ZAR",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection("shop_codes").document(joinCode),
        mapOf(
          "shopId" to shopId,
          "shopName" to cleanName,
          "ownerUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        shopRef.collection("members").document(uid),
        mapOf(
          "uid" to uid,
          "shopId" to shopId,
          "ownerUid" to uid,
          "email" to email,
          "displayName" to displayName,
          "role" to UserRole.MANAGER.name,
          "staffId" to "",
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        shopRef.collection("scheduleConfig").document("default"),
        mapOf(
          "ownerUid" to uid,
          "openDays" to listOf(1L, 2L, 3L, 4L, 5L, 6L),
          "openTimeMinutes" to 480L,
          "closeTimeMinutes" to 1020L,
          "slotIntervalMinutes" to 30L,
          "maxConcurrentBays" to 2L,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection("users").document(uid),
        mapOf(
          "uid" to uid,
          "email" to email,
          "displayName" to displayName,
          "shopId" to shopId,
          "role" to UserRole.MANAGER.name,
          "staffId" to "",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      val defaultCity = SOUTH_AFRICA_CITY_PRESETS.first()
      batch.set(
        db.collection("public_shops").document(shopId),
        mapOf(
          "shopId" to shopId,
          "shopName" to cleanName,
          "joinCode" to joinCode,
          "ownerUid" to uid,
          "address" to defaultCity.suburbHint,
          "city" to defaultCity.name,
          "latitude" to defaultCity.latitude,
          "longitude" to defaultCity.longitude,
          "startingPriceZar" to 30.0,
          "openHoursLabel" to "08:00 - 17:00",
          "baysCount" to 2L,
          "categories" to listOf("Wash & Dry", "Wash & Vacuum", "Vacuum Only"),
          "listed" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      runCatching { seedDefaultWashMenuIfMissing(shopId, uid, emptyList()) }
      Result.success(
        UserLink(
          id = uid,
          uid = uid,
          email = email,
          displayName = displayName,
          shopId = shopId,
          role = UserRole.MANAGER.name,
          staffId = "",
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "shops/$shopId")
      Result.failure(e)
    }
  }

  suspend fun acceptStaffInvite(invite: StaffInvite): Result<UserLink> {
    val uid = requireUserId()
    val email = currentUserEmailLower()
    val displayName = currentUserDisplayName()
    val shopId = invite.shopId
    return try {
      val batch = db.batch()
      val shopRef = db.collection("shops").document(shopId)
      batch.set(
        shopRef.collection("members").document(uid),
        mapOf(
          "uid" to uid,
          "shopId" to shopId,
          "ownerUid" to invite.ownerUid,
          "email" to email,
          "displayName" to displayName,
          "role" to UserRole.STAFF.name,
          "staffId" to invite.staffId,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection("users").document(uid),
        mapOf(
          "uid" to uid,
          "email" to email,
          "displayName" to displayName,
          "shopId" to shopId,
          "role" to UserRole.STAFF.name,
          "staffId" to invite.staffId,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()

      // Link uid onto StaffProfile so future assignments match uid directly too
      runCatching {
        shopRef.collection("staff").document(invite.staffId)
          .update(
            mapOf(
              "linkedUid" to uid,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
      }

      Result.success(
        UserLink(
          id = uid,
          uid = uid,
          email = email,
          displayName = displayName,
          shopId = shopId,
          role = UserRole.STAFF.name,
          staffId = invite.staffId,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "shops/$shopId/members/$uid")
      Result.failure(e)
    }
  }

  suspend fun joinShopWithCode(rawCode: String): Result<UserLink> {
    val code = rawCode.trim().uppercase()
    require(code.matches(Regex("^[A-Z0-9]{4,12}$"))) { "Enter a valid 4–12 character Shop Code." }
    val uid = requireUserId()
    val email = currentUserEmailLower()
    val displayName = currentUserDisplayName()
    return try {
      val codeSnap = db.collection("shop_codes").document(code).get().await()
      if (!codeSnap.exists()) {
        return Result.failure(IllegalArgumentException("No carwash found for code $code."))
      }
      val lookup = codeSnap.toObject(ShopCodeLookup::class.java)
        ?: return Result.failure(IllegalStateException("Invalid shop code record."))

      // Check if an email-linked staff invite exists for this shop
      val invite = if (email.isNotBlank()) {
        val invSnap = db.collection("staff_invites").document(email).get().await()
        if (invSnap.exists()) invSnap.toObject(StaffInvite::class.java) else null
      } else null

      val matchingStaffId = if (invite != null && invite.shopId == lookup.shopId) invite.staffId else ""
      val batch = db.batch()
      val shopRef = db.collection("shops").document(lookup.shopId)
      batch.set(
        shopRef.collection("members").document(uid),
        mapOf(
          "uid" to uid,
          "shopId" to lookup.shopId,
          "ownerUid" to lookup.ownerUid,
          "email" to email,
          "displayName" to displayName,
          "role" to UserRole.STAFF.name,
          "staffId" to matchingStaffId,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection("users").document(uid),
        mapOf(
          "uid" to uid,
          "email" to email,
          "displayName" to displayName,
          "shopId" to lookup.shopId,
          "role" to UserRole.STAFF.name,
          "staffId" to matchingStaffId,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      if (matchingStaffId.isNotBlank()) {
        runCatching {
          shopRef.collection("staff").document(matchingStaffId)
            .update(mapOf("linkedUid" to uid, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        }
      }
      Result.success(
        UserLink(
          id = uid,
          uid = uid,
          email = email,
          displayName = displayName,
          shopId = lookup.shopId,
          role = UserRole.STAFF.name,
          staffId = matchingStaffId,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, "shop_codes/$code")
      Result.failure(e)
    }
  }

  suspend fun joinShopAsCustomer(rawCode: String): Result<UserLink> {
    val code = rawCode.trim().uppercase()
    require(code.matches(Regex("^[A-Z0-9]{4,12}$"))) { "Enter a valid 4–12 character Shop Code." }
    val uid = requireUserId()
    val email = currentUserEmailLower()
    val displayName = currentUserDisplayName()
    return try {
      val codeSnap = db.collection("shop_codes").document(code).get().await()
      if (!codeSnap.exists()) {
        return Result.failure(IllegalArgumentException("No carwash found for code $code."))
      }
      val lookup = codeSnap.toObject(ShopCodeLookup::class.java)
        ?: return Result.failure(IllegalStateException("Invalid shop code record."))

      val shopRef = db.collection("shops").document(lookup.shopId)
      val existingMember = runCatching { shopRef.collection("members").document(uid).get().await() }.getOrNull()
      val existingUserLink = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()

      val batch = db.batch()
      if (existingMember == null || !existingMember.exists()) {
        batch.set(
          shopRef.collection("members").document(uid),
          mapOf(
            "uid" to uid,
            "shopId" to lookup.shopId,
            "ownerUid" to lookup.ownerUid,
            "email" to email,
            "displayName" to displayName,
            "role" to UserRole.CUSTOMER.name,
            "staffId" to "",
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      if (existingUserLink != null && existingUserLink.exists()) {
        batch.update(
          db.collection("users").document(uid),
          mapOf(
            "shopId" to lookup.shopId,
            "displayName" to displayName,
            "email" to email,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.set(
          db.collection("users").document(uid),
          mapOf(
            "uid" to uid,
            "email" to email,
            "displayName" to displayName,
            "shopId" to lookup.shopId,
            "role" to UserRole.CUSTOMER.name,
            "staffId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()

      Result.success(
        UserLink(
          id = uid,
          uid = uid,
          email = email,
          displayName = displayName,
          shopId = lookup.shopId,
          role = UserRole.CUSTOMER.name,
          staffId = "",
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "shop_codes/$code")
      Result.failure(e)
    }
  }

  suspend fun leaveCustomerShop(): Result<Unit> {
    val uid = requireUserId()
    val path = "users/$uid"
    return try {
      db.collection("users").document(uid).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- PUBLIC DIRECTORY & SHOP SETTINGS ---

  fun observePublicShops(): Flow<List<PublicShopListing>> = flow {
    val path = "public_shops"
    emitAll(
      db.collection("public_shops")
        .whereEqualTo("listed", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(PublicShopListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.shopName.lowercase() }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val toLog = firestoreError ?: (error as? Exception)
          if (toLog != null) {
            handleFirestoreError(toLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeOwnPublicShop(shopId: String): Flow<PublicShopListing?> = flow {
    val uid = requireUserId()
    val path = "public_shops/$shopId"
    emitAll(
      db.collection("public_shops").document(shopId)
        .snapshots()
        .map { it.toObject(PublicShopListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .logFirestoreErrors(OperationType.GET, path, uid)
    )
  }

  suspend fun syncPublicShopListing(
    shop: Shop,
    existingListing: PublicShopListing?,
    services: List<WashService>,
    scheduleConfig: ScheduleConfig,
  ): Result<Unit> {
    if (shop.id.isBlank() || shop.joinCode.isBlank()) return Result.success(Unit)
    val path = "public_shops/${shop.id}"
    return try {
      val uid = requireUserId()
      if (shop.ownerUid != uid) return Result.success(Unit)
      val safeShopName = shop.name.trim().ifBlank { "My Carwash" }.take(80)
      val activeServices = services.filter { it.active }
      val lowestPrice = activeServices.minOfOrNull { it.priceZar } ?: existingListing?.startingPriceZar ?: 30.0
      val categories = activeServices
        .mapNotNull { it.category.trim().take(40).ifBlank { null } }
        .distinct()
        .take(8)
        .ifEmpty { existingListing?.categories ?: listOf("Wash & Dry", "Wash & Vacuum") }
      val openHours = "${formatMinutesAsTime(scheduleConfig.openTimeMinutes)} - ${formatMinutesAsTime(scheduleConfig.closeTimeMinutes)}"
      val bays = scheduleConfig.maxConcurrentBays.coerceIn(1L, 20L)
      val preset = SOUTH_AFRICA_CITY_PRESETS.first()
      val docRef = db.collection("public_shops").document(shop.id)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        docRef.set(
          mapOf(
            "shopId" to shop.id,
            "shopName" to safeShopName,
            "joinCode" to shop.joinCode,
            "ownerUid" to shop.ownerUid,
            "address" to (existingListing?.address?.take(140) ?: preset.suburbHint),
            "city" to (existingListing?.city?.take(60) ?: preset.name),
            "latitude" to (existingListing?.latitude ?: preset.latitude).coerceIn(-90.0, 90.0),
            "longitude" to (existingListing?.longitude ?: preset.longitude).coerceIn(-180.0, 180.0),
            "startingPriceZar" to lowestPrice.coerceIn(0.0, 1_000_000.0),
            "openHoursLabel" to openHours.take(60),
            "baysCount" to bays,
            "categories" to categories,
            "listed" to (existingListing?.listed ?: true),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "shopName" to safeShopName,
            "startingPriceZar" to lowestPrice.coerceIn(0.0, 1_000_000.0),
            "openHoursLabel" to openHours.take(60),
            "baysCount" to bays,
            "categories" to categories,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  // --- SHOP & SCHEDULE OBSERVATION ---

  fun observeShop(shopId: String): Flow<Shop?> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId"
    emitAll(
      db.collection("shops").document(shopId)
        .snapshots()
        .map { it.toObject(Shop::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .logFirestoreErrors(OperationType.GET, path, uid)
    )
  }

  suspend fun updateShopSettings(
    shop: Shop,
    newName: String,
    newPin: String,
    address: String,
    city: String,
    latitude: Double,
    longitude: Double,
    listed: Boolean,
    services: List<WashService>,
    scheduleConfig: ScheduleConfig,
  ): Result<Unit> {
    val cleanName = newName.trim().take(80)
    val cleanPin = newPin.trim()
    val cleanAddress = address.trim().take(140)
    val cleanCity = city.trim().take(60).ifBlank { "Johannesburg" }
    val safeLat = latitude.coerceIn(-90.0, 90.0)
    val safeLng = longitude.coerceIn(-180.0, 180.0)
    require(cleanName.isNotBlank()) { "Shop name is required." }
    require(cleanPin.matches(Regex("^[0-9]{4}$"))) { "PIN must be 4 digits." }
    val path = "shops/${shop.id}"
    return try {
      requireUserId()
      val activeServices = services.filter { it.active }
      val lowestPrice = activeServices.minOfOrNull { it.priceZar } ?: 30.0
      val categories = activeServices
        .mapNotNull { it.category.trim().take(40).ifBlank { null } }
        .distinct()
        .take(8)
        .ifEmpty { listOf("Wash & Dry", "Wash & Vacuum") }
      val openHours = "${formatMinutesAsTime(scheduleConfig.openTimeMinutes)} - ${formatMinutesAsTime(scheduleConfig.closeTimeMinutes)}"
      val bays = scheduleConfig.maxConcurrentBays.coerceIn(1L, 20L)

      val publicDocRef = db.collection("public_shops").document(shop.id)
      val publicExists = runCatching { publicDocRef.get().await().exists() }.getOrDefault(false)

      val batch = db.batch()
      batch.update(
        db.collection("shops").document(shop.id),
        mapOf(
          "name" to cleanName,
          "managerPin" to cleanPin,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (shop.joinCode.isNotBlank()) {
        batch.update(
          db.collection("shop_codes").document(shop.joinCode),
          mapOf("shopName" to cleanName),
        )
      }
      if (publicExists) {
        batch.update(
          publicDocRef,
          mapOf(
            "shopName" to cleanName,
            "address" to cleanAddress,
            "city" to cleanCity,
            "latitude" to safeLat,
            "longitude" to safeLng,
            "startingPriceZar" to lowestPrice.coerceIn(0.0, 1_000_000.0),
            "openHoursLabel" to openHours.take(60),
            "baysCount" to bays,
            "categories" to categories,
            "listed" to listed,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else if (shop.joinCode.isNotBlank()) {
        batch.set(
          publicDocRef,
          mapOf(
            "shopId" to shop.id,
            "shopName" to cleanName,
            "joinCode" to shop.joinCode,
            "ownerUid" to shop.ownerUid,
            "address" to cleanAddress,
            "city" to cleanCity,
            "latitude" to safeLat,
            "longitude" to safeLng,
            "startingPriceZar" to lowestPrice.coerceIn(0.0, 1_000_000.0),
            "openHoursLabel" to openHours.take(60),
            "baysCount" to bays,
            "categories" to categories,
            "listed" to listed,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  fun observeScheduleConfig(shopId: String): Flow<ScheduleConfig> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/scheduleConfig/default"
    emitAll(
      db.collection("shops").document(shopId)
        .collection("scheduleConfig").document("default")
        .snapshots()
        .map { snap ->
          snap.toObject(ScheduleConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: ScheduleConfig()
        }
        .logFirestoreErrors(OperationType.GET, path, uid)
    )
  }

  suspend fun saveScheduleConfig(
    shopId: String,
    ownerUid: String,
    openDays: List<Long>,
    openTimeMinutes: Long,
    closeTimeMinutes: Long,
    slotIntervalMinutes: Long,
    maxConcurrentBays: Long,
  ): Result<Unit> {
    val path = "shops/$shopId/scheduleConfig/default"
    return try {
      requireUserId()
      require(closeTimeMinutes > openTimeMinutes) { "Closing time must be after opening time." }
      val bays = maxConcurrentBays.coerceIn(1L, 20L)
      val openHours = "${formatMinutesAsTime(openTimeMinutes)} - ${formatMinutesAsTime(closeTimeMinutes)}"
      val docRef = db.collection("shops").document(shopId).collection("scheduleConfig").document("default")
      docRef.update(
        mapOf(
          "openDays" to openDays.distinct().sorted(),
          "openTimeMinutes" to openTimeMinutes,
          "closeTimeMinutes" to closeTimeMinutes,
          "slotIntervalMinutes" to slotIntervalMinutes,
          "maxConcurrentBays" to bays,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      runCatching {
        val pubRef = db.collection("public_shops").document(shopId)
        if (pubRef.get().await().exists()) {
          pubRef.update(
            mapOf(
              "openHoursLabel" to openHours.take(60),
              "baysCount" to bays,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  fun observeBlockedSlots(shopId: String, ownerUid: String): Flow<List<BlockedSlot>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/blockedSlots"
    emitAll(
      db.collection("shops").document(shopId).collection("blockedSlots")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(BlockedSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<BlockedSlot> { it.date }.thenBy { it.startTimeMinutes })
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun addBlockedSlot(
    shopId: String,
    ownerUid: String,
    date: String,
    startTimeMinutes: Long,
    endTimeMinutes: Long,
    allDay: Boolean,
    reason: String,
  ): Result<Unit> {
    val path = "shops/$shopId/blockedSlots"
    return try {
      requireUserId()
      val cleanReason = reason.trim().take(120).ifBlank { "Closed / Full" }
      val start = if (allDay) 0L else startTimeMinutes
      val end = if (allDay) 1440L else endTimeMinutes
      require(end > start) { "End time must be after start time." }
      db.collection("shops").document(shopId).collection("blockedSlots").document()
        .set(
          mapOf(
            "ownerUid" to ownerUid,
            "date" to date,
            "startTimeMinutes" to start,
            "endTimeMinutes" to end,
            "allDay" to allDay,
            "reason" to cleanReason,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteBlockedSlot(shopId: String, blockId: String): Result<Unit> {
    val path = "shops/$shopId/blockedSlots/$blockId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("blockedSlots").document(blockId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- SERVICES ---

  fun observeServices(shopId: String, ownerUid: String): Flow<List<WashService>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/services"
    emitAll(
      db.collection("shops").document(shopId).collection("services")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(WashService::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun seedDefaultWashMenuIfMissing(
    shopId: String,
    ownerUid: String,
    existingServices: List<WashService>,
  ): Result<Int> {
    val existingIds = existingServices.map { it.id }.toSet()
    val existingNames = existingServices.map { it.name.trim().lowercase() }.toSet()
    val missing = DEFAULT_WASH_SERVICES.filter { tpl ->
      !existingIds.contains(tpl.docId) && !existingNames.contains(tpl.name.trim().lowercase())
    }
    if (missing.isEmpty()) return Result.success(0)

    val servicesCol = db.collection("shops").document(shopId).collection("services")
    return try {
      requireUserId()
      val batch = db.batch()
      missing.forEach { tpl ->
        batch.set(
          servicesCol.document(tpl.docId),
          mapOf(
            "ownerUid" to ownerUid,
            "name" to tpl.name.take(80),
            "category" to tpl.category.take(40),
            "priceZar" to tpl.priceZar,
            "durationMinutes" to tpl.durationMinutes,
            "active" to true,
            "supplyUsage" to emptyList<Map<String, Any>>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(missing.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "shops/$shopId/services")
      Result.failure(e)
    }
  }

  suspend fun saveService(
    shopId: String,
    ownerUid: String,
    serviceId: String?,
    name: String,
    category: String = "",
    priceZar: Double,
    durationMinutes: Long,
    active: Boolean,
    supplyUsage: List<ServiceSupplyUsage> = emptyList(),
  ): Result<Unit> {
    val cleanName = name.trim().take(80)
    val cleanCategory = category.trim().take(40)
    require(cleanName.isNotBlank()) { "Service name is required." }
    require(priceZar >= 0.0) { "Price cannot be negative." }
    require(durationMinutes in 5L..600L) { "Duration must be between 5 and 600 minutes." }
    val usageMaps = supplyUsage
      .filter { it.inventoryItemId.isNotBlank() && it.quantityUsed > 0.0 }
      .take(20)
      .map { u ->
        mapOf(
          "inventoryItemId" to u.inventoryItemId,
          "itemName" to u.itemName.trim().take(80),
          "unit" to u.unit.trim().take(24),
          "quantityUsed" to u.quantityUsed.coerceAtLeast(0.0),
        )
      }
    val col = db.collection("shops").document(shopId).collection("services")
    val docRef = if (serviceId.isNullOrBlank()) col.document() else col.document(serviceId)
    return try {
      requireUserId()
      if (serviceId.isNullOrBlank()) {
        docRef.set(
          mapOf(
            "ownerUid" to ownerUid,
            "name" to cleanName,
            "category" to cleanCategory,
            "priceZar" to priceZar,
            "durationMinutes" to durationMinutes,
            "active" to active,
            "supplyUsage" to usageMaps,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "name" to cleanName,
            "category" to cleanCategory,
            "priceZar" to priceZar,
            "durationMinutes" to durationMinutes,
            "active" to active,
            "supplyUsage" to usageMaps,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (serviceId == null) OperationType.CREATE else OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteService(shopId: String, serviceId: String): Result<Unit> {
    val path = "shops/$shopId/services/$serviceId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("services").document(serviceId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- CUSTOMERS ---

  fun observeCustomers(shopId: String, ownerUid: String): Flow<List<Customer>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/customers"
    emitAll(
      db.collection("shops").document(shopId).collection("customers")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun saveCustomer(
    shopId: String,
    ownerUid: String,
    customerId: String?,
    name: String,
    phone: String,
    notes: String,
    vehicles: List<CustomerVehicle> = emptyList(),
    loyaltyCount: Long = 0L,
    loyaltyTarget: Long = 10L,
    totalWashes: Long = 0L,
  ): Result<String> {
    val cleanName = name.trim().take(80)
    val cleanPhone = phone.trim().take(30)
    val cleanNotes = notes.trim().take(500)
    require(cleanName.isNotBlank()) { "Customer name is required." }
    require(cleanPhone.isNotBlank()) { "Customer phone is required." }
    val cleanVehicles = vehicles
      .filter { it.makeModel.isNotBlank() }
      .take(10)
      .map { v ->
        mapOf(
          "makeModel" to v.makeModel.trim().take(80),
          "plate" to v.plate.trim().uppercase().take(24),
          "color" to v.color.trim().take(30),
        )
      }
    val safeTarget = loyaltyTarget.coerceIn(1L, 100L)
    val safeLoyalty = loyaltyCount.coerceIn(0L, 1000L)
    val safeTotal = totalWashes.coerceIn(0L, 100000L)
    val col = db.collection("shops").document(shopId).collection("customers")
    val docRef = if (customerId.isNullOrBlank()) col.document() else col.document(customerId)
    return try {
      requireUserId()
      if (customerId.isNullOrBlank()) {
        docRef.set(
          mapOf(
            "ownerUid" to ownerUid,
            "name" to cleanName,
            "phone" to cleanPhone,
            "notes" to cleanNotes,
            "vehicles" to cleanVehicles,
            "loyaltyCount" to safeLoyalty,
            "loyaltyTarget" to safeTarget,
            "totalWashes" to safeTotal,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "name" to cleanName,
            "phone" to cleanPhone,
            "notes" to cleanNotes,
            "vehicles" to cleanVehicles,
            "loyaltyCount" to safeLoyalty,
            "loyaltyTarget" to safeTarget,
            "totalWashes" to safeTotal,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (customerId == null) OperationType.CREATE else OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  // --- STAFF ---

  fun observeStaffForManager(shopId: String, ownerUid: String): Flow<List<StaffProfile>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/staff"
    emitAll(
      db.collection("shops").document(shopId).collection("staff")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<StaffProfile> { it.active }.thenBy { it.name.lowercase() })
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  fun observeOwnStaffProfile(shopId: String, staffUid: String): Flow<List<StaffProfile>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/staff"
    emitAll(
      db.collection("shops").document(shopId).collection("staff")
        .whereEqualTo("linkedUid", staffUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun saveStaffMember(
    shopId: String,
    shopName: String,
    ownerUid: String,
    existing: StaffProfile?,
    name: String,
    phone: String,
    roleTitle: String,
    active: Boolean,
    linkedEmail: String,
    commissionType: CommissionType,
    commissionValue: Double,
  ): Result<String> {
    val cleanName = name.trim().take(80)
    val cleanPhone = phone.trim().take(30)
    val cleanRoleTitle = roleTitle.trim().take(50).ifBlank { "Washer" }
    val cleanEmail = linkedEmail.trim().lowercase().take(160)
    require(cleanName.isNotBlank()) { "Staff name is required." }
    require(commissionValue >= 0.0) { "Commission cannot be negative." }
    if (commissionType == CommissionType.PERCENTAGE) {
      require(commissionValue <= 100.0) { "Percentage commission cannot exceed 100%." }
    }

    val col = db.collection("shops").document(shopId).collection("staff")
    val docRef = if (existing == null || existing.id.isBlank()) col.document() else col.document(existing.id)
    val staffId = docRef.id

    return try {
      requireUserId()
      if (existing == null || existing.id.isBlank()) {
        docRef.set(
          mapOf(
            "ownerUid" to ownerUid,
            "name" to cleanName,
            "phone" to cleanPhone,
            "roleTitle" to cleanRoleTitle,
            "active" to active,
            "linkedEmail" to cleanEmail,
            "linkedUid" to "",
            "commissionType" to commissionType.name,
            "commissionValue" to commissionValue,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        val nextUid = if (existing.linkedEmail == cleanEmail) existing.linkedUid else ""
        docRef.update(
          mapOf(
            "name" to cleanName,
            "phone" to cleanPhone,
            "roleTitle" to cleanRoleTitle,
            "active" to active,
            "linkedEmail" to cleanEmail,
            "linkedUid" to nextUid,
            "commissionType" to commissionType.name,
            "commissionValue" to commissionValue,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      // Sync email invite document if an email is configured
      val previousEmail = existing?.linkedEmail?.trim()?.lowercase().orEmpty()
      if (previousEmail.isNotBlank() && previousEmail != cleanEmail) {
        runCatching { db.collection("staff_invites").document(previousEmail).delete().await() }
      }
      if (cleanEmail.isNotBlank() && cleanEmail.contains("@")) {
        val inviteRef = db.collection("staff_invites").document(cleanEmail)
        val existingInvite = runCatching { inviteRef.get().await() }.getOrNull()
        if (existingInvite != null && existingInvite.exists()) {
          inviteRef.update(
            mapOf(
              "shopName" to shopName.take(80),
              "staffId" to staffId,
              "staffName" to cleanName,
              "email" to cleanEmail,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        } else {
          inviteRef.set(
            mapOf(
              "shopId" to shopId,
              "shopName" to shopName.take(80),
              "ownerUid" to ownerUid,
              "staffId" to staffId,
              "staffName" to cleanName,
              "email" to cleanEmail,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }

      Result.success(staffId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  // --- BOOKINGS ---

  fun observeBookingsForManager(shopId: String, ownerUid: String): Flow<List<Booking>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/bookings"
    emitAll(
      db.collection("shops").document(shopId).collection("bookings")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<Booking> { it.scheduledDate }.thenBy { it.startTimeMinutes })
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  fun observeBookingsForStaff(
    shopId: String,
    staffUid: String,
    staffEmailLower: String,
  ): Flow<List<Booking>> {
    val col = db.collection("shops").document(shopId).collection("bookings")
    val path = "shops/$shopId/bookings"
    val byUidFlow =
      col.whereEqualTo("assignedStaffUid", staffUid)
        .snapshots()
        .map { snap -> snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .logFirestoreErrors(OperationType.LIST, path, staffUid)

    if (staffEmailLower.isBlank()) {
      return byUidFlow.map { list ->
        list.sortedWith(compareBy<Booking> { it.scheduledDate }.thenBy { it.startTimeMinutes })
      }
    }

    val byEmailFlow =
      col.whereEqualTo("assignedStaffEmail", staffEmailLower)
        .snapshots()
        .map { snap -> snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .logFirestoreErrors(OperationType.LIST, path, staffUid)

    return combine(byUidFlow, byEmailFlow) { a, b ->
      (a + b).distinctBy { it.id }
        .sortedWith(compareBy<Booking> { it.scheduledDate }.thenBy { it.startTimeMinutes })
    }
  }

  fun observeBookingsForCustomer(shopId: String, customerUid: String): Flow<List<Booking>> = flow {
    val path = "shops/$shopId/bookings"
    emitAll(
      db.collection("shops").document(shopId).collection("bookings")
        .whereEqualTo("customerUid", customerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<Booking> { it.scheduledDate }.thenByDescending { it.startTimeMinutes })
        }
        .logFirestoreErrors(OperationType.LIST, path, customerUid)
    )
  }

  fun observeSlotLocks(shopId: String, ownerUid: String): Flow<List<SlotLock>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/slotLocks"
    emitAll(
      db.collection("shops").document(shopId).collection("slotLocks")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(SlotLock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun submitOnlineBookingRequest(
    shopId: String,
    ownerUid: String,
    source: BookingSource,
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn>,
    scheduledDate: String,
    startTimeMinutes: Long,
    notes: String,
  ): Result<Unit> {
    val cleanName = customerName.trim().take(80)
    val cleanPhone = customerPhone.trim().take(30)
    val cleanCar = carDetails.trim().take(100)
    val cleanPlate = carPlate.trim().uppercase().take(24)
    val cleanNotes = notes.trim().take(500)
    require(cleanName.isNotBlank()) { "Your name is required." }
    require(cleanPhone.isNotBlank()) { "Your phone number is required." }
    require(cleanCar.isNotBlank()) { "Vehicle details are required." }

    val cleanAddOns = selectedAddOns.distinctBy { it.id }.take(10)
    val addOnNames = cleanAddOns.map { it.shortLabel.trim().take(40) }
    val addOnTotalZar = cleanAddOns.sumOf { it.priceZar.coerceAtLeast(0.0) }
    val totalZar = calculateBookingTotalZar(service.priceZar, cleanAddOns, redeemLoyalty = false)
    val duration = calculateBookingDurationMinutes(service.durationMinutes, cleanAddOns)

    val path = "shops/$shopId/bookings"
    return try {
      val uid = requireUserId()
      val effectiveCustomerUid = if (source == BookingSource.ONLINE) uid else ""
      db.collection("shops").document(shopId).collection("bookings").document()
        .set(
          mapOf(
            "ownerUid" to ownerUid,
            "bookingSource" to source.name,
            "customerUid" to effectiveCustomerUid,
            "customerId" to "",
            "customerName" to cleanName,
            "customerPhone" to cleanPhone,
            "carDetails" to cleanCar,
            "carPlate" to cleanPlate,
            "serviceId" to service.id,
            "serviceName" to service.name.take(80),
            "servicePriceZar" to totalZar,
            "addOnNames" to addOnNames,
            "addOnTotalZar" to addOnTotalZar,
            "scheduledDate" to scheduledDate,
            "startTimeMinutes" to startTimeMinutes,
            "durationMinutes" to duration,
            "status" to BookingStatus.PENDING_APPROVAL.name,
            "assignedStaffId" to "",
            "assignedStaffName" to "",
            "assignedStaffUid" to "",
            "assignedStaffEmail" to "",
            "paymentStatus" to PaymentStatus.UNPAID.name,
            "paymentMethod" to PaymentMethod.NONE.name,
            "staffShareZar" to 0.0,
            "staffSharePaid" to false,
            "inspectionDone" to false,
            "inspectionFlags" to emptyList<String>(),
            "inspectionZones" to emptyList<String>(),
            "inspectionNotes" to "",
            "inspectionSignature" to "",
            "inspectionSignedBy" to "",
            "inspectedBy" to "",
            "inventoryDeducted" to false,
            "loyaltyRedeemed" to false,
            "notes" to cleanNotes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun cancelOwnPendingBooking(shopId: String, bookingId: String): Result<Unit> {
    val path = "shops/$shopId/bookings/$bookingId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("bookings").document(bookingId)
        .update(
          mapOf(
            "status" to BookingStatus.CANCELLED.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveBooking(
    shopId: String,
    ownerUid: String,
    existing: Booking?,
    customerId: String,
    existingCustomer: Customer?,
    customerName: String,
    customerPhone: String,
    carDetails: String,
    carPlate: String,
    service: WashService,
    selectedAddOns: List<ServiceAddOn> = emptyList(),
    scheduledDate: String,
    startTimeMinutes: Long,
    assignedStaff: StaffProfile?,
    notes: String,
    redeemLoyalty: Boolean = false,
  ): Result<Unit> {
    val cleanCustomerName = customerName.trim().take(80)
    val cleanCustomerPhone = customerPhone.trim().take(30)
    val cleanCarDetails = carDetails.trim().take(100)
    val cleanCarPlate = carPlate.trim().uppercase().take(24)
    val cleanNotes = notes.trim().take(500)
    require(cleanCustomerName.isNotBlank()) { "Customer name is required." }
    require(cleanCarDetails.isNotBlank()) { "Car details are required." }

    val cleanAddOns = selectedAddOns.distinctBy { it.id }.take(10)
    val addOnNames = cleanAddOns.map { it.shortLabel.trim().take(40) }
    val rawAddOnTotal = cleanAddOns.sumOf { it.priceZar.coerceAtLeast(0.0) }
    val effectiveDuration = calculateBookingDurationMinutes(service.durationMinutes, cleanAddOns)

    return try {
      requireUserId()
      val newVehicle = CustomerVehicle(
        makeModel = cleanCarDetails.take(80),
        plate = cleanCarPlate,
        color = "",
      )

      // Auto-create customer record if creating a new manual booking without an existing customerId
      var resolvedCustomerId = customerId
      if (resolvedCustomerId.isBlank() && cleanCustomerPhone.isNotBlank()) {
        val createdId = saveCustomer(
          shopId = shopId,
          ownerUid = ownerUid,
          customerId = null,
          name = cleanCustomerName,
          phone = cleanCustomerPhone,
          notes = "",
          vehicles = listOf(newVehicle),
        ).getOrNull()
        if (!createdId.isNullOrBlank()) resolvedCustomerId = createdId
      }

      val col = db.collection("shops").document(shopId).collection("bookings")
      val docRef = if (existing == null || existing.id.isBlank()) col.document() else col.document(existing.id)

      val staffId = assignedStaff?.id.orEmpty()
      val staffName = assignedStaff?.name.orEmpty()
      val staffUid = assignedStaff?.linkedUid.orEmpty()
      val staffEmail = assignedStaff?.linkedEmail?.lowercase().orEmpty()

      if (existing == null || existing.id.isBlank()) {
        val canRedeem = redeemLoyalty && existingCustomer != null && existingCustomer.isRewardReady
        val addOnTotalZar = if (canRedeem) 0.0 else rawAddOnTotal
        val effectivePrice = calculateBookingTotalZar(service.priceZar, cleanAddOns, canRedeem)
        val batch = db.batch()
        batch.set(
          docRef,
          mapOf(
            "ownerUid" to ownerUid,
            "bookingSource" to BookingSource.SHOP.name,
            "customerUid" to "",
            "customerId" to resolvedCustomerId,
            "customerName" to cleanCustomerName,
            "customerPhone" to cleanCustomerPhone,
            "carDetails" to cleanCarDetails,
            "carPlate" to cleanCarPlate,
            "serviceId" to service.id,
            "serviceName" to service.name.take(80),
            "servicePriceZar" to effectivePrice,
            "addOnNames" to addOnNames,
            "addOnTotalZar" to addOnTotalZar,
            "scheduledDate" to scheduledDate,
            "startTimeMinutes" to startTimeMinutes,
            "durationMinutes" to effectiveDuration,
            "status" to BookingStatus.BOOKED.name,
            "assignedStaffId" to staffId,
            "assignedStaffName" to staffName.take(80),
            "assignedStaffUid" to staffUid,
            "assignedStaffEmail" to staffEmail,
            "paymentStatus" to if (canRedeem) PaymentStatus.PAID.name else PaymentStatus.UNPAID.name,
            "paymentMethod" to if (canRedeem) PaymentMethod.OTHER.name else PaymentMethod.NONE.name,
            "staffShareZar" to 0.0,
            "staffSharePaid" to false,
            "inspectionDone" to false,
            "inspectionFlags" to emptyList<String>(),
            "inspectionZones" to emptyList<String>(),
            "inspectionNotes" to "",
            "inspectionSignature" to "",
            "inspectionSignedBy" to "",
            "inspectedBy" to "",
            "inventoryDeducted" to false,
            "loyaltyRedeemed" to canRedeem,
            "notes" to cleanNotes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.set(
          db.collection("shops").document(shopId).collection("slotLocks").document(docRef.id),
          mapOf(
            "ownerUid" to ownerUid,
            "date" to scheduledDate,
            "startTimeMinutes" to startTimeMinutes,
            "durationMinutes" to effectiveDuration,
            "active" to true,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

        // Update existing customer's saved vehicles and loyalty points if redeemed
        if (existingCustomer != null && existingCustomer.id.isNotBlank()) {
          val hasVehicle = existingCustomer.vehicles.any { v ->
            (cleanCarPlate.isNotBlank() && v.plate.equals(cleanCarPlate, ignoreCase = true)) ||
              v.makeModel.equals(cleanCarDetails, ignoreCase = true)
          }
          val updatedVehicles = if (!hasVehicle && existingCustomer.vehicles.size < 10) {
            existingCustomer.vehicles + newVehicle
          } else {
            existingCustomer.vehicles
          }
          val nextLoyalty = if (canRedeem) {
            (existingCustomer.loyaltyCount - existingCustomer.loyaltyTarget).coerceAtLeast(0L)
          } else {
            existingCustomer.loyaltyCount
          }
          if (!hasVehicle || canRedeem) {
            val custRef = db.collection("shops").document(shopId).collection("customers").document(existingCustomer.id)
            batch.update(
              custRef,
              mapOf(
                "vehicles" to updatedVehicles.map { v ->
                  mapOf(
                    "makeModel" to v.makeModel.take(80),
                    "plate" to v.plate.uppercase().take(24),
                    "color" to v.color.take(30),
                  )
                },
                "loyaltyCount" to nextLoyalty,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
        batch.commit().await()
      } else {
        val currentStatus = existing.statusEnum()
        val addOnTotalZar = if (existing.loyaltyRedeemed) 0.0 else rawAddOnTotal
        val effectivePrice = calculateBookingTotalZar(service.priceZar, cleanAddOns, existing.loyaltyRedeemed)
        val newShare = if (currentStatus == BookingStatus.COMPLETED) {
          calculateStaffShare(effectivePrice, assignedStaff)
        } else 0.0

        val batch = db.batch()
        batch.update(
          docRef,
          mapOf(
            "customerId" to resolvedCustomerId,
            "customerName" to cleanCustomerName,
            "customerPhone" to cleanCustomerPhone,
            "carDetails" to cleanCarDetails,
            "carPlate" to cleanCarPlate,
            "serviceId" to service.id,
            "serviceName" to service.name.take(80),
            "servicePriceZar" to effectivePrice,
            "addOnNames" to addOnNames,
            "addOnTotalZar" to addOnTotalZar,
            "scheduledDate" to scheduledDate,
            "startTimeMinutes" to startTimeMinutes,
            "durationMinutes" to effectiveDuration,
            "assignedStaffId" to staffId,
            "assignedStaffName" to staffName.take(80),
            "assignedStaffUid" to staffUid,
            "assignedStaffEmail" to staffEmail,
            "staffShareZar" to newShare,
            "notes" to cleanNotes,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        val lockActive = currentStatus == BookingStatus.BOOKED || currentStatus == BookingStatus.IN_PROGRESS
        batch.set(
          db.collection("shops").document(shopId).collection("slotLocks").document(docRef.id),
          mapOf(
            "ownerUid" to ownerUid,
            "date" to scheduledDate,
            "startTimeMinutes" to startTimeMinutes,
            "durationMinutes" to effectiveDuration,
            "active" to lockActive,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "shops/$shopId/bookings")
      Result.failure(e)
    }
  }

  suspend fun savePreWashInspection(
    shopId: String,
    bookingId: String,
    flags: List<String>,
    zones: List<String>,
    notes: String,
    signatureEncoded: String,
    signedBy: String,
    inspectorNameOverride: String? = null,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/$bookingId"
    return try {
      requireUserId()
      val cleanFlags = flags.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(15)
      val cleanZones = zones.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(16)
      val cleanNotes = notes.trim().take(400)
      val cleanSig = signatureEncoded.trim().take(4000)
      val cleanSigner = signedBy.trim().take(80)
      require(cleanSig.isNotBlank()) { "Customer or bay-lead signature is required." }
      val actor = inspectorNameOverride?.trim()?.take(80)?.ifBlank { null } ?: currentUserDisplayName()
      db.collection("shops").document(shopId).collection("bookings").document(bookingId)
        .update(
          mapOf(
            "inspectionDone" to true,
            "inspectionFlags" to cleanFlags,
            "inspectionZones" to cleanZones,
            "inspectionNotes" to cleanNotes,
            "inspectionSignature" to cleanSig,
            "inspectionSignedBy" to cleanSigner,
            "inspectionAt" to FieldValue.serverTimestamp(),
            "inspectedBy" to actor,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun approvePendingBooking(
    shopId: String,
    ownerUid: String,
    booking: Booking,
    assignedStaff: StaffProfile?,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val shopRef = db.collection("shops").document(shopId)
      val batch = db.batch()
      val staffId = assignedStaff?.id ?: booking.assignedStaffId
      val staffName = assignedStaff?.name?.take(80) ?: booking.assignedStaffName
      val staffUid = assignedStaff?.linkedUid ?: booking.assignedStaffUid
      val staffEmail = assignedStaff?.linkedEmail?.lowercase() ?: booking.assignedStaffEmail
      batch.update(
        shopRef.collection("bookings").document(booking.id),
        mapOf(
          "status" to BookingStatus.BOOKED.name,
          "assignedStaffId" to staffId,
          "assignedStaffName" to staffName,
          "assignedStaffUid" to staffUid,
          "assignedStaffEmail" to staffEmail,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        shopRef.collection("slotLocks").document(booking.id),
        mapOf(
          "ownerUid" to ownerUid,
          "date" to booking.scheduledDate,
          "startTimeMinutes" to booking.startTimeMinutes,
          "durationMinutes" to booking.durationMinutes,
          "active" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingStatusAsManager(
    shopId: String,
    ownerUid: String,
    booking: Booking,
    newStatus: BookingStatus,
    assignedStaff: StaffProfile?,
    service: WashService?,
    inventoryItems: List<InventoryItem>,
    customer: Customer?,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val share = if (newStatus == BookingStatus.COMPLETED) {
        calculateStaffShare(booking.servicePriceZar, assignedStaff)
      } else {
        0.0
      }
      val updates = mutableMapOf<String, Any>(
        "status" to newStatus.name,
        "staffShareZar" to share,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      val isFirstCompletion = newStatus == BookingStatus.COMPLETED && booking.completedAt == null
      if (isFirstCompletion) {
        updates["completedAt"] = FieldValue.serverTimestamp()
      }

      val shopRef = db.collection("shops").document(shopId)
      val batch = db.batch()

      // Auto-deduct service supply recipe once on first completion
      if (newStatus == BookingStatus.COMPLETED && !booking.inventoryDeducted && service != null && service.supplyUsage.isNotEmpty()) {
        val qtyTracker = inventoryItems.associate { it.id to it.currentQuantity }.toMutableMap()
        val itemMap = inventoryItems.associateBy { it.id }
        var anyDeducted = false
        service.supplyUsage.forEach { usage ->
          val item = itemMap[usage.inventoryItemId]
          if (item != null && usage.quantityUsed > 0.0) {
            val currentQty = qtyTracker[item.id] ?: item.currentQuantity
            val nextQty = (currentQty - usage.quantityUsed).coerceAtLeast(0.0)
            qtyTracker[item.id] = nextQty
            anyDeducted = true

            batch.update(
              shopRef.collection("inventory").document(item.id),
              mapOf(
                "currentQuantity" to nextQty,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            batch.set(
              shopRef.collection("inventoryLogs").document(),
              mapOf(
                "ownerUid" to ownerUid,
                "itemId" to item.id,
                "itemName" to item.name,
                "changeType" to InventoryChangeType.DEDUCTION.name,
                "deltaQuantity" to -usage.quantityUsed,
                "resultingQuantity" to nextQty,
                "note" to "Auto: ${booking.serviceName} (${booking.carDetails})".take(200),
                "actorName" to currentUserDisplayName(),
                "createdAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
        if (anyDeducted) {
          updates["inventoryDeducted"] = true
        }
      }

      // Increment customer total washes & loyalty wash counter on first completion
      if (isFirstCompletion && customer != null && customer.id.isNotBlank()) {
        val nextTotal = (customer.totalWashes + 1L).coerceAtMost(100000L)
        val nextLoyalty = if (booking.loyaltyRedeemed) {
          customer.loyaltyCount
        } else {
          (customer.loyaltyCount + 1L).coerceAtMost(1000L)
        }
        batch.update(
          shopRef.collection("customers").document(customer.id),
          mapOf(
            "totalWashes" to nextTotal,
            "loyaltyCount" to nextLoyalty,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.update(shopRef.collection("bookings").document(booking.id), updates)
      val lockActive = newStatus == BookingStatus.BOOKED || newStatus == BookingStatus.IN_PROGRESS
      batch.set(
        shopRef.collection("slotLocks").document(booking.id),
        mapOf(
          "ownerUid" to ownerUid,
          "date" to booking.scheduledDate,
          "startTimeMinutes" to booking.startTimeMinutes,
          "durationMinutes" to booking.durationMinutes,
          "active" to lockActive,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun reconcileSlotLocks(
    shopId: String,
    ownerUid: String,
    bookings: List<Booking>,
    existingLocks: List<SlotLock>,
  ): Result<Unit> {
    val lockMap = existingLocks.associateBy { it.id }
    val staleOrMissing = bookings.filter { b ->
      val shouldBeActive = b.statusEnum() == BookingStatus.BOOKED || b.statusEnum() == BookingStatus.IN_PROGRESS
      val existing = lockMap[b.id]
      if (existing == null) shouldBeActive
      else existing.active != shouldBeActive ||
        existing.date != b.scheduledDate ||
        existing.startTimeMinutes != b.startTimeMinutes ||
        existing.durationMinutes != b.durationMinutes
    }.take(25)
    if (staleOrMissing.isEmpty()) return Result.success(Unit)
    return try {
      requireUserId()
      val batch = db.batch()
      val col = db.collection("shops").document(shopId).collection("slotLocks")
      staleOrMissing.forEach { b ->
        val shouldBeActive = b.statusEnum() == BookingStatus.BOOKED || b.statusEnum() == BookingStatus.IN_PROGRESS
        batch.set(
          col.document(b.id),
          mapOf(
            "ownerUid" to ownerUid,
            "date" to b.scheduledDate,
            "startTimeMinutes" to b.startTimeMinutes,
            "durationMinutes" to b.durationMinutes,
            "active" to shouldBeActive,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "shops/$shopId/slotLocks")
      Result.failure(e)
    }
  }

  suspend fun reconcileCompletedSupplies(
    shopId: String,
    ownerUid: String,
    booking: Booking,
    service: WashService,
    inventoryItems: List<InventoryItem>,
  ): Result<Unit> {
    if (booking.inventoryDeducted || service.supplyUsage.isEmpty()) return Result.success(Unit)
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val shopRef = db.collection("shops").document(shopId)
      val batch = db.batch()
      val qtyTracker = inventoryItems.associate { it.id to it.currentQuantity }.toMutableMap()
      val itemMap = inventoryItems.associateBy { it.id }
      var anyDeducted = false
      service.supplyUsage.forEach { usage ->
        val item = itemMap[usage.inventoryItemId]
        if (item != null && usage.quantityUsed > 0.0) {
          val currentQty = qtyTracker[item.id] ?: item.currentQuantity
          val nextQty = (currentQty - usage.quantityUsed).coerceAtLeast(0.0)
          qtyTracker[item.id] = nextQty
          anyDeducted = true
          batch.update(
            shopRef.collection("inventory").document(item.id),
            mapOf("currentQuantity" to nextQty, "updatedAt" to FieldValue.serverTimestamp()),
          )
          batch.set(
            shopRef.collection("inventoryLogs").document(),
            mapOf(
              "ownerUid" to ownerUid,
              "itemId" to item.id,
              "itemName" to item.name,
              "changeType" to InventoryChangeType.DEDUCTION.name,
              "deltaQuantity" to -usage.quantityUsed,
              "resultingQuantity" to nextQty,
              "note" to "Auto: ${booking.serviceName} (${booking.carDetails})".take(200),
              "actorName" to currentUserDisplayName(),
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }
      if (anyDeducted) {
        batch.update(
          shopRef.collection("bookings").document(booking.id),
          mapOf("inventoryDeducted" to true, "updatedAt" to FieldValue.serverTimestamp()),
        )
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingStatusAsStaff(
    shopId: String,
    booking: Booking,
    newStatus: BookingStatus,
    notes: String? = null,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val updates = mutableMapOf<String, Any>(
        "status" to newStatus.name,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (newStatus == BookingStatus.COMPLETED) {
        updates["completedAt"] = FieldValue.serverTimestamp()
      }
      if (notes != null) {
        updates["notes"] = notes.trim().take(500)
      }
      db.collection("shops").document(shopId).collection("bookings").document(booking.id)
        .update(updates)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun assignStaffToBooking(
    shopId: String,
    booking: Booking,
    staff: StaffProfile?,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val isCompleted = booking.statusEnum() == BookingStatus.COMPLETED
      val share = if (isCompleted) calculateStaffShare(booking.servicePriceZar, staff) else 0.0
      db.collection("shops").document(shopId).collection("bookings").document(booking.id)
        .update(
          mapOf(
            "assignedStaffId" to staff?.id.orEmpty(),
            "assignedStaffName" to (staff?.name?.take(80).orEmpty()),
            "assignedStaffUid" to staff?.linkedUid.orEmpty(),
            "assignedStaffEmail" to (staff?.linkedEmail?.lowercase().orEmpty()),
            "staffShareZar" to share,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingPayment(
    shopId: String,
    booking: Booking,
    paymentStatus: PaymentStatus,
    paymentMethod: PaymentMethod,
    assignedStaff: StaffProfile?,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val finalMethod = if (paymentStatus == PaymentStatus.PAID) {
        if (paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else paymentMethod
      } else {
        PaymentMethod.NONE
      }
      val share = if (booking.statusEnum() == BookingStatus.COMPLETED) {
        calculateStaffShare(booking.servicePriceZar, assignedStaff)
      } else {
        0.0
      }
      val updates = mutableMapOf<String, Any>(
        "paymentStatus" to paymentStatus.name,
        "paymentMethod" to finalMethod.name,
        "staffShareZar" to share,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      db.collection("shops").document(shopId).collection("bookings").document(booking.id)
        .update(updates)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markStaffSharesPaid(
    shopId: String,
    bookingsWithShare: List<Pair<Booking, Double>>,
  ): Result<Unit> {
    val eligible = bookingsWithShare.filter { (b, share) ->
      b.statusEnum() == BookingStatus.COMPLETED &&
        share > 0.0 &&
        !b.staffSharePaid
    }
    if (eligible.isEmpty()) return Result.success(Unit)
    return try {
      requireUserId()
      val batch = db.batch()
      val col = db.collection("shops").document(shopId).collection("bookings")
      eligible.forEach { (b, share) ->
        batch.update(
          col.document(b.id),
          mapOf(
            "staffShareZar" to share,
            "staffSharePaid" to true,
            "staffSharePaidAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "shops/$shopId/bookings")
      Result.failure(e)
    }
  }

  suspend fun toggleSingleSharePaid(
    shopId: String,
    booking: Booking,
    computedShareZar: Double,
    paid: Boolean,
  ): Result<Unit> {
    val path = "shops/$shopId/bookings/${booking.id}"
    return try {
      requireUserId()
      val updates = mutableMapOf<String, Any>(
        "staffSharePaid" to paid,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (booking.staffShareZar <= 0.0 && computedShareZar > 0.0) {
        updates["staffShareZar"] = computedShareZar
      }
      if (paid) {
        updates["staffSharePaidAt"] = FieldValue.serverTimestamp()
      }
      db.collection("shops").document(shopId).collection("bookings").document(booking.id)
        .update(updates)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  // --- INVENTORY & LOGS ---

  fun observeInventory(shopId: String, ownerUid: String): Flow<List<InventoryItem>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/inventory"
    emitAll(
      db.collection("shops").document(shopId).collection("inventory")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<InventoryItem> { it.isLowStock }.thenBy { it.name.lowercase() })
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  fun observeInventoryLogs(shopId: String, ownerUid: String): Flow<List<InventoryLog>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/inventoryLogs"
    emitAll(
      db.collection("shops").document(shopId).collection("inventoryLogs")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(InventoryLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun createInventoryItem(
    shopId: String,
    ownerUid: String,
    name: String,
    unit: String,
    initialQty: Double,
    minStockLevel: Double,
  ): Result<Unit> {
    val cleanName = name.trim().take(80)
    val cleanUnit = unit.trim().take(24).ifBlank { "units" }
    require(cleanName.isNotBlank()) { "Item name is required." }
    require(initialQty >= 0.0) { "Initial stock cannot be negative." }
    require(minStockLevel >= 0.0) { "Minimum level cannot be negative." }

    val shopRef = db.collection("shops").document(shopId)
    val itemRef = shopRef.collection("inventory").document()
    val logRef = shopRef.collection("inventoryLogs").document()

    return try {
      requireUserId()
      val batch = db.batch()
      batch.set(
        itemRef,
        mapOf(
          "ownerUid" to ownerUid,
          "name" to cleanName,
          "unit" to cleanUnit,
          "currentQuantity" to initialQty,
          "minStockLevel" to minStockLevel,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        logRef,
        mapOf(
          "ownerUid" to ownerUid,
          "itemId" to itemRef.id,
          "itemName" to cleanName,
          "changeType" to InventoryChangeType.DELIVERY.name,
          "deltaQuantity" to initialQty,
          "resultingQuantity" to initialQty,
          "note" to "Initial stock added",
          "actorName" to currentUserDisplayName(),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, itemRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateInventoryMeta(
    shopId: String,
    itemId: String,
    name: String,
    unit: String,
    minStockLevel: Double,
  ): Result<Unit> {
    val cleanName = name.trim().take(80)
    val cleanUnit = unit.trim().take(24).ifBlank { "units" }
    require(cleanName.isNotBlank()) { "Item name is required." }
    require(minStockLevel >= 0.0) { "Minimum level cannot be negative." }
    val path = "shops/$shopId/inventory/$itemId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("inventory").document(itemId)
        .update(
          mapOf(
            "name" to cleanName,
            "unit" to cleanUnit,
            "minStockLevel" to minStockLevel,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun adjustInventoryStock(
    shopId: String,
    ownerUid: String,
    item: InventoryItem,
    changeType: InventoryChangeType,
    quantityAmount: Double,
    note: String,
  ): Result<Unit> {
    require(quantityAmount > 0.0) { "Quantity must be greater than zero." }
    val delta = when (changeType) {
      InventoryChangeType.DELIVERY -> quantityAmount
      InventoryChangeType.DEDUCTION -> -quantityAmount
      InventoryChangeType.ADJUSTMENT -> quantityAmount
    }
    val resulting = (item.currentQuantity + delta).coerceAtLeast(0.0)
    val shopRef = db.collection("shops").document(shopId)
    val itemRef = shopRef.collection("inventory").document(item.id)
    val logRef = shopRef.collection("inventoryLogs").document()

    return try {
      requireUserId()
      val batch = db.batch()
      batch.update(
        itemRef,
        mapOf(
          "currentQuantity" to resulting,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        logRef,
        mapOf(
          "ownerUid" to ownerUid,
          "itemId" to item.id,
          "itemName" to item.name,
          "changeType" to changeType.name,
          "deltaQuantity" to delta,
          "resultingQuantity" to resulting,
          "note" to note.trim().take(200).ifBlank { changeType.label },
          "actorName" to currentUserDisplayName(),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, itemRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteInventoryItem(shopId: String, itemId: String): Result<Unit> {
    val path = "shops/$shopId/inventory/$itemId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("inventory").document(itemId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  // --- EXPENSES ---

  fun observeExpenses(shopId: String, ownerUid: String): Flow<List<ShopExpense>> = flow {
    val uid = requireUserId()
    val path = "shops/$shopId/expenses"
    emitAll(
      db.collection("shops").document(shopId).collection("expenses")
        .whereEqualTo("ownerUid", ownerUid)
        .snapshots()
        .map { snap ->
          snap.toObjects(ShopExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareByDescending<ShopExpense> { it.expenseDate }.thenByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE })
        }
        .logFirestoreErrors(OperationType.LIST, path, uid)
    )
  }

  suspend fun saveExpense(
    shopId: String,
    ownerUid: String,
    expenseId: String?,
    category: ExpenseCategory,
    description: String,
    amountZar: Double,
    expenseDate: String,
  ): Result<Unit> {
    val cleanDesc = description.trim().take(120)
    require(cleanDesc.isNotBlank()) { "Expense description is required." }
    require(amountZar >= 0.0 && amountZar <= 1_000_000.0) { "Enter a valid ZAR amount." }
    require(expenseDate.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Invalid date format." }
    val col = db.collection("shops").document(shopId).collection("expenses")
    val docRef = if (expenseId.isNullOrBlank()) col.document() else col.document(expenseId)
    return try {
      requireUserId()
      if (expenseId.isNullOrBlank()) {
        docRef.set(
          mapOf(
            "ownerUid" to ownerUid,
            "category" to category.name,
            "description" to cleanDesc,
            "amountZar" to amountZar,
            "expenseDate" to expenseDate,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "category" to category.name,
            "description" to cleanDesc,
            "amountZar" to amountZar,
            "expenseDate" to expenseDate,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (expenseId == null) OperationType.CREATE else OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteExpense(shopId: String, expenseId: String): Result<Unit> {
    val path = "shops/$shopId/expenses/$expenseId"
    return try {
      requireUserId()
      db.collection("shops").document(shopId).collection("expenses").document(expenseId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  private fun generateJoinCode(seed: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix = buildString {
      val hash = seed.hashCode()
      var value = kotlin.math.abs(hash)
      repeat(4) {
        append(alphabet[value % alphabet.length])
        value /= alphabet.length
        if (value == 0) value = (seed.length * 37 + it * 13)
      }
    }
    return "WB$suffix"
  }
}

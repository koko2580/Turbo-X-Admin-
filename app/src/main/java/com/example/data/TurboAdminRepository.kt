package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountStatus
import com.example.model.AdminEntry
import com.example.model.CpuMode
import com.example.model.DeviceGift
import com.example.model.DeviceGiftStatus
import com.example.model.FeedbackStatus
import com.example.model.FeedbackTicket
import com.example.model.GiftCode
import com.example.model.GlobalAppConfig
import com.example.model.TurboUserProfile
import com.example.validation.AdminValidators
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface TurboAdminDataSource {
    suspend fun checkAdminAuthorization(user: FirebaseUser): Result<Boolean>
    fun observeGlobalConfig(): Flow<GlobalAppConfig>
    suspend fun saveGlobalConfig(config: GlobalAppConfig): Result<Unit>
    suspend fun pushGlobalGiftDrop(giftId: String, minutes: Int, title: String): Result<Unit>
    fun observeDeviceGifts(): Flow<List<DeviceGift>>
    suspend fun upsertDeviceGift(gift: DeviceGift): Result<Unit>
    suspend fun toggleDeviceSuspension(deviceId: String, suspended: Boolean): Result<Unit>
    suspend fun revokeDeviceGift(deviceId: String): Result<Unit>
    suspend fun deleteDeviceGift(deviceId: String): Result<Unit>
    fun observeGiftCodes(): Flow<List<GiftCode>>
    suspend fun upsertGiftCode(giftCode: GiftCode): Result<Unit>
    suspend fun toggleGiftCodeActive(code: String, active: Boolean): Result<Unit>
    suspend fun deleteGiftCode(code: String): Result<Unit>
    fun observeUsers(): Flow<List<TurboUserProfile>>
    suspend fun updateUserModeration(userId: String, accountStatus: AccountStatus, adminNote: String): Result<Unit>
    fun observeFeedback(): Flow<List<FeedbackTicket>>
    suspend fun updateFeedbackTicket(feedbackId: String, status: FeedbackStatus, adminReply: String): Result<Unit>
    fun observeAdmins(): Flow<List<AdminEntry>>
    suspend fun addAdmin(uid: String, email: String, role: String): Result<Unit>
    suspend fun removeAdmin(uid: String): Result<Unit>
}

class TurboAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : TurboAdminDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            context.applicationContext.getString(R.string.firestore_database_id),
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Administrator must be signed in with Google before accessing Firestore.")

    override suspend fun checkAdminAuthorization(user: FirebaseUser): Result<Boolean> {
        val emailMatchesPrimary =
            user.email.equals(AdminValidators.PRIMARY_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
        if (emailMatchesPrimary) {
            try {
                val adminDocRef = db.collection("admins").document(user.uid)
                val existing = adminDocRef.get().await()
                if (!existing.exists()) {
                    adminDocRef.set(
                        mapOf(
                            "uid" to user.uid,
                            "email" to user.email.orEmpty(),
                            "role" to "OWNER",
                            "addedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort bootstrap only; primary admin email still unlocks UI diagnostics.
            }
            return Result.success(true)
        }
        val path = "admins/${user.uid}"
        return try {
            val snapshot = db.collection("admins").document(user.uid).get().await()
            Result.success(snapshot.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override fun observeGlobalConfig(): Flow<GlobalAppConfig> = flow {
        val uid = requireUserId()
        val path = "app_config/global"
        emitAll(
            db.collection("app_config").document("global")
                .snapshots()
                .map { snapshot -> snapshot.toGlobalAppConfig() }
                .handleStreamErrors(OperationType.GET, path, uid)
        )
    }

    override suspend fun saveGlobalConfig(config: GlobalAppConfig): Result<Unit> {
        val path = "app_config/global"
        return try {
            requireUserId()
            val validation = AdminValidators.validateGlobalConfigInput(
                latestVersionCode = config.latestVersionCode,
                latestVersionName = config.latestVersionName,
                turboRewardMinutes = config.turboRewardMinutes,
                recommendedCpuMode = config.recommendedCpuMode,
                globalGiftMinutes = config.globalGiftMinutes,
                globalGiftId = config.globalGiftId,
                globalGiftTitle = config.globalGiftTitle,
                updateUrl = config.updateUrl,
                forceUpdate = config.forceUpdate,
                maintenanceMode = config.maintenanceMode,
                maintenanceMessage = config.maintenanceMessage,
            )
            require(validation.isValid) { validation.errorMessage ?: "Invalid global configuration." }

            val payload = mapOf(
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.trim(),
                "bannerEnabled" to config.bannerEnabled,
                "bannerTitle" to config.bannerTitle.trim(),
                "bannerMessage" to config.bannerMessage.trim(),
                "latestVersionCode" to config.latestVersionCode,
                "latestVersionName" to config.latestVersionName.trim(),
                "forceUpdate" to config.forceUpdate,
                "updateNotes" to config.updateNotes.trim(),
                "updateUrl" to config.updateUrl.trim(),
                "xSpacePromoEnabled" to config.xSpacePromoEnabled,
                "turboRewardMinutes" to config.turboRewardMinutes,
                "recommendedCpuMode" to CpuMode.fromRaw(config.recommendedCpuMode).name,
                "globalGiftId" to config.globalGiftId.trim(),
                "globalGiftMinutes" to config.globalGiftMinutes,
                "globalGiftTitle" to config.globalGiftTitle.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("app_config").document("global")
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushGlobalGiftDrop(giftId: String, minutes: Int, title: String): Result<Unit> {
        val path = "app_config/global"
        return try {
            requireUserId()
            val cleanId = giftId.trim()
            val cleanTitle = title.trim()
            require(cleanId.isNotEmpty()) { "Global Gift ID is required." }
            val minCheck = AdminValidators.validateGlobalGiftMinutes(minutes)
            require(minCheck.isValid) { minCheck.errorMessage ?: "Invalid gift minutes." }
            if (minutes > 0) {
                require(cleanTitle.isNotEmpty()) { "Global Gift Title is required." }
            }

            val payload = mapOf(
                "globalGiftId" to cleanId,
                "globalGiftMinutes" to minutes,
                "globalGiftTitle" to cleanTitle,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("app_config").document("global")
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeDeviceGifts(): Flow<List<DeviceGift>> = flow {
        val uid = requireUserId()
        val path = "device_gifts"
        emitAll(
            db.collection("device_gifts")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.map { it.toDeviceGift() }
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun upsertDeviceGift(gift: DeviceGift): Result<Unit> {
        val normalizedId = AdminValidators.normalizeDeviceId(gift.deviceId)
        val path = "device_gifts/$normalizedId"
        return try {
            requireUserId()
            val validation = AdminValidators.validateDeviceGiftInput(
                deviceId = normalizedId,
                giftId = gift.giftId,
                bonusMinutes = gift.bonusMinutes,
                giftTitle = gift.giftTitle,
                status = gift.status,
            )
            require(validation.isValid) { validation.errorMessage ?: "Invalid device gift." }

            val payload = mapOf(
                "deviceId" to normalizedId,
                "giftId" to gift.giftId.trim(),
                "bonusMinutes" to gift.bonusMinutes,
                "giftTitle" to gift.giftTitle.trim(),
                "giftMessage" to gift.giftMessage.trim(),
                "status" to DeviceGiftStatus.fromRaw(gift.status).name,
                "deviceSuspended" to gift.deviceSuspended,
                "adminNote" to gift.adminNote.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("device_gifts").document(normalizedId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleDeviceSuspension(deviceId: String, suspended: Boolean): Result<Unit> {
        val normalizedId = AdminValidators.normalizeDeviceId(deviceId)
        val path = "device_gifts/$normalizedId"
        return try {
            requireUserId()
            require(AdminValidators.validateDeviceId(normalizedId).isValid) { "Invalid device ID." }
            db.collection("device_gifts").document(normalizedId)
                .update(
                    mapOf(
                        "deviceSuspended" to suspended,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun revokeDeviceGift(deviceId: String): Result<Unit> {
        val normalizedId = AdminValidators.normalizeDeviceId(deviceId)
        val path = "device_gifts/$normalizedId"
        return try {
            requireUserId()
            require(AdminValidators.validateDeviceId(normalizedId).isValid) { "Invalid device ID." }
            db.collection("device_gifts").document(normalizedId)
                .update(
                    mapOf(
                        "status" to DeviceGiftStatus.REVOKED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteDeviceGift(deviceId: String): Result<Unit> {
        val normalizedId = AdminValidators.normalizeDeviceId(deviceId)
        val path = "device_gifts/$normalizedId"
        return try {
            requireUserId()
            require(normalizedId.isNotEmpty()) { "Device ID must not be blank." }
            db.collection("device_gifts").document(normalizedId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeGiftCodes(): Flow<List<GiftCode>> = flow {
        val uid = requireUserId()
        val path = "gift_codes"
        emitAll(
            db.collection("gift_codes")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.map { it.toGiftCode() }
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun upsertGiftCode(giftCode: GiftCode): Result<Unit> {
        val normalizedCode = AdminValidators.normalizeGiftCode(giftCode.code)
        val normalizedTarget = AdminValidators.normalizeDeviceId(giftCode.targetDeviceId)
        val path = "gift_codes/$normalizedCode"
        return try {
            requireUserId()
            val validation = AdminValidators.validateGiftCodeInput(
                code = normalizedCode,
                bonusMinutes = giftCode.bonusMinutes,
                giftTitle = giftCode.giftTitle,
                targetDeviceId = normalizedTarget,
            )
            require(validation.isValid) { validation.errorMessage ?: "Invalid gift code." }

            val payload = mapOf(
                "code" to normalizedCode,
                "bonusMinutes" to giftCode.bonusMinutes,
                "giftTitle" to giftCode.giftTitle.trim(),
                "giftMessage" to giftCode.giftMessage.trim(),
                "active" to giftCode.active,
                "targetDeviceId" to normalizedTarget,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("gift_codes").document(normalizedCode).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleGiftCodeActive(code: String, active: Boolean): Result<Unit> {
        val normalizedCode = AdminValidators.normalizeGiftCode(code)
        val path = "gift_codes/$normalizedCode"
        return try {
            requireUserId()
            require(AdminValidators.validateGiftCode(normalizedCode).isValid) { "Invalid gift code." }
            db.collection("gift_codes").document(normalizedCode)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteGiftCode(code: String): Result<Unit> {
        val normalizedCode = AdminValidators.normalizeGiftCode(code)
        val path = "gift_codes/$normalizedCode"
        return try {
            requireUserId()
            require(normalizedCode.isNotEmpty()) { "Code must not be blank." }
            db.collection("gift_codes").document(normalizedCode).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeUsers(): Flow<List<TurboUserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.map { it.toTurboUserProfile() }
                        .sortedByDescending { it.lastSeenAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun updateUserModeration(
        userId: String,
        accountStatus: AccountStatus,
        adminNote: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireUserId()
            require(userId.isNotBlank()) { "User ID must not be blank." }
            db.collection("users").document(userId)
                .update(
                    mapOf(
                        "accountStatus" to accountStatus.name,
                        "adminNote" to adminNote.trim(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeFeedback(): Flow<List<FeedbackTicket>> = flow {
        val uid = requireUserId()
        val path = "feedback"
        emitAll(
            db.collection("feedback")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.map { it.toFeedbackTicket() }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun updateFeedbackTicket(
        feedbackId: String,
        status: FeedbackStatus,
        adminReply: String,
    ): Result<Unit> {
        val path = "feedback/$feedbackId"
        return try {
            requireUserId()
            require(feedbackId.isNotBlank()) { "Feedback ID must not be blank." }
            db.collection("feedback").document(feedbackId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "adminReply" to adminReply.trim(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeAdmins(): Flow<List<AdminEntry>> = flow {
        val uid = requireUserId()
        val path = "admins"
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.documents.map { it.toAdminEntry() }
                        .sortedByDescending { it.addedAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(OperationType.LIST, path, uid)
        )
    }

    override suspend fun addAdmin(uid: String, email: String, role: String): Result<Unit> {
        val cleanUid = uid.trim()
        val path = "admins/$cleanUid"
        return try {
            requireUserId()
            val validation = AdminValidators.validateAdminEntryInput(cleanUid, email, role)
            require(validation.isValid) { validation.errorMessage ?: "Invalid admin entry." }
            val payload = mapOf(
                "uid" to cleanUid,
                "email" to email.trim(),
                "role" to role.trim().uppercase(),
                "addedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("admins").document(cleanUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun removeAdmin(uid: String): Result<Unit> {
        val cleanUid = uid.trim()
        val path = "admins/$cleanUid"
        return try {
            val currentUid = requireUserId()
            require(cleanUid.isNotEmpty()) { "Admin UID must not be blank." }
            require(cleanUid != currentUid) { "You cannot remove your own currently active admin entry." }
            db.collection("admins").document(cleanUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun <T> Flow<T>.handleStreamErrors(
        operationType: OperationType,
        path: String,
        uid: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}

private fun DocumentSnapshot.toGlobalAppConfig(): GlobalAppConfig {
    if (!exists()) return GlobalAppConfig()
    return GlobalAppConfig(
        maintenanceMode = getBoolean("maintenanceMode") ?: false,
        maintenanceMessage = getString("maintenanceMessage").orEmpty(),
        bannerEnabled = getBoolean("bannerEnabled") ?: false,
        bannerTitle = getString("bannerTitle").orEmpty(),
        bannerMessage = getString("bannerMessage").orEmpty(),
        latestVersionCode = (get("latestVersionCode") as? Number)?.toInt() ?: 1,
        latestVersionName = getString("latestVersionName")?.ifBlank { "1.0.0" } ?: "1.0.0",
        forceUpdate = getBoolean("forceUpdate") ?: false,
        updateNotes = getString("updateNotes").orEmpty(),
        updateUrl = getString("updateUrl").orEmpty(),
        xSpacePromoEnabled = getBoolean("xSpacePromoEnabled") ?: false,
        turboRewardMinutes = ((get("turboRewardMinutes") as? Number)?.toInt() ?: 30).coerceIn(1, 360),
        recommendedCpuMode = CpuMode.fromRaw(getString("recommendedCpuMode")).name,
        globalGiftId = getString("globalGiftId").orEmpty(),
        globalGiftMinutes = ((get("globalGiftMinutes") as? Number)?.toInt() ?: 0).coerceIn(0, 10080),
        globalGiftTitle = getString("globalGiftTitle").orEmpty(),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )
}

private fun DocumentSnapshot.toDeviceGift(): DeviceGift {
    val resolvedId = getString("deviceId")?.ifBlank { id } ?: id
    return DeviceGift(
        documentId = id,
        deviceId = resolvedId,
        giftId = getString("giftId").orEmpty(),
        bonusMinutes = ((get("bonusMinutes") as? Number)?.toInt() ?: 0).coerceIn(0, 10080),
        giftTitle = getString("giftTitle").orEmpty(),
        giftMessage = getString("giftMessage").orEmpty(),
        status = DeviceGiftStatus.fromRaw(getString("status")).name,
        deviceSuspended = getBoolean("deviceSuspended") ?: false,
        adminNote = getString("adminNote").orEmpty(),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )
}

private fun DocumentSnapshot.toGiftCode(): GiftCode {
    val resolvedCode = getString("code")?.ifBlank { id } ?: id
    return GiftCode(
        documentId = id,
        code = resolvedCode,
        bonusMinutes = ((get("bonusMinutes") as? Number)?.toInt() ?: 60).coerceIn(1, 10080),
        giftTitle = getString("giftTitle").orEmpty(),
        giftMessage = getString("giftMessage").orEmpty(),
        active = getBoolean("active") ?: true,
        targetDeviceId = getString("targetDeviceId").orEmpty(),
        updatedAt = getTimestamp("updatedAt", ServerTimestampBehavior.ESTIMATE),
    )
}

private fun DocumentSnapshot.toTurboUserProfile(): TurboUserProfile =
    TurboUserProfile(
        documentId = id,
        uid = getString("uid")?.ifBlank { id } ?: id,
        email = getString("email").orEmpty(),
        displayName = getString("displayName").orEmpty(),
        appVersion = getString("appVersion").orEmpty(),
        totalLaunchCount = (get("totalLaunchCount") as? Number)?.toLong() ?: 0L,
        remainingTurboSeconds = (get("remainingTurboSeconds") as? Number)?.toLong() ?: 0L,
        lastSeenAt = getTimestamp("lastSeenAt", ServerTimestampBehavior.ESTIMATE),
        accountStatus = AccountStatus.fromRaw(getString("accountStatus")).name,
        adminNote = getString("adminNote").orEmpty(),
    )

private fun DocumentSnapshot.toFeedbackTicket(): FeedbackTicket =
    FeedbackTicket(
        id = id,
        uid = getString("uid").orEmpty(),
        email = getString("email").orEmpty(),
        displayName = getString("displayName").orEmpty(),
        category = getString("category").orEmpty(),
        message = getString("message").orEmpty(),
        appVersion = getString("appVersion").orEmpty(),
        createdAt = getTimestamp("createdAt", ServerTimestampBehavior.ESTIMATE),
        status = FeedbackStatus.fromRaw(getString("status")).name,
        adminReply = getString("adminReply").orEmpty(),
    )

private fun DocumentSnapshot.toAdminEntry(): AdminEntry =
    AdminEntry(
        documentId = id,
        uid = getString("uid")?.ifBlank { id } ?: id,
        email = getString("email").orEmpty(),
        role = getString("role")?.ifBlank { "ADMIN" } ?: "ADMIN",
        addedAt = getTimestamp("addedAt", ServerTimestampBehavior.ESTIMATE),
    )

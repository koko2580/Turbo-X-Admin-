package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CpuMode(val label: String) {
    ENERGY_SAVING("Energy Saving"),
    BALANCED("Balanced"),
    ACCELERATION("Acceleration");

    companion object {
        fun fromRaw(raw: String?): CpuMode =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class DeviceGiftStatus(val label: String) {
    ACTIVE("ACTIVE"),
    REVOKED("REVOKED");

    companion object {
        fun fromRaw(raw: String?): DeviceGiftStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("ACTIVE"),
    SUSPENDED("SUSPENDED");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class FeedbackStatus(val label: String) {
    OPEN("OPEN"),
    IN_PROGRESS("IN_PROGRESS"),
    RESOLVED("RESOLVED");

    companion object {
        fun fromRaw(raw: String?): FeedbackStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class GlobalAppConfig(
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val bannerEnabled: Boolean = false,
    val bannerTitle: String = "",
    val bannerMessage: String = "",
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0.0",
    val forceUpdate: Boolean = false,
    val updateNotes: String = "",
    val updateUrl: String = "",
    val xSpacePromoEnabled: Boolean = false,
    val turboRewardMinutes: Int = 30,
    val recommendedCpuMode: String = CpuMode.BALANCED.name,
    val globalGiftId: String = "",
    val globalGiftMinutes: Int = 0,
    val globalGiftTitle: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DeviceGift(
    @DocumentId val documentId: String = "",
    val deviceId: String = "",
    val giftId: String = "",
    val bonusMinutes: Int = 0,
    val giftTitle: String = "",
    val giftMessage: String = "",
    val status: String = DeviceGiftStatus.ACTIVE.name,
    val deviceSuspended: Boolean = false,
    val adminNote: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GiftCode(
    @DocumentId val documentId: String = "",
    val code: String = "",
    val bonusMinutes: Int = 60,
    val giftTitle: String = "",
    val giftMessage: String = "",
    val active: Boolean = true,
    val targetDeviceId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TurboUserProfile(
    @DocumentId val documentId: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val appVersion: String = "",
    val totalLaunchCount: Long = 0L,
    val remainingTurboSeconds: Long = 0L,
    val lastSeenAt: Timestamp? = null,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val adminNote: String = "",
) {
    val resolvedUid: String
        get() = uid.ifBlank { documentId }
}

@Keep
@IgnoreExtraProperties
data class FeedbackTicket(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val category: String = "",
    val message: String = "",
    val appVersion: String = "",
    val createdAt: Timestamp? = null,
    val status: String = FeedbackStatus.OPEN.name,
    val adminReply: String = "",
)

@Keep
@IgnoreExtraProperties
data class AdminEntry(
    @DocumentId val documentId: String = "",
    val uid: String = "",
    val email: String = "",
    val role: String = "ADMIN",
    @ServerTimestamp val addedAt: Timestamp? = null,
) {
    val resolvedUid: String
        get() = uid.ifBlank { documentId }
}

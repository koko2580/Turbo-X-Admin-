package com.example.validation

import com.example.model.AccountStatus
import com.example.model.CpuMode
import com.example.model.DeviceGiftStatus
import com.example.model.FeedbackStatus

object AdminValidators {
    const val PRIMARY_ADMIN_EMAIL = "chink9646@gmail.com"
    const val MIN_TURBO_REWARD_MINUTES = 1
    const val MAX_TURBO_REWARD_MINUTES = 360
    const val MIN_DEVICE_GIFT_MINUTES = 0
    const val MAX_GIFT_MINUTES = 10080
    const val MIN_GIFT_CODE_MINUTES = 1

    val DEVICE_ID_REGEX = Regex("^TX-[A-F0-9]{4}-[A-F0-9]{4}$")
    val GIFT_CODE_REGEX = Regex("^[A-Z0-9_-]{3,32}$")
    val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null,
    )

    fun normalizeDeviceId(raw: String): String = raw.trim().uppercase()

    fun normalizeGiftCode(raw: String): String = raw.trim().uppercase()

    fun validateDeviceId(raw: String): ValidationResult {
        val normalized = normalizeDeviceId(raw)
        return when {
            normalized.isEmpty() -> ValidationResult(false, "Device ID is required (e.g. TX-A1B2-C3D4).")
            !DEVICE_ID_REGEX.matches(normalized) ->
                ValidationResult(false, "Device ID must match TX-XXXX-XXXX using uppercase hex (0-9, A-F).")
            else -> ValidationResult(true)
        }
    }

    fun validateOptionalTargetDeviceId(raw: String): ValidationResult {
        val normalized = normalizeDeviceId(raw)
        if (normalized.isEmpty()) return ValidationResult(true)
        return validateDeviceId(normalized)
    }

    fun validateGiftCode(raw: String): ValidationResult {
        val normalized = normalizeGiftCode(raw)
        return when {
            normalized.isEmpty() -> ValidationResult(false, "Gift code is required.")
            !GIFT_CODE_REGEX.matches(normalized) ->
                ValidationResult(false, "Code must be 3–32 characters using A-Z, 0-9, '_' or '-'.")
            else -> ValidationResult(true)
        }
    }

    fun validateTurboRewardMinutes(minutes: Int): ValidationResult =
        if (minutes in MIN_TURBO_REWARD_MINUTES..MAX_TURBO_REWARD_MINUTES) {
            ValidationResult(true)
        } else {
            ValidationResult(
                false,
                "Turbo reward minutes must be between $MIN_TURBO_REWARD_MINUTES and $MAX_TURBO_REWARD_MINUTES."
            )
        }

    fun validateGlobalGiftMinutes(minutes: Int): ValidationResult =
        if (minutes in MIN_DEVICE_GIFT_MINUTES..MAX_GIFT_MINUTES) {
            ValidationResult(true)
        } else {
            ValidationResult(false, "Global gift minutes must be between 0 and $MAX_GIFT_MINUTES.")
        }

    fun validateDeviceGiftMinutes(minutes: Int): ValidationResult =
        if (minutes in MIN_DEVICE_GIFT_MINUTES..MAX_GIFT_MINUTES) {
            ValidationResult(true)
        } else {
            ValidationResult(false, "Device bonus minutes must be between 0 and $MAX_GIFT_MINUTES.")
        }

    fun validateGiftCodeMinutes(minutes: Int): ValidationResult =
        if (minutes in MIN_GIFT_CODE_MINUTES..MAX_GIFT_MINUTES) {
            ValidationResult(true)
        } else {
            ValidationResult(
                false,
                "Gift code bonus minutes must be between $MIN_GIFT_CODE_MINUTES and $MAX_GIFT_MINUTES."
            )
        }

    fun validateGlobalConfigInput(
        latestVersionCode: Int,
        latestVersionName: String,
        turboRewardMinutes: Int,
        recommendedCpuMode: String,
        globalGiftMinutes: Int,
        globalGiftId: String,
        globalGiftTitle: String,
        updateUrl: String,
        forceUpdate: Boolean,
        maintenanceMode: Boolean,
        maintenanceMessage: String,
    ): ValidationResult {
        if (latestVersionCode < 1) {
            return ValidationResult(false, "Latest version code must be at least 1.")
        }
        if (latestVersionName.trim().isEmpty()) {
            return ValidationResult(false, "Latest version name is required.")
        }
        if (maintenanceMode && maintenanceMessage.trim().isEmpty()) {
            return ValidationResult(false, "Maintenance message cannot be empty when Maintenance Mode is enabled.")
        }
        if (forceUpdate && updateUrl.trim().isNotEmpty() &&
            !updateUrl.trim().startsWith("https://") && !updateUrl.trim().startsWith("http://")
        ) {
            return ValidationResult(false, "Update URL must start with https:// or http://.")
        }
        validateTurboRewardMinutes(turboRewardMinutes).takeIf { !it.isValid }?.let { return it }
        if (CpuMode.entries.none { it.name == recommendedCpuMode }) {
            return ValidationResult(false, "Invalid CPU mode: $recommendedCpuMode.")
        }
        validateGlobalGiftMinutes(globalGiftMinutes).takeIf { !it.isValid }?.let { return it }
        if (globalGiftMinutes > 0 && globalGiftId.trim().isEmpty()) {
            return ValidationResult(false, "Global Gift ID is required when Global Gift minutes > 0.")
        }
        if (globalGiftId.trim().isNotEmpty() && globalGiftTitle.trim().isEmpty()) {
            return ValidationResult(false, "Global Gift Title is required when Global Gift ID is set.")
        }
        return ValidationResult(true)
    }

    fun validateDeviceGiftInput(
        deviceId: String,
        giftId: String,
        bonusMinutes: Int,
        giftTitle: String,
        status: String,
    ): ValidationResult {
        validateDeviceId(deviceId).takeIf { !it.isValid }?.let { return it }
        validateDeviceGiftMinutes(bonusMinutes).takeIf { !it.isValid }?.let { return it }
        if (giftId.trim().isEmpty()) {
            return ValidationResult(false, "Gift ID is required so the client claims the drop once.")
        }
        if (bonusMinutes > 0 && giftTitle.trim().isEmpty()) {
            return ValidationResult(false, "Gift title is required when bonus minutes > 0.")
        }
        if (DeviceGiftStatus.entries.none { it.name == status }) {
            return ValidationResult(false, "Status must be ACTIVE or REVOKED.")
        }
        return ValidationResult(true)
    }

    fun validateGiftCodeInput(
        code: String,
        bonusMinutes: Int,
        giftTitle: String,
        targetDeviceId: String,
    ): ValidationResult {
        validateGiftCode(code).takeIf { !it.isValid }?.let { return it }
        validateGiftCodeMinutes(bonusMinutes).takeIf { !it.isValid }?.let { return it }
        if (giftTitle.trim().isEmpty()) {
            return ValidationResult(false, "Gift title is required.")
        }
        validateOptionalTargetDeviceId(targetDeviceId).takeIf { !it.isValid }?.let { return it }
        return ValidationResult(true)
    }

    fun validateAdminEntryInput(uid: String, email: String, role: String): ValidationResult {
        if (uid.trim().length < 6) {
            return ValidationResult(false, "Admin UID must be at least 6 characters.")
        }
        if (!EMAIL_REGEX.matches(email.trim())) {
            return ValidationResult(false, "Enter a valid administrator email address.")
        }
        if (role.trim().isEmpty()) {
            return ValidationResult(false, "Role is required (e.g. ADMIN or OWNER).")
        }
        return ValidationResult(true)
    }

    fun isValidAccountStatus(raw: String): Boolean =
        AccountStatus.entries.any { it.name == raw }

    fun isValidFeedbackStatus(raw: String): Boolean =
        FeedbackStatus.entries.any { it.name == raw }
}

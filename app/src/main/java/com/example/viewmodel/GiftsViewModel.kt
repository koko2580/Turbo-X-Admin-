package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TurboAdminDataSource
import com.example.model.DeviceGift
import com.example.model.DeviceGiftStatus
import com.example.model.GiftCode
import com.example.validation.AdminValidators
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GiftsActionState(
    val isSubmitting: Boolean = false,
    val validationError: String? = null,
    val feedbackBanner: String? = null,
)

class GiftsViewModel(
    private val repository: TurboAdminDataSource,
    private val currentUserId: String,
) : ViewModel() {

    val deviceGiftsState: StateFlow<UiState<List<DeviceGift>>> = repository.observeDeviceGifts()
        .map<List<DeviceGift>, UiState<List<DeviceGift>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing device_gifts for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load device gifts"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val giftCodesState: StateFlow<UiState<List<GiftCode>>> = repository.observeGiftCodes()
        .map<List<GiftCode>, UiState<List<GiftCode>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing gift_codes for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load gift codes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _actionState = MutableStateFlow(GiftsActionState())
    val actionState: StateFlow<GiftsActionState> = _actionState.asStateFlow()

    fun saveDeviceGift(
        deviceIdRaw: String,
        giftId: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        status: DeviceGiftStatus,
        deviceSuspended: Boolean,
        adminNote: String,
    ): Boolean {
        val normalizedId = AdminValidators.normalizeDeviceId(deviceIdRaw)
        val bonusMinutes = bonusMinutesRaw.trim().toIntOrNull()
        if (bonusMinutes == null) {
            _actionState.update { it.copy(validationError = "Bonus minutes must be a valid integer (0..10080).") }
            return false
        }
        val validation = AdminValidators.validateDeviceGiftInput(
            deviceId = normalizedId,
            giftId = giftId,
            bonusMinutes = bonusMinutes,
            giftTitle = giftTitle,
            status = status.name,
        )
        if (!validation.isValid) {
            _actionState.update { it.copy(validationError = validation.errorMessage) }
            return false
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, validationError = null, feedbackBanner = null) }
            val result = repository.upsertDeviceGift(
                DeviceGift(
                    deviceId = normalizedId,
                    giftId = giftId,
                    bonusMinutes = bonusMinutes,
                    giftTitle = giftTitle,
                    giftMessage = giftMessage,
                    status = status.name,
                    deviceSuspended = deviceSuspended,
                    adminNote = adminNote,
                )
            )
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(isSubmitting = false, feedbackBanner = "Device record $normalizedId updated.")
                } else {
                    state.copy(
                        isSubmitting = false,
                        validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to save device gift."
                    )
                }
            }
        }
        return true
    }

    fun toggleDeviceSuspension(deviceId: String, suspended: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleDeviceSuspension(deviceId, suspended)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        feedbackBanner = if (suspended) "Device $deviceId suspended." else "Device $deviceId reactivated."
                    )
                } else {
                    state.copy(validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to update device status.")
                }
            }
        }
    }

    fun revokeDeviceGift(deviceId: String) {
        viewModelScope.launch {
            val result = repository.revokeDeviceGift(deviceId)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(feedbackBanner = "Gift for $deviceId revoked.")
                } else {
                    state.copy(validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to revoke gift.")
                }
            }
        }
    }

    fun deleteDeviceGift(deviceId: String) {
        viewModelScope.launch {
            val result = repository.deleteDeviceGift(deviceId)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(feedbackBanner = "Device record $deviceId removed.")
                } else {
                    state.copy(validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to delete record.")
                }
            }
        }
    }

    fun saveGiftCode(
        codeRaw: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        active: Boolean,
        targetDeviceIdRaw: String,
    ): Boolean {
        val normalizedCode = AdminValidators.normalizeGiftCode(codeRaw)
        val normalizedTarget = AdminValidators.normalizeDeviceId(targetDeviceIdRaw)
        val bonusMinutes = bonusMinutesRaw.trim().toIntOrNull()
        if (bonusMinutes == null) {
            _actionState.update { it.copy(validationError = "Bonus minutes must be a valid integer (1..10080).") }
            return false
        }
        val validation = AdminValidators.validateGiftCodeInput(
            code = normalizedCode,
            bonusMinutes = bonusMinutes,
            giftTitle = giftTitle,
            targetDeviceId = normalizedTarget,
        )
        if (!validation.isValid) {
            _actionState.update { it.copy(validationError = validation.errorMessage) }
            return false
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, validationError = null, feedbackBanner = null) }
            val result = repository.upsertGiftCode(
                GiftCode(
                    code = normalizedCode,
                    bonusMinutes = bonusMinutes,
                    giftTitle = giftTitle,
                    giftMessage = giftMessage,
                    active = active,
                    targetDeviceId = normalizedTarget,
                )
            )
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(isSubmitting = false, feedbackBanner = "Gift code $normalizedCode saved.")
                } else {
                    state.copy(
                        isSubmitting = false,
                        validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to save gift code."
                    )
                }
            }
        }
        return true
    }

    fun toggleGiftCodeActive(code: String, active: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleGiftCodeActive(code, active)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(feedbackBanner = if (active) "$code enabled." else "$code paused.")
                } else {
                    state.copy(validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to toggle code.")
                }
            }
        }
    }

    fun deleteGiftCode(code: String) {
        viewModelScope.launch {
            val result = repository.deleteGiftCode(code)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(feedbackBanner = "Code $code deleted.")
                } else {
                    state.copy(validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to delete code.")
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(validationError = null, feedbackBanner = null) }
    }

    private companion object {
        const val TAG = "GiftsViewModel"
    }
}

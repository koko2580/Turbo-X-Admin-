package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAiAssistant
import com.example.data.TurboAdminDataSource
import com.example.model.CpuMode
import com.example.model.GlobalAppConfig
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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ControlUiActionState(
    val isSavingConfig: Boolean = false,
    val isSendingGiftDrop: Boolean = false,
    val isAiThinking: Boolean = false,
    val validationError: String? = null,
    val feedbackBanner: String? = null,
)

class ControlViewModel(
    private val repository: TurboAdminDataSource,
    private val aiAssistant: AdminAiAssistant?,
    private val currentUserId: String,
) : ViewModel() {

    val configState: StateFlow<UiState<GlobalAppConfig>> = repository.observeGlobalConfig()
        .map<GlobalAppConfig, UiState<GlobalAppConfig>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing global config for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to observe global config"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _actionState = MutableStateFlow(ControlUiActionState())
    val actionState: StateFlow<ControlUiActionState> = _actionState.asStateFlow()

    fun saveGlobalConfig(
        maintenanceMode: Boolean,
        maintenanceMessage: String,
        bannerEnabled: Boolean,
        bannerTitle: String,
        bannerMessage: String,
        latestVersionCodeRaw: String,
        latestVersionName: String,
        forceUpdate: Boolean,
        updateNotes: String,
        updateUrl: String,
        xSpacePromoEnabled: Boolean,
        turboRewardMinutes: Int,
        recommendedCpuMode: CpuMode,
        globalGiftId: String,
        globalGiftMinutesRaw: String,
        globalGiftTitle: String,
    ) {
        val versionCode = latestVersionCodeRaw.trim().toIntOrNull()
        val globalGiftMinutes = globalGiftMinutesRaw.trim().toIntOrNull()
        if (versionCode == null) {
            _actionState.update { it.copy(validationError = "Latest version code must be a valid integer.") }
            return
        }
        if (globalGiftMinutes == null) {
            _actionState.update { it.copy(validationError = "Global gift minutes must be a valid integer (0..10080).") }
            return
        }
        val validation = AdminValidators.validateGlobalConfigInput(
            latestVersionCode = versionCode,
            latestVersionName = latestVersionName,
            turboRewardMinutes = turboRewardMinutes,
            recommendedCpuMode = recommendedCpuMode.name,
            globalGiftMinutes = globalGiftMinutes,
            globalGiftId = globalGiftId,
            globalGiftTitle = globalGiftTitle,
            updateUrl = updateUrl,
            forceUpdate = forceUpdate,
            maintenanceMode = maintenanceMode,
            maintenanceMessage = maintenanceMessage,
        )
        if (!validation.isValid) {
            _actionState.update { it.copy(validationError = validation.errorMessage) }
            return
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSavingConfig = true, validationError = null, feedbackBanner = null) }
            val result = repository.saveGlobalConfig(
                GlobalAppConfig(
                    maintenanceMode = maintenanceMode,
                    maintenanceMessage = maintenanceMessage,
                    bannerEnabled = bannerEnabled,
                    bannerTitle = bannerTitle,
                    bannerMessage = bannerMessage,
                    latestVersionCode = versionCode,
                    latestVersionName = latestVersionName,
                    forceUpdate = forceUpdate,
                    updateNotes = updateNotes,
                    updateUrl = updateUrl,
                    xSpacePromoEnabled = xSpacePromoEnabled,
                    turboRewardMinutes = turboRewardMinutes,
                    recommendedCpuMode = recommendedCpuMode.name,
                    globalGiftId = globalGiftId,
                    globalGiftMinutes = globalGiftMinutes,
                    globalGiftTitle = globalGiftTitle,
                )
            )
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(isSavingConfig = false, feedbackBanner = "Global configuration saved live.")
                } else {
                    state.copy(
                        isSavingConfig = false,
                        validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to save global config."
                    )
                }
            }
        }
    }

    fun sendGlobalGiftDrop(giftId: String, minutesRaw: String, title: String) {
        val minutes = minutesRaw.trim().toIntOrNull()
        if (minutes == null) {
            _actionState.update { it.copy(validationError = "Global gift minutes must be a valid integer.") }
            return
        }
        val minValidation = AdminValidators.validateGlobalGiftMinutes(minutes)
        if (!minValidation.isValid) {
            _actionState.update { it.copy(validationError = minValidation.errorMessage) }
            return
        }
        if (giftId.trim().isEmpty()) {
            _actionState.update { it.copy(validationError = "Global Gift ID is required (e.g. GIFT-2026-01).") }
            return
        }
        if (minutes > 0 && title.trim().isEmpty()) {
            _actionState.update { it.copy(validationError = "Global Gift Title is required.") }
            return
        }

        viewModelScope.launch {
            _actionState.update { it.copy(isSendingGiftDrop = true, validationError = null, feedbackBanner = null) }
            val result = repository.pushGlobalGiftDrop(giftId, minutes, title)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(isSendingGiftDrop = false, feedbackBanner = "Global gift drop '$giftId' deployed!")
                } else {
                    state.copy(
                        isSendingGiftDrop = false,
                        validationError = result.exceptionOrNull()?.localizedMessage ?: "Failed to deploy global gift."
                    )
                }
            }
        }
    }

    fun polishReleaseNotesWithAi(
        versionName: String,
        roughNotes: String,
        onStreamChunk: (String) -> Unit,
    ) {
        val assistant = aiAssistant ?: return
        viewModelScope.launch {
            _actionState.update { it.copy(isAiThinking = true, validationError = null) }
            try {
                assistant.draftReleaseNotesStream(versionName, roughNotes).collect { text ->
                    onStreamChunk(text)
                }
                _actionState.update { it.copy(isAiThinking = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI release notes generation failed", e)
                _actionState.update {
                    it.copy(
                        isAiThinking = false,
                        validationError = e.localizedMessage ?: "Gemini release notes generation failed."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(validationError = null, feedbackBanner = null) }
    }

    private companion object {
        const val TAG = "ControlViewModel"
    }
}

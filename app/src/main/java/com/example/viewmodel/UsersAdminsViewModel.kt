package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TurboAdminDataSource
import com.example.model.AccountStatus
import com.example.model.AdminEntry
import com.example.model.TurboUserProfile
import com.example.validation.AdminValidators
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UsersAdminsActionState(
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class UsersAdminsViewModel(
    private val repository: TurboAdminDataSource,
    private val currentUserId: String,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val rawUsers: StateFlow<UiState<List<TurboUserProfile>>> = repository.observeUsers()
        .map<List<TurboUserProfile>, UiState<List<TurboUserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing users for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load users"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val filteredUsersState: StateFlow<UiState<List<TurboUserProfile>>> =
        combine(rawUsers, _searchQuery) { state, query ->
            when (state) {
                is UiState.Success -> {
                    val needle = query.trim().lowercase()
                    val filtered = if (needle.isEmpty()) {
                        state.data
                    } else {
                        state.data.filter { user ->
                            user.displayName.lowercase().contains(needle) ||
                                user.email.lowercase().contains(needle) ||
                                user.resolvedUid.lowercase().contains(needle)
                        }
                    }
                    UiState.Success(filtered)
                }
                else -> state
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val adminsState: StateFlow<UiState<List<AdminEntry>>> = repository.observeAdmins()
        .map<List<AdminEntry>, UiState<List<AdminEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing admins for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load admins"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _actionState = MutableStateFlow(UsersAdminsActionState())
    val actionState: StateFlow<UsersAdminsActionState> = _actionState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateUserModeration(
        userId: String,
        accountStatus: AccountStatus,
        adminNote: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val result = repository.updateUserModeration(userId, accountStatus, adminNote)
            _actionState.update { state ->
                if (result.isSuccess) {
                    onComplete()
                    state.copy(isSubmitting = false, successMessage = "User status updated to ${accountStatus.label}.")
                } else {
                    state.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to update user."
                    )
                }
            }
        }
    }

    fun addAdmin(uid: String, email: String, role: String, onSuccess: () -> Unit = {}) {
        val validation = AdminValidators.validateAdminEntryInput(uid, email, role)
        if (!validation.isValid) {
            _actionState.update { it.copy(errorMessage = validation.errorMessage) }
            return
        }
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val result = repository.addAdmin(uid, email, role)
            _actionState.update { state ->
                if (result.isSuccess) {
                    onSuccess()
                    state.copy(isSubmitting = false, successMessage = "Admin ${email.trim()} authorized.")
                } else {
                    state.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to add admin."
                    )
                }
            }
        }
    }

    fun removeAdmin(uid: String) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
            val result = repository.removeAdmin(uid)
            _actionState.update { state ->
                if (result.isSuccess) {
                    state.copy(isSubmitting = false, successMessage = "Admin removed.")
                } else {
                    state.copy(
                        isSubmitting = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to remove admin."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private companion object {
        const val TAG = "UsersAdminsVM"
    }
}

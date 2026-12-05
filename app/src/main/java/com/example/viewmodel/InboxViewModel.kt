package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAiAssistant
import com.example.data.TurboAdminDataSource
import com.example.model.FeedbackStatus
import com.example.model.FeedbackTicket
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

enum class InboxFilter(val label: String) {
    ALL("All"),
    OPEN("OPEN"),
    IN_PROGRESS("IN_PROGRESS"),
    RESOLVED("RESOLVED"),
}

data class InboxActionState(
    val isSaving: Boolean = false,
    val isAiThinking: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class InboxViewModel(
    private val repository: TurboAdminDataSource,
    private val aiAssistant: AdminAiAssistant?,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(InboxFilter.ALL)
    val selectedFilter: StateFlow<InboxFilter> = _selectedFilter.asStateFlow()

    private val rawTickets: StateFlow<UiState<List<FeedbackTicket>>> = repository.observeFeedback()
        .map<List<FeedbackTicket>, UiState<List<FeedbackTicket>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing feedback for $currentUserId", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load feedback inbox"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val filteredTicketsState: StateFlow<UiState<List<FeedbackTicket>>> =
        combine(rawTickets, _selectedFilter) { state, filter ->
            when (state) {
                is UiState.Success -> {
                    val filtered = if (filter == InboxFilter.ALL) {
                        state.data
                    } else {
                        state.data.filter { it.status == filter.name }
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

    private val _actionState = MutableStateFlow(InboxActionState())
    val actionState: StateFlow<InboxActionState> = _actionState.asStateFlow()

    fun setFilter(filter: InboxFilter) {
        _selectedFilter.value = filter
    }

    fun updateTicket(
        feedbackId: String,
        status: FeedbackStatus,
        adminReply: String,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _actionState.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            val result = repository.updateFeedbackTicket(feedbackId, status, adminReply)
            _actionState.update { state ->
                if (result.isSuccess) {
                    onComplete()
                    state.copy(isSaving = false, successMessage = "Ticket updated to ${status.label}.")
                } else {
                    state.copy(
                        isSaving = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to update ticket."
                    )
                }
            }
        }
    }

    fun draftReplyWithAi(ticket: FeedbackTicket, onDraftUpdate: (String) -> Unit) {
        val assistant = aiAssistant ?: return
        viewModelScope.launch {
            _actionState.update { it.copy(isAiThinking = true, errorMessage = null) }
            try {
                assistant.draftFeedbackReplyStream(ticket).collect { text ->
                    onDraftUpdate(text)
                }
                _actionState.update { it.copy(isAiThinking = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI reply drafting failed", e)
                _actionState.update {
                    it.copy(
                        isAiThinking = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate AI draft reply."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private companion object {
        const val TAG = "InboxViewModel"
    }
}

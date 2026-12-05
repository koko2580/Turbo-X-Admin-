package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FeedbackStatus
import com.example.model.FeedbackTicket
import com.example.ui.components.ActionMessageBanner
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.CommandCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoTextStyle
import com.example.viewmodel.InboxActionState
import com.example.viewmodel.InboxFilter
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InboxScreen(
    ticketsState: UiState<List<FeedbackTicket>>,
    selectedFilter: InboxFilter,
    actionState: InboxActionState,
    onSelectFilter: (InboxFilter) -> Unit,
    onUpdateTicket: (feedbackId: String, status: FeedbackStatus, adminReply: String, onComplete: () -> Unit) -> Unit,
    onDraftReplyWithAi: (ticket: FeedbackTicket, onDraftUpdate: (String) -> Unit) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTicket by remember { mutableStateOf<FeedbackTicket?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(InboxFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("inbox_filter_${filter.name}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ActionMessageBanner(
                    errorMessage = actionState.errorMessage,
                    successMessage = actionState.successMessage,
                    onDismiss = onDismissMessage,
                )
            }

            when (ticketsState) {
                is UiState.Loading -> item { CenteredLoadingState("Loading /feedback inbox…") }
                is UiState.Error -> item {
                    ActionMessageBanner(
                        errorMessage = ticketsState.message,
                        successMessage = null,
                        onDismiss = {},
                    )
                }
                is UiState.Success -> {
                    val tickets = ticketsState.data
                    if (tickets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Forum,
                                title = "Inbox clear",
                                subtitle = stringResource(R.string.inbox_empty),
                            )
                        }
                    } else {
                        items(tickets, key = { it.id }) { ticket ->
                            TicketCard(
                                ticket = ticket,
                                onClick = { activeTicket = ticket },
                            )
                        }
                    }
                }
            }
        }
    }

    val ticketToEdit = activeTicket
    if (ticketToEdit != null) {
        var draftStatus by remember(ticketToEdit.id) {
            mutableStateOf(FeedbackStatus.fromRaw(ticketToEdit.status))
        }
        var draftReply by remember(ticketToEdit.id) {
            mutableStateOf(ticketToEdit.adminReply)
        }

        ModalBottomSheet(
            onDismissRequest = { activeTicket = null },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("inbox_reply_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.inbox_reply_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (ticketToEdit.category.isNotBlank()) {
                        StatusPill(
                            text = ticketToEdit.category,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Text(
                    text = "${ticketToEdit.displayName.ifBlank { "Player" }} (${ticketToEdit.email.ifBlank { ticketToEdit.uid }})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = ticketToEdit.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Ticket Status",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackStatus.entries.forEach { st ->
                        FilterChip(
                            selected = draftStatus == st,
                            onClick = { draftStatus = st },
                            label = { Text(st.label) },
                            modifier = Modifier.testTag("ticket_status_${st.name}"),
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDraftReplyWithAi(ticketToEdit) { streamed ->
                            draftReply = streamed
                        }
                    },
                    enabled = !actionState.isAiThinking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("ai_draft_reply_button"),
                ) {
                    if (actionState.isAiThinking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_ai_thinking))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_ai_draft))
                    }
                }

                OutlinedTextField(
                    value = draftReply,
                    onValueChange = { draftReply = it },
                    label = { Text("Admin Reply") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inbox_reply_input"),
                )

                Button(
                    onClick = {
                        onUpdateTicket(ticketToEdit.id, draftStatus, draftReply) {
                            activeTicket = null
                        }
                    },
                    enabled = !actionState.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_ticket_button"),
                ) {
                    if (actionState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving…")
                    } else {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.inbox_save_reply))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TicketCard(
    ticket: FeedbackTicket,
    onClick: () -> Unit,
) {
    val status = FeedbackStatus.fromRaw(ticket.status)
    val (pillBg, pillFg) = when (status) {
        FeedbackStatus.OPEN -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        FeedbackStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        FeedbackStatus.RESOLVED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    }

    CommandCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("ticket_card_${ticket.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ticket.displayName.ifBlank { ticket.email.ifBlank { "Player ${ticket.uid.take(8)}" } },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${ticket.category.ifBlank { "General" }} • v${ticket.appVersion.ifBlank { "?" }} • ${formatTimestamp(ticket.createdAt)}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                text = status.label,
                containerColor = pillBg,
                contentColor = pillFg,
            )
        }

        Text(
            text = ticket.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (ticket.adminReply.isNotBlank()) {
            Text(
                text = "Reply: ${ticket.adminReply}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

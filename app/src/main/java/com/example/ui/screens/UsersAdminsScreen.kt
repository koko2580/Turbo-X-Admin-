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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccountStatus
import com.example.model.AdminEntry
import com.example.model.TurboUserProfile
import com.example.ui.components.ActionMessageBanner
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.CommandCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoTextStyle
import com.example.viewmodel.UiState
import com.example.viewmodel.UsersAdminsActionState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UsersAdminsScreen(
    usersState: UiState<List<TurboUserProfile>>,
    adminsState: UiState<List<AdminEntry>>,
    searchQuery: String,
    currentUserUid: String,
    actionState: UsersAdminsActionState,
    onSearchQueryChange: (String) -> Unit,
    onUpdateUserModeration: (userId: String, status: AccountStatus, note: String, onComplete: () -> Unit) -> Unit,
    onAddAdmin: (uid: String, email: String, role: String, onSuccess: () -> Unit) -> Unit,
    onRemoveAdmin: (uid: String) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedUser by remember { mutableStateOf<TurboUserProfile?>(null) }
    var showAdminsSheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                placeholder = { Text(stringResource(R.string.users_search_placeholder)) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("users_search_input"),
            )
            OutlinedButton(
                onClick = { showAdminsSheet = true },
                modifier = Modifier
                    .height(52.dp)
                    .testTag("manage_admins_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Admins")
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

            when (usersState) {
                is UiState.Loading -> item { CenteredLoadingState("Loading synced /users…") }
                is UiState.Error -> item {
                    ActionMessageBanner(
                        errorMessage = usersState.message,
                        successMessage = null,
                        onDismiss = {},
                    )
                }
                is UiState.Success -> {
                    val users = usersState.data
                    if (users.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Group,
                                title = "No matching players",
                                subtitle = stringResource(R.string.users_empty),
                            )
                        }
                    } else {
                        items(users, key = { it.resolvedUid }) { user ->
                            UserProfileCard(
                                user = user,
                                onClick = { selectedUser = user },
                            )
                        }
                    }
                }
            }
        }
    }

    val userToModerate = selectedUser
    if (userToModerate != null) {
        var suspended by remember(userToModerate.resolvedUid) {
            mutableStateOf(AccountStatus.fromRaw(userToModerate.accountStatus) == AccountStatus.SUSPENDED)
        }
        var adminNote by remember(userToModerate.resolvedUid) {
            mutableStateOf(userToModerate.adminNote)
        }

        ModalBottomSheet(
            onDismissRequest = { selectedUser = null },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("user_moderation_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = userToModerate.displayName.ifBlank { "Turbo X Player" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${userToModerate.email}\nUID: ${userToModerate.resolvedUid}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (suspended) "Account SUSPENDED" else "Account ACTIVE",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (suspended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = "Toggle to pause or reactivate player access",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = suspended,
                        onCheckedChange = { suspended = it },
                        modifier = Modifier.testTag("user_suspend_switch"),
                    )
                }

                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Admin Note") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_admin_note_input"),
                )

                Button(
                    onClick = {
                        val nextStatus = if (suspended) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
                        onUpdateUserModeration(userToModerate.resolvedUid, nextStatus, adminNote) {
                            selectedUser = null
                        }
                    },
                    enabled = !actionState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_user_moderation_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAdminsSheet) {
        var newUid by rememberSaveable { mutableStateOf("") }
        var newEmail by rememberSaveable { mutableStateOf("") }
        var newRole by rememberSaveable { mutableStateOf("ADMIN") }

        ModalBottomSheet(
            onDismissRequest = { showAdminsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("admins_sheet"),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.admins_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                item {
                    ActionMessageBanner(
                        errorMessage = actionState.errorMessage,
                        successMessage = actionState.successMessage,
                        onDismiss = onDismissMessage,
                    )
                }
                item {
                    CommandCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = stringResource(R.string.admins_add_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = newUid,
                            onValueChange = { newUid = it },
                            label = { Text("Firebase Auth UID") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_uid_input"),
                        )
                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text("Google Email") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_email_input"),
                        )
                        OutlinedTextField(
                            value = newRole,
                            onValueChange = { newRole = it.uppercase() },
                            label = { Text("Role (e.g. ADMIN, OWNER)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_role_input"),
                        )
                        Button(
                            onClick = {
                                onAddAdmin(newUid, newEmail, newRole) {
                                    newUid = ""
                                    newEmail = ""
                                    newRole = "ADMIN"
                                }
                            },
                            enabled = !actionState.isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_admin_button"),
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.admins_add_button))
                        }
                    }
                }

                when (adminsState) {
                    is UiState.Loading -> item { CenteredLoadingState("Loading /admins…") }
                    is UiState.Error -> item {
                        ActionMessageBanner(
                            errorMessage = adminsState.message,
                            successMessage = null,
                            onDismiss = {},
                        )
                    }
                    is UiState.Success -> {
                        items(adminsState.data, key = { it.resolvedUid }) { admin ->
                            CommandCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = admin.email.ifBlank { admin.resolvedUid },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "UID: ${admin.resolvedUid} • ${formatTimestamp(admin.addedAt)}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            text = admin.role,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        )
                                        if (admin.resolvedUid != currentUserUid) {
                                            IconButton(onClick = { onRemoveAdmin(admin.resolvedUid) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "Remove admin",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserProfileCard(
    user: TurboUserProfile,
    onClick: () -> Unit,
) {
    val status = AccountStatus.fromRaw(user.accountStatus)
    val isSuspended = status == AccountStatus.SUSPENDED

    CommandCard(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("user_card_${user.resolvedUid}"),
        borderColor = if (isSuspended) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName.ifBlank { "Turbo X Player" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = user.email.ifBlank { user.resolvedUid },
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                text = status.label,
                containerColor = if (isSuspended) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (isSuspended) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                },
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusPill(
                text = "Launches: ${user.totalLaunchCount}",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
            StatusPill(
                text = "Turbo Left: ${formatDurationSeconds(user.remainingTurboSeconds)}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            )
            if (user.appVersion.isNotBlank()) {
                StatusPill(
                    text = "v${user.appVersion}",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = "UID: ${user.resolvedUid} • Seen: ${formatTimestamp(user.lastSeenAt)}",
            style = MonoTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (user.adminNote.isNotBlank()) {
            Text(
                text = "Note: ${user.adminNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

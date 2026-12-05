package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeviceGift
import com.example.model.DeviceGiftStatus
import com.example.model.GiftCode
import com.example.ui.components.ActionMessageBanner
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.CommandCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoTextStyle
import com.example.validation.AdminValidators
import com.example.viewmodel.GiftsActionState
import com.example.viewmodel.UiState
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftsScreen(
    deviceGiftsState: UiState<List<DeviceGift>>,
    giftCodesState: UiState<List<GiftCode>>,
    actionState: GiftsActionState,
    onSaveDeviceGift: (
        deviceId: String,
        giftId: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        status: DeviceGiftStatus,
        deviceSuspended: Boolean,
        adminNote: String,
    ) -> Boolean,
    onToggleDeviceSuspension: (deviceId: String, suspended: Boolean) -> Unit,
    onRevokeDeviceGift: (deviceId: String) -> Unit,
    onDeleteDeviceGift: (deviceId: String) -> Unit,
    onSaveGiftCode: (
        code: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        active: Boolean,
        targetDeviceId: String,
    ) -> Boolean,
    onToggleGiftCodeActive: (code: String, active: Boolean) -> Unit,
    onDeleteGiftCode: (code: String) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            SegmentedButton(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("gifts_subtab_device"),
            ) {
                Text("Device Gifts")
            }
            SegmentedButton(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.ConfirmationNumber,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("gifts_subtab_codes"),
            ) {
                Text("Gift Codes")
            }
        }

        if (selectedSubTab == 0) {
            DeviceGiftsSection(
                deviceGiftsState = deviceGiftsState,
                actionState = actionState,
                onSaveDeviceGift = onSaveDeviceGift,
                onToggleDeviceSuspension = onToggleDeviceSuspension,
                onRevokeDeviceGift = onRevokeDeviceGift,
                onDeleteDeviceGift = onDeleteDeviceGift,
                onDismissMessage = onDismissMessage,
            )
        } else {
            GiftCodesSection(
                giftCodesState = giftCodesState,
                actionState = actionState,
                onSaveGiftCode = onSaveGiftCode,
                onToggleGiftCodeActive = onToggleGiftCodeActive,
                onDeleteGiftCode = onDeleteGiftCode,
                onDismissMessage = onDismissMessage,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceGiftsSection(
    deviceGiftsState: UiState<List<DeviceGift>>,
    actionState: GiftsActionState,
    onSaveDeviceGift: (
        deviceId: String,
        giftId: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        status: DeviceGiftStatus,
        deviceSuspended: Boolean,
        adminNote: String,
    ) -> Boolean,
    onToggleDeviceSuspension: (deviceId: String, suspended: Boolean) -> Unit,
    onRevokeDeviceGift: (deviceId: String) -> Unit,
    onDeleteDeviceGift: (deviceId: String) -> Unit,
    onDismissMessage: () -> Unit,
) {
    var deviceId by rememberSaveable { mutableStateOf("") }
    var giftId by rememberSaveable { mutableStateOf("DG-" + UUID.randomUUID().toString().take(6).uppercase()) }
    var bonusMinutesRaw by rememberSaveable { mutableStateOf("60") }
    var giftTitle by rememberSaveable { mutableStateOf("") }
    var giftMessage by rememberSaveable { mutableStateOf("") }
    var statusName by rememberSaveable { mutableStateOf(DeviceGiftStatus.ACTIVE.name) }
    var deviceSuspended by rememberSaveable { mutableStateOf(false) }
    var adminNote by rememberSaveable { mutableStateOf("") }

    val deviceIdError = if (deviceId.isNotEmpty()) {
        AdminValidators.validateDeviceId(deviceId).errorMessage
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        if (!actionState.validationError.isNullOrBlank() || !actionState.feedbackBanner.isNullOrBlank()) {
            ActionMessageBanner(
                errorMessage = actionState.validationError,
                successMessage = actionState.feedbackBanner,
                onDismiss = onDismissMessage,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {

        item {
            CommandCard {
                SectionHeader(
                    title = stringResource(R.string.gifts_section_device),
                    subtitle = "Target TX-XXXX-XXXX device ID or suspend device access",
                    icon = Icons.Filled.Devices,
                )

                OutlinedTextField(
                    value = deviceId,
                    onValueChange = { deviceId = it.uppercase() },
                    label = { Text("Device ID (TX-XXXX-XXXX)") },
                    placeholder = { Text("TX-A1B2-C3D4") },
                    isError = deviceIdError != null,
                    supportingText = deviceIdError?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_id_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = giftId,
                        onValueChange = { giftId = it.uppercase() },
                        label = { Text("Unique Gift ID") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("device_gift_id_input"),
                    )
                    OutlinedTextField(
                        value = bonusMinutesRaw,
                        onValueChange = { bonusMinutesRaw = it.filter(Char::isDigit) },
                        label = { Text("Min (0..10080)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("device_bonus_minutes_input"),
                    )
                    TextButton(
                        onClick = { giftId = "DG-" + UUID.randomUUID().toString().take(6).uppercase() },
                    ) {
                        Text("New ID")
                    }
                }

                OutlinedTextField(
                    value = giftTitle,
                    onValueChange = { giftTitle = it },
                    label = { Text("Gift Title") },
                    placeholder = { Text("VIP Bonus Time") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_gift_title_input"),
                )

                OutlinedTextField(
                    value = giftMessage,
                    onValueChange = { giftMessage = it },
                    label = { Text("Gift Message") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_gift_message_input"),
                )

                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Internal Admin Note") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_admin_note_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeviceGiftStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusName == st.name,
                                onClick = { statusName = st.name },
                                label = { Text(st.label) },
                                modifier = Modifier.testTag("device_status_${st.name}"),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Suspend",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (deviceSuspended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(
                            checked = deviceSuspended,
                            onCheckedChange = { deviceSuspended = it },
                            modifier = Modifier.testTag("device_suspended_switch"),
                        )
                    }
                }

                Button(
                    onClick = {
                        onSaveDeviceGift(
                            deviceId,
                            giftId,
                            bonusMinutesRaw,
                            giftTitle,
                            giftMessage,
                            DeviceGiftStatus.fromRaw(statusName),
                            deviceSuspended,
                            adminNote,
                        )
                    },
                    enabled = !actionState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_device_gift_button"),
                ) {
                    if (actionState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving…")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.gifts_send_device))
                    }
                }
            }
        }

        item {
            Text(
                text = "Active & Recent /device_gifts Records",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        when (deviceGiftsState) {
            is UiState.Loading -> item { CenteredLoadingState("Loading /device_gifts…") }
            is UiState.Error -> item {
                ActionMessageBanner(
                    errorMessage = deviceGiftsState.message,
                    successMessage = null,
                    onDismiss = {},
                )
            }
            is UiState.Success -> {
                val records = deviceGiftsState.data
                if (records.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Devices,
                            title = "No device drops yet",
                            subtitle = "Dispatch a gift or suspension rule above to populate /device_gifts.",
                        )
                    }
                } else {
                    items(records, key = { it.deviceId }) { record ->
                        CommandCard(
                            borderColor = if (record.deviceSuspended) {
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
                                Text(
                                    text = record.deviceId,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (record.deviceSuspended) {
                                        StatusPill(
                                            text = "SUSPENDED",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    StatusPill(
                                        text = record.status,
                                        containerColor = if (record.status == DeviceGiftStatus.ACTIVE.name) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (record.status == DeviceGiftStatus.ACTIVE.name) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }

                            Text(
                                text = "${record.giftTitle.ifBlank { "Device Control" }} • +${record.bonusMinutes} min",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (record.giftMessage.isNotBlank()) {
                                Text(
                                    text = record.giftMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (record.adminNote.isNotBlank()) {
                                Text(
                                    text = "Note: ${record.adminNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            Text(
                                text = "Gift ID: ${record.giftId} • ${formatTimestamp(record.updatedAt)}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        deviceId = record.deviceId
                                        giftId = record.giftId
                                        bonusMinutesRaw = record.bonusMinutes.toString()
                                        giftTitle = record.giftTitle
                                        giftMessage = record.giftMessage
                                        statusName = record.status
                                        deviceSuspended = record.deviceSuspended
                                        adminNote = record.adminNote
                                    },
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onToggleDeviceSuspension(record.deviceId, !record.deviceSuspended)
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (record.deviceSuspended) Icons.Filled.PlayCircle else Icons.Filled.PauseCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (record.deviceSuspended) "Unsuspend" else "Suspend")
                                }
                                if (record.status == DeviceGiftStatus.ACTIVE.name) {
                                    TextButton(onClick = { onRevokeDeviceGift(record.deviceId) }) {
                                        Text("Revoke")
                                    }
                                }
                                IconButton(onClick = { onDeleteDeviceGift(record.deviceId) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete device gift",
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GiftCodesSection(
    giftCodesState: UiState<List<GiftCode>>,
    actionState: GiftsActionState,
    onSaveGiftCode: (
        code: String,
        bonusMinutesRaw: String,
        giftTitle: String,
        giftMessage: String,
        active: Boolean,
        targetDeviceId: String,
    ) -> Boolean,
    onToggleGiftCodeActive: (code: String, active: Boolean) -> Unit,
    onDeleteGiftCode: (code: String) -> Unit,
    onDismissMessage: () -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var bonusMinutesRaw by rememberSaveable { mutableStateOf("60") }
    var giftTitle by rememberSaveable { mutableStateOf("") }
    var giftMessage by rememberSaveable { mutableStateOf("") }
    var targetDeviceId by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }

    val codeError = if (code.isNotEmpty()) AdminValidators.validateGiftCode(code).errorMessage else null
    val targetError = if (targetDeviceId.isNotEmpty()) {
        AdminValidators.validateOptionalTargetDeviceId(targetDeviceId).errorMessage
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        if (!actionState.validationError.isNullOrBlank() || !actionState.feedbackBanner.isNullOrBlank()) {
            ActionMessageBanner(
                errorMessage = actionState.validationError,
                successMessage = actionState.feedbackBanner,
                onDismiss = onDismissMessage,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {

        item {
            CommandCard {
                SectionHeader(
                    title = stringResource(R.string.gifts_section_codes),
                    subtitle = "Create public or device-locked promo codes",
                    icon = Icons.Filled.ConfirmationNumber,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = active,
                                onCheckedChange = { active = it },
                                modifier = Modifier.testTag("gift_code_active_switch"),
                            )
                        }
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase() },
                        label = { Text("Promo Code") },
                        placeholder = { Text("TURBO60") },
                        isError = codeError != null,
                        supportingText = codeError?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("gift_code_input"),
                    )
                    OutlinedTextField(
                        value = bonusMinutesRaw,
                        onValueChange = { bonusMinutesRaw = it.filter(Char::isDigit) },
                        label = { Text("Min (1..10080)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gift_code_minutes_input"),
                    )
                }

                OutlinedTextField(
                    value = giftTitle,
                    onValueChange = { giftTitle = it },
                    label = { Text("Gift Title") },
                    placeholder = { Text("Weekend Nitro Pack") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_code_title_input"),
                )

                OutlinedTextField(
                    value = giftMessage,
                    onValueChange = { giftMessage = it },
                    label = { Text("Gift Message") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_code_message_input"),
                )

                OutlinedTextField(
                    value = targetDeviceId,
                    onValueChange = { targetDeviceId = it.uppercase() },
                    label = { Text("Optional Target Device ID (leave empty for public)") },
                    placeholder = { Text("TX-A1B2-C3D4") },
                    isError = targetError != null,
                    supportingText = targetError?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_code_target_device_input"),
                )

                Button(
                    onClick = {
                        onSaveGiftCode(code, bonusMinutesRaw, giftTitle, giftMessage, active, targetDeviceId)
                    },
                    enabled = !actionState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_gift_code_button"),
                ) {
                    Text(stringResource(R.string.gifts_create_code))
                }
            }
        }

        item {
            Text(
                text = "Existing /gift_codes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        when (giftCodesState) {
            is UiState.Loading -> item { CenteredLoadingState("Loading /gift_codes…") }
            is UiState.Error -> item {
                ActionMessageBanner(
                    errorMessage = giftCodesState.message,
                    successMessage = null,
                    onDismiss = {},
                )
            }
            is UiState.Success -> {
                val codes = giftCodesState.data
                if (codes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.ConfirmationNumber,
                            title = "No promo codes yet",
                            subtitle = "Create a redeemable gift code above for Turbo X players.",
                        )
                    }
                } else {
                    items(codes, key = { it.code }) { item ->
                        CommandCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.code,
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    StatusPill(
                                        text = "+${item.bonusMinutes}m",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    )
                                    if (item.targetDeviceId.isNotBlank()) {
                                        StatusPill(
                                            text = item.targetDeviceId,
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                }
                                Switch(
                                    checked = item.active,
                                    onCheckedChange = { onToggleGiftCodeActive(item.code, it) },
                                )
                            }

                            Text(
                                text = item.giftTitle.ifBlank { "Turbo Gift Code" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (item.giftMessage.isNotBlank()) {
                                Text(
                                    text = item.giftMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (item.targetDeviceId.isNotBlank()) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Device-locked",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    } else {
                                        Text(
                                            text = "Public • ${formatTimestamp(item.updatedAt)}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row {
                                    TextButton(
                                        onClick = {
                                            code = item.code
                                            bonusMinutesRaw = item.bonusMinutes.toString()
                                            giftTitle = item.giftTitle
                                            giftMessage = item.giftMessage
                                            targetDeviceId = item.targetDeviceId
                                            active = item.active
                                        },
                                    ) {
                                        Text("Edit")
                                    }
                                    IconButton(onClick = { onDeleteGiftCode(item.code) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete gift code",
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
    }
    }
}

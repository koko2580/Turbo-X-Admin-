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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.model.CpuMode
import com.example.model.GlobalAppConfig
import com.example.ui.components.ActionMessageBanner
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.CommandCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoTextStyle
import com.example.validation.AdminValidators
import com.example.viewmodel.ControlUiActionState
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(
    configState: UiState<GlobalAppConfig>,
    actionState: ControlUiActionState,
    onSaveGlobalConfig: (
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
    ) -> Unit,
    onSendGlobalGiftDrop: (giftId: String, minutesRaw: String, title: String) -> Unit,
    onPolishReleaseNotes: (versionName: String, roughNotes: String, onStream: (String) -> Unit) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (configState) {
        is UiState.Loading -> CenteredLoadingState("Syncing /app_config/global…", modifier)
        is UiState.Error -> {
            Column(modifier = modifier.padding(16.dp)) {
                ActionMessageBanner(
                    errorMessage = configState.message,
                    successMessage = null,
                    onDismiss = {},
                )
            }
        }
        is UiState.Success -> {
            val remote = configState.data
            var maintenanceMode by rememberSaveable { mutableStateOf(remote.maintenanceMode) }
            var maintenanceMessage by rememberSaveable { mutableStateOf(remote.maintenanceMessage) }
            var bannerEnabled by rememberSaveable { mutableStateOf(remote.bannerEnabled) }
            var bannerTitle by rememberSaveable { mutableStateOf(remote.bannerTitle) }
            var bannerMessage by rememberSaveable { mutableStateOf(remote.bannerMessage) }
            var latestVersionCodeRaw by rememberSaveable { mutableStateOf(remote.latestVersionCode.toString()) }
            var latestVersionName by rememberSaveable { mutableStateOf(remote.latestVersionName) }
            var forceUpdate by rememberSaveable { mutableStateOf(remote.forceUpdate) }
            var updateNotes by rememberSaveable { mutableStateOf(remote.updateNotes) }
            var updateUrl by rememberSaveable { mutableStateOf(remote.updateUrl) }
            var xSpacePromoEnabled by rememberSaveable { mutableStateOf(remote.xSpacePromoEnabled) }
            var turboRewardSlider by rememberSaveable { mutableFloatStateOf(remote.turboRewardMinutes.toFloat()) }
            var selectedCpuModeName by rememberSaveable { mutableStateOf(remote.recommendedCpuMode) }
            var globalGiftId by rememberSaveable { mutableStateOf(remote.globalGiftId) }
            var globalGiftMinutesRaw by rememberSaveable { mutableStateOf(remote.globalGiftMinutes.toString()) }
            var globalGiftTitle by rememberSaveable { mutableStateOf(remote.globalGiftTitle) }

            LaunchedEffect(remote) {
                maintenanceMode = remote.maintenanceMode
                maintenanceMessage = remote.maintenanceMessage
                bannerEnabled = remote.bannerEnabled
                bannerTitle = remote.bannerTitle
                bannerMessage = remote.bannerMessage
                latestVersionCodeRaw = remote.latestVersionCode.toString()
                latestVersionName = remote.latestVersionName
                forceUpdate = remote.forceUpdate
                updateNotes = remote.updateNotes
                updateUrl = remote.updateUrl
                xSpacePromoEnabled = remote.xSpacePromoEnabled
                turboRewardSlider = remote.turboRewardMinutes.toFloat()
                selectedCpuModeName = remote.recommendedCpuMode
                globalGiftId = remote.globalGiftId
                globalGiftMinutesRaw = remote.globalGiftMinutes.toString()
                globalGiftTitle = remote.globalGiftTitle
            }

            Column(modifier = modifier.fillMaxSize()) {
                if (!actionState.validationError.isNullOrBlank() || !actionState.feedbackBanner.isNullOrBlank()) {
                    ActionMessageBanner(
                        errorMessage = actionState.validationError,
                        successMessage = actionState.feedbackBanner,
                        onDismiss = onDismissMessage,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {

                // Live Telemetry Overview Banner
                item {
                    CommandCard(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = if (remote.maintenanceMode) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.control_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusPill(
                                text = if (remote.maintenanceMode) "MAINTENANCE ON" else "LIVE ONLINE",
                                containerColor = if (remote.maintenanceMode) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (remote.maintenanceMode) {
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
                                text = "v${remote.latestVersionName} (${remote.latestVersionCode})",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                            StatusPill(
                                text = "CPU: ${CpuMode.fromRaw(remote.recommendedCpuMode).label}",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusPill(
                                text = "Ad Reward: ${remote.turboRewardMinutes}m",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "Last synced: ${formatTimestamp(remote.updatedAt)}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 1. Maintenance Mode Card
                item {
                    CommandCard {
                        SectionHeader(
                            title = stringResource(R.string.control_maintenance_title),
                            subtitle = stringResource(R.string.control_maintenance_desc),
                            icon = Icons.Filled.Build,
                            tint = if (maintenanceMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            trailing = {
                                Switch(
                                    checked = maintenanceMode,
                                    onCheckedChange = { maintenanceMode = it },
                                    modifier = Modifier.testTag("maintenance_switch"),
                                )
                            },
                        )
                        OutlinedTextField(
                            value = maintenanceMessage,
                            onValueChange = { maintenanceMessage = it },
                            label = { Text("Maintenance Message") },
                            placeholder = { Text("Servers undergoing optimization. Back shortly!") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("maintenance_message_input"),
                        )
                    }
                }

                // 2. Global Announcement Banner Card
                item {
                    CommandCard {
                        SectionHeader(
                            title = stringResource(R.string.control_banner_title),
                            subtitle = "Show an in-app broadcast banner across Turbo X",
                            icon = Icons.Filled.Campaign,
                            trailing = {
                                Switch(
                                    checked = bannerEnabled,
                                    onCheckedChange = { bannerEnabled = it },
                                    modifier = Modifier.testTag("banner_switch"),
                                )
                            },
                        )
                        OutlinedTextField(
                            value = bannerTitle,
                            onValueChange = { bannerTitle = it },
                            label = { Text("Banner Title") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_title_input"),
                        )
                        OutlinedTextField(
                            value = bannerMessage,
                            onValueChange = { bannerMessage = it },
                            label = { Text("Banner Message") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_message_input"),
                        )
                    }
                }

                // 3. App Update & Force Update Card
                item {
                    CommandCard {
                        SectionHeader(
                            title = stringResource(R.string.control_update_title),
                            subtitle = "Control version prompts and mandatory updates",
                            icon = Icons.Filled.SystemUpdate,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Force",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = forceUpdate,
                                        onCheckedChange = { forceUpdate = it },
                                        modifier = Modifier.testTag("force_update_switch"),
                                    )
                                }
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = latestVersionCodeRaw,
                                onValueChange = { latestVersionCodeRaw = it.filter(Char::isDigit) },
                                label = { Text("Version Code") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("version_code_input"),
                            )
                            OutlinedTextField(
                                value = latestVersionName,
                                onValueChange = { latestVersionName = it },
                                label = { Text("Version Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("version_name_input"),
                            )
                        }
                        OutlinedTextField(
                            value = updateUrl,
                            onValueChange = { updateUrl = it },
                            label = { Text("Update URL") },
                            placeholder = { Text("https://play.google.com/store/apps/details?id=com.turbo.x") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_url_input"),
                        )
                        OutlinedTextField(
                            value = updateNotes,
                            onValueChange = { updateNotes = it },
                            label = { Text("Update Notes") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_notes_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                onPolishReleaseNotes(latestVersionName, updateNotes) { streamed ->
                                    updateNotes = streamed
                                }
                            },
                            enabled = !actionState.isAiThinking,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_polish_notes_button"),
                        ) {
                            if (actionState.isAiThinking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_ai_thinking))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Polish Update Notes with Gemini Thinking")
                            }
                        }
                    }
                }

                // 4. X-Space Promo, Ad Reward Slider, Recommended CPU Mode
                item {
                    val rewardMinutes = turboRewardSlider.roundToInt().coerceIn(
                        AdminValidators.MIN_TURBO_REWARD_MINUTES,
                        AdminValidators.MAX_TURBO_REWARD_MINUTES,
                    )
                    CommandCard {
                        SectionHeader(
                            title = stringResource(R.string.control_promo_title),
                            subtitle = "X-Space Promo & Turbo Ad Reward duration",
                            icon = Icons.Filled.Speed,
                            tint = MaterialTheme.colorScheme.secondary,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "X-Space",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = xSpacePromoEnabled,
                                        onCheckedChange = { xSpacePromoEnabled = it },
                                        modifier = Modifier.testTag("xspace_promo_switch"),
                                    )
                                }
                            },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ad Reward Minutes (1..360)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusPill(
                                text = "$rewardMinutes min",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = turboRewardSlider,
                            onValueChange = { turboRewardSlider = it },
                            valueRange = 1f..360f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("turbo_reward_slider"),
                        )

                        Text(
                            text = stringResource(R.string.control_cpu_mode_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CpuMode.entries.forEach { mode ->
                                val selected = selectedCpuModeName == mode.name
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCpuModeName = mode.name },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("cpu_mode_${mode.name}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                onSaveGlobalConfig(
                                    maintenanceMode,
                                    maintenanceMessage,
                                    bannerEnabled,
                                    bannerTitle,
                                    bannerMessage,
                                    latestVersionCodeRaw,
                                    latestVersionName,
                                    forceUpdate,
                                    updateNotes,
                                    updateUrl,
                                    xSpacePromoEnabled,
                                    rewardMinutes,
                                    CpuMode.fromRaw(selectedCpuModeName),
                                    globalGiftId,
                                    globalGiftMinutesRaw,
                                    globalGiftTitle,
                                )
                            },
                            enabled = !actionState.isSavingConfig,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_global_config_button"),
                        ) {
                            if (actionState.isSavingConfig) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_saving))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    }
                }

                // 5. Dedicated "Send Global Gift Drop" Card
                item {
                    CommandCard(
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.control_global_gift_title),
                            subtitle = "Changing Global Gift ID delivers a one-time bonus to all users",
                            icon = Icons.Filled.CardGiftcard,
                            tint = MaterialTheme.colorScheme.secondary,
                            trailing = {
                                TextButton(
                                    onClick = {
                                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                        globalGiftId = "GIFT-$stamp"
                                    },
                                    modifier = Modifier.testTag("generate_global_gift_id_button"),
                                ) {
                                    Text("New ID")
                                }
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = globalGiftId,
                                onValueChange = { globalGiftId = it.uppercase() },
                                label = { Text("Global Gift ID") },
                                placeholder = { Text("GIFT-2026-01") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("global_gift_id_input"),
                            )
                            OutlinedTextField(
                                value = globalGiftMinutesRaw,
                                onValueChange = { globalGiftMinutesRaw = it.filter(Char::isDigit) },
                                label = { Text("Minutes (0..10080)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("global_gift_minutes_input"),
                            )
                        }
                        OutlinedTextField(
                            value = globalGiftTitle,
                            onValueChange = { globalGiftTitle = it },
                            label = { Text("Gift Title") },
                            placeholder = { Text("Weekend Turbo Boost") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("global_gift_title_input"),
                        )
                        Button(
                            onClick = {
                                onSendGlobalGiftDrop(globalGiftId, globalGiftMinutesRaw, globalGiftTitle)
                            },
                            enabled = !actionState.isSendingGiftDrop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("deploy_global_gift_button"),
                        ) {
                            if (actionState.isSendingGiftDrop) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Deploying Drop…")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.RocketLaunch,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.control_push_global_gift))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

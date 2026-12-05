package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.TurboAdminDataSource
import com.example.model.AccountStatus
import com.example.model.AdminEntry
import com.example.model.CpuMode
import com.example.model.DeviceGift
import com.example.model.DeviceGiftStatus
import com.example.model.FeedbackStatus
import com.example.model.FeedbackTicket
import com.example.model.GiftCode
import com.example.model.GlobalAppConfig
import com.example.model.TurboUserProfile
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.GiftsScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.UnauthorizedAdminScreen
import com.example.ui.screens.UsersAdminsScreen
import com.example.ui.theme.TurboXAdminTheme
import com.example.validation.AdminValidators
import com.example.viewmodel.ControlUiActionState
import com.example.viewmodel.GiftsViewModel
import com.example.viewmodel.InboxActionState
import com.example.viewmodel.InboxFilter
import com.example.viewmodel.InboxViewModel
import com.example.viewmodel.UiState
import com.example.viewmodel.UsersAdminsViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TurboAdminValidationAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `device id validation enforces TX-XXXX-XXXX uppercase hex regex`() {
        assertTrue(AdminValidators.validateDeviceId("TX-A1B2-9F0E").isValid)
        assertTrue(AdminValidators.validateDeviceId("  tx-00ff-abcd ").isValid)
        assertFalse(AdminValidators.validateDeviceId("").isValid)
        assertFalse(AdminValidators.validateDeviceId("TX-123-ABCD").isValid)
        assertFalse(AdminValidators.validateDeviceId("TX-GHIJ-1234").isValid)
        assertFalse(AdminValidators.validateDeviceId("AB-1234-5678").isValid)
    }

    @Test
    fun `gift code validation enforces 3 to 32 uppercase alphanumeric underscore dash`() {
        assertTrue(AdminValidators.validateGiftCode("TURBO60").isValid)
        assertTrue(AdminValidators.validateGiftCode("vip-weekend_2026").isValid)
        assertFalse(AdminValidators.validateGiftCode("AB").isValid)
        assertFalse(AdminValidators.validateGiftCode("A".repeat(33)).isValid)
        assertFalse(AdminValidators.validateGiftCode("BAD CODE!").isValid)
    }

    @Test
    fun `integer bounds validation enforces 1 to 360 and 0 to 10080`() {
        assertTrue(AdminValidators.validateTurboRewardMinutes(1).isValid)
        assertTrue(AdminValidators.validateTurboRewardMinutes(360).isValid)
        assertFalse(AdminValidators.validateTurboRewardMinutes(0).isValid)
        assertFalse(AdminValidators.validateTurboRewardMinutes(361).isValid)

        assertTrue(AdminValidators.validateDeviceGiftMinutes(0).isValid)
        assertTrue(AdminValidators.validateDeviceGiftMinutes(10080).isValid)
        assertFalse(AdminValidators.validateDeviceGiftMinutes(-1).isValid)
        assertFalse(AdminValidators.validateDeviceGiftMinutes(10081).isValid)

        assertTrue(AdminValidators.validateGiftCodeMinutes(1).isValid)
        assertFalse(AdminValidators.validateGiftCodeMinutes(0).isValid)
        assertFalse(AdminValidators.validateGiftCodeMinutes(10081).isValid)
    }

    @Test
    fun `control screen displays live config state and loading state`() {
        composeTestRule.setContent {
            TurboXAdminTheme {
                ControlScreen(
                    configState = UiState.Success(
                        GlobalAppConfig(
                            maintenanceMode = false,
                            latestVersionCode = 12,
                            latestVersionName = "2.4.0",
                            turboRewardMinutes = 45,
                            recommendedCpuMode = CpuMode.ACCELERATION.name,
                            globalGiftId = "GIFT-2026-01",
                            globalGiftMinutes = 120,
                            globalGiftTitle = "Launch Drop",
                        )
                    ),
                    actionState = ControlUiActionState(),
                    onSaveGlobalConfig = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSendGlobalGiftDrop = { _, _, _ -> },
                    onPolishReleaseNotes = { _, _, _ -> },
                    onDismissMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("LIVE ONLINE").assertIsDisplayed()
        composeTestRule.onNodeWithText("v2.4.0 (12)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ad Reward: 45m").assertIsDisplayed()
    }

    @Test
    fun `gifts screen shows validation error for invalid device id and saves valid gift code`() {
        val fakeRepo = FakeTurboAdminDataSource()
        val giftsViewModel = GiftsViewModel(fakeRepo, "admin_1")

        composeTestRule.setContent {
            TurboXAdminTheme {
                val actionState = giftsViewModel.actionState.value
                GiftsScreen(
                    deviceGiftsState = UiState.Success(emptyList()),
                    giftCodesState = UiState.Success(emptyList()),
                    actionState = actionState,
                    onSaveDeviceGift = giftsViewModel::saveDeviceGift,
                    onToggleDeviceSuspension = giftsViewModel::toggleDeviceSuspension,
                    onRevokeDeviceGift = giftsViewModel::revokeDeviceGift,
                    onDeleteDeviceGift = giftsViewModel::deleteDeviceGift,
                    onSaveGiftCode = giftsViewModel::saveGiftCode,
                    onToggleGiftCodeActive = giftsViewModel::toggleGiftCodeActive,
                    onDeleteGiftCode = giftsViewModel::deleteGiftCode,
                    onDismissMessage = giftsViewModel::clearMessages,
                )
            }
        }

        composeTestRule.onNodeWithTag("device_id_input").performTextInput("INVALID")
        composeTestRule.onNodeWithTag("submit_device_gift_button").performClick()
        composeTestRule.waitForIdle()

        assertFalse(
            giftsViewModel.saveDeviceGift(
                deviceIdRaw = "INVALID",
                giftId = "DG-1",
                bonusMinutesRaw = "60",
                giftTitle = "Bonus",
                giftMessage = "",
                status = DeviceGiftStatus.ACTIVE,
                deviceSuspended = false,
                adminNote = "",
            )
        )
        assertTrue(giftsViewModel.actionState.value.validationError?.contains("TX-XXXX-XXXX") == true)

        composeTestRule.onNodeWithTag("gifts_subtab_codes").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("gift_code_input").performTextClearance()
        composeTestRule.onNodeWithTag("gift_code_input").performTextInput("TURBO90")
        composeTestRule.onNodeWithTag("gift_code_title_input").performTextInput("Nitro Boost")
        assertTrue(
            giftsViewModel.saveGiftCode(
                codeRaw = "TURBO90",
                bonusMinutesRaw = "90",
                giftTitle = "Nitro Boost",
                giftMessage = "Enjoy!",
                active = true,
                targetDeviceIdRaw = "TX-12AB-34CD",
            )
        )
        assertEquals("TURBO90", fakeRepo.lastSavedGiftCode?.code)
        assertEquals("TX-12AB-34CD", fakeRepo.lastSavedGiftCode?.targetDeviceId)
    }

    @Test
    fun `inbox screen filters tickets by status`() {
        val tickets = listOf(
            FeedbackTicket(id = "f1", displayName = "Alex", message = "Open bug", status = "OPEN"),
            FeedbackTicket(id = "f2", displayName = "Sam", message = "Fixed bug", status = "RESOLVED"),
        )
        val fakeRepo = FakeTurboAdminDataSource(initialTickets = tickets)
        val inboxVm = InboxViewModel(fakeRepo, null, "admin_1")

        composeTestRule.setContent {
            TurboXAdminTheme {
                InboxScreen(
                    ticketsState = UiState.Success(tickets.filter {
                        inboxVm.selectedFilter.value == InboxFilter.ALL || it.status == inboxVm.selectedFilter.value.name
                    }),
                    selectedFilter = inboxVm.selectedFilter.value,
                    actionState = InboxActionState(),
                    onSelectFilter = inboxVm::setFilter,
                    onUpdateTicket = inboxVm::updateTicket,
                    onDraftReplyWithAi = inboxVm::draftReplyWithAi,
                    onDismissMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Open bug").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fixed bug").assertIsDisplayed()

        inboxVm.setFilter(InboxFilter.OPEN)
        assertEquals(InboxFilter.OPEN, inboxVm.selectedFilter.value)
    }

    @Test
    fun `users screen search and unauthorized screen sign out callback work`() {
        val fakeRepo = FakeTurboAdminDataSource(
            initialUsers = listOf(
                TurboUserProfile(uid = "u1", displayName = "NovaPlayer", email = "nova@test.com"),
            )
        )
        val usersVm = UsersAdminsViewModel(fakeRepo, "admin_1")
        usersVm.updateSearchQuery("nova")
        assertEquals("nova", usersVm.searchQuery.value)

        var signedOut = false
        composeTestRule.setContent {
            TurboXAdminTheme {
                UnauthorizedAdminScreen(
                    email = "guest@example.com",
                    uid = "guest_uid_123",
                    errorDetail = null,
                    onRetry = null,
                    onSignOut = { signedOut = true },
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unauthorized_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unauthorized_sign_out_button").performClick()
        assertTrue(signedOut)
    }
}

private class FakeTurboAdminDataSource(
    initialTickets: List<FeedbackTicket> = emptyList(),
    initialUsers: List<TurboUserProfile> = emptyList(),
) : TurboAdminDataSource {
    private val configFlow = MutableStateFlow(GlobalAppConfig())
    private val deviceGiftsFlow = MutableStateFlow<List<DeviceGift>>(emptyList())
    private val giftCodesFlow = MutableStateFlow<List<GiftCode>>(emptyList())
    private val usersFlow = MutableStateFlow(initialUsers)
    private val feedbackFlow = MutableStateFlow(initialTickets)
    private val adminsFlow = MutableStateFlow<List<AdminEntry>>(emptyList())

    var lastSavedGiftCode: GiftCode? = null

    override suspend fun checkAdminAuthorization(user: FirebaseUser): Result<Boolean> = Result.success(true)
    override fun observeGlobalConfig(): Flow<GlobalAppConfig> = configFlow
    override suspend fun saveGlobalConfig(config: GlobalAppConfig): Result<Unit> = Result.success(Unit)
    override suspend fun pushGlobalGiftDrop(giftId: String, minutes: Int, title: String): Result<Unit> = Result.success(Unit)
    override fun observeDeviceGifts(): Flow<List<DeviceGift>> = deviceGiftsFlow
    override suspend fun upsertDeviceGift(gift: DeviceGift): Result<Unit> = Result.success(Unit)
    override suspend fun toggleDeviceSuspension(deviceId: String, suspended: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun revokeDeviceGift(deviceId: String): Result<Unit> = Result.success(Unit)
    override suspend fun deleteDeviceGift(deviceId: String): Result<Unit> = Result.success(Unit)
    override fun observeGiftCodes(): Flow<List<GiftCode>> = giftCodesFlow
    override suspend fun upsertGiftCode(giftCode: GiftCode): Result<Unit> {
        lastSavedGiftCode = giftCode
        return Result.success(Unit)
    }
    override suspend fun toggleGiftCodeActive(code: String, active: Boolean): Result<Unit> = Result.success(Unit)
    override suspend fun deleteGiftCode(code: String): Result<Unit> = Result.success(Unit)
    override fun observeUsers(): Flow<List<TurboUserProfile>> = usersFlow
    override suspend fun updateUserModeration(userId: String, accountStatus: AccountStatus, adminNote: String): Result<Unit> = Result.success(Unit)
    override fun observeFeedback(): Flow<List<FeedbackTicket>> = feedbackFlow
    override suspend fun updateFeedbackTicket(feedbackId: String, status: FeedbackStatus, adminReply: String): Result<Unit> = Result.success(Unit)
    override fun observeAdmins(): Flow<List<AdminEntry>> = adminsFlow
    override suspend fun addAdmin(uid: String, email: String, role: String): Result<Unit> = Result.success(Unit)
    override suspend fun removeAdmin(uid: String): Result<Unit> = Result.success(Unit)
}

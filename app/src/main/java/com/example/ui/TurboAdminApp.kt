package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOutAdmin
import com.example.data.GeminiThinkingRepository
import com.example.data.TurboAdminRepository
import com.example.ui.components.AdminDiagnosticsSheet
import com.example.ui.screens.AdminVerificationLoadingScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.GiftsScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.UnauthorizedAdminScreen
import com.example.ui.screens.UsersAdminsScreen
import com.example.viewmodel.ControlViewModel
import com.example.viewmodel.GiftsViewModel
import com.example.viewmodel.InboxViewModel
import com.example.viewmodel.UsersAdminsViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private sealed interface AdminAuthGateState {
    data object Checking : AdminAuthGateState
    data object Authorized : AdminAuthGateState
    data class Unauthorized(val errorMessage: String? = null, val canRetry: Boolean = false) : AdminAuthGateState
}

enum class AdminTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CONTROL(R.string.nav_control, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_control"),
    GIFTS(R.string.nav_gifts, Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_gifts"),
    INBOX(R.string.nav_inbox, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_inbox"),
    USERS(R.string.nav_users, Icons.Filled.Group, Icons.Outlined.Group, "nav_users"),
}

@Composable
fun TurboAdminApp(
    auth: FirebaseAuth = Firebase.auth,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val repository = remember(context) {
        val db = FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            context.applicationContext.getString(R.string.firestore_database_id),
        )
        TurboAdminRepository(db, auth)
    }

    var gateState by remember(user.uid) { mutableStateOf<AdminAuthGateState>(AdminAuthGateState.Checking) }
    var verifyAttempt by remember(user.uid) { mutableIntStateOf(0) }

    LaunchedEffect(user.uid, verifyAttempt) {
        gateState = AdminAuthGateState.Checking
        val result = repository.checkAdminAuthorization(user)
        gateState = result.fold(
            onSuccess = { authorized ->
                if (authorized) AdminAuthGateState.Authorized
                else AdminAuthGateState.Unauthorized()
            },
            onFailure = { error ->
                AdminAuthGateState.Unauthorized(
                    errorMessage = error.localizedMessage ?: "Failed to verify admin clearance.",
                    canRetry = true,
                )
            },
        )
    }

    when (val currentGate = gateState) {
        is AdminAuthGateState.Checking -> AdminVerificationLoadingScreen()
        is AdminAuthGateState.Unauthorized -> {
            UnauthorizedAdminScreen(
                email = user.email,
                uid = user.uid,
                errorDetail = currentGate.errorMessage,
                onRetry = if (currentGate.canRetry) {
                    { verifyAttempt++ }
                } else null,
                onSignOut = {
                    signOutAdmin(credentialManager, scope)
                },
            )
        }
        is AdminAuthGateState.Authorized -> {
            key(user.uid) {
                CommandCenterShell(
                    user = user,
                    onSignOut = {
                        signOutAdmin(credentialManager, scope)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandCenterShell(
    user: FirebaseUser,
    onSignOut: () -> Unit,
) {
    val uid = user.uid
    val aiAssistant = remember { GeminiThinkingRepository() }

    val controlViewModel: ControlViewModel = viewModel(
        key = "control_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(
                    FirebaseApp.getInstance(),
                    app.getString(R.string.firestore_database_id),
                )
                ControlViewModel(TurboAdminRepository(db), aiAssistant, uid)
            }
        },
    )

    val giftsViewModel: GiftsViewModel = viewModel(
        key = "gifts_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(
                    FirebaseApp.getInstance(),
                    app.getString(R.string.firestore_database_id),
                )
                GiftsViewModel(TurboAdminRepository(db), uid)
            }
        },
    )

    val inboxViewModel: InboxViewModel = viewModel(
        key = "inbox_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(
                    FirebaseApp.getInstance(),
                    app.getString(R.string.firestore_database_id),
                )
                InboxViewModel(TurboAdminRepository(db), aiAssistant, uid)
            }
        },
    )

    val usersAdminsViewModel: UsersAdminsViewModel = viewModel(
        key = "users_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(
                    FirebaseApp.getInstance(),
                    app.getString(R.string.firestore_database_id),
                )
                UsersAdminsViewModel(TurboAdminRepository(db), uid)
            }
        },
    )

    var selectedTab by rememberSaveable { mutableStateOf(AdminTab.CONTROL) }
    var showDiagnosticsSheet by rememberSaveable { mutableStateOf(false) }

    val configState by controlViewModel.configState.collectAsStateWithLifecycle()
    val controlAction by controlViewModel.actionState.collectAsStateWithLifecycle()

    val deviceGiftsState by giftsViewModel.deviceGiftsState.collectAsStateWithLifecycle()
    val giftCodesState by giftsViewModel.giftCodesState.collectAsStateWithLifecycle()
    val giftsAction by giftsViewModel.actionState.collectAsStateWithLifecycle()

    val ticketsState by inboxViewModel.filteredTicketsState.collectAsStateWithLifecycle()
    val selectedInboxFilter by inboxViewModel.selectedFilter.collectAsStateWithLifecycle()
    val inboxAction by inboxViewModel.actionState.collectAsStateWithLifecycle()

    val usersState by usersAdminsViewModel.filteredUsersState.collectAsStateWithLifecycle()
    val adminsState by usersAdminsViewModel.adminsState.collectAsStateWithLifecycle()
    val userSearchQuery by usersAdminsViewModel.searchQuery.collectAsStateWithLifecycle()
    val usersAction by usersAdminsViewModel.actionState.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = user.email ?: stringResource(R.string.app_subtitle),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showDiagnosticsSheet = true },
                            modifier = Modifier.testTag("top_bar_diagnostics_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "Admin Diagnostics",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("top_bar_sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.auth_sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AdminTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        AdminTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val paneModifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxSize()

                    when (selectedTab) {
                        AdminTab.CONTROL -> ControlScreen(
                            configState = configState,
                            actionState = controlAction,
                            onSaveGlobalConfig = controlViewModel::saveGlobalConfig,
                            onSendGlobalGiftDrop = controlViewModel::sendGlobalGiftDrop,
                            onPolishReleaseNotes = controlViewModel::polishReleaseNotesWithAi,
                            onDismissMessage = controlViewModel::clearMessages,
                            modifier = paneModifier,
                        )
                        AdminTab.GIFTS -> GiftsScreen(
                            deviceGiftsState = deviceGiftsState,
                            giftCodesState = giftCodesState,
                            actionState = giftsAction,
                            onSaveDeviceGift = giftsViewModel::saveDeviceGift,
                            onToggleDeviceSuspension = giftsViewModel::toggleDeviceSuspension,
                            onRevokeDeviceGift = giftsViewModel::revokeDeviceGift,
                            onDeleteDeviceGift = giftsViewModel::deleteDeviceGift,
                            onSaveGiftCode = giftsViewModel::saveGiftCode,
                            onToggleGiftCodeActive = giftsViewModel::toggleGiftCodeActive,
                            onDeleteGiftCode = giftsViewModel::deleteGiftCode,
                            onDismissMessage = giftsViewModel::clearMessages,
                            modifier = paneModifier,
                        )
                        AdminTab.INBOX -> InboxScreen(
                            ticketsState = ticketsState,
                            selectedFilter = selectedInboxFilter,
                            actionState = inboxAction,
                            onSelectFilter = inboxViewModel::setFilter,
                            onUpdateTicket = inboxViewModel::updateTicket,
                            onDraftReplyWithAi = inboxViewModel::draftReplyWithAi,
                            onDismissMessage = inboxViewModel::clearMessages,
                            modifier = paneModifier,
                        )
                        AdminTab.USERS -> UsersAdminsScreen(
                            usersState = usersState,
                            adminsState = adminsState,
                            searchQuery = userSearchQuery,
                            currentUserUid = uid,
                            actionState = usersAction,
                            onSearchQueryChange = usersAdminsViewModel::updateSearchQuery,
                            onUpdateUserModeration = usersAdminsViewModel::updateUserModeration,
                            onAddAdmin = usersAdminsViewModel::addAdmin,
                            onRemoveAdmin = usersAdminsViewModel::removeAdmin,
                            onDismissMessage = usersAdminsViewModel::clearMessages,
                            modifier = paneModifier,
                        )
                    }
                }
            }
        }
    }

    if (showDiagnosticsSheet) {
        val context = LocalContext.current
        val databaseId = remember(context) {
            context.applicationContext.getString(R.string.firestore_database_id)
        }
        val db = remember(databaseId) {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
        }
        AdminDiagnosticsSheet(
            user = user,
            db = db,
            databaseId = databaseId,
            onDismiss = { showDiagnosticsSheet = false },
        )
    }
}

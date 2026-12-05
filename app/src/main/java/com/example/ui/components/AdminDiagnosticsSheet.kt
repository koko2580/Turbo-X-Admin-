package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AdminDiagnosticReport
import com.example.data.AdminDiagnosticsHelper
import com.example.data.DiagnosticProbeStatus
import com.example.ui.theme.MonoTextStyle
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDiagnosticsSheet(
    user: FirebaseUser,
    db: FirebaseFirestore,
    databaseId: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var report by remember { mutableStateOf<AdminDiagnosticReport?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var actionBanner by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    fun refreshDiagnostics(forceTokenRefresh: Boolean) {
        scope.launch {
            isLoading = true
            actionError = null
            report = AdminDiagnosticsHelper.runDiagnostics(
                db = db,
                user = user,
                databaseId = databaseId,
                forceTokenRefresh = forceTokenRefresh,
            )
            isLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        refreshDiagnostics(forceTokenRefresh = false)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("admin_diagnostics_sheet"),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Admin & Firestore Diagnostics",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            item {
                ActionMessageBanner(
                    errorMessage = actionError,
                    successMessage = actionBanner,
                    onDismiss = {
                        actionError = null
                        actionBanner = null
                    },
                )
            }

            item {
                CommandCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "Account & Database Identity",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Email: ${user.email.orEmpty()} (verified=${user.isEmailVerified})\n" +
                            "UID: ${user.uid}\n" +
                            "Database: $databaseId",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyText(context, "Firebase UID", user.uid)
                                actionBanner = "Copied UID: ${user.uid}"
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy UID")
                        }
                        OutlinedButton(
                            onClick = { refreshDiagnostics(forceTokenRefresh = true) },
                            enabled = !isLoading,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-test")
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                actionError = null
                                actionBanner = null
                                val res = AdminDiagnosticsHelper.tryBootstrapPrimaryAdmin(db, user)
                                if (res.isSuccess) {
                                    actionBanner = "Created /admins/${user.uid}. Re-testing permissions…"
                                    refreshDiagnostics(forceTokenRefresh = true)
                                } else {
                                    actionError = res.exceptionOrNull()?.localizedMessage
                                        ?: "Cannot write /admins/${user.uid} until Firestore Rules allow it."
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Register My UID in /admins")
                    }
                }
            }

            if (isLoading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Testing Firestore collection permissions…")
                    }
                }
            }

            val currentReport = report
            if (currentReport != null) {
                items(currentReport.probes, key = { it.path }) { probe ->
                    val (bg, fg) = when (probe.status) {
                        DiagnosticProbeStatus.OK ->
                            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
                        DiagnosticProbeStatus.MISSING ->
                            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                        DiagnosticProbeStatus.PERMISSION_DENIED, DiagnosticProbeStatus.ERROR ->
                            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "/${probe.path}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        StatusPill(
                            text = probe.detail,
                            containerColor = bg,
                            contentColor = fg,
                        )
                    }
                }

                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "If Save/Send returns PERMISSION_DENIED, verify Firestore Rules & /admins/${user.uid} in Firebase Console for database $databaseId.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                copyText(context, "Firestore Rules", AdminDiagnosticsHelper.ADMIN_RULES_SNIPPET)
                                actionBanner = "Copied Firestore Rules snippet to clipboard."
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Admin Firestore Rules")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

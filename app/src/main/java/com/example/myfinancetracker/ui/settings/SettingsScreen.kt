@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.myfinancetracker.security.BiometricAuthHelper
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.util.DateUtil

private fun hasReceiveSmsPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED

/** True if Android will still show the permission dialog next time; false once it's permanently blocked. */
private fun shouldShowRequestPermissionRationaleCompat(context: android.content.Context): Boolean {
    val activity = context as? android.app.Activity ?: return true
    return ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECEIVE_SMS)
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenTools: () -> Unit,
    onDataWiped: () -> Unit
) {
    val context = LocalContext.current
    // The switch always reflects Android's actual RECEIVE_SMS grant state — not a separate
    // "did the user opt in" flag — so it can never drift out of sync with what the OS thinks,
    // including when the user grants or revokes the permission from system Settings directly.
    var smsOptIn by remember { mutableStateOf(hasReceiveSmsPermission(context)) }
    var blockScreenshots by remember { mutableStateOf(viewModel.blockScreenshots) }
    var showSmsRationale by remember { mutableStateOf(false) }
    var showReadSmsRationale by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showRevokeInstructions by remember { mutableStateOf(false) }
    var appLockEnabled by remember { mutableStateOf(viewModel.appLockEnabled) }
    var showNoDeviceLockMessage by remember { mutableStateOf(false) }
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }
    var showEncryptDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var exportPassword by remember { mutableStateOf<String?>(null) }
    var restorePassword by remember { mutableStateOf("") }

    val scanResult by viewModel.scanResult.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    // Re-check the real permission whenever the user comes back to this screen (e.g. after
    // visiting system Settings to grant or revoke it there) instead of trusting stale state.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                smsOptIn = hasReceiveSmsPermission(context)
                viewModel.smsTrackingOptIn = smsOptIn
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val receiveSmsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            smsOptIn = true
            viewModel.smsTrackingOptIn = true
        } else {
            smsOptIn = false
            viewModel.smsTrackingOptIn = false
            val alreadyAskedBefore = !shouldShowRequestPermissionRationaleCompat(context)
            permissionDeniedMessage = if (alreadyAskedBefore) {
                "SMS permission is blocked for this app. Android won't show the prompt again automatically — " +
                    "tap below to open this app's system settings and allow it under Permissions > SMS."
            } else {
                "SMS permission was not granted. You can still add transactions by pasting a bank message, " +
                    "or enable this later from your phone's app settings."
            }
        }
    }

    val readSmsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.scanInbox(context)
        else permissionDeniedMessage = "Inbox scan needs the 'Read SMS' permission. You can paste messages individually instead."
    }

    val pendingRestore by viewModel.pendingRestore.collectAsState()
    val encryptedPayload by viewModel.encryptedPayload.collectAsState()
    val backupMessage by viewModel.backupMessage.collectAsState()

    // The system file picker grants access to the one chosen file, so no storage permission is needed.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportBackup(context.contentResolver, uri)
    }
    val encryptedExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = exportPassword
        exportPassword = null
        if (uri != null && password != null) viewModel.exportEncryptedBackup(context.contentResolver, uri, password)
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportCsv(context.contentResolver, uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.openBackup(context.contentResolver, uri)
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            SectionTitle("Finance tools")
            Text("Transfers, repayments, budgets, recurring drafts, reconciliation and category rules.")
            Button(onClick = onOpenTools, modifier = Modifier.padding(top = 8.dp)) { Text("Open finance tools") }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            SectionTitle("SMS tracking")
            Text(
                "When turned on, the app watches for new incoming SMS. It only ever reads messages to look for bank transaction " +
                    "alerts — it never uploads SMS content anywhere, and messages that aren't clearly a transaction are ignored.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automatically track new bank messages")
                Switch(
                    checked = smsOptIn,
                    onCheckedChange = { turnOn ->
                        if (turnOn) {
                            showSmsRationale = true
                        } else {
                            // Apps cannot revoke their own runtime permissions — only the user
                            // can, from system Settings. Guide them there instead of silently
                            // flipping a flag that wouldn't actually stop the broadcast receiver.
                            showRevokeInstructions = true
                        }
                    }
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SectionTitle("Scan existing messages")
            Text(
                "One-time scan of your SMS inbox for bank messages from the last 90 days. Needs the 'Read SMS' permission, " +
                    "requested only when you tap the button below.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(
                onClick = { showReadSmsRationale = true },
                enabled = !isScanning,
                modifier = Modifier.padding(top = 8.dp)
            ) { Text(if (isScanning) "Scanning…" else "Scan inbox") }
            scanResult?.let { result ->
                Text(
                    "Scanned ${result.scanned} messages: ${result.autoAdded} added automatically, " +
                        "${result.queuedForReview} queued for review, ${result.ignored} were not transactions.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(
                    onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.padding(top = 8.dp)
                ) { Text("Enable notifications") }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SectionTitle("Privacy & security")
            Text(
                "All data is stored only on this device, in a private app database. It is never uploaded, backed up to the " +
                    "cloud, or shared with any other app. There is no at-rest encryption beyond Android's normal app sandboxing — " +
                    "use a device screen lock for extra protection.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hide app contents in recent apps / screenshots")
                Switch(
                    checked = blockScreenshots,
                    onCheckedChange = {
                        blockScreenshots = it
                        viewModel.blockScreenshots = it
                    }
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Require fingerprint/face/PIN to open the app")
                Switch(
                    checked = appLockEnabled,
                    onCheckedChange = { turnOn ->
                        if (turnOn && !BiometricAuthHelper.canAuthenticate(context)) {
                            showNoDeviceLockMessage = true
                        } else {
                            appLockEnabled = turnOn
                            viewModel.appLockEnabled = turnOn
                        }
                    }
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SectionTitle("Backup")
            Text(
                "Your data exists only on this phone, so save a backup in case you lose or reset it. The file contains your " +
                    "accounts, transactions, loans and finance tools. Messages still waiting for review aren't included. " +
                    "Use the encrypted option to protect the file with a password.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showEncryptDialog = true }) { Text("Save encrypted") }
                OutlinedButton(onClick = {
                    exportLauncher.launch("finance-backup-${java.time.LocalDate.now()}.json")
                }) { Text("Save plain JSON") }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Some file apps don't label .json files as JSON, so accept anything and check the content.
                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("*/*")) }) { Text("Restore") }
                OutlinedButton(onClick = { csvExportLauncher.launch("finance-transactions-${java.time.LocalDate.now()}.csv") }) { Text("Export CSV") }
            }

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            SectionTitle("Danger zone")
            OutlinedButton(onClick = { showWipeConfirm = true }) { Text("Erase all app data") }
        }
    }

    if (showSmsRationale) {
        AlertDialog(
            onDismissRequest = { showSmsRationale = false },
            title = { Text("Allow SMS access?") },
            text = {
                Text(
                    "This lets the app notice new bank SMS as they arrive so it can suggest a transaction for you to " +
                        "confirm. It never reads messages from people you message, and it never sends message content anywhere."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSmsRationale = false
                    receiveSmsLauncher.launch(Manifest.permission.RECEIVE_SMS)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showSmsRationale = false }) { Text("Not now") } }
        )
    }

    if (showReadSmsRationale) {
        AlertDialog(
            onDismissRequest = { showReadSmsRationale = false },
            title = { Text("Allow reading your SMS inbox?") },
            text = {
                Text(
                    "This lets the app do a one-time scan of your existing messages for bank transaction alerts from the " +
                        "last 90 days. It only looks for transaction messages and does not keep unrelated messages."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showReadSmsRationale = false
                    readSmsLauncher.launch(Manifest.permission.READ_SMS)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showReadSmsRationale = false }) { Text("Cancel") } }
        )
    }

    permissionDeniedMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { permissionDeniedMessage = null },
            title = { Text("Permission not granted") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    permissionDeniedMessage = null
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) { Text("Open app settings") }
            },
            dismissButton = { TextButton(onClick = { permissionDeniedMessage = null }) { Text("OK") } }
        )
    }

    if (showRevokeInstructions) {
        AlertDialog(
            onDismissRequest = { showRevokeInstructions = false },
            title = { Text("Turn off SMS access") },
            text = {
                Text(
                    "Android doesn't let an app remove its own permission — you'll need to turn it off from this app's " +
                        "system settings page (Permissions > SMS > Don't allow)."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRevokeInstructions = false
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) { Text("Open app settings") }
            },
            dismissButton = { TextButton(onClick = { showRevokeInstructions = false }) { Text("Cancel") } }
        )
    }

    pendingRestore?.let { backup ->
        ConfirmDialog(
            title = "Replace everything with this backup?",
            message = "Backup from ${DateUtil.formatDateTime(backup.exportedAt)}: ${viewModel.describe(backup)}.\n\n" +
                "Everything now in the app, including messages waiting for review, will be deleted and replaced. " +
                "This cannot be undone.",
            confirmLabel = "Replace",
            onConfirm = viewModel::confirmRestore,
            onDismiss = viewModel::cancelRestore
        )
    }

    if (showEncryptDialog) {
        AlertDialog(onDismissRequest = { showEncryptDialog = false; backupPassword = ""; confirmPassword = "" },
            title = { Text("Encrypt backup") }, text = { Column {
                Text("Choose a password of at least 8 characters. You will need it to restore this file.")
                OutlinedTextField(backupPassword, { backupPassword = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(confirmPassword, { confirmPassword = it }, label = { Text("Confirm password") }, visualTransformation = PasswordVisualTransformation())
            } }, confirmButton = { TextButton(enabled = backupPassword.length >= 8 && backupPassword == confirmPassword,
                onClick = { exportPassword = backupPassword; backupPassword = ""; confirmPassword = ""; showEncryptDialog = false;
                    encryptedExportLauncher.launch("finance-backup-${java.time.LocalDate.now()}.mft") }) { Text("Choose file") } },
            dismissButton = { TextButton(onClick = { showEncryptDialog = false; backupPassword = ""; confirmPassword = "" }) { Text("Cancel") } })
    }

    if (encryptedPayload != null) {
        AlertDialog(onDismissRequest = { viewModel.cancelEncryptedRestore(); restorePassword = "" },
            title = { Text("Unlock backup") }, text = { OutlinedTextField(restorePassword, { restorePassword = it },
                label = { Text("Backup password") }, visualTransformation = PasswordVisualTransformation()) },
            confirmButton = { TextButton(onClick = { viewModel.unlockBackup(restorePassword); restorePassword = "" }) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = { viewModel.cancelEncryptedRestore(); restorePassword = "" }) { Text("Cancel") } })
    }

    backupMessage?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearBackupMessage,
            title = { Text("Backup") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearBackupMessage) { Text("OK") } }
        )
    }

    if (showNoDeviceLockMessage) {
        AlertDialog(
            onDismissRequest = { showNoDeviceLockMessage = false },
            title = { Text("No screen lock set up") },
            text = {
                Text(
                    "App lock needs a fingerprint, face unlock, or PIN/pattern/password set up on this device first. " +
                        "Set one up in your phone's Settings > Security, then come back and try again."
                )
            },
            confirmButton = { TextButton(onClick = { showNoDeviceLockMessage = false }) { Text("OK") } }
        )
    }

    if (showWipeConfirm) {
        ConfirmDialog(
            title = "Erase all app data?",
            message = "This permanently deletes every account, transaction and loan stored by this app on this device. This cannot be undone.",
            confirmLabel = "Erase",
            onConfirm = {
                showWipeConfirm = false
                viewModel.wipeAllData(onDataWiped)
            },
            onDismiss = { showWipeConfirm = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
}

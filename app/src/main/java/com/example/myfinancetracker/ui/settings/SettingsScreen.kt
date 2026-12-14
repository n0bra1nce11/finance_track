@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.settings

import android.Manifest
import android.content.Intent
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.ui.components.ConfirmDialog

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onDataWiped: () -> Unit
) {
    val context = LocalContext.current
    var smsOptIn by remember { mutableStateOf(viewModel.smsTrackingOptIn) }
    var blockScreenshots by remember { mutableStateOf(viewModel.blockScreenshots) }
    var showSmsRationale by remember { mutableStateOf(false) }
    var showReadSmsRationale by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }

    val scanResult by viewModel.scanResult.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val receiveSmsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            smsOptIn = true
            viewModel.smsTrackingOptIn = true
        } else {
            smsOptIn = false
            viewModel.smsTrackingOptIn = false
            permissionDeniedMessage = "SMS permission was not granted. You can still add transactions by pasting a bank message, " +
                "or enable this later from your phone's app settings."
        }
    }

    val readSmsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.scanInbox(context)
        else permissionDeniedMessage = "Inbox scan needs the 'Read SMS' permission. You can paste messages individually instead."
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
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
                            smsOptIn = false
                            viewModel.smsTrackingOptIn = false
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
                ) { Text("Enable review notifications") }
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

    if (showWipeConfirm) {
        ConfirmDialog(
            title = "Erase all app data?",
            message = "This permanently deletes every account and transaction stored by this app on this device. This cannot be undone.",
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

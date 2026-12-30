@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.sms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.repository.SmsIngestOutcome
import kotlinx.coroutines.launch

@Composable
fun SmsPasteScreen(
    viewModel: SmsReviewViewModel,
    onQueuedForReview: (Long) -> Unit,
    onBack: () -> Unit
) {
    var sender by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.pasteOutcome.collect { outcome ->
            when (outcome) {
                SmsIngestOutcome.AUTO_ADDED -> {
                    body = ""
                    scope.launch { snackbarHostState.showSnackbar("Added to your transactions") }
                }
                SmsIngestOutcome.QUEUED_FOR_REVIEW -> {
                    body = ""
                    val latest = viewModel.pendingItems.value.maxByOrNull { it.detectedAt }
                    if (latest != null) onQueuedForReview(latest.id)
                    else scope.launch { snackbarHostState.showSnackbar("Queued for review — open the review queue to confirm it") }
                }
                SmsIngestOutcome.ALREADY_QUEUED -> {
                    scope.launch { snackbarHostState.showSnackbar("This looks like a message already waiting for review") }
                }
                SmsIngestOutcome.ALREADY_RECORDED -> {
                    scope.launch { snackbarHostState.showSnackbar("Already recorded as a self bank transfer") }
                }
                SmsIngestOutcome.IGNORED -> {
                    scope.launch {
                        snackbarHostState.showSnackbar("This doesn't look like a bank transaction message, so nothing was saved")
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Paste a bank message") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                "Use this when SMS permission isn't available, or for a message that arrived before you set up tracking. " +
                    "The text is only used to extract transaction details — it is not kept afterwards unless you choose to keep it on the review screen.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text("Sender (optional, e.g. HDFCBK)") },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Message text") },
                modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 8.dp)
            )
            Button(
                onClick = { viewModel.submitPastedMessage(sender, body) },
                enabled = body.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) { Text("Process message") }
        }
    }
}

package com.example.myfinancetracker.ui.settings

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.backup.BackupCodec
import com.example.myfinancetracker.data.backup.BackupData
import com.example.myfinancetracker.data.backup.BackupFormatException
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.sms.InboxScanner
import com.example.myfinancetracker.util.AppPreferences
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class SettingsViewModel(
    private val repository: FinanceRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _scanResult = MutableStateFlow<InboxScanner.ScanResult?>(null)
    val scanResult: StateFlow<InboxScanner.ScanResult?> = _scanResult

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    /** A checked backup waiting for the user to confirm that it should replace the current data. */
    private val _pendingRestore = MutableStateFlow<BackupData?>(null)
    val pendingRestore: StateFlow<BackupData?> = _pendingRestore

    /** Outcome of the last backup or restore, shown until dismissed. */
    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage

    var blockScreenshots: Boolean
        get() = preferences.blockScreenshots
        set(value) { preferences.blockScreenshots = value }

    var smsTrackingOptIn: Boolean
        get() = preferences.smsTrackingOptIn
        set(value) { preferences.smsTrackingOptIn = value }

    var appLockEnabled: Boolean
        get() = preferences.appLockEnabled
        set(value) { preferences.appLockEnabled = value }

    fun scanInbox(context: Context, daysBack: Int = 90) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val result = InboxScanner.scanInbox(context, repository, DateUtil.daysAgo(daysBack))
                _scanResult.value = result
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun exportBackup(resolver: ContentResolver, destination: Uri) = backupAction("The backup couldn't be saved. Try a different location.") {
        val backup = repository.createBackup()
        withContext(Dispatchers.IO) {
            val stream = resolver.openOutputStream(destination, "wt") ?: throw IOException("No output stream")
            stream.bufferedWriter().use { it.write(BackupCodec.encode(backup)) }
        }
        _backupMessage.value = "Backup saved: ${describe(backup)}. The file isn't encrypted, so keep it somewhere private."
    }

    /** Reads and checks the file. Nothing changes until [confirmRestore]. */
    fun openBackup(resolver: ContentResolver, source: Uri) = backupAction("The file couldn't be read.") {
        _pendingRestore.value = withContext(Dispatchers.IO) {
            val stream = resolver.openInputStream(source) ?: throw IOException("No input stream")
            BackupCodec.decode(stream.bufferedReader().use { it.readText() })
        }
    }

    fun confirmRestore() {
        val backup = _pendingRestore.value ?: return
        _pendingRestore.value = null
        backupAction("The restore failed, so your existing data was left unchanged.") {
            repository.restoreBackup(backup)
            _backupMessage.value = "Restored ${describe(backup)}."
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }

    fun describe(backup: BackupData): String = listOf(
        backup.accounts.size to "account",
        backup.transactions.size to "transaction",
        backup.loans.size to "loan"
    ).joinToString(", ") { (count, noun) -> if (count == 1) "1 $noun" else "$count ${noun}s" }

    private fun backupAction(failureMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupFormatException) {
                _backupMessage.value = e.message
            } catch (e: Exception) {
                // Storage apps throw all sorts here (IOException, SecurityException, ...), and a
                // failed backup must be reported, not crash the app.
                _backupMessage.value = failureMessage
            }
        }
    }

    fun wipeAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.wipeAllData()
            onDone()
        }
    }
}

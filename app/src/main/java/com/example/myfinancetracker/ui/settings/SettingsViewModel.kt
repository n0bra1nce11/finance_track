package com.example.myfinancetracker.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.sms.InboxScanner
import com.example.myfinancetracker.util.AppPreferences
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: FinanceRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _scanResult = MutableStateFlow<InboxScanner.ScanResult?>(null)
    val scanResult: StateFlow<InboxScanner.ScanResult?> = _scanResult

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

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

    fun wipeAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.wipeAllData()
            onDone()
        }
    }
}

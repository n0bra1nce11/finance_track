package com.example.myfinancetracker.security

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.myfinancetracker.util.AppPreferences

/**
 * Shows [AppLockScreen] on top of the app's content whenever app lock is turned on and the app
 * hasn't been unlocked yet since it was last brought to the foreground.
 *
 * [content] is always kept composed underneath — overlaid, never swapped out — so that anything
 * with in-flight state (a pending activity-result callback like the voice-entry mic button, a
 * screen's scroll position, its ViewModel, the nav back stack) survives a lock/unlock cycle
 * instead of silently losing its result or resetting to the start destination.
 *
 * The lock decision is re-evaluated explicitly on every ON_START (not left to Compose's normal
 * recomposition-on-state-change, which wouldn't necessarily fire here — e.g. the very first
 * background/foreground cycle after turning the setting on wouldn't change any state Compose is
 * already subscribed to) and [AppLockState] is cleared on every ON_STOP, so returning to the app
 * always re-prompts while the setting is on.
 */
@Composable
fun AppLockGate(
    activity: FragmentActivity,
    preferences: AppPreferences,
    content: @Composable () -> Unit
) {
    var showLock by remember { mutableStateOf(preferences.appLockEnabled && !AppLockState.isUnlocked) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> AppLockState.isUnlocked = false
                Lifecycle.Event.ON_START -> {
                    showLock = preferences.appLockEnabled && !AppLockState.isUnlocked
                    if (showLock) errorMessage = null
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun tryUnlock() {
        BiometricAuthHelper.authenticate(
            activity = activity,
            onSuccess = {
                AppLockState.isUnlocked = true
                showLock = false
                errorMessage = null
            },
            onError = { message -> errorMessage = message }
        )
    }

    if (showLock) {
        LaunchedEffect(Unit) { tryUnlock() }
    }

    Box(Modifier.fillMaxSize()) {
        content()
        if (showLock) {
            AppLockScreen(errorMessage = errorMessage, onUnlockClick = { tryUnlock() })
        }
    }
}

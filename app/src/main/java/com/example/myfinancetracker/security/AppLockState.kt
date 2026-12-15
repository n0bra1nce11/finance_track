package com.example.myfinancetracker.security

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the app has been unlocked during the current process lifetime. A plain in-memory
 * singleton is enough here: process death naturally forces re-authentication on the next cold
 * start, and [com.example.myfinancetracker.MainActivity] resets this to false whenever the app
 * is backgrounded, so returning to the foreground always re-prompts while app lock is on.
 */
object AppLockState {
    var isUnlocked by mutableStateOf(false)
}

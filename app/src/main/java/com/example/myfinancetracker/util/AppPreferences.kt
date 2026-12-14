package com.example.myfinancetracker.util

import android.content.Context

/**
 * Small, non-sensitive app settings only (UI toggles). Never holds SMS content, account
 * numbers, or transaction data — all of that lives only in the Room database.
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    var blockScreenshots: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, value).apply()

    var smsTrackingOptIn: Boolean
        get() = prefs.getBoolean(KEY_SMS_OPT_IN, false)
        set(value) = prefs.edit().putBoolean(KEY_SMS_OPT_IN, value).apply()

    companion object {
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_SMS_OPT_IN = "sms_opt_in"
    }
}

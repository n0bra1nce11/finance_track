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

    /** Whether the app should require biometric/PIN unlock each time it's brought to the foreground. */
    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK, value).apply()

    /** Day number of the last loan-reminder check, so a reminder is never repeated or skipped. */
    var lastLoanReminderDay: Long?
        get() = if (prefs.contains(KEY_LOAN_REMINDER_DAY)) prefs.getLong(KEY_LOAN_REMINDER_DAY, 0) else null
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_LOAN_REMINDER_DAY) else putLong(KEY_LOAN_REMINDER_DAY, value)
        }.apply()

    companion object {
        private const val KEY_LOAN_REMINDER_DAY = "last_loan_reminder_day"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_SMS_OPT_IN = "sms_opt_in"
        private const val KEY_APP_LOCK = "app_lock_enabled"
    }
}

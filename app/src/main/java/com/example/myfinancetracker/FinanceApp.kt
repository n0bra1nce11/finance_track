package com.example.myfinancetracker

import android.app.Application
import com.example.myfinancetracker.notifications.NotificationHelper
import com.example.myfinancetracker.reminders.LoanReminderReceiver

class FinanceApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannels(this)
        LoanReminderReceiver.scheduleNext(this, container.preferences.lastLoanReminderDay)
    }
}

package com.example.myfinancetracker

import android.app.Application
import com.example.myfinancetracker.notifications.NotificationHelper

class FinanceApp : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannel(this)
    }
}

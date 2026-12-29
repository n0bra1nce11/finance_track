package com.example.myfinancetracker

import android.content.Context
import com.example.myfinancetracker.data.db.AppDatabase
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.util.AppPreferences

/**
 * Minimal manual dependency container. No DI framework is used — the app is small enough that
 * a single hand-written holder is easier to read and debug than Hilt/Koin wiring.
 */
class AppContainer(context: Context) {
    private val database: AppDatabase = AppDatabase.getInstance(context)
    val repository: FinanceRepository = FinanceRepository(database, context.applicationContext)
    val preferences: AppPreferences = AppPreferences(context)
}

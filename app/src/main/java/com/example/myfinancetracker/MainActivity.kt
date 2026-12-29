package com.example.myfinancetracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.example.myfinancetracker.security.AppLockGate
import com.example.myfinancetracker.ui.navigation.Destinations
import com.example.myfinancetracker.ui.navigation.FinanceNavHost
import com.example.myfinancetracker.ui.theme.MyFinanceTrackerTheme

// FragmentActivity (not plain ComponentActivity) because androidx.biometric.BiometricPrompt
// needs one to host its internal result-handling fragment. FragmentActivity extends
// ComponentActivity, so Compose's setContent still works exactly the same.
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as FinanceApp).container
        applyScreenshotProtection(container.preferences.blockScreenshots)

        // Only on a fresh start: after a rotation the navigation state is restored by itself, and
        // following the notification again would stack a second copy of the screen.
        val startRoute = if (savedInstanceState == null) requestedDestination()?.route else null

        setContent {
            MyFinanceTrackerTheme {
                AppLockGate(activity = this, preferences = container.preferences) {
                    FinanceNavHost(
                        repository = container.repository,
                        preferences = container.preferences,
                        startRoute = startRoute
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as FinanceApp).container
        applyScreenshotProtection(container.preferences.blockScreenshots)
    }

    private fun applyScreenshotProtection(enabled: Boolean) {
        if (enabled) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // The activity is exported, so any app can send extras: accept known destinations only.
    private fun requestedDestination(): Destination? {
        val name = intent?.getStringExtra(EXTRA_DESTINATION)
        return Destination.entries.firstOrNull { it.name == name }
    }

    /** Screens a notification can open directly. */
    enum class Destination(val route: String) {
        REVIEW_QUEUE(Destinations.SMS_REVIEW_LIST),
        LENDING(Destinations.LENDING),
        BUDGETS(Destinations.financeTools("Budgets"))
    }

    companion object {
        private const val EXTRA_DESTINATION = "destination"

        fun newIntent(context: Context, destination: Destination): Intent =
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_DESTINATION, destination.name)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
    }
}

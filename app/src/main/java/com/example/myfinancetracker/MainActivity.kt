package com.example.myfinancetracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.example.myfinancetracker.security.AppLockGate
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

        val openReviewQueue = intent?.getBooleanExtra(EXTRA_OPEN_REVIEW, false) ?: false

        setContent {
            MyFinanceTrackerTheme {
                AppLockGate(activity = this, preferences = container.preferences) {
                    FinanceNavHost(
                        repository = container.repository,
                        preferences = container.preferences,
                        startInReviewQueue = openReviewQueue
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

    companion object {
        private const val EXTRA_OPEN_REVIEW = "open_review"

        fun newReviewIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_OPEN_REVIEW, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
    }
}

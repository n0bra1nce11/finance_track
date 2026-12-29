package com.example.myfinancetracker.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.myfinancetracker.MainActivity
import com.example.myfinancetracker.R

/** Local notifications only. SMS content is never included in any of them. */
object NotificationHelper {
    private const val REVIEW_CHANNEL_ID = "review_queue"
    private const val LOANS_CHANNEL_ID = "loan_reminders"
    private const val BUDGET_CHANNEL_ID = "budget_alerts"
    private const val REVIEW_NOTIFICATION_ID = 1001
    private const val LOANS_NOTIFICATION_ID = 1002
    private const val BUDGET_NOTIFICATION_ID = 1003

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    REVIEW_CHANNEL_ID, "Transactions to review", NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Shown when a bank message needs your confirmation before it's recorded." },
                NotificationChannel(
                    LOANS_CHANNEL_ID, "Loan reminders", NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Shown when money you lent or borrowed is due." },
                NotificationChannel(
                    BUDGET_CHANNEL_ID, "Budget alerts", NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Shown when an enabled monthly category budget is exceeded." }
            )
        )
    }

    fun areEnabled(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notifyReviewNeeded(context: Context, pendingCount: Int) {
        val notification = builder(context, REVIEW_CHANNEL_ID, MainActivity.Destination.REVIEW_QUEUE)
            .setContentTitle("Transaction needs review")
            .setContentText(
                if (pendingCount == 1) "1 message is waiting for your confirmation"
                else "$pendingCount messages are waiting for your confirmation"
            )
            .build()
        post(context, REVIEW_NOTIFICATION_ID, notification)
    }

    fun notifyBudgetExceeded(context: Context, category: String, hideDetails: Boolean): Boolean {
        val notification = builder(context, BUDGET_CHANNEL_ID, MainActivity.Destination.BUDGETS)
            .setContentTitle("Monthly budget exceeded")
            .setContentText(if (hideDetails) "Open the app to review your budgets" else "$category spending is above its limit")
            .build()
        return post(context, BUDGET_NOTIFICATION_ID + category.hashCode(), notification)
    }

    /**
     * Names and amounts are kept off a lock screen set to hide sensitive content, and left out
     * altogether when [hideDetails] is true (the user has turned on app lock).
     *
     * @return false when notifications are switched off, so nothing was shown.
     */
    fun notifyLoansDue(context: Context, lines: List<String>, hideDetails: Boolean): Boolean {
        val title = if (lines.size == 1) "A loan is due" else "${lines.size} loans are due"
        val generic = builder(context, LOANS_CHANNEL_ID, MainActivity.Destination.LENDING)
            .setContentTitle(title)
            .setContentText("Open the app to see the details")
            .build()
        val notification = if (hideDetails) generic else {
            builder(context, LOANS_CHANNEL_ID, MainActivity.Destination.LENDING)
                .setContentTitle(title)
                .setContentText(lines.first())
                .setStyle(NotificationCompat.InboxStyle().also { style -> lines.forEach(style::addLine) })
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(generic)
                .build()
        }
        return post(context, LOANS_NOTIFICATION_ID, notification)
    }

    private fun builder(context: Context, channelId: String, destination: MainActivity.Destination) =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    // Extras alone don't make two PendingIntents distinct, so each needs its own code.
                    destination.ordinal,
                    MainActivity.newIntent(context, destination),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

    private fun post(context: Context, id: Int, notification: Notification): Boolean {
        if (!areEnabled(context)) return false
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (e: SecurityException) {
            false // Permission revoked between the check and the call.
        }
    }
}

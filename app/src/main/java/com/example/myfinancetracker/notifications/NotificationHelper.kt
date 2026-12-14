package com.example.myfinancetracker.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.example.myfinancetracker.MainActivity
import com.example.myfinancetracker.R

/**
 * Posts a local notification when a parsed SMS needs the user's attention. No notification
 * ever includes SMS content or financial amounts — only a generic prompt to open the app.
 */
object NotificationHelper {
    private const val CHANNEL_ID = "review_queue"
    private const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Transactions to review",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shown when a bank message needs your confirmation before it's recorded."
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun notifyReviewNeeded(context: Context, pendingCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = MainActivity.newReviewIntent(context)
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            0,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Transaction needs review")
            .setContentText(
                if (pendingCount == 1) "1 message is waiting for your confirmation"
                else "$pendingCount messages are waiting for your confirmation"
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompatSafe.notify(context, NOTIFICATION_ID, notification)
    }
}

/** Tiny wrapper so a SecurityException from a revoked permission can never crash the receiver. */
private object NotificationManagerCompatSafe {
    fun notify(context: Context, id: Int, notification: android.app.Notification) {
        try {
            androidx.core.app.NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call; nothing to do.
        }
    }
}

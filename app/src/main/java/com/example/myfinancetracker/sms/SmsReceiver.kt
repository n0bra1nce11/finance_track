package com.example.myfinancetracker.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.myfinancetracker.FinanceApp
import com.example.myfinancetracker.data.repository.SmsIngestOutcome
import com.example.myfinancetracker.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * Fires only while the app has been granted RECEIVE_SMS and the user has turned SMS tracking
 * on (the manifest registers this unconditionally, but the app only requests the permission,
 * and therefore only ever actually receives this broadcast, after the user opts in). Nothing
 * here logs the message body; it is handed straight to the parser/repository and discarded as
 * soon as it has been turned into extracted fields (or dropped, if it isn't a transaction).
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // A long SMS can arrive as several PDUs from the same sender/timestamp; join them back
        // into one body before parsing, same as the default messaging app would show it.
        val sender = messages.first().originatingAddress.orEmpty()
        val receivedAt = messages.first().timestampMillis
        val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }

        val app = context.applicationContext as? FinanceApp ?: return
        val repository = app.container.repository

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val outcome = repository.processIncomingSms(sender, body, receivedAt)
                if (outcome == SmsIngestOutcome.QUEUED_FOR_REVIEW) {
                    val current = repository.observePendingCount().firstOrNull() ?: 1
                    NotificationHelper.notifyReviewNeeded(context, current)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

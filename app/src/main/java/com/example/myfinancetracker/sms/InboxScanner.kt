package com.example.myfinancetracker.sms

import android.content.Context
import android.provider.Telephony
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.data.repository.SmsIngestOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One-time scan of the device's SMS inbox, used only when the user explicitly taps
 * "Scan inbox for bank messages" and has granted READ_SMS for that purpose. Only runs on
 * demand — the app never scans the inbox in the background. Messages are read, parsed, and
 * discarded in the same way as a live broadcast; nothing here keeps a copy of unrelated SMS.
 */
object InboxScanner {

    data class ScanResult(
        val scanned: Int,
        val autoAdded: Int,
        val queuedForReview: Int,
        val ignored: Int
    )

    suspend fun scanInbox(
        context: Context,
        repository: FinanceRepository,
        sinceMillis: Long
    ): ScanResult = withContext(Dispatchers.IO) {
        var scanned = 0
        var autoAdded = 0
        var queued = 0
        var ignored = 0

        val uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(sinceMillis.toString())

        context.contentResolver.query(uri, projection, selection, selectionArgs, "${Telephony.Sms.DATE} ASC")
            ?.use { cursor ->
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                while (cursor.moveToNext()) {
                    val address = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                    if (body.isBlank()) continue
                    scanned++
                    when (repository.processIncomingSms(address, body, date)) {
                        SmsIngestOutcome.AUTO_ADDED -> autoAdded++
                        SmsIngestOutcome.QUEUED_FOR_REVIEW -> queued++
                        SmsIngestOutcome.IGNORED, SmsIngestOutcome.ALREADY_QUEUED, SmsIngestOutcome.ALREADY_RECORDED -> ignored++
                    }
                }
            }

        ScanResult(scanned, autoAdded, queued, ignored)
    }
}

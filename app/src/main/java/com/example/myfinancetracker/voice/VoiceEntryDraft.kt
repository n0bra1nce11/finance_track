package com.example.myfinancetracker.voice

import com.example.myfinancetracker.data.model.TransactionType

/**
 * What [VoiceEntryParser] managed to make out of a spoken sentence. Every field is a best
 * guess, never a certainty — the manual-entry form always opens pre-filled with these values
 * rather than saving them directly, so the user confirms (or corrects) before anything is
 * written to the ledger.
 */
data class VoiceEntryDraft(
    val amount: Double? = null,
    val type: TransactionType? = null,
    val accountId: Long? = null,
    val category: String? = null
) {
    val isEmpty: Boolean get() = amount == null && type == null && accountId == null && category == null

    companion object {
        private var pending: VoiceEntryDraft? = null

        fun set(draft: VoiceEntryDraft) {
            pending = draft
        }

        /** Reads and clears the pending draft; a second call (e.g. reopening the form) gets null. */
        fun consume(): VoiceEntryDraft? {
            val value = pending
            pending = null
            return value
        }
    }
}

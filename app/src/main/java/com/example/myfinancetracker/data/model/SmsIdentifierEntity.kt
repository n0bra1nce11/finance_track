package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A sender address or ID fragment (e.g. "HDFCBK", "VM-ICICIB") that identifies which
 * [AccountEntity] an incoming bank SMS belongs to. An account can have several, since banks
 * send from more than one sender ID.
 */
@Entity(
    tableName = "sms_identifiers",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId"), Index("pattern")]
)
data class SmsIdentifierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    /** Case-insensitive substring match against the SMS sender address. */
    val pattern: String
)

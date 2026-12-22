package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionSource
import com.example.myfinancetracker.data.model.TransactionType
import org.junit.rules.ExternalResource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/** Runs tests in Nepal's UTC+5:45, where mixing up UTC and local dates shows up as a wrong day. */
class NepalTimeRule : ExternalResource() {
    private val original = TimeZone.getDefault()
    override fun before() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kathmandu"))
    override fun after() = TimeZone.setDefault(original)
}

fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
    LocalDateTime.of(year, month, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun day(year: Int, month: Int, day: Int): Long = LocalDate.of(year, month, day).toEpochDay()

fun tx(
    id: Long = 1,
    accountId: Long = 1,
    amount: Double = 100.0,
    type: TransactionType = TransactionType.EXPENSE,
    date: Long,
    category: String? = null,
    note: String? = null,
    counterparty: String? = null,
    referenceId: String? = null
) = TransactionEntity(
    id = id, accountId = accountId, amount = amount, type = type, date = date, category = category, note = note,
    source = TransactionSource.MANUAL, counterparty = counterparty, referenceId = referenceId, dedupeHash = "h$id"
)

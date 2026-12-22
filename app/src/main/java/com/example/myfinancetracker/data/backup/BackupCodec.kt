package com.example.myfinancetracker.data.backup

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.SmsIdentifierEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionSource
import com.example.myfinancetracker.data.model.TransactionType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Everything a backup holds. The SMS review queue is deliberately left out: it contains full
 * message text, and a new inbox scan can rebuild it.
 */
data class BackupData(
    val exportedAt: Long,
    val accounts: List<AccountEntity>,
    val smsIdentifiers: List<SmsIdentifierEntity>,
    val transactions: List<TransactionEntity>,
    val loans: List<LoanEntity>
)

/** The file isn't a usable backup. [message] is written to be shown to the user. */
class BackupFormatException(message: String) : Exception(message)

/** Converts [BackupData] to and from JSON, checking the whole file before anything is restored. */
object BackupCodec {
    private const val FORMAT = "my-finance-tracker-backup"
    private const val VERSION = 1

    fun encode(data: BackupData): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("exportedAt", data.exportedAt)
        put("accounts", data.accounts.toArray { a ->
            put("id", a.id)
            put("name", a.name)
            putOpt("bankName", a.bankName)
            put("type", a.type.name)
            putOpt("accountLast4", a.accountLast4)
            putOpt("openingBalance", a.openingBalance)
            putOpt("openingBalanceDate", a.openingBalanceDate)
            put("archived", a.archived)
            put("createdAt", a.createdAt)
        })
        put("smsIdentifiers", data.smsIdentifiers.toArray { i ->
            put("id", i.id)
            put("accountId", i.accountId)
            put("pattern", i.pattern)
        })
        put("transactions", data.transactions.toArray { t ->
            put("id", t.id)
            put("accountId", t.accountId)
            put("amount", t.amount)
            put("type", t.type.name)
            put("date", t.date)
            putOpt("category", t.category)
            putOpt("note", t.note)
            put("source", t.source.name)
            putOpt("referenceId", t.referenceId)
            putOpt("counterparty", t.counterparty)
            putOpt("smsSender", t.smsSender)
            put("dedupeHash", t.dedupeHash)
            putOpt("originalMessage", t.originalMessage)
            put("createdAt", t.createdAt)
        })
        put("loans", data.loans.toArray { l ->
            put("id", l.id)
            put("personName", l.personName)
            put("amount", l.amount)
            put("type", l.type.name)
            put("date", l.date)
            putOpt("dueDate", l.dueDate)
            putOpt("note", l.note)
            put("isSettled", l.isSettled)
            put("createdAt", l.createdAt)
        })
    }.toString(2)

    @Throws(BackupFormatException::class)
    fun decode(json: String): BackupData {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw BackupFormatException("This file isn't a My Finance Tracker backup.")
        }
        if (root.optString("format") != FORMAT) {
            throw BackupFormatException("This file isn't a My Finance Tracker backup.")
        }
        if (root.optInt("version") > VERSION) {
            throw BackupFormatException("This backup was made by a newer version of the app. Update the app, then try again.")
        }
        return try {
            read(root).also(::validate)
        } catch (e: JSONException) {
            throw BackupFormatException("This backup is damaged or incomplete, so nothing was restored.")
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("This backup is damaged or incomplete, so nothing was restored.")
        }
    }

    private fun read(root: JSONObject) = BackupData(
        exportedAt = root.getLong("exportedAt"),
        accounts = root.getJSONArray("accounts").mapObjects { o ->
            AccountEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                bankName = o.stringOrNull("bankName"),
                type = AccountType.valueOf(o.getString("type")),
                accountLast4 = o.stringOrNull("accountLast4"),
                openingBalance = if (o.isNull("openingBalance")) null else o.getDouble("openingBalance"),
                openingBalanceDate = o.longOrNull("openingBalanceDate"),
                archived = o.getBoolean("archived"),
                createdAt = o.getLong("createdAt")
            )
        },
        smsIdentifiers = root.getJSONArray("smsIdentifiers").mapObjects { o ->
            SmsIdentifierEntity(id = o.getLong("id"), accountId = o.getLong("accountId"), pattern = o.getString("pattern"))
        },
        transactions = root.getJSONArray("transactions").mapObjects { o ->
            TransactionEntity(
                id = o.getLong("id"),
                accountId = o.getLong("accountId"),
                amount = o.getDouble("amount"),
                type = TransactionType.valueOf(o.getString("type")),
                date = o.getLong("date"),
                category = o.stringOrNull("category"),
                note = o.stringOrNull("note"),
                source = TransactionSource.valueOf(o.getString("source")),
                referenceId = o.stringOrNull("referenceId"),
                counterparty = o.stringOrNull("counterparty"),
                smsSender = o.stringOrNull("smsSender"),
                dedupeHash = o.getString("dedupeHash"),
                originalMessage = o.stringOrNull("originalMessage"),
                createdAt = o.getLong("createdAt")
            )
        },
        loans = root.getJSONArray("loans").mapObjects { o ->
            LoanEntity(
                id = o.getLong("id"),
                personName = o.getString("personName"),
                amount = o.getDouble("amount"),
                type = LoanType.valueOf(o.getString("type")),
                date = o.getLong("date"),
                dueDate = o.longOrNull("dueDate"),
                note = o.stringOrNull("note"),
                isSettled = o.getBoolean("isSettled"),
                createdAt = o.getLong("createdAt")
            )
        }
    )

    private fun validate(data: BackupData) {
        val accountIds = data.accounts.map { it.id }
        requireUniqueIds(accountIds)
        requireUniqueIds(data.smsIdentifiers.map { it.id })
        requireUniqueIds(data.transactions.map { it.id })
        requireUniqueIds(data.loans.map { it.id })
        val known = accountIds.toSet()
        require(data.smsIdentifiers.all { it.accountId in known })
        require(data.transactions.all { it.accountId in known })
        require((data.transactions.map { it.amount } + data.loans.map { it.amount }).all { it.isFinite() && it > 0 })
        require(data.accounts.all { it.name.isNotBlank() } && data.loans.all { it.personName.isNotBlank() })
    }

    // 0 would make Room assign a fresh id, silently detaching rows that point at the old one.
    private fun requireUniqueIds(ids: List<Long>) = require(ids.all { it > 0 } && ids.toSet().size == ids.size)

    private fun <T> List<T>.toArray(write: JSONObject.(T) -> Unit): JSONArray =
        JSONArray().also { array -> forEach { item -> array.put(JSONObject().apply { write(item) }) } }

    private fun <T> JSONArray.mapObjects(read: (JSONObject) -> T): List<T> =
        (0 until length()).map { read(getJSONObject(it)) }

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)
    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
}

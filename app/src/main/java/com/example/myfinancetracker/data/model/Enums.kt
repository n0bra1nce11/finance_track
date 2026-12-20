package com.example.myfinancetracker.data.model

/** Whether a transaction increases or decreases the account balance. */
enum class TransactionType {
    INCOME,
    EXPENSE
}

/** Whether an account represents a real bank account or the built-in cash source. */
enum class AccountType {
    BANK,
    CASH
}

/** Where a transaction's data originally came from. Never implies the data was verified. */
enum class TransactionSource {
    SMS_AUTO,   // parsed with high confidence and added without a review step
    SMS_REVIEWED, // parsed, then confirmed or corrected by the user on the review screen
    MANUAL      // typed in by hand, including cash entries
}

/**
 * How sure the parser is about a parsed SMS. Only HIGH confidence results skip manual review.
 */
enum class ParseConfidence {
    HIGH,
    LOW
}

/** Resolution status of an item sitting in the review queue. */
enum class PendingStatus {
    PENDING,
    DISMISSED
}

/** Direction of a loan entry in the Lending tab — independent of the regular transaction ledger. */
enum class LoanType {
    /** Money you handed to someone else; they owe you. */
    LEND,
    /** Money someone handed you; you owe them. */
    BORROW
}

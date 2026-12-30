package com.example.myfinancetracker.ui.navigation

object Destinations {
    const val DASHBOARD = "dashboard"
    const val ACCOUNTS = "accounts"
    const val INSIGHTS = "insights"
    const val LENDING = "lending"
    const val SETTINGS = "settings"
    const val FINANCE_TOOLS = "finance_tools"
    const val FINANCE_TOOLS_ARG = "section"
    const val FINANCE_TOOLS_ROUTE = "$FINANCE_TOOLS?$FINANCE_TOOLS_ARG={$FINANCE_TOOLS_ARG}"
    fun financeTools(section: String = "Transfers") = "$FINANCE_TOOLS?$FINANCE_TOOLS_ARG=$section"

    const val ACCOUNT_EDIT = "account_edit"
    const val ACCOUNT_EDIT_ARG = "accountId"
    const val ACCOUNT_EDIT_ROUTE = "$ACCOUNT_EDIT?$ACCOUNT_EDIT_ARG={$ACCOUNT_EDIT_ARG}"
    fun accountEdit(accountId: Long = -1L) = "$ACCOUNT_EDIT?$ACCOUNT_EDIT_ARG=$accountId"

    const val TRANSACTION_DETAIL = "transaction_detail"
    const val TRANSACTION_DETAIL_ARG = "transactionId"
    const val TRANSACTION_DETAIL_ROUTE = "$TRANSACTION_DETAIL/{$TRANSACTION_DETAIL_ARG}"
    fun transactionDetail(transactionId: Long) = "$TRANSACTION_DETAIL/$transactionId"

    const val MANUAL_ENTRY = "manual_entry"
    const val MANUAL_ENTRY_EDIT_ARG = "editId"
    const val MANUAL_ENTRY_ACCOUNT_ARG = "accountId"
    const val MANUAL_ENTRY_TYPE_ARG = "type"
    const val MANUAL_ENTRY_ROUTE =
        "$MANUAL_ENTRY?$MANUAL_ENTRY_EDIT_ARG={$MANUAL_ENTRY_EDIT_ARG}&$MANUAL_ENTRY_ACCOUNT_ARG={$MANUAL_ENTRY_ACCOUNT_ARG}&$MANUAL_ENTRY_TYPE_ARG={$MANUAL_ENTRY_TYPE_ARG}"
    fun manualEntry(editId: Long = -1L, accountId: Long = -1L, type: String = "EXPENSE") =
        "$MANUAL_ENTRY?$MANUAL_ENTRY_EDIT_ARG=$editId&$MANUAL_ENTRY_ACCOUNT_ARG=$accountId&$MANUAL_ENTRY_TYPE_ARG=$type"

    const val TRANSFER = "transfer"
    const val TRANSFER_ID_ARG = "transferId"
    const val TRANSFER_ROUTE = "$TRANSFER?$TRANSFER_ID_ARG={$TRANSFER_ID_ARG}"
    fun transferEntry(id: Long = -1L) = "$TRANSFER?$TRANSFER_ID_ARG=$id"

    const val TRANSFER_CONVERT = "transfer_convert"
    const val TRANSFER_CONVERT_ARG = "transactionId"
    const val TRANSFER_CONVERT_ROUTE = "$TRANSFER_CONVERT/{$TRANSFER_CONVERT_ARG}"
    fun transferConvert(transactionId: Long) = "$TRANSFER_CONVERT/$transactionId"

    const val SMS_REVIEW_LIST = "sms_review_list"
    const val SMS_REVIEW_DETAIL = "sms_review_detail"
    const val SMS_REVIEW_DETAIL_ARG = "pendingId"
    const val SMS_REVIEW_DETAIL_ROUTE = "$SMS_REVIEW_DETAIL/{$SMS_REVIEW_DETAIL_ARG}"
    fun smsReviewDetail(pendingId: Long) = "$SMS_REVIEW_DETAIL/$pendingId"

    const val SMS_PASTE = "sms_paste"

    const val LOAN_ENTRY = "loan_entry"
    const val LOAN_ENTRY_EDIT_ARG = "editId"
    const val LOAN_ENTRY_TYPE_ARG = "type"
    const val LOAN_ENTRY_ROUTE = "$LOAN_ENTRY?$LOAN_ENTRY_EDIT_ARG={$LOAN_ENTRY_EDIT_ARG}&$LOAN_ENTRY_TYPE_ARG={$LOAN_ENTRY_TYPE_ARG}"
    fun loanEntry(editId: Long = -1L, type: String = "LEND") =
        "$LOAN_ENTRY?$LOAN_ENTRY_EDIT_ARG=$editId&$LOAN_ENTRY_TYPE_ARG=$type"
}

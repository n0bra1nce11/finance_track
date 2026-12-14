package com.example.myfinancetracker.data.repository

/** Result of trying to figure out which account an incoming SMS belongs to. */
sealed class AccountMatch {
    data class Single(val accountId: Long) : AccountMatch()
    data class Multiple(val accountIds: List<Long>) : AccountMatch()
    object None : AccountMatch()
}

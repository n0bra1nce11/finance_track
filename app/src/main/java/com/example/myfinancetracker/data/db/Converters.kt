package com.example.myfinancetracker.data.db

import androidx.room.TypeConverter
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.PendingStatus
import com.example.myfinancetracker.data.model.TransactionSource
import com.example.myfinancetracker.data.model.TransactionType

class Converters {
    @TypeConverter
    fun toTransactionType(value: String?): TransactionType? = value?.let { TransactionType.valueOf(it) }

    @TypeConverter
    fun fromTransactionType(value: TransactionType?): String? = value?.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toTransactionSource(value: String): TransactionSource = TransactionSource.valueOf(value)

    @TypeConverter
    fun fromTransactionSource(value: TransactionSource): String = value.name

    @TypeConverter
    fun toParseConfidence(value: String): ParseConfidence = ParseConfidence.valueOf(value)

    @TypeConverter
    fun fromParseConfidence(value: ParseConfidence): String = value.name

    @TypeConverter
    fun toPendingStatus(value: String): PendingStatus = PendingStatus.valueOf(value)

    @TypeConverter
    fun fromPendingStatus(value: PendingStatus): String = value.name

    @TypeConverter
    fun toLoanType(value: String): LoanType = LoanType.valueOf(value)

    @TypeConverter
    fun fromLoanType(value: LoanType): String = value.name
}

package com.example.myfinancetracker.util

import java.text.NumberFormat
import java.util.Locale

/**
 * Plain numeric formatting with a Rupee symbol. This is a display helper only — it never
 * talks to any currency conversion or banking service.
 */
object CurrencyFormat {
    private val formatter = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 2
    }

    fun format(amount: Double): String = "₹${formatter.format(amount)}"

    fun formatSigned(amount: Double, isIncome: Boolean): String {
        val sign = if (isIncome) "+" else "-"
        return "$sign${format(amount)}"
    }
}

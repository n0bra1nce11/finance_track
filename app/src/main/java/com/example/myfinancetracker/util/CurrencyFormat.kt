package com.example.myfinancetracker.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Money formatting for display. "Rs" is what Nepali (and Indian) banks print, unlike the ₹ sign,
 * which is specifically the Indian rupee. The en-IN locale is used only for its lakh/crore digit
 * grouping (1,00,000.00), which Nepal shares. No currency conversion happens anywhere.
 */
object CurrencyFormat {
    private const val SYMBOL = "Rs"

    private val formatter = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 2
    }

    fun format(amount: Double): String {
        // Below half a paisa it prints as 0.00, so don't put a minus sign in front of it.
        val sign = if (amount <= -0.005) "-" else ""
        return "$sign$SYMBOL ${formatter.format(abs(amount))}"
    }

    fun formatSigned(amount: Double, isIncome: Boolean): String {
        val sign = if (isIncome) "+" else "-"
        return "$sign${format(amount)}"
    }

    /**
     * Plain digits for pre-filling an amount field. Double.toString() switches to "1.0E7" at ten
     * million, which the amount fields reject.
     */
    fun toInputText(amount: Double): String =
        BigDecimal(amount).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

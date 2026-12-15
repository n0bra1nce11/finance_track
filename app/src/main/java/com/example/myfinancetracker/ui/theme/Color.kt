package com.example.myfinancetracker.ui.theme

import androidx.compose.ui.graphics.Color

val GreenPrimary = Color(0xFF1B5E20)
val GreenPrimaryContainer = Color(0xFFA5D6A7)
val IncomeGreen = Color(0xFF2E7D32)
val ExpenseRed = Color(0xFFC62828)
val NeutralGray = Color(0xFF616161)

val DarkGreenPrimary = Color(0xFF81C784)
val DarkGreenPrimaryContainer = Color(0xFF2E4D32)

/** Fixed, colorblind-friendlyish palette for chart slices/bars — last color doubles as "Other". */
object ChartPalette {
    val colors = listOf(
        Color(0xFF1B5E20),
        Color(0xFF2E7D32),
        Color(0xFF558B2F),
        Color(0xFF9E9D24),
        Color(0xFFEF6C00),
        Color(0xFFD84315),
        Color(0xFF6D4C41),
        Color(0xFF757575)
    )
}

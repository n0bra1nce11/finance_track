package com.example.myfinancetracker.ui.insights

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.ui.theme.ChartPalette
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CategorySlice(val label: String, val amount: Double, val color: Color)
data class MonthlyBucket(val label: String, val income: Double, val expense: Double)

data class InsightsUiState(
    val selectedType: TransactionType = TransactionType.EXPENSE,
    val categoryBreakdown: List<CategorySlice> = emptyList(),
    val monthlyTrend: List<MonthlyBucket> = emptyList(),
    val hasAnyDataThisMonth: Boolean = false,
    val isLoading: Boolean = true
)

class InsightsViewModel(private val repository: FinanceRepository) : ViewModel() {

    private val selectedType = MutableStateFlow(TransactionType.EXPENSE)

    fun setType(type: TransactionType) {
        selectedType.value = type
    }

    val uiState: StateFlow<InsightsUiState> = combine(
        repository.observeAllTransactions(),
        selectedType
    ) { transactions, type ->
        val monthStart = DateUtil.startOfMonth()
        val monthEnd = DateUtil.endOfDay(DateUtil.now())
        val thisMonth = transactions.filter { it.date in monthStart..monthEnd && it.type == type }

        val grouped = thisMonth
            .groupBy { it.category?.takeIf(String::isNotBlank) ?: "Uncategorized" }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }

        val topCount = ChartPalette.colors.size - 1
        val top = grouped.take(topCount)
        val rest = grouped.drop(topCount)
        val slices = top.mapIndexed { index, (label, amount) ->
            CategorySlice(label, amount, ChartPalette.colors[index % ChartPalette.colors.size])
        } + if (rest.isNotEmpty()) {
            listOf(CategorySlice("Other", rest.sumOf { it.second }, ChartPalette.colors.last()))
        } else emptyList()

        val monthlyTrend = buildMonthlyTrend(transactions)

        InsightsUiState(
            selectedType = type,
            categoryBreakdown = slices,
            monthlyTrend = monthlyTrend,
            hasAnyDataThisMonth = thisMonth.isNotEmpty(),
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())

    private fun buildMonthlyTrend(transactions: List<com.example.myfinancetracker.data.model.TransactionEntity>): List<MonthlyBucket> {
        val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        val cal = Calendar.getInstance()
        val months = (5 downTo 0).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -offset)
            c.set(Calendar.DAY_OF_MONTH, 1)
            val start = DateUtil.startOfDay(c.timeInMillis)
            c.add(Calendar.MONTH, 1)
            c.add(Calendar.DAY_OF_MONTH, -1)
            val end = DateUtil.endOfDay(c.timeInMillis)
            Triple(monthFormat.format(java.util.Date(start)), start, end)
        }
        return months.map { (label, start, end) ->
            val inRange = transactions.filter { it.date in start..end }
            val income = inRange.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val expense = inRange.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            MonthlyBucket(label, income, expense)
        }
    }
}

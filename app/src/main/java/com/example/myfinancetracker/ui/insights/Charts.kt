package com.example.myfinancetracker.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.ui.theme.ExpenseRed
import com.example.myfinancetracker.ui.theme.IncomeGreen
import com.example.myfinancetracker.util.CurrencyFormat

@Composable
fun DonutChart(slices: List<CategorySlice>, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.amount }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.4f),
            contentAlignment = Alignment.Center
        ) {
            if (total <= 0.0) {
                Text("No spending recorded yet this month", style = MaterialTheme.typography.bodyMedium)
            } else {
                Canvas(modifier = Modifier.size(180.dp)) {
                    val strokeWidth = size.minDimension * 0.22f
                    val arcSize = Size(size.minDimension - strokeWidth, size.minDimension - strokeWidth)
                    val topLeft = Offset(
                        (size.width - arcSize.width) / 2f,
                        (size.height - arcSize.height) / 2f
                    )
                    var startAngle = -90f
                    slices.forEach { slice ->
                        val sweep = (slice.amount / total * 360.0).toFloat()
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                        startAngle += sweep
                    }
                }
                Text(CurrencyFormat.format(total), style = MaterialTheme.typography.titleMedium)
            }
        }

        slices.forEach { slice ->
            val pct = if (total > 0) (slice.amount / total * 100).toInt() else 0
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(slice.color)
                )
                Text(
                    slice.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                Text("$pct% · ${CurrencyFormat.format(slice.amount)}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun MonthlyTrendChart(buckets: List<MonthlyBucket>, modifier: Modifier = Modifier) {
    val maxValue = (buckets.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0.0).coerceAtLeast(1.0)

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            LegendDot(IncomeGreen, "Income")
            Spacer(Modifier.width(16.dp))
            LegendDot(ExpenseRed, "Expense")
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            buckets.forEach { bucket ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Bar(bucket.income, maxValue, IncomeGreen)
                        Bar(bucket.expense, maxValue, ExpenseRed)
                    }
                    Text(
                        bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Bar(value: Double, maxValue: Double, color: Color) {
    val fraction = (value / maxValue).coerceIn(0.0, 1.0).toFloat().coerceAtLeast(0.02f)
    val maxHeightDp = 120.dp
    Box(
        modifier = Modifier
            .width(14.dp)
            .height(maxHeightDp * fraction)
            .background(color)
    )
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 4.dp))
    }
}

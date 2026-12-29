package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.RecurringTemplateEntity
import java.time.Instant
import java.time.ZoneId

object RecurringSchedule {
    fun nextDate(item: RecurringTemplateEntity): Long {
        val date = Instant.ofEpochMilli(item.nextDate).atZone(ZoneId.systemDefault())
        val next = when (item.frequency) {
            "DAILY" -> date.plusDays(1)
            "WEEKLY" -> date.plusWeeks(1)
            "MONTHLY" -> {
                val following = date.plusMonths(1)
                following.withDayOfMonth(minOf(if (item.anchorDay in 1..31) item.anchorDay else date.dayOfMonth,
                    following.toLocalDate().lengthOfMonth()))
            }
            else -> throw IllegalArgumentException("Unknown recurrence frequency")
        }
        return next.toInstant().toEpochMilli()
    }
}

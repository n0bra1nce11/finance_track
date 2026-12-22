package com.example.myfinancetracker.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.myfinancetracker.FinanceApp
import com.example.myfinancetracker.notifications.NotificationHelper
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Once-a-day check for loans that are due, some time between 9 and 10 am. The one-hour window
 * keeps it battery-friendly and needs no special permission. (A repeating alarm would be simpler,
 * but Android lets those drift by up to 18 hours, past the due date itself.)
 *
 * Alarms are lost on reboot, so this also listens for BOOT_COMPLETED. It does nothing with it
 * directly: the broadcast starts the process, and [FinanceApp] schedules the alarm on every start.
 */
class LoanReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CHECK) return
        val container = (context.applicationContext as? FinanceApp)?.container ?: return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val today = DateUtil.epochDay(DateUtil.now())
                val lastChecked = container.preferences.lastLoanReminderDay ?: (today - 1)
                val loans = container.repository.getUnsettledLoansWithDueDate()
                val due = LoanReminders.dueForReminder(loans, lastChecked, today)
                // Only move on once the reminder was really shown: with notifications switched
                // off, it should still appear after the user turns them back on.
                val delivered = due.isEmpty() || NotificationHelper.notifyLoansDue(
                    context = context,
                    lines = due.map { LoanReminders.notificationLine(it, today) },
                    hideDetails = container.preferences.appLockEnabled
                )
                container.preferences.lastLoanReminderDay = if (delivered) today else lastChecked
            } finally {
                scheduleTomorrow(context)
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_CHECK = "com.example.myfinancetracker.action.CHECK_LOANS"
        private val CHECK_TIME = LocalTime.of(9, 0)

        /** Schedules the next check, catching up shortly if today's was missed (e.g. phone off). */
        fun scheduleNext(context: Context, lastCheckedDay: Long?) {
            val now = ZonedDateTime.now()
            val todayAtCheckTime = now.with(CHECK_TIME)
            val next = when {
                now.isBefore(todayAtCheckTime) -> todayAtCheckTime
                lastCheckedDay != now.toLocalDate().toEpochDay() -> now.plusMinutes(1)
                else -> todayAtCheckTime.plusDays(1)
            }
            setAlarm(context, next)
        }

        private fun scheduleTomorrow(context: Context) =
            setAlarm(context, ZonedDateTime.now().plusDays(1).with(CHECK_TIME))

        private fun setAlarm(context: Context, time: ZonedDateTime) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                time.toInstant().toEpochMilli(),
                AlarmManager.INTERVAL_HOUR,
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(context, LoanReminderReceiver::class.java).setAction(ACTION_CHECK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
    }
}

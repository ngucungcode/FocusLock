package com.focuslock.fl.enforcement

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.R
import com.focuslock.fl.data.SessionMode
import kotlinx.coroutines.launch

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val scheduleId = intent.getLongExtra(ScheduleCoordinator.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return

        val pendingResult = goAsync()
        val app = FocusLockApp.instance

        app.appScope.launch {
            try {
                val schedule = app.repository.getScheduleById(scheduleId)
                if (schedule != null && schedule.enabled) {
                    when (action) {
                        ScheduleCoordinator.ACTION_WARNING_5MIN -> {
                            postWarningNotification(context, schedule.id.toInt(), schedule.title, schedule.durationMinutes)
                        }
                        ScheduleCoordinator.ACTION_TRIGGER_START -> {
                            if (!app.sessionStore.current.isCommitmentLocked) {
                                val mode = if (schedule.pomodoroEnabled) SessionMode.POMODORO else SessionMode.SCHEDULED
                                val cycles = if (schedule.pomodoroEnabled) {
                                    (schedule.durationMinutes / schedule.pomodoroFocusMinutes.coerceAtLeast(10)).coerceAtLeast(1)
                                } else {
                                    1
                                }
                                FocusSessionService.startSession(
                                    context = context,
                                    mode = mode,
                                    durationMinutes = schedule.durationMinutes,
                                    goalTitle = schedule.title,
                                    microTasks = emptyList(),
                                    profileId = schedule.profileId,
                                    hardcoreMode = schedule.hardcoreMode,
                                    pomodoroCycles = cycles,
                                    pomodoroFocusMin = schedule.pomodoroFocusMinutes,
                                    pomodoroBreakMin = schedule.pomodoroBreakMinutes
                                )
                            }
                        }
                    }
                }
                ScheduleCoordinator.rescheduleAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postWarningNotification(context: Context, id: Int, title: String, durationMin: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(context, FocusLockApp.CHANNEL_SCHEDULE_WARNING)
            .setSmallIcon(R.drawable.ic_tile_lock)
            .setContentTitle("FL • Sắp khoá tự động sau 5 phút")
            .setContentText("Lịch \"$title\" ($durationMin phút) sắp bắt đầu. Hãy lưu công việc đang dở!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(5000 + id, notif)
    }
}

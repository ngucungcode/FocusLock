package com.focuslock.fl.enforcement

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.data.FocusScheduleEntity
import java.time.LocalDateTime
import java.time.ZoneId

object ScheduleCoordinator {

    const val ACTION_WARNING_5MIN = "com.focuslock.fl.action.SCHEDULE_WARNING_5MIN"
    const val ACTION_TRIGGER_START = "com.focuslock.fl.action.SCHEDULE_TRIGGER_START"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"

    suspend fun rescheduleAll(context: Context) {
        val schedules = FocusLockApp.instance.repository.getAllSchedules()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = LocalDateTime.now()

        schedules.forEach { schedule ->
            cancelForSchedule(context, alarmManager, schedule.id)
            if (schedule.enabled) {
                scheduleNextOccurrence(context, alarmManager, schedule, now)
            }
        }
    }

    private fun scheduleNextOccurrence(
        context: Context,
        alarmManager: AlarmManager,
        schedule: FocusScheduleEntity,
        now: LocalDateTime
    ) {
        val days = schedule.daysOfWeekSet()
        if (days.isEmpty()) return

        var nextStart: LocalDateTime? = null
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (date.dayOfWeek.value !in days) continue
            val candidate = date.atTime(schedule.startHour, schedule.startMinute)
            if (candidate.isAfter(now.plusSeconds(5))) {
                nextStart = candidate
                break
            }
        }
        val targetStart = nextStart ?: return

        val zone = ZoneId.systemDefault()
        val startEpochMs = targetStart.atZone(zone).toInstant().toEpochMilli()
        val warnEpochMs = targetStart.minusMinutes(5).atZone(zone).toInstant().toEpochMilli()

        // 1. Đặt báo thức chính xác bắt đầu phiên khoá
        val startPi = buildPendingIntent(
            context = context,
            requestCode = (schedule.id * 10 + 1).toInt(),
            action = ACTION_TRIGGER_START,
            scheduleId = schedule.id
        )
        setExactSafely(alarmManager, startEpochMs, startPi)

        // 2. Đặt thông báo nhắc trước 5 phút (nếu thời điểm nhắc vẫn ở tương lai)
        if (warnEpochMs > System.currentTimeMillis() + 5_000L) {
            val warnPi = buildPendingIntent(
                context = context,
                requestCode = (schedule.id * 10 + 2).toInt(),
                action = ACTION_WARNING_5MIN,
                scheduleId = schedule.id
            )
            setExactSafely(alarmManager, warnEpochMs, warnPi)
        }
    }

    private fun cancelForSchedule(context: Context, alarmManager: AlarmManager, scheduleId: Long) {
        val startPi = buildPendingIntent(
            context,
            (scheduleId * 10 + 1).toInt(),
            ACTION_TRIGGER_START,
            scheduleId
        )
        val warnPi = buildPendingIntent(
            context,
            (scheduleId * 10 + 2).toInt(),
            ACTION_WARNING_5MIN,
            scheduleId
        )
        alarmManager.cancel(startPi)
        alarmManager.cancel(warnPi)
    }

    private fun buildPendingIntent(
        context: Context,
        requestCode: Int,
        action: String,
        scheduleId: Long
    ): PendingIntent {
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setExactSafely(alarmManager: AlarmManager, triggerAtMs: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }
}

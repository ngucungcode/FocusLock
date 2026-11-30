package com.focuslock.fl.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.LocalDateTime

@Serializable
@Entity(tableName = "whitelist_profiles")
data class WhitelistProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val allowedPackagesCsv: String = "",
    val allowedDomainsCsv: String = "vi.wikipedia.org,en.wikipedia.org,dictionary.cambridge.org,translate.google.com",
    val enableStudyBrowser: Boolean = true,
    val isDefault: Boolean = false
) {
    fun allowedPackagesSet(): Set<String> =
        allowedPackagesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun allowedDomainsSet(): Set<String> =
        allowedDomainsCsv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
}

@Serializable
@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val daysOfWeekCsv: String = "1,2,3,4,5", // 1 = Thứ Hai ... 7 = Chủ Nhật
    val startHour: Int = 19,
    val startMinute: Int = 30,
    val durationMinutes: Int = 90,
    val profileId: Long = 1,
    val hardcoreMode: Boolean = false,
    val pomodoroEnabled: Boolean = false,
    val pomodoroFocusMinutes: Int = 50,
    val pomodoroBreakMinutes: Int = 10,
    val enabled: Boolean = true
) {
    fun daysOfWeekSet(): Set<Int> =
        daysOfWeekCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()

    /**
     * Trả về true nếu lịch đang bật và chỉ còn <= 15 phút nữa là tới giờ khoá.
     * Trong khoảng đóng băng này, ứng dụng cấm tắt lịch, xoá lịch hoặc thêm bớt Whitelist của lịch.
     */
    fun isInPreLockFreezeWindow(now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (!enabled) return false
        val days = daysOfWeekSet()
        if (days.isEmpty()) return false

        for (dayOffset in 0..1) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset.toLong())
            if (candidateDate.dayOfWeek.value !in days) continue
            val startDateTime = candidateDate.atTime(startHour, startMinute)
            val diffMinutes = java.time.Duration.between(now, startDateTime).toMinutes()
            val diffSeconds = java.time.Duration.between(now, startDateTime).seconds
            if (diffSeconds in 0..(15 * 60)) {
                return true
            }
            if (diffMinutes in -durationMinutes.toLong()..0L && diffSeconds <= 0) {
                // Đang nằm ngay trong khung giờ lịch chạy
                return true
            }
        }
        return false
    }
}

@Entity(tableName = "quick_capture_notes")
data class QuickCaptureNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val content: String,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val reviewed: Boolean = false
)

@Entity(tableName = "blocked_notifications")
data class BlockedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAtEpochMs: Long = System.currentTimeMillis(),
    val reviewed: Boolean = false
)

@Entity(tableName = "focus_session_records")
data class FocusSessionRecordEntity(
    @PrimaryKey val sessionId: String,
    val goalTitle: String,
    val profileName: String,
    val startedAtEpochMs: Long,
    val completedMinutes: Int,
    val completedMicroTasks: Int,
    val interceptedCount: Int,
    val emergencyUsedCount: Int
)

@Serializable
data class MicroTaskItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

@Serializable
enum class SessionMode {
    QUICK,
    SCHEDULED,
    POMODORO
}

@Serializable
enum class SessionPhase {
    IDLE,
    LOCKED_FOCUS,
    POMODORO_BREAK,
    EMERGENCY_PASS_3MIN,
    POST_SESSION_REVIEW
}

@Serializable
data class BackupPayload(
    val exportedAtEpochMs: Long,
    val profiles: List<WhitelistProfileEntity>,
    val schedules: List<FocusScheduleEntity>
)

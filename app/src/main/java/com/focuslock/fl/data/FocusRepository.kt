package com.focuslock.fl.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

class FocusRepository(
    private val dao: FocusLockDao,
    val sessionStore: ActiveSessionStore,
    private val context: Context
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val profilesFlow: Flow<List<WhitelistProfileEntity>> = dao.observeProfiles()
    val schedulesFlow: Flow<List<FocusScheduleEntity>> = dao.observeSchedules()
    val unreviewedNotesFlow: Flow<List<QuickCaptureNoteEntity>> = dao.observeUnreviewedNotes()
    val unreviewedNotificationsFlow: Flow<List<BlockedNotificationEntity>> = dao.observeUnreviewedNotifications()
    val recentSessionsFlow: Flow<List<FocusSessionRecordEntity>> = dao.observeRecentSessions()
    val totalFocusMinutesFlow: Flow<Int> = dao.observeTotalFocusMinutes()
    val totalInterceptedFlow: Flow<Int> = dao.observeTotalInterceptedAttempts()
    val totalCompletedMicroTasksFlow: Flow<Int> = dao.observeTotalCompletedMicroTasks()
    val totalSessionsCountFlow: Flow<Int> = dao.observeTotalSessionsCount()

    suspend fun ensureDefaultProfiles() {
        val existing = dao.getAllProfiles()
        if (existing.isNotEmpty()) return

        dao.upsertProfile(
            WhitelistProfileEntity(
                name = "Học sâu (0 ứng dụng)",
                allowedPackagesCsv = "",
                allowedDomainsCsv = "vi.wikipedia.org,en.wikipedia.org,dictionary.cambridge.org",
                enableStudyBrowser = false,
                isDefault = true
            )
        )
        dao.upsertProfile(
            WhitelistProfileEntity(
                name = "Ngoại ngữ & Tra cứu",
                allowedPackagesCsv = "com.ichi2.anki,com.google.android.apps.docs",
                allowedDomainsCsv = "vi.wikipedia.org,en.wikipedia.org,dictionary.cambridge.org,oxfordlearnersdictionaries.com,translate.google.com",
                enableStudyBrowser = true,
                isDefault = false
            )
        )
        dao.upsertProfile(
            WhitelistProfileEntity(
                name = "Nghỉ đêm yên tĩnh",
                allowedPackagesCsv = "com.google.android.deskclock,com.sec.android.app.clockpackage",
                allowedDomainsCsv = "",
                enableStudyBrowser = false,
                isDefault = false
            )
        )
    }

    suspend fun getProfileOrDefault(profileId: Long): WhitelistProfileEntity {
        return dao.getProfileById(profileId)
            ?: dao.getAllProfiles().firstOrNull()
            ?: WhitelistProfileEntity(id = 1, name = "Học sâu (0 ứng dụng)", isDefault = true)
    }

    suspend fun getAllSchedules(): List<FocusScheduleEntity> = dao.getAllSchedules()

    suspend fun getScheduleById(id: Long): FocusScheduleEntity? = dao.getScheduleById(id)

    /**
     * Kiểm tra xem một Hồ sơ Whitelist có đang bị khoá chỉnh sửa do phiên học đang chạy
     * hoặc do một lịch tự động sử dụng hồ sơ đó sắp bắt đầu trong vòng 15 phút tới hay không.
     */
    suspend fun checkProfileEditLockReason(profileId: Long): String? {
        if (sessionStore.current.isCommitmentLocked) {
            return "Đang trong phiên tập trung (bao gồm cả giờ giải lao/khẩn cấp). Không thể chỉnh sửa Whitelist lúc này."
        }
        val now = LocalDateTime.now()
        val schedules = dao.getAllSchedules()
        val frozen = schedules.firstOrNull { it.profileId == profileId && it.isInPreLockFreezeWindow(now) }
        if (frozen != null) {
            return "Hồ sơ này gắn với lịch \"${frozen.title}\" sắp chạy trong dưới 15 phút nữa nên đã bị đóng băng chỉnh sửa."
        }
        return null
    }

    suspend fun saveProfileSafely(profile: WhitelistProfileEntity): Result<Long> {
        val lockReason = if (profile.id != 0L) checkProfileEditLockReason(profile.id) else {
            if (sessionStore.current.isCommitmentLocked) "Đang trong phiên tập trung, không thể tạo mới hồ sơ." else null
        }
        if (lockReason != null) {
            return Result.failure(IllegalStateException(lockReason))
        }
        return Result.success(dao.upsertProfile(profile))
    }

    suspend fun deleteProfileSafely(profile: WhitelistProfileEntity): Result<Unit> {
        if (profile.isDefault) {
            return Result.failure(IllegalStateException("Không thể xoá hồ sơ mặc định."))
        }
        val lockReason = checkProfileEditLockReason(profile.id)
        if (lockReason != null) {
            return Result.failure(IllegalStateException(lockReason))
        }
        dao.deleteProfile(profile)
        return Result.success(Unit)
    }

    suspend fun saveScheduleSafely(schedule: FocusScheduleEntity): Result<Long> {
        if (sessionStore.current.isCommitmentLocked) {
            return Result.failure(IllegalStateException("Đang trong phiên tập trung, không thể chỉnh sửa lịch tự động."))
        }
        if (schedule.id != 0L) {
            val existing = dao.getScheduleById(schedule.id)
            if (existing != null && existing.isInPreLockFreezeWindow()) {
                return Result.failure(
                    IllegalStateException("Lịch \"${existing.title}\" đã vào khung đóng băng 15 phút trước giờ học, không thể tắt hay sửa lúc này!")
                )
            }
        }
        return Result.success(dao.upsertSchedule(schedule))
    }

    suspend fun deleteScheduleSafely(schedule: FocusScheduleEntity): Result<Unit> {
        if (sessionStore.current.isCommitmentLocked) {
            return Result.failure(IllegalStateException("Đang trong phiên tập trung, không thể xoá lịch tự động."))
        }
        if (schedule.isInPreLockFreezeWindow()) {
            return Result.failure(
                IllegalStateException("Lịch \"${schedule.title}\" sắp bắt đầu trong dưới 15 phút nữa, không thể xoá lúc này!")
            )
        }
        dao.deleteSchedule(schedule)
        return Result.success(Unit)
    }

    suspend fun addQuickCaptureNote(sessionId: String, content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        dao.insertQuickNote(
            QuickCaptureNoteEntity(
                sessionId = sessionId.ifEmpty { "manual" },
                content = trimmed
            )
        )
    }

    suspend fun deleteQuickNote(noteId: Long) {
        dao.deleteQuickNote(noteId)
    }

    suspend fun recordBlockedNotification(
        sessionId: String,
        packageName: String,
        appLabel: String,
        title: String,
        text: String
    ) {
        if (title.isBlank() && text.isBlank()) return
        dao.insertBlockedNotification(
            BlockedNotificationEntity(
                sessionId = sessionId,
                packageName = packageName,
                appLabel = appLabel,
                title = title.take(120),
                text = text.take(300)
            )
        )
    }

    suspend fun completePostSessionReview() {
        dao.markAllNotesReviewed()
        dao.markAllNotificationsReviewed()
        dao.clearReviewedNotifications()
    }

    suspend fun recordCompletedSession(state: ActiveSessionState) {
        val minutes = (state.totalFocusAccumulatedSeconds / 60L).toInt().coerceAtLeast(1)
        val completedTasks = state.microTasks.count { it.done }
        dao.upsertSessionRecord(
            FocusSessionRecordEntity(
                sessionId = state.sessionId,
                goalTitle = state.goalTitle.ifBlank { "Phiên tập trung" },
                profileName = state.profileName,
                startedAtEpochMs = state.startedAtWallEpochMs,
                completedMinutes = minutes,
                completedMicroTasks = completedTasks,
                interceptedCount = state.interceptedAttempts,
                emergencyUsedCount = state.emergencyPassUsedCount
            )
        )
    }

    suspend fun exportBackupJson(): String {
        val payload = BackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            profiles = dao.getAllProfiles(),
            schedules = dao.getAllSchedules()
        )
        return json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> {
        if (sessionStore.current.isCommitmentLocked) {
            return Result.failure(IllegalStateException("Không thể nhập bản sao lưu khi đang trong phiên tập trung."))
        }
        return try {
            val payload = json.decodeFromString<BackupPayload>(rawJson)
            payload.profiles.forEach { dao.upsertProfile(it) }
            payload.schedules.forEach { dao.upsertSchedule(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Tệp sao lưu không hợp lệ: ${e.message}"))
        }
    }
}

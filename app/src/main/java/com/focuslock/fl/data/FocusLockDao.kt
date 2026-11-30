package com.focuslock.fl.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusLockDao {

    // --- Whitelist Profiles ---
    @Query("SELECT * FROM whitelist_profiles ORDER BY isDefault DESC, id ASC")
    fun observeProfiles(): Flow<List<WhitelistProfileEntity>>

    @Query("SELECT * FROM whitelist_profiles ORDER BY isDefault DESC, id ASC")
    suspend fun getAllProfiles(): List<WhitelistProfileEntity>

    @Query("SELECT * FROM whitelist_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): WhitelistProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: WhitelistProfileEntity): Long

    @Delete
    suspend fun deleteProfile(profile: WhitelistProfileEntity)

    // --- Focus Schedules ---
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeSchedules(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    suspend fun getAllSchedules(): List<FocusScheduleEntity>

    @Query("SELECT * FROM focus_schedules WHERE id = :id LIMIT 1")
    suspend fun getScheduleById(id: Long): FocusScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: FocusScheduleEntity): Long

    @Delete
    suspend fun deleteSchedule(schedule: FocusScheduleEntity)

    // --- Quick Capture Notes (Hộp cất ý nghĩ) ---
    @Query("SELECT * FROM quick_capture_notes WHERE reviewed = 0 ORDER BY createdAtEpochMs DESC")
    fun observeUnreviewedNotes(): Flow<List<QuickCaptureNoteEntity>>

    @Query("SELECT * FROM quick_capture_notes WHERE sessionId = :sessionId ORDER BY createdAtEpochMs ASC")
    fun observeNotesForSession(sessionId: String): Flow<List<QuickCaptureNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuickNote(note: QuickCaptureNoteEntity): Long

    @Query("UPDATE quick_capture_notes SET reviewed = 1 WHERE reviewed = 0")
    suspend fun markAllNotesReviewed()

    @Query("DELETE FROM quick_capture_notes WHERE id = :noteId")
    suspend fun deleteQuickNote(noteId: Long)

    // --- Blocked Notifications Digest ---
    @Query("SELECT * FROM blocked_notifications WHERE reviewed = 0 ORDER BY postedAtEpochMs DESC LIMIT 200")
    fun observeUnreviewedNotifications(): Flow<List<BlockedNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedNotification(item: BlockedNotificationEntity): Long

    @Query("UPDATE blocked_notifications SET reviewed = 1 WHERE reviewed = 0")
    suspend fun markAllNotificationsReviewed()

    @Query("DELETE FROM blocked_notifications WHERE reviewed = 1")
    suspend fun clearReviewedNotifications()

    // --- Focus Session Records & Sustainable Stats ---
    @Query("SELECT * FROM focus_session_records ORDER BY startedAtEpochMs DESC LIMIT 100")
    fun observeRecentSessions(): Flow<List<FocusSessionRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionRecord(record: FocusSessionRecordEntity)

    @Query("SELECT COALESCE(SUM(completedMinutes), 0) FROM focus_session_records")
    fun observeTotalFocusMinutes(): Flow<Int>

    @Query("SELECT COALESCE(SUM(interceptedCount), 0) FROM focus_session_records")
    fun observeTotalInterceptedAttempts(): Flow<Int>

    @Query("SELECT COALESCE(SUM(completedMicroTasks), 0) FROM focus_session_records")
    fun observeTotalCompletedMicroTasks(): Flow<Int>

    @Query("SELECT COUNT(*) FROM focus_session_records")
    fun observeTotalSessionsCount(): Flow<Int>
}

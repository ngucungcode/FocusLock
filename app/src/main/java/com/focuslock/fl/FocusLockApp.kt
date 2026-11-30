package com.focuslock.fl

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.focuslock.fl.audio.ProceduralNoiseEngine
import com.focuslock.fl.data.ActiveSessionStore
import com.focuslock.fl.data.FocusLockDatabase
import com.focuslock.fl.data.FocusRepository
import com.focuslock.fl.enforcement.ScheduleCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusLockApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var protectedContext: Context
        private set

    lateinit var sessionStore: ActiveSessionStore
        private set

    lateinit var database: FocusLockDatabase
        private set

    lateinit var repository: FocusRepository
        private set

    lateinit var noiseEngine: ProceduralNoiseEngine
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        protectedContext = createDeviceProtectedStorageContext()

        createNotificationChannels()

        sessionStore = ActiveSessionStore(protectedContext)
        database = FocusLockDatabase.getInstance(protectedContext)
        repository = FocusRepository(database.dao(), sessionStore, protectedContext)
        noiseEngine = ProceduralNoiseEngine()

        appScope.launch {
            repository.ensureDefaultProfiles()
            ScheduleCoordinator.rescheduleAll(this@FocusLockApp)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val sessionChannel = NotificationChannel(
                CHANNEL_ACTIVE_SESSION,
                "Phiên Tập Trung Đang Chạy",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị đồng hồ đếm ngược phiên khoá tập trung của FocusLock (FL)"
                setShowBadge(false)
            }

            val scheduleChannel = NotificationChannel(
                CHANNEL_SCHEDULE_WARNING,
                "Nhắc Lịch Khoá Tự Động",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo trước 5 phút khi sắp đến khung giờ khoá tự động"
            }

            manager.createNotificationChannel(sessionChannel)
            manager.createNotificationChannel(scheduleChannel)
        }
    }

    companion object {
        const val CHANNEL_ACTIVE_SESSION = "fl_active_session_channel"
        const val CHANNEL_SCHEDULE_WARNING = "fl_schedule_warning_channel"

        @Volatile
        lateinit var instance: FocusLockApp
            private set
    }
}

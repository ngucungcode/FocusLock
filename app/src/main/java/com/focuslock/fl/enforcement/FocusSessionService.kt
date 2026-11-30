package com.focuslock.fl.enforcement

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.R
import com.focuslock.fl.data.ActiveSessionState
import com.focuslock.fl.data.MicroTaskItem
import com.focuslock.fl.data.SessionMode
import com.focuslock.fl.data.SessionPhase
import com.focuslock.fl.ui.MainActivity
import com.focuslock.fl.ui.focusspace.FocusSpaceActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class FocusSessionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var overlay: FloatingCountdownOverlay

    private val app: FocusLockApp
        get() = FocusLockApp.instance

    override fun onCreate() {
        super.onCreate()
        overlay = FloatingCountdownOverlay(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RESUME_OR_SYNC -> {
                val state = app.sessionStore.current
                if (state.isCommitmentLocked) {
                    promoteToForeground(state)
                    acquireSessionWakeLock()
                    if (state.phase == SessionPhase.LOCKED_FOCUS) {
                        serviceScope.launch {
                            val suspended = ShizukuSuspender.suspendNonWhitelistedApps(
                                this@FocusSessionService,
                                state.allowedPackages
                            )
                            app.sessionStore.update { it.copy(suspendedPackages = it.suspendedPackages + suspended) }
                        }
                        launchFocusSpace()
                    }
                    ensureTickerRunning()
                } else {
                    stopSelf()
                }
            }

            ACTION_ACTIVATE_EMERGENCY_3MIN -> {
                val cur = app.sessionStore.current
                if (cur.isActive && cur.phase == SessionPhase.LOCKED_FOCUS && !cur.hardcoreMode) {
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val next = app.sessionStore.update {
                        it.copy(
                            phase = SessionPhase.EMERGENCY_PASS_3MIN,
                            emergencyRemainingSeconds = 180L,
                            emergencyPassUsedCount = it.emergencyPassUsedCount + 1,
                            lastTickElapsedRealtimeMs = nowElapsed,
                            lastBootCount = app.sessionStore.currentBootCount()
                        )
                    }
                    serviceScope.launch {
                        ShizukuSuspender.unsuspendAllApps(this@FocusSessionService, cur.suspendedPackages)
                    }
                    overlay.showOrUpdatePill("Vé khẩn cấp • 03:00", isEmergency = true)
                    updateForegroundNotification(next)
                    ensureTickerRunning()
                }
            }

            ACTION_RELOCK_FROM_EMERGENCY -> {
                val cur = app.sessionStore.current
                if (cur.isActive && cur.phase == SessionPhase.EMERGENCY_PASS_3MIN) {
                    relockIntoFocusPhase()
                }
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(state: ActiveSessionState) {
        val notification = buildSessionNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireSessionWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusLock:SessionTimerLock").apply {
            setReferenceCounted(false)
            acquire(12 * 60 * 60 * 1000L) // Tối đa 12 giờ bảo vệ bộ đếm
        }
    }

    private fun releaseSessionWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Throwable) {}
        wakeLock = null
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive) {
                val (_, current) = app.sessionStore.advanceMonotonicTick()
                if (!current.isCommitmentLocked) {
                    overlay.hidePill()
                    releaseSessionWakeLock()
                    stopSelf()
                    break
                }

                handleMilestonesAndTransitions(current)
                delay(1000L)
            }
        }
    }

    private suspend fun handleMilestonesAndTransitions(state: ActiveSessionState) {
        when (state.phase) {
            SessionPhase.LOCKED_FOCUS -> {
                overlay.hidePill()

                // Rung nhẹ báo mốc 50% thời gian (nếu hiệp dài từ 10 phút trở lên)
                if (!state.halfwayCueFired &&
                    state.phaseDurationSeconds >= 600L &&
                    state.phaseElapsedSeconds >= state.phaseDurationSeconds / 2L
                ) {
                    app.sessionStore.update { it.copy(halfwayCueFired = true) }
                    vibrateGentlePulse(doublePulse = false)
                }

                // Rung nhẹ báo còn 5 phút cuối (nếu hiệp dài từ 15 phút trở lên)
                if (!state.fiveMinCueFired &&
                    state.phaseDurationSeconds >= 900L &&
                    state.remainingPhaseSeconds in 1L..300L
                ) {
                    app.sessionStore.update { it.copy(fiveMinCueFired = true) }
                    vibrateGentlePulse(doublePulse = true)
                }

                if (state.remainingPhaseSeconds <= 0L) {
                    if (state.mode == SessionMode.POMODORO && state.currentCycle < state.totalCycles) {
                        enterPomodoroBreak(state)
                    } else {
                        completeEntireSession(state)
                    }
                } else {
                    updateForegroundNotification(state)
                }
            }

            SessionPhase.POMODORO_BREAK -> {
                val rem = state.remainingPhaseSeconds
                if (rem <= 0L) {
                    // Hết giờ giải lao -> Tự động khoá sập lại ngay hiệp tiếp theo!
                    enterNextPomodoroFocusCycle(state)
                } else {
                    overlay.showOrUpdatePill(
                        "Giải lao (${state.currentCycle}/${state.totalCycles}) • ${formatMmSs(rem)}",
                        isEmergency = false
                    )
                    updateForegroundNotification(state)
                }
            }

            SessionPhase.EMERGENCY_PASS_3MIN -> {
                val rem = state.emergencyRemainingSeconds
                if (rem <= 0L) {
                    // Hết 3 phút cấp cứu -> Tự động khoá chặt trở lại ngay!
                    relockIntoFocusPhase()
                } else {
                    overlay.showOrUpdatePill(
                        "Khẩn cấp • ${formatMmSs(rem)} (Tự khoá lại)",
                        isEmergency = true
                    )
                    updateForegroundNotification(state)
                }
            }

            else -> Unit
        }
    }

    private suspend fun enterPomodoroBreak(state: ActiveSessionState) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val next = app.sessionStore.update {
            it.copy(
                phase = SessionPhase.POMODORO_BREAK,
                phaseDurationSeconds = it.pomodoroBreakSeconds,
                phaseElapsedSeconds = 0L,
                lastTickElapsedRealtimeMs = nowElapsed,
                lastBootCount = app.sessionStore.currentBootCount()
            )
        }
        app.noiseEngine.stop()
        ShizukuSuspender.unsuspendAllApps(this, state.suspendedPackages)
        vibrateGentlePulse(doublePulse = true)
        overlay.showOrUpdatePill(
            "Giải lao (${next.currentCycle}/${next.totalCycles}) • ${formatMmSs(next.remainingPhaseSeconds)}",
            isEmergency = false
        )
        updateForegroundNotification(next)
    }

    private suspend fun enterNextPomodoroFocusCycle(state: ActiveSessionState) {
        overlay.hidePill()
        val nowElapsed = SystemClock.elapsedRealtime()
        val suspended = ShizukuSuspender.suspendNonWhitelistedApps(this, state.allowedPackages)
        val next = app.sessionStore.update {
            it.copy(
                phase = SessionPhase.LOCKED_FOCUS,
                currentCycle = it.currentCycle + 1,
                phaseDurationSeconds = it.pomodoroFocusSeconds,
                phaseElapsedSeconds = 0L,
                halfwayCueFired = false,
                fiveMinCueFired = false,
                lastTickElapsedRealtimeMs = nowElapsed,
                lastBootCount = app.sessionStore.currentBootCount(),
                suspendedPackages = it.suspendedPackages + suspended
            )
        }
        vibrateGentlePulse(doublePulse = true)
        updateForegroundNotification(next)
        launchFocusSpace()
    }

    private fun relockIntoFocusPhase() {
        overlay.hidePill()
        val nowElapsed = SystemClock.elapsedRealtime()
        val next = app.sessionStore.update {
            it.copy(
                phase = SessionPhase.LOCKED_FOCUS,
                emergencyRemainingSeconds = 0L,
                lastTickElapsedRealtimeMs = nowElapsed,
                lastBootCount = app.sessionStore.currentBootCount()
            )
        }
        serviceScope.launch {
            val suspended = ShizukuSuspender.suspendNonWhitelistedApps(
                this@FocusSessionService,
                next.allowedPackages
            )
            app.sessionStore.update { it.copy(suspendedPackages = it.suspendedPackages + suspended) }
        }
        vibrateGentlePulse(doublePulse = false)
        updateForegroundNotification(next)
        launchFocusSpace()
    }

    private suspend fun completeEntireSession(state: ActiveSessionState) {
        overlay.hidePill()
        app.noiseEngine.stop()
        app.repository.recordCompletedSession(state)
        ShizukuSuspender.unsuspendAllApps(this, state.suspendedPackages)

        app.sessionStore.replace(
            ActiveSessionState(
                isActive = false,
                sessionId = state.sessionId,
                phase = SessionPhase.POST_SESSION_REVIEW,
                goalTitle = state.goalTitle,
                profileName = state.profileName,
                totalFocusAccumulatedSeconds = state.totalFocusAccumulatedSeconds,
                interceptedAttempts = state.interceptedAttempts,
                microTasks = state.microTasks
            )
        )

        vibrateGentlePulse(doublePulse = true)
        releaseSessionWakeLock()

        val reviewIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_REVIEW, true)
        }
        try {
            startActivity(reviewIntent)
        } catch (_: Throwable) {}

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun launchFocusSpace() {
        val intent = Intent(this, FocusSpaceActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Throwable) {}
    }

    private fun updateForegroundNotification(state: ActiveSessionState) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildSessionNotification(state))
    }

    private fun buildSessionNotification(state: ActiveSessionState): Notification {
        val targetIntent = Intent(this, FocusSpaceActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            targetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (state.phase) {
            SessionPhase.LOCKED_FOCUS -> "FL Đang Khoá Tập Trung • Còn ${formatHhMmSs(state.remainingPhaseSeconds)}"
            SessionPhase.POMODORO_BREAK -> "FL Giải Lao (${state.currentCycle}/${state.totalCycles}) • Còn ${formatMmSs(state.remainingPhaseSeconds)}"
            SessionPhase.EMERGENCY_PASS_3MIN -> "FL Mở Khẩn Cấp • Tự khoá sau ${formatMmSs(state.emergencyRemainingSeconds)}"
            else -> "FocusLock (FL)"
        }

        val subtitle = state.goalTitle.ifBlank { "Hồ sơ: ${state.profileName}" }

        return NotificationCompat.Builder(this, FocusLockApp.CHANNEL_ACTIVE_SESSION)
            .setSmallIcon(R.drawable.ic_tile_lock)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pi)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
    }

    private fun vibrateGentlePulse(doublePulse: Boolean) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                val pattern = if (doublePulse) longArrayOf(0, 70, 110, 90) else longArrayOf(0, 80)
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Throwable) {}
    }

    override fun onDestroy() {
        overlay.hidePill()
        releaseSessionWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4101
        const val ACTION_RESUME_OR_SYNC = "com.focuslock.fl.action.RESUME_OR_SYNC"
        const val ACTION_ACTIVATE_EMERGENCY_3MIN = "com.focuslock.fl.action.ACTIVATE_EMERGENCY_3MIN"
        const val ACTION_RELOCK_FROM_EMERGENCY = "com.focuslock.fl.action.RELOCK_FROM_EMERGENCY"

        fun formatMmSs(totalSec: Long): String {
            val m = totalSec / 60L
            val s = totalSec % 60L
            return "%02d:%02d".format(m, s)
        }

        fun formatHhMmSs(totalSec: Long): String {
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
        }

        suspend fun startSession(
            context: Context,
            mode: SessionMode,
            durationMinutes: Int,
            goalTitle: String,
            microTasks: List<String>,
            profileId: Long,
            hardcoreMode: Boolean,
            pomodoroCycles: Int = 1,
            pomodoroFocusMin: Int = 50,
            pomodoroBreakMin: Int = 10
        ) {
            val app = FocusLockApp.instance
            if (app.sessionStore.current.isCommitmentLocked) return

            val profile = app.repository.getProfileOrDefault(profileId)
            val nowElapsed = SystemClock.elapsedRealtime()
            val bootCount = app.sessionStore.currentBootCount()

            val initialFocusSeconds = if (mode == SessionMode.POMODORO) {
                pomodoroFocusMin.coerceAtLeast(5) * 60L
            } else {
                durationMinutes.coerceAtLeast(1) * 60L
            }

            val cleanTasks = microTasks
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(3)
                .mapIndexed { idx, text -> MicroTaskItem(id = "task_$idx", text = text, done = false) }

            val newState = ActiveSessionState(
                isActive = true,
                sessionId = UUID.randomUUID().toString(),
                mode = mode,
                phase = SessionPhase.LOCKED_FOCUS,
                goalTitle = goalTitle.trim(),
                microTasks = cleanTasks,
                profileId = profile.id,
                profileName = profile.name,
                allowedPackages = profile.allowedPackagesSet(),
                allowedDomains = profile.allowedDomainsSet(),
                studyBrowserEnabled = profile.enableStudyBrowser,
                hardcoreMode = hardcoreMode,
                startedAtWallEpochMs = System.currentTimeMillis(),
                phaseDurationSeconds = initialFocusSeconds,
                phaseElapsedSeconds = 0L,
                totalFocusAccumulatedSeconds = 0L,
                lastTickElapsedRealtimeMs = nowElapsed,
                lastBootCount = bootCount,
                currentCycle = 1,
                totalCycles = if (mode == SessionMode.POMODORO) pomodoroCycles.coerceIn(1, 12) else 1,
                pomodoroFocusSeconds = pomodoroFocusMin.coerceAtLeast(5) * 60L,
                pomodoroBreakSeconds = pomodoroBreakMin.coerceAtLeast(2) * 60L
            )

            app.sessionStore.replace(newState)
            syncService(context)
        }

        fun syncService(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_RESUME_OR_SYNC
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun activateEmergencyPass(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_ACTIVATE_EMERGENCY_3MIN
            }
            context.startService(intent)
        }

        fun relockEmergencyNow(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_RELOCK_FROM_EMERGENCY
            }
            context.startService(intent)
        }
    }
}

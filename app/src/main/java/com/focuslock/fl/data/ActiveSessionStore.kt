package com.focuslock.fl.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ActiveSessionState(
    val isActive: Boolean = false,
    val sessionId: String = "",
    val mode: SessionMode = SessionMode.QUICK,
    val phase: SessionPhase = SessionPhase.IDLE,
    val goalTitle: String = "",
    val microTasks: List<MicroTaskItem> = emptyList(),
    val profileId: Long = 1L,
    val profileName: String = "Học sâu (0 ứng dụng)",
    val allowedPackages: Set<String> = emptySet(),
    val allowedDomains: Set<String> = emptySet(),
    val studyBrowserEnabled: Boolean = true,
    val hardcoreMode: Boolean = false,
    val startedAtWallEpochMs: Long = 0L,

    // Quản lý bộ đếm chống chỉnh giờ hệ thống (Monotonic Clock + Boot Count)
    val phaseDurationSeconds: Long = 0L,
    val phaseElapsedSeconds: Long = 0L,
    val totalFocusAccumulatedSeconds: Long = 0L,
    val lastTickElapsedRealtimeMs: Long = 0L,
    val lastBootCount: Int = -1,

    // Chu kỳ Pomodoro
    val currentCycle: Int = 1,
    val totalCycles: Int = 1,
    val pomodoroFocusSeconds: Long = 3000L,
    val pomodoroBreakSeconds: Long = 600L,

    // Vé khẩn cấp 3 phút (180s)
    val emergencyRemainingSeconds: Long = 0L,
    val emergencyPassUsedCount: Int = 0,
    val preEmergencyElapsedSeconds: Long = 0L,

    // Nhắc mốc 50% & 5 phút cuối + đếm số lần chặn phản xạ mở máy
    val halfwayCueFired: Boolean = false,
    val fiveMinCueFired: Boolean = false,
    val interceptedAttempts: Int = 0,

    // Các gói đã được đóng băng qua Shizuku để khôi phục sạch sẽ khi kết thúc
    val suspendedPackages: Set<String> = emptySet()
) {
    val remainingPhaseSeconds: Long
        get() = when (phase) {
            SessionPhase.EMERGENCY_PASS_3MIN -> emergencyRemainingSeconds.coerceAtLeast(0L)
            SessionPhase.LOCKED_FOCUS, SessionPhase.POMODORO_BREAK ->
                (phaseDurationSeconds - phaseElapsedSeconds).coerceAtLeast(0L)
            else -> 0L
        }

    val progressFraction: Float
        get() {
            val total = when (phase) {
                SessionPhase.EMERGENCY_PASS_3MIN -> 180L
                else -> phaseDurationSeconds
            }
            if (total <= 0L) return 0f
            return (remainingPhaseSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    /**
     * Trả về true khi điện thoại đang trong pha phải chặn ứng dụng ngoài Whitelist.
     * Lưu ý: Cả khi đang nghỉ giải lao Pomodoro hay Vé khẩn cấp 3 phút, `isCommitmentLocked` vẫn là true
     * nên người dùng vẫn bị cấm huỷ phiên hoặc sửa Whitelist!
     */
    val isStrictBlockingNow: Boolean
        get() = isActive && phase == SessionPhase.LOCKED_FOCUS

    val isCommitmentLocked: Boolean
        get() = isActive && (
            phase == SessionPhase.LOCKED_FOCUS ||
                phase == SessionPhase.POMODORO_BREAK ||
                phase == SessionPhase.EMERGENCY_PASS_3MIN
            )
}

class ActiveSessionStore(context: Context) {

    private val appContext = context.createDeviceProtectedStorageContext()
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(loadFromDisk())
    val state: StateFlow<ActiveSessionState> = _state.asStateFlow()

    val current: ActiveSessionState
        get() = _state.value

    @Synchronized
    fun update(transform: (ActiveSessionState) -> ActiveSessionState): ActiveSessionState {
        val next = transform(_state.value)
        _state.value = next
        saveToDisk(next)
        return next
    }

    @Synchronized
    fun replace(newState: ActiveSessionState) {
        _state.value = newState
        saveToDisk(newState)
    }

    fun currentBootCount(): Int {
        return try {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, 0)
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Tính toán số giây thực tế đã trôi qua dựa trên đồng hồ đơn điệu CPU (`SystemClock.elapsedRealtime()`).
     * Chống hoàn toàn việc chỉnh nhanh đồng hồ hệ thống hoặc đổi múi giờ.
     * Nếu vừa khởi động lại máy (`bootCount` thay đổi), mốc neo đơn điệu sẽ được đặt lại từ thời điểm lên nguồn
     * mà không làm mất số giây còn lại của phiên khoá.
     */
    @Synchronized
    fun advanceMonotonicTick(): Pair<ActiveSessionState, ActiveSessionState> {
        val prev = _state.value
        if (!prev.isActive) return prev to prev

        val nowElapsedMs = SystemClock.elapsedRealtime()
        val boot = currentBootCount()

        val deltaSeconds: Long = if (prev.lastBootCount != boot || prev.lastTickElapsedRealtimeMs <= 0L || nowElapsedMs < prev.lastTickElapsedRealtimeMs) {
            1L
        } else {
            ((nowElapsedMs - prev.lastTickElapsedRealtimeMs) / 1000L).coerceIn(0L, 120L)
        }

        if (deltaSeconds <= 0L && prev.lastBootCount == boot) {
            return prev to prev
        }

        val updated = when (prev.phase) {
            SessionPhase.LOCKED_FOCUS -> {
                val nextElapsed = (prev.phaseElapsedSeconds + deltaSeconds).coerceAtMost(prev.phaseDurationSeconds)
                prev.copy(
                    phaseElapsedSeconds = nextElapsed,
                    totalFocusAccumulatedSeconds = prev.totalFocusAccumulatedSeconds + deltaSeconds,
                    lastTickElapsedRealtimeMs = nowElapsedMs,
                    lastBootCount = boot
                )
            }
            SessionPhase.POMODORO_BREAK -> {
                val nextElapsed = (prev.phaseElapsedSeconds + deltaSeconds).coerceAtMost(prev.phaseDurationSeconds)
                prev.copy(
                    phaseElapsedSeconds = nextElapsed,
                    lastTickElapsedRealtimeMs = nowElapsedMs,
                    lastBootCount = boot
                )
            }
            SessionPhase.EMERGENCY_PASS_3MIN -> {
                val nextRem = (prev.emergencyRemainingSeconds - deltaSeconds).coerceAtLeast(0L)
                prev.copy(
                    emergencyRemainingSeconds = nextRem,
                    lastTickElapsedRealtimeMs = nowElapsedMs,
                    lastBootCount = boot
                )
            }
            else -> prev.copy(
                lastTickElapsedRealtimeMs = nowElapsedMs,
                lastBootCount = boot
            )
        }

        _state.value = updated
        saveToDisk(updated)
        return prev to updated
    }

    private fun loadFromDisk(): ActiveSessionState {
        val raw = prefs.getString(KEY_ACTIVE_JSON, null) ?: return ActiveSessionState()
        return try {
            json.decodeFromString<ActiveSessionState>(raw)
        } catch (_: Exception) {
            ActiveSessionState()
        }
    }

    private fun saveToDisk(state: ActiveSessionState) {
        prefs.edit().putString(KEY_ACTIVE_JSON, json.encodeToString(state)).commit()
    }

    companion object {
        private const val PREFS_NAME = "fl_direct_boot_session_store"
        private const val KEY_ACTIVE_JSON = "active_session_json"
    }
}

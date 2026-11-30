package com.focuslock.fl.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.domain.SystemAllowlistEvaluator
import com.focuslock.fl.ui.focusspace.FocusSpaceActivity

class FocusAccessibilityService : AccessibilityService() {

    private lateinit var overlay: FloatingCountdownOverlay
    private var lastInterceptTimestampMs: Long = 0L
    private var lastCounterIncrementMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = FloatingCountdownOverlay(this)
        val state = FocusLockApp.instance.sessionStore.current
        if (state.isStrictBlockingNow) {
            FocusSessionService.syncService(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString()

        val store = FocusLockApp.instance.sessionStore
        val state = store.current
        if (!state.isStrictBlockingNow) return

        val allowed = SystemAllowlistEvaluator.isForegroundWindowAllowed(
            context = this,
            packageName = pkg,
            className = cls,
            whitelistedPackages = state.allowedPackages
        )
        if (allowed) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastInterceptTimestampMs < 220L) return
        lastInterceptTimestampMs = now

        val isHomeLauncher = pkg in SystemAllowlistEvaluator.getHomeLauncherPackages(this)
        if (!isHomeLauncher) {
            // Ứng dụng bị khoá / Cài đặt / Trình duyệt ngoài -> phủ màn chắn tức thì và cộng bộ đếm phản xạ mở máy
            overlay.flashInstantShield()
            if (now - lastCounterIncrementMs > 2500L) {
                lastCounterIncrementMs = now
                store.update { it.copy(interceptedAttempts = it.interceptedAttempts + 1) }
            }
        }

        redirectToFocusSpace()
    }

    private fun redirectToFocusSpace() {
        val intent = Intent(this, FocusSpaceActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        try {
            startActivity(intent)
        } catch (_: Throwable) {
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, FocusAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentStr = splitter.next()
                val enabledComponent = ComponentName.unflattenFromString(componentStr)
                if (enabledComponent != null && enabledComponent == expected) {
                    return true
                }
            }
            return false
        }
    }
}

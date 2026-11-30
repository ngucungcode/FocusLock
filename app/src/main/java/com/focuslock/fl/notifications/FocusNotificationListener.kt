package com.focuslock.fl.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.domain.SystemAllowlistEvaluator
import kotlinx.coroutines.launch

class FocusNotificationListener : NotificationListenerService() {

    private var lastSavedSignature: String = ""
    private var lastSavedEpochMs: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val app = FocusLockApp.instance
        val state = app.sessionStore.current
        if (!state.isStrictBlockingNow) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return
        if (pkg in state.allowedPackages) return

        val notification = sbn.notification ?: return

        // Không huỷ thông báo cuộc gọi đến hoặc báo thức khẩn cấp
        if (notification.category == Notification.CATEGORY_CALL ||
            notification.category == Notification.CATEGORY_ALARM
        ) {
            return
        }
        if (SystemAllowlistEvaluator.isPhoneCallActiveOrRinging(this)) {
            return
        }

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            .orEmpty()

        // Huỷ thông báo trên thanh trạng thái để không làm đứt mạch tập trung
        if (sbn.isClearable) {
            try {
                cancelNotification(sbn.key)
            } catch (_: Throwable) {}
        }

        if (title.isBlank() && text.isBlank()) return

        val signature = "$pkg|$title|$text"
        val now = System.currentTimeMillis()
        if (signature == lastSavedSignature && now - lastSavedEpochMs < 10_000L) {
            return
        }
        lastSavedSignature = signature
        lastSavedEpochMs = now

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            pkg
        }

        app.appScope.launch {
            app.repository.recordBlockedNotification(
                sessionId = state.sessionId,
                packageName = pkg,
                appLabel = appLabel,
                title = title,
                text = text
            )
        }
    }

    companion object {
        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, FocusNotificationListener::class.java).flattenToString()
            return flat.contains(target)
        }
    }
}

package com.focuslock.fl.enforcement

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focuslock.fl.FocusLockApp
import kotlinx.coroutines.launch

class DirectBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = FocusLockApp.instance

        // Khôi phục ngay phiên khoá đang chạy từ vùng lưu trữ Direct Boot
        if (app.sessionStore.current.isCommitmentLocked) {
            FocusSessionService.syncService(context)
        }

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pending = goAsync()
            app.appScope.launch {
                try {
                    ScheduleCoordinator.rescheduleAll(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

package com.focuslock.fl.enforcement

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.focuslock.fl.FocusLockApp

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val locked = FocusLockApp.instance.sessionStore.current.isCommitmentLocked
        return if (locked) {
            "Phiên tập trung FocusLock (FL) đang chạy! Vui lòng hoàn thành phiên học trước khi thay đổi quyền quản trị."
        } else {
            "Tắt quyền Quản trị thiết bị sẽ làm giảm khả năng bảo vệ ứng dụng khỏi bị gỡ cài đặt ngoài ý muốn."
        }
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context, FocusDeviceAdminReceiver::class.java)

        fun isAdminActive(context: Context): Boolean {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            return dpm?.isAdminActive(componentName(context)) == true
        }
    }
}

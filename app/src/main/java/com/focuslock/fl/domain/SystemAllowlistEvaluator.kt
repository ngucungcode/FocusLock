package com.focuslock.fl.domain

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
import android.telecom.TelecomManager

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean
)

object SystemAllowlistEvaluator {

    private val CORE_NEVER_SUSPEND_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.providers.settings",
        "com.android.providers.telephony",
        "com.android.providers.media",
        "com.android.providers.downloads",
        "com.google.android.gms",
        "com.google.android.gsf",
        "moe.shizuku.privileged.api"
    )

    private val CALL_UI_PACKAGES = setOf(
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.server.telecom",
        "com.android.phone",
        "com.xiaomi.incallui",
        "com.oplus.incallui"
    )

    fun getHomeLauncherPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    fun getActiveInputMethodPackage(context: Context): String? {
        return try {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ) ?: return null
            defaultIme.substringBefore('/').takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun isPhoneCallActiveOrRinging(context: Context): Boolean {
        return try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.isInCall == true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Xác định xem một cửa sổ tiền cảnh có được phép hiển thị ngay lúc đang khoá hay không.
     */
    fun isForegroundWindowAllowed(
        context: Context,
        packageName: String,
        className: String?,
        whitelistedPackages: Set<String>
    ): Boolean {
        if (packageName == context.packageName) return true
        if (packageName == "android" || packageName == "com.android.systemui") return true

        // Luôn cho phép bàn phím ảo đang kích hoạt
        val activeIme = getActiveInputMethodPackage(context)
        if (activeIme != null && packageName == activeIme) return true

        // Cho phép hộp thoại cấp quyền hệ thống cơ bản nếu đang hiển thị nổi
        if (packageName == "com.android.permissioncontroller" || packageName == "com.google.android.permissioncontroller") {
            return true
        }

        // Cho phép Bảng Cài đặt Nhanh An toàn (Wi-Fi Panel & Volume Panel) nhưng khoá toàn bộ Cài đặt gốc còn lại
        if (packageName == "com.android.settings") {
            val cls = className.orEmpty()
            if (cls.contains("SettingsPanelActivity", ignoreCase = true) ||
                cls.contains("Panel", ignoreCase = true)
            ) {
                return true
            }
            return false
        }

        // Chặn tuyệt đối trình quản lý Shizuku & trình gỡ cài đặt trong lúc đang khoá để bảo vệ quyền
        if (packageName == "moe.shizuku.privileged.api" ||
            packageName == "com.android.packageinstaller" ||
            packageName == "com.google.android.packageinstaller"
        ) {
            return false
        }

        // Luôn cho phép giao diện nhận cuộc gọi SIM đến khi có cuộc gọi thực sự
        if (packageName in CALL_UI_PACKAGES && isPhoneCallActiveOrRinging(context)) {
            return true
        }
        if (packageName == "com.android.incallui" || packageName == "com.samsung.android.incallui") {
            return true
        }

        // Chặn Launcher gốc để tự động đưa người dùng về Màn hình Tập trung Tối giản
        if (packageName in getHomeLauncherPackages(context)) {
            return false
        }

        return packageName in whitelistedPackages
    }

    /**
     * Danh sách các gói ứng dụng người dùng có thể được đóng băng an toàn bằng Shizuku `cmd package suspend`.
     * Tuyệt đối không đóng băng Launcher gốc, Bàn phím, SystemUI, Điện thoại, Cài đặt hay Shizuku.
     */
    fun computeSuspendablePackages(
        context: Context,
        whitelistedPackages: Set<String>
    ): Set<String> {
        val pm = context.packageManager
        val homeLaunchers = getHomeLauncherPackages(context)
        val activeIme = getActiveInputMethodPackage(context)

        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchablePackages = pm.queryIntentActivities(launchIntent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()

        return launchablePackages.filter { pkg ->
            pkg != context.packageName &&
                pkg != activeIme &&
                pkg !in whitelistedPackages &&
                pkg !in homeLaunchers &&
                pkg !in CORE_NEVER_SUSPEND_PACKAGES &&
                pkg !in CALL_UI_PACKAGES
        }.toSet()
    }

    /**
     * Truy vấn toàn bộ ứng dụng có biểu tượng mở trên máy để hiển thị trong bộ chọn Whitelist.
     */
    fun querySelectableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val homeLaunchers = getHomeLauncherPackages(context)
        val blockedFromSelection = setOf(
            context.packageName,
            "com.android.settings",
            "moe.shizuku.privileged.api",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller"
        ) + homeLaunchers

        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(launchIntent, 0)

        return activities
            .mapNotNull { resolveInfo ->
                val appInfo = resolveInfo.activityInfo?.applicationInfo ?: return@mapNotNull null
                val pkg = appInfo.packageName
                if (pkg in blockedFromSelection) return@mapNotNull null
                val label = resolveInfo.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isSystemApp = isSystem
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

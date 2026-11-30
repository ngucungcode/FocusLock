package com.focuslock.fl.ui.onboarding

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focuslock.fl.enforcement.FocusAccessibilityService
import com.focuslock.fl.enforcement.FocusDeviceAdminReceiver
import com.focuslock.fl.enforcement.ShizukuSuspender
import com.focuslock.fl.notifications.FocusNotificationListener
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.BreakAmber
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import rikka.shizuku.Shizuku

@Composable
fun PermissionsSetupSection() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger += 1
            }
        }
        val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
            refreshTrigger += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        try {
            Shizuku.addRequestPermissionResultListener(shizukuListener)
        } catch (_: Throwable) {}

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                Shizuku.removeRequestPermissionResultListener(shizukuListener)
            } catch (_: Throwable) {}
        }
    }

    val accessibilityGranted = remember(refreshTrigger) { FocusAccessibilityService.isEnabled(context) }
    val overlayGranted = remember(refreshTrigger) { Settings.canDrawOverlays(context) }
    val notifListenerGranted = remember(refreshTrigger) { FocusNotificationListener.isEnabled(context) }
    val deviceAdminGranted = remember(refreshTrigger) { FocusDeviceAdminReceiver.isAdminActive(context) }
    val shizukuAlive = remember(refreshTrigger) { ShizukuSuspender.isBinderAlive() }
    val shizukuGranted = remember(refreshTrigger) { ShizukuSuspender.isReadyAndGranted() }
    val batteryIgnored = remember(refreshTrigger) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDark
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Lớp Bảo Vệ Hệ Thống",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "Bật đầy đủ các quyền dưới đây để FocusLock (FL) khoá chặt đa tầng không kẽ hở.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            PermissionItemRow(
                title = "1. Dịch vụ Trợ năng (Bắt buộc)",
                subtitle = if (accessibilityGranted) {
                    "Đã bật • Canh gác cửa sổ tiền cảnh dưới 40ms"
                } else {
                    "Cần bật mục \"FL Bảo vệ Tập trung\" trong Trợ năng"
                },
                granted = accessibilityGranted,
                buttonLabel = "Mở",
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            )

            PermissionItemRow(
                title = "2. Hiển thị trên ứng dụng khác (Bắt buộc)",
                subtitle = if (overlayGranted) {
                    "Đã bật • Chắn màn hình tức thì & hiện đồng hồ nổi"
                } else {
                    "Cho phép phủ màn hình chặn và đồng hồ đếm ngược nổi"
                },
                granted = overlayGranted,
                buttonLabel = "Cấp",
                onAction = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                }
            )

            PermissionItemRow(
                title = "3. Shizuku — Đóng băng cấp Hệ điều hành",
                subtitle = when {
                    shizukuGranted -> "Đã kết nối Shizuku • Đóng băng icon, tắt cửa sổ nổi & chia đôi màn hình"
                    shizukuAlive -> "Shizuku đang chạy • Bấm nút bên cạnh để cấp quyền cho FL"
                    else -> "Tuỳ chọn nâng cao • Hãy khởi động dịch vụ Shizuku nếu muốn đóng băng cấp OS"
                },
                granted = shizukuGranted,
                highlightWarning = shizukuAlive && !shizukuGranted,
                buttonLabel = if (shizukuAlive) "Cấp" else "Kiểm tra",
                onAction = {
                    if (shizukuAlive) {
                        ShizukuSuspender.requestPermissionIfNeeded()
                    } else {
                        val launchShizuku = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                        if (launchShizuku != null) {
                            context.startActivity(launchShizuku)
                        }
                    }
                    refreshTrigger += 1
                }
            )

            PermissionItemRow(
                title = "4. Lọc & Thu gom Thông báo",
                subtitle = if (notifListenerGranted) {
                    "Đã bật • Giữ yên lặng tuyệt đối và lưu vào Tóm tắt sau giờ học"
                } else {
                    "Chặn thông báo gây xao nhãng và gom vào hộp thư cuối buổi"
                },
                granted = notifListenerGranted,
                buttonLabel = "Bật",
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            )

            PermissionItemRow(
                title = "5. Quản trị Thiết bị (Chống gỡ cài đặt)",
                subtitle = if (deviceAdminGranted) {
                    "Đã bật • Bảo vệ FocusLock không bị gỡ cài đặt giữa chừng"
                } else {
                    "Ngăn việc xoá ứng dụng bốc đồng khi đang học"
                },
                granted = deviceAdminGranted,
                buttonLabel = "Bật",
                onAction = {
                    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(
                            DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                            FocusDeviceAdminReceiver.componentName(context)
                        )
                        putExtra(
                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            "Giúp bảo vệ FocusLock không bị gỡ cài đặt khi phiên tập trung đang diễn ra."
                        )
                    }
                    context.startActivity(intent)
                }
            )

            PermissionItemRow(
                title = "6. Không giới hạn Pin chạy nền",
                subtitle = if (batteryIgnored) {
                    "Đã tối ưu • Bộ đếm giờ và Lịch tự động luôn chính xác"
                } else {
                    "Ngăn hệ thống tự tắt dịch vụ khoá khi tắt màn hình lâu"
                },
                granted = batteryIgnored,
                buttonLabel = "Cho phép",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}")
                        )
                        try {
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    highlightWarning: Boolean = false,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = when {
                    granted -> FocusEmerald
                    highlightWarning -> BreakAmber
                    else -> TextSecondary
                },
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }

        if (!granted) {
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(onClick = onAction) {
                Text(buttonLabel)
            }
        }
    }
}

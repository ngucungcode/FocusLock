package com.focuslock.fl.ui.focusspace

import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeQuickSettingsSheet(
    torchEnabled: Boolean,
    onToggleTorch: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxMediaVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var mediaVolume by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxMediaVol.toFloat()
        )
    }

    val initialBrightness = remember {
        try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
        } catch (_: Throwable) {
            0.5f
        }
    }
    var brightness by remember { mutableFloatStateOf(initialBrightness.coerceIn(0.05f, 1f)) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val btEnabled = remember {
        try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled == true
        } catch (_: Throwable) {
            false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Cài Đặt Nhanh An Toàn",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "Điều chỉnh kết nối và phần cứng thiết yếu mà không mở ứng dụng Cài đặt gốc.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            try {
                                context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                            } catch (_: Throwable) {
                                statusMessage = "Không thể mở bảng mạng trên thiết bị này."
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null)
                    Text("  Wi-Fi / Mạng")
                }

                FilledTonalButton(
                    onClick = {
                        onToggleTorch(!torchEnabled)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FlashlightOn, contentDescription = null)
                    Text(if (torchEnabled) "  Tắt Đèn pin" else "  Bật Đèn pin")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            try {
                                context.startActivity(Intent(Settings.Panel.ACTION_VOLUME))
                            } catch (_: Throwable) {}
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null)
                    Text("  Bảng Âm lượng")
                }

                FilledTonalButton(
                    onClick = {
                        statusMessage = if (btEnabled) {
                            "Bluetooth hiện đang BẬT và giữ kết nối tai nghe bình thường."
                        } else {
                            "Bluetooth đang TẮT. Để bảo vệ khoá hệ thống, hãy bật sẵn tai nghe trước phiên học."
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Bluetooth, contentDescription = null)
                    Text(if (btEnabled) "  BT: Đang bật" else "  BT: Đang tắt")
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Âm lượng đa phương tiện", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("${(mediaVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
                Slider(
                    value = mediaVolume,
                    onValueChange = { v ->
                        mediaVolume = v
                        val targetStep = (v * maxMediaVol).toInt().coerceIn(0, maxMediaVol)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                    }
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Độ sáng màn hình", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("${(brightness * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
                Slider(
                    value = brightness,
                    onValueChange = { b ->
                        brightness = b.coerceIn(0.05f, 1f)
                        (context as? Activity)?.window?.let { win ->
                            val lp = win.attributes
                            lp.screenBrightness = brightness
                            win.attributes = lp
                        }
                        if (Settings.System.canWrite(context)) {
                            try {
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                    (brightness * 255).toInt().coerceIn(10, 255)
                                )
                            } catch (_: Throwable) {}
                        }
                    }
                )
            }

            statusMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

object TorchHelper {
    fun setTorch(context: Context, enable: Boolean): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            val torchCameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(torchCameraId, enable)
            enable
        } catch (_: Throwable) {
            false
        }
    }
}

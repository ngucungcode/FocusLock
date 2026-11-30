package com.focuslock.fl.ui.review

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.data.SessionPhase
import com.focuslock.fl.ui.onboarding.PermissionsSetupSection
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.SurfaceElevated
import com.focuslock.fl.ui.theme.TextMuted
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReviewAndStatsScreen() {
    val context = LocalContext.current
    val app = FocusLockApp.instance
    val scope = rememberCoroutineScope()

    val unreviewedNotes by app.repository.unreviewedNotesFlow.collectAsState(initial = emptyList())
    val unreviewedNotifs by app.repository.unreviewedNotificationsFlow.collectAsState(initial = emptyList())
    val totalMinutes by app.repository.totalFocusMinutesFlow.collectAsState(initial = 0)
    val totalIntercepted by app.repository.totalInterceptedFlow.collectAsState(initial = 0)
    val totalMicroTasks by app.repository.totalCompletedMicroTasksFlow.collectAsState(initial = 0)
    val totalSessions by app.repository.totalSessionsCountFlow.collectAsState(initial = 0)
    val recentSessions by app.repository.recentSessionsFlow.collectAsState(initial = emptyList())
    val sessionState by app.sessionStore.state.collectAsState()

    var showBackupArea by remember { mutableStateOf(false) }
    var backupText by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val focusHours = totalMinutes / 60.0
    val rankTitle = when {
        totalMinutes >= 6000 -> "Bậc 5 • Làm Chủ Sự Chú Ý (100h+)"
        totalMinutes >= 2400 -> "Bậc 4 • Kỷ Luật Bền Bỉ (40h+)"
        totalMinutes >= 900 -> "Bậc 3 • Vào Guồng Sâu (15h+)"
        totalMinutes >= 180 -> "Bậc 2 • Giữ Nhịp Vững (3h+)"
        else -> "Bậc 1 • Khởi Động Tập Trung"
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hộp thư Tổng kết Sau Giờ Học (nếu có Ghi chú cất tạm hoặc Thông báo bị chặn)
        if (unreviewedNotes.isNotEmpty() || unreviewedNotifs.isNotEmpty() || sessionState.phase == SessionPhase.POST_SESSION_REVIEW) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, FocusEmerald, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tổng Kết Sau Giờ Học",
                            style = MaterialTheme.typography.titleLarge,
                            color = FocusEmerald
                        )
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    app.repository.completePostSessionReview()
                                    if (sessionState.phase == SessionPhase.POST_SESSION_REVIEW) {
                                        app.sessionStore.update { it.copy(phase = SessionPhase.IDLE) }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Text(" Đã xem xong")
                        }
                    }

                    if (unreviewedNotes.isNotEmpty()) {
                        Text(
                            text = "Ý NGHĨ ĐÃ CẤT TRONG LÚC HỌC (${unreviewedNotes.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        unreviewedNotes.forEach { note ->
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "• ${note.content}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (unreviewedNotifs.isNotEmpty()) {
                        HorizontalDivider(color = BorderSubtle)
                        Text(
                            text = "THÔNG BÁO ĐÃ CHẶN ĐỂ GIỮ TẬP TRUNG (${unreviewedNotifs.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        unreviewedNotifs.take(25).forEach { item ->
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val launch = context.packageManager.getLaunchIntentForPackage(item.packageName)
                                        if (launch != null) {
                                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(launch)
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.appLabel, style = MaterialTheme.typography.labelMedium, color = FocusEmerald)
                                        Text(
                                            timeFmt.format(Date(item.postedAtEpochMs)),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextMuted
                                        )
                                    }
                                    if (item.title.isNotBlank()) {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    }
                                    if (item.text.isNotBlank()) {
                                        Text(item.text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Thống kê bền vững (Tích luỹ bảo lưu, không xoá thành tích khi nghỉ ngơi)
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
                Text("Thành Quả Tập Trung Tích Luỹ", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    text = "$rankTitle • Mọi phút học đều được bảo lưu vĩnh viễn, không mất cấp bậc khi bạn nghỉ ngơi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FocusEmerald
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBox(
                        value = "%.1f giờ".format(focusHours),
                        label = "Tổng giờ tập trung",
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        value = "$totalIntercepted lần",
                        label = "Chặn phản xạ mở máy",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBox(
                        value = "$totalSessions phiên",
                        label = "Phiên hoàn thành",
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        value = "$totalMicroTasks bước",
                        label = "Việc nhỏ hoàn tất",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (recentSessions.isNotEmpty()) {
                    HorizontalDivider(color = BorderSubtle)
                    Text("PHIÊN HỌC GẦN ĐÂY", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    recentSessions.take(5).forEach { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = rec.goalTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${rec.completedMinutes}p • Chặn ${rec.interceptedCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Khu vực kiểm tra & bật quyền hệ thống 1 chạm
        PermissionsSetupSection()

        // 4. Sao lưu & Khôi phục dữ liệu Offline JSON
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = SurfaceDark
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sao Lưu Cấu Hình Offline (JSON)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    OutlinedButton(onClick = { showBackupArea = !showBackupArea }) {
                        Text(if (showBackupArea) "Ẩn" else "Mở")
                    }
                }

                if (showBackupArea) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    val exported = app.repository.exportBackupJson()
                                    backupText = exported
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("FocusLockBackup", exported))
                                    backupStatus = "Đã xuất và sao chép JSON vào bộ nhớ tạm!"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Xuất & Chép JSON")
                        }

                        Button(
                            enabled = !sessionState.isCommitmentLocked && backupText.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    app.repository.importBackupJson(backupText)
                                        .onSuccess { backupStatus = "Đã khôi phục Hồ sơ & Lịch thành công!" }
                                        .onFailure { backupStatus = it.message }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Nhập từ JSON")
                        }
                    }

                    OutlinedTextField(
                        value = backupText,
                        onValueChange = { backupText = it },
                        placeholder = { Text("Dán nội dung JSON sao lưu vào đây để khôi phục...") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 6
                    )

                    backupStatus?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = FocusEmerald)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun StatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = FocusEmerald)
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

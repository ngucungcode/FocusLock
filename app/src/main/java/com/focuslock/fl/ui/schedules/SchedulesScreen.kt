package com.focuslock.fl.ui.schedules

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.data.FocusScheduleEntity
import com.focuslock.fl.data.WhitelistProfileEntity
import com.focuslock.fl.enforcement.ScheduleCoordinator
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.BreakAmber
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextMuted
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.launch

private val DAY_LABELS = listOf(
    1 to "T2",
    2 to "T3",
    3 to "T4",
    4 to "T5",
    5 to "T6",
    6 to "T7",
    7 to "CN"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen() {
    val context = LocalContext.current
    val app = FocusLockApp.instance
    val scope = rememberCoroutineScope()

    val schedules by app.repository.schedulesFlow.collectAsState(initial = emptyList())
    val profiles by app.repository.profilesFlow.collectAsState(initial = emptyList())
    val sessionState by app.sessionStore.state.collectAsState()

    var showCreateSheet by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lịch Khoá Tự Động", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Báo trước 5 phút rồi tự động khoá máy đúng giờ. Khoá quyền tắt lịch trước giờ bắt đầu 15 phút.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            FilledTonalButton(
                enabled = !sessionState.isCommitmentLocked,
                onClick = { showCreateSheet = true }
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Thêm lịch")
            }
        }

        errorMessage?.let { msg ->
            Surface(
                color = AlertCrimson.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = AlertCrimson,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (schedules.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark
            ) {
                Text(
                    text = "Chưa có lịch tự động nào. Thêm khung giờ tự học cố định (VD: 19:30 mỗi tối) để không cần dựa vào ý chí lúc bắt đầu!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }

        schedules.forEach { item ->
            val profileName = profiles.firstOrNull { it.id == item.profileId }?.name ?: "Hồ sơ mặc định"
            val frozen = item.isInPreLockFreezeWindow()
            val daysReadable = DAY_LABELS.filter { it.first in item.daysOfWeekSet() }.joinToString(", ") { it.second }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (frozen) BreakAmber else BorderSubtle, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "%02d:%02d • %d phút".format(item.startHour, item.startMinute, item.durationMinutes),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (item.enabled) FocusEmerald else TextMuted
                            )
                            Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }

                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    app.repository.saveScheduleSafely(item.copy(enabled = checked))
                                        .onSuccess {
                                            errorMessage = null
                                            ScheduleCoordinator.rescheduleAll(context)
                                        }
                                        .onFailure { errorMessage = it.message }
                                }
                            }
                        )
                    }

                    Text(
                        text = "$daysReadable • Hồ sơ: $profileName" +
                            (if (item.pomodoroEnabled) " • Pomodoro ${item.pomodoroFocusMinutes}/${item.pomodoroBreakMinutes}p" else "") +
                            (if (item.hardcoreMode) " • Tử Chiến" else ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (frozen) {
                            Text(
                                text = "Đang trong 15 phút đóng băng trước giờ học — Không thể tắt/xoá",
                                style = MaterialTheme.typography.labelMedium,
                                color = BreakAmber,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        IconButton(
                            onClick = {
                                scope.launch {
                                    app.repository.deleteScheduleSafely(item)
                                        .onSuccess {
                                            errorMessage = null
                                            ScheduleCoordinator.rescheduleAll(context)
                                        }
                                        .onFailure { errorMessage = it.message }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Xoá lịch", tint = TextMuted)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showCreateSheet) {
        ScheduleEditorSheet(
            profiles = profiles,
            onDismiss = { showCreateSheet = false },
            onSave = { newSchedule ->
                scope.launch {
                    app.repository.saveScheduleSafely(newSchedule)
                        .onSuccess {
                            errorMessage = null
                            showCreateSheet = false
                            ScheduleCoordinator.rescheduleAll(context)
                        }
                        .onFailure { errorMessage = it.message }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorSheet(
    profiles: List<WhitelistProfileEntity>,
    onDismiss: () -> Unit,
    onSave: (FocusScheduleEntity) -> Unit
) {
    var title by remember { mutableStateOf("Tự học buổi tối") }
    var hourText by remember { mutableStateOf("19") }
    var minuteText by remember { mutableStateOf("30") }
    var durationText by remember { mutableStateOf("90") }
    var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
    var selectedProfileId by remember { mutableLongStateOf(profiles.firstOrNull()?.id ?: 1L) }
    var pomodoroEnabled by remember { mutableStateOf(false) }
    var hardcoreMode by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Thêm Lịch Khoá Cưỡng Chế", style = MaterialTheme.typography.titleLarge, color = TextPrimary)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tên khung giờ học") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hourText,
                    onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Giờ (0-23)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = minuteText,
                    onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Phút (0-59)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Số phút") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Các ngày lặp lại trong tuần", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAY_LABELS.forEach { (dayInt, label) ->
                    val chosen = dayInt in selectedDays
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            selectedDays = if (chosen && selectedDays.size > 1) {
                                selectedDays - dayInt
                            } else {
                                selectedDays + dayInt
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            Text("Hồ sơ Whitelist áp dụng", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { prof ->
                    FilterChip(
                        selected = selectedProfileId == prof.id,
                        onClick = { selectedProfileId = prof.id },
                        label = { Text(prof.name) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Chia chu kỳ Pomodoro (50p học / 10p nghỉ)", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Text("Hết giờ nghỉ tự động khoá sập lại ngay", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Switch(checked = pomodoroEnabled, onCheckedChange = { pomodoroEnabled = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Chế độ Tử Chiến", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Text("Tắt hoàn toàn cả Vé khẩn cấp 3 phút", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Switch(checked = hardcoreMode, onCheckedChange = { hardcoreMode = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Huỷ")
                }
                Button(
                    onClick = {
                        val h = (hourText.toIntOrNull() ?: 19).coerceIn(0, 23)
                        val m = (minuteText.toIntOrNull() ?: 30).coerceIn(0, 59)
                        val dur = (durationText.toIntOrNull() ?: 60).coerceIn(10, 720)
                        onSave(
                            FocusScheduleEntity(
                                title = title.trim().ifEmpty { "Phiên học định kỳ" },
                                daysOfWeekCsv = selectedDays.sorted().joinToString(","),
                                startHour = h,
                                startMinute = m,
                                durationMinutes = dur,
                                profileId = selectedProfileId,
                                hardcoreMode = hardcoreMode,
                                pomodoroEnabled = pomodoroEnabled,
                                enabled = true
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu lịch")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

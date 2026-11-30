package com.focuslock.fl.ui.focusspace

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.audio.AmbientSoundMode
import com.focuslock.fl.browser.StudyBrowserActivity
import com.focuslock.fl.data.ActiveSessionState
import com.focuslock.fl.data.SessionMode
import com.focuslock.fl.data.SessionPhase
import com.focuslock.fl.enforcement.FocusSessionService
import com.focuslock.fl.ui.MainActivity
import com.focuslock.fl.ui.emergency.EmergencyChallengeDialog
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.BreakAmber
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.FocusLockTheme
import com.focuslock.fl.ui.theme.OledBlack
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.SurfaceElevated
import com.focuslock.fl.ui.theme.TextMuted
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

class FocusSpaceActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FocusLockTheme {
                val app = FocusLockApp.instance
                val sessionState by app.sessionStore.state.collectAsState()
                val soundMode by app.noiseEngine.mode.collectAsState()
                val soundVol by app.noiseEngine.volume.collectAsState()
                val sessionNotes by app.database.dao()
                    .observeNotesForSession(sessionState.sessionId)
                    .collectAsState(initial = emptyList())

                // Khi phiên học đã kết thúc hoàn toàn -> đóng màn hình khoá để trả về trải nghiệm bình thường
                LaunchedEffect(sessionState.isActive, sessionState.phase) {
                    if (!sessionState.isActive) {
                        if (sessionState.phase == SessionPhase.POST_SESSION_REVIEW) {
                            startActivity(
                                Intent(this@FocusSpaceActivity, MainActivity::class.java).apply {
                                    putExtra(MainActivity.EXTRA_OPEN_REVIEW, true)
                                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                }
                            )
                        }
                        finish()
                    }
                }

                // Chặn phím Back khi đang khoá cứng
                BackHandler(enabled = sessionState.isStrictBlockingNow) {
                    // Giữ nguyên trên Màn hình Tập trung Tối giản
                }

                FocusSpaceScreen(
                    state = sessionState,
                    soundMode = soundMode,
                    soundVolume = soundVol,
                    capturedNotesCount = sessionNotes.size,
                    onCycleSoundMode = { app.noiseEngine.cycleMode() },
                    onVolumeChange = { app.noiseEngine.setVolume(it) },
                    onToggleMicroTask = { taskId ->
                        app.sessionStore.update { cur ->
                            cur.copy(
                                microTasks = cur.microTasks.map { t ->
                                    if (t.id == taskId) t.copy(done = !t.done) else t
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusSpaceScreen(
    state: ActiveSessionState,
    soundMode: AmbientSoundMode,
    soundVolume: Float,
    capturedNotesCount: Int,
    onCycleSoundMode: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMicroTask: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var currentWallClock by remember { mutableStateOf("") }
    var showQuickCaptureSheet by remember { mutableStateOf(false) }
    var quickNoteText by remember { mutableStateOf("") }
    var showSafeSettingsSheet by remember { mutableStateOf(false) }
    var showEmergencyChallenge by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var launchFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        while (true) {
            currentWallClock = LocalTime.now().format(formatter)
            delay(10_000L)
        }
    }

    val whitelistedAppItems = remember(state.allowedPackages) {
        val pm = context.packageManager
        state.allowedPackages.mapNotNull { pkg ->
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(ai).toString()
                pkg to label
            } catch (_: Throwable) {
                null
            }
        }.sortedBy { it.second.lowercase() }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction,
        label = "visualTimerProgress"
    )

    val ringColor = when (state.phase) {
        SessionPhase.LOCKED_FOCUS -> FocusEmerald
        SessionPhase.POMODORO_BREAK -> BreakAmber
        SessionPhase.EMERGENCY_PASS_3MIN -> AlertCrimson
        else -> FocusEmerald
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Thanh tiêu đề tối giản Dumbphone
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(ringColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "FL • ${state.profileName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
            Text(
                text = currentWallClock,
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Vòng cung Visual Time Timer trực quan chống mù thời gian
        Box(
            modifier = Modifier.size(226.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 11.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

                drawArc(
                    color = SurfaceElevated,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val phaseBadge = when (state.phase) {
                    SessionPhase.LOCKED_FOCUS -> if (state.mode == SessionMode.POMODORO) {
                        "HIỆP ${state.currentCycle}/${state.totalCycles}"
                    } else {
                        "CÒN LẠI"
                    }
                    SessionPhase.POMODORO_BREAK -> "GIẢI LAO (${state.currentCycle}/${state.totalCycles})"
                    SessionPhase.EMERGENCY_PASS_3MIN -> "MỞ KHẨN CẤP"
                    else -> "PHIÊN HỌC"
                }

                Text(
                    text = phaseBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = FocusSessionService.formatHhMmSs(state.remainingPhaseSeconds),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${(state.progressFraction * 100).toInt()}% quỹ thời gian",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
        }

        if (state.phase == SessionPhase.EMERGENCY_PASS_3MIN) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { FocusSessionService.relockEmergencyNow(context) },
                colors = ButtonDefaults.buttonColors(containerColor = FocusEmerald),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Lock, contentDescription = null)
                Text("  Đã xong việc gấp — Khoá lại ngay")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Mỏ neo Mục tiêu & Danh sách Micro-tasks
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
                Text(
                    text = "MỤC TIÊU DUY NHẤT LÚC NÀY",
                    style = MaterialTheme.typography.labelMedium,
                    color = FocusEmerald
                )
                Text(
                    text = state.goalTitle.ifBlank { "Tập trung hoàn thành bài học hiện tại" },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                if (state.microTasks.isNotEmpty()) {
                    HorizontalDivider(color = BorderSubtle)
                    state.microTasks.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleMicroTask(item.id)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.done) FocusEmerald else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.done) TextMuted else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Hàng công cụ hỗ trợ nhanh: Cất ý nghĩ nhanh (Quick Capture) & Cài đặt an toàn
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = { showQuickCaptureSheet = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                val suffix = if (capturedNotesCount > 0) " ($capturedNotesCount)" else ""
                Text("  Cất ý nghĩ$suffix")
            }

            FilledTonalButton(
                onClick = { showSafeSettingsSheet = true },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Cài đặt an toàn")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Thanh điều khiển Âm thanh nền Offline (Brown / White / Rain Noise)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCycleSoundMode() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (soundMode != AmbientSoundMode.OFF) FocusEmerald else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = soundMode.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Chạm để đổi",
                        style = MaterialTheme.typography.labelMedium,
                        color = FocusEmerald
                    )
                }

                if (soundMode != AmbientSoundMode.OFF) {
                    Slider(
                        value = soundVolume,
                        onValueChange = onVolumeChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Danh sách chữ tối giản các ứng dụng được phép trong Whitelist + Trình duyệt Học tập
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            color = SurfaceDark
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "CÔNG CỤ ĐƯỢC PHÉP MỞ",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                if (state.studyBrowserEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                context.startActivity(Intent(context, StudyBrowserActivity::class.java))
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Language,
                                contentDescription = null,
                                tint = FocusEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Trình duyệt Học tập Nội bộ",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (whitelistedAppItems.isEmpty() && !state.studyBrowserEnabled) {
                    Text(
                        text = "Chế độ 0 ứng dụng • Hãy đặt điện thoại xuống và tập trung hoàn toàn.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    whitelistedAppItems.forEach { (pkg, label) ->
                        HorizontalDivider(color = BorderSubtle.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                                    if (launchIntent != null) {
                                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(launchIntent)
                                    } else {
                                        launchFeedback = "Không thể khởi chạy $label"
                                    }
                                }
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                launchFeedback?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = AlertCrimson)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Bộ đếm khích lệ phản xạ đã chặn & Lối thoát khẩn cấp 3 phút (ẩn nếu bật Tử Chiến)
        if (state.interceptedAttempts > 0) {
            Text(
                text = "Đã bảo vệ bạn khỏi ${state.interceptedAttempts} lần mở máy theo thói quen trong phiên này",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (state.hardcoreMode) {
            Text(
                text = "Chế độ Tử Chiến • Khoá tuyệt đối cho đến khi đồng hồ về 00:00",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else if (state.phase == SessionPhase.LOCKED_FOCUS) {
            TextButton(onClick = { showEmergencyChallenge = true }) {
                Text(
                    text = "Việc khẩn cấp thật sự? Xin mở tạm 3 phút",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }
    }

    // Ngăn kéo "Hộp cất ý nghĩ" (Quick Capture) 1 chạm
    if (showQuickCaptureSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickCaptureSheet = false },
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Hộp Cất Ý Nghĩ Nhanh",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Ghi nhanh việc vừa chợt nhớ ra để não yên tâm học tiếp. FocusLock sẽ nhắc lại ngay khi hết giờ!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = quickNoteText,
                    onValueChange = { quickNoteText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("VD: Nhắn lại cho nhóm trưởng lúc 21:30...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            val note = quickNoteText
                            if (note.isNotBlank()) {
                                scope.launch {
                                    FocusLockApp.instance.repository.addQuickCaptureNote(state.sessionId, note)
                                }
                                quickNoteText = ""
                                showQuickCaptureSheet = false
                            }
                        }
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showQuickCaptureSheet = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Đóng")
                    }
                    Button(
                        onClick = {
                            val note = quickNoteText
                            if (note.isNotBlank()) {
                                scope.launch {
                                    FocusLockApp.instance.repository.addQuickCaptureNote(state.sessionId, note)
                                }
                                quickNoteText = ""
                                showQuickCaptureSheet = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cất đi & Học tiếp")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showSafeSettingsSheet) {
        SafeQuickSettingsSheet(
            torchEnabled = torchOn,
            onToggleTorch = { target ->
                torchOn = TorchHelper.setTorch(context, target)
            },
            onDismiss = { showSafeSettingsSheet = false }
        )
    }

    if (showEmergencyChallenge) {
        EmergencyChallengeDialog(
            onDismiss = { showEmergencyChallenge = false },
            onUnlocked3Min = {
                showEmergencyChallenge = false
                FocusSessionService.activateEmergencyPass(context)
            }
        )
    }
}

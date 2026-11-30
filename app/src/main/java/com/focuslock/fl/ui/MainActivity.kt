package com.focuslock.fl.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.data.SessionMode
import com.focuslock.fl.data.WhitelistProfileEntity
import com.focuslock.fl.enforcement.FocusAccessibilityService
import com.focuslock.fl.enforcement.FocusSessionService
import com.focuslock.fl.ui.focusspace.FocusSpaceActivity
import com.focuslock.fl.ui.profiles.ProfilesScreen
import com.focuslock.fl.ui.review.ReviewAndStatsScreen
import com.focuslock.fl.ui.schedules.SchedulesScreen
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.BreakAmber
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.FocusLockTheme
import com.focuslock.fl.ui.theme.OledBlack
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val openReviewInitially = intent?.getBooleanExtra(EXTRA_OPEN_REVIEW, false) == true

        setContent {
            FocusLockTheme {
                val app = FocusLockApp.instance
                val sessionState by app.sessionStore.state.collectAsState()
                val profiles by app.repository.profilesFlow.collectAsState(initial = emptyList())

                var selectedTab by remember { mutableIntStateOf(if (openReviewInitially) 3 else 0) }

                // Xin quyền thông báo trên Android 13+ để hiển thị đồng hồ phiên học và nhắc lịch trước 5 phút
                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                // Tự động chuyển thẳng sang FocusSpaceActivity nếu đang trong pha khoá nghiêm ngặt
                LaunchedEffect(sessionState.isStrictBlockingNow) {
                    if (sessionState.isStrictBlockingNow) {
                        FocusSessionService.syncService(this@MainActivity)
                        startActivity(
                            Intent(this@MainActivity, FocusSpaceActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                        )
                        finish()
                    }
                }

                Scaffold(
                    containerColor = OledBlack,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceDark) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                label = { Text("Bắt đầu") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                label = { Text("Lịch tự động") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                                label = { Text("Whitelist") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Default.Assessment, contentDescription = null) },
                                label = { Text("Tổng kết") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Column(modifier = Modifier.padding(innerPadding)) {
                        if (sessionState.isCommitmentLocked && !sessionState.isStrictBlockingNow) {
                            // Đang trong giờ giải lao Pomodoro hoặc 3 phút khẩn cấp
                            Surface(
                                color = BreakAmber.copy(alpha = 0.16f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Phiên học đang tạm nghỉ/khẩn cấp • Sẽ tự khoá lại sau ${FocusSessionService.formatMmSs(sessionState.remainingPhaseSeconds)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BreakAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            startActivity(Intent(this@MainActivity, FocusSpaceActivity::class.java))
                                        }
                                    ) {
                                        Text("Mở FL")
                                    }
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> StartSessionDashboard(
                                profiles = profiles,
                                isCommitmentLocked = sessionState.isCommitmentLocked,
                                onJumpToPermissions = { selectedTab = 3 }
                            )
                            1 -> SchedulesScreen()
                            2 -> ProfilesScreen()
                            3 -> ReviewAndStatsScreen()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_REVIEW = "extra_open_post_session_review"
    }
}

@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class
)
@Composable
private fun StartSessionDashboard(
    profiles: List<WhitelistProfileEntity>,
    isCommitmentLocked: Boolean,
    onJumpToPermissions: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val accessibilityReady = remember { FocusAccessibilityService.isEnabled(context) }
    val overlayReady = remember { Settings.canDrawOverlays(context) }

    var usePomodoro by remember { mutableStateOf(false) }
    var selectedDurationMin by remember { mutableIntStateOf(45) }
    var customDurationText by remember { mutableStateOf("45") }

    var pomoFocusText by remember { mutableStateOf("50") }
    var pomoBreakText by remember { mutableStateOf("10") }
    var pomoCyclesText by remember { mutableStateOf("3") }

    var goalTitle by remember { mutableStateOf("") }
    var task1 by remember { mutableStateOf("") }
    var task2 by remember { mutableStateOf("") }
    var task3 by remember { mutableStateOf("") }

    var selectedProfileId by remember(profiles) {
        mutableLongStateOf(profiles.firstOrNull()?.id ?: 1L)
    }
    var hardcoreMode by remember { mutableStateOf(false) }

    val quickPresets = listOf(25, 45, 60, 90, 120, 180)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Đầu trang thương hiệu FL tối giản
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "FocusLock (FL)",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Khoá trọn vẹn xao nhãng • Giữ trọn vẹn sự chú ý",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        if (!accessibilityReady || !overlayReady) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BreakAmber, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = SurfaceDark
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = BreakAmber)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cần hoàn tất cấp quyền bảo vệ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Hãy bật Trợ năng, Hiển thị lớp phủ và Shizuku ở mục Tổng kết để khoá máy đạt hiệu lực tối đa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Button(onClick = onJumpToPermissions) {
                        Text("Cấp ngay")
                    }
                }
            }
        }

        // Chọn chế độ Khoá liền mạch hay Chu kỳ Pomodoro
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !usePomodoro,
                onClick = { usePomodoro = false },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text("Khoá Liền Mạch")
            }
            SegmentedButton(
                selected = usePomodoro,
                onClick = { usePomodoro = true },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text("Chu Kỳ Pomodoro")
            }
        }

        // Cấu hình Thời lượng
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
                if (!usePomodoro) {
                    Text("Chọn nhanh thời gian khoá", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickPresets.forEach { preset ->
                            FilterChip(
                                selected = selectedDurationMin == preset && customDurationText == preset.toString(),
                                onClick = {
                                    selectedDurationMin = preset
                                    customDurationText = preset.toString()
                                },
                                label = {
                                    Text(if (preset >= 60 && preset % 60 == 0) "${preset / 60} giờ" else "$preset phút")
                                }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customDurationText,
                        onValueChange = { raw ->
                            val clean = raw.filter(Char::isDigit).take(3)
                            customDurationText = clean
                            clean.toIntOrNull()?.let { selectedDurationMin = it }
                        },
                        label = { Text("Hoặc nhập số phút tuỳ ý (1 - 720)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "Chu kỳ Học – Nghỉ tự động khoá lại",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        "Hết giờ giải lao, máy sẽ tự động khoá chặt trở lại ngay lập tức để tránh trượt dài.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = pomoFocusText,
                            onValueChange = { pomoFocusText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Học (phút)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pomoBreakText,
                            onValueChange = { pomoBreakText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Nghỉ (phút)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pomoCyclesText,
                            onValueChange = { pomoCyclesText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Số hiệp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Mỏ neo Mục tiêu & 3 bước nhỏ (Micro-tasks)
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
                Text("Mỏ Neo Mục Tiêu Phiên Học", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                OutlinedTextField(
                    value = goalTitle,
                    onValueChange = { goalTitle = it },
                    label = { Text("Việc quan trọng nhất trong phiên này là gì?") },
                    placeholder = { Text("VD: Hoàn thành đề cương Chương 4") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = task1,
                    onValueChange = { task1 = it },
                    label = { Text("Bước nhỏ 1 (tuỳ chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = task2,
                    onValueChange = { task2 = it },
                    label = { Text("Bước nhỏ 2 (tuỳ chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = task3,
                    onValueChange = { task3 = it },
                    label = { Text("Bước nhỏ 3 (tuỳ chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Chọn Hồ sơ Whitelist & Chế độ Tử Chiến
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
                Text("Hồ sơ Whitelist sử dụng", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEach { profile ->
                        FilterChip(
                            selected = selectedProfileId == profile.id,
                            onClick = { selectedProfileId = profile.id },
                            label = { Text(profile.name) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Chế độ Tử Chiến (Không đường lui)",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (hardcoreMode) AlertCrimson else TextPrimary
                        )
                        Text(
                            if (hardcoreMode) {
                                "Đã bật • Tắt sạch cả Vé khẩn cấp 3 phút cho đến hết giờ!"
                            } else {
                                "Mặc định: Có Vé khẩn cấp mở tạm 3 phút (sau khi chờ 180s + gõ mã dài)."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(checked = hardcoreMode, onCheckedChange = { hardcoreMode = it })
                }
            }
        }

        Button(
            enabled = !isCommitmentLocked,
            onClick = {
                scope.launch {
                    val dur = (customDurationText.toIntOrNull() ?: selectedDurationMin).coerceIn(1, 720)
                    val focusMin = (pomoFocusText.toIntOrNull() ?: 50).coerceIn(5, 180)
                    val breakMin = (pomoBreakText.toIntOrNull() ?: 10).coerceIn(2, 60)
                    val cycles = (pomoCyclesText.toIntOrNull() ?: 3).coerceIn(1, 12)

                    FocusSessionService.startSession(
                        context = context,
                        mode = if (usePomodoro) SessionMode.POMODORO else SessionMode.QUICK,
                        durationMinutes = dur,
                        goalTitle = goalTitle,
                        microTasks = listOf(task1, task2, task3),
                        profileId = selectedProfileId,
                        hardcoreMode = hardcoreMode,
                        pomodoroCycles = cycles,
                        pomodoroFocusMin = focusMin,
                        pomodoroBreakMin = breakMin
                    )
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (hardcoreMode) AlertCrimson else FocusEmerald
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Text(
                text = if (hardcoreMode) "  KHOÁ TỬ CHIẾN NGAY" else "  BẮT ĐẦU KHOÁ TẬP TRUNG",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

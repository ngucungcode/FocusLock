package com.focuslock.fl.ui.emergency

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.focuslock.fl.enforcement.FocusSessionService
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.SurfaceElevated
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.random.Random

private object DisabledClipboardToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden
    override fun hide() = Unit
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) = Unit
}

private fun generateStrictChallengeCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789"
    return (1..8).joinToString("-") {
        buildString {
            repeat(4) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }
}

@Composable
fun EmergencyChallengeDialog(
    onDismiss: () -> Unit,
    onUnlocked3Min: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var waitRemainingSec by remember { mutableIntStateOf(180) }
    var resetNotice by remember { mutableStateOf<String?>(null) }
    val challengeTarget = remember { generateStrictChallengeCode() }
    var typedInput by remember { mutableStateOf("") }

    // Giữ màn hình sáng trong lúc đếm ngược chờ 180s
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Nếu tắt màn hình hoặc thoát ra ngoài trước khi chờ đủ 180s -> Reset lại về 180s!
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if ((event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) && waitRemainingSec > 0) {
                waitRemainingSec = 180
                typedInput = ""
                resetNotice = "Bạn vừa rời màn hình nên bộ đếm 180 giây đã đặt lại từ đầu."
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(waitRemainingSec) {
        if (waitRemainingSec > 0) {
            delay(1000L)
            waitRemainingSec -= 1
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = SurfaceDark
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Vé Khẩn Cấp Mở Tạm 3 Phút",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )

                Text(
                    text = "Cơ chế này không huỷ phiên học. Sau khi vượt qua rào cản bên dưới, máy chỉ mở tạm đúng 03:00 phút để bạn xử lý việc cấp bách rồi tự động khoá chặt trở lại.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                resetNotice?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertCrimson
                    )
                }

                if (waitRemainingSec > 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceElevated, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Bước 1/2 • Giữ màn hình sáng và chờ",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = FocusSessionService.formatMmSs(waitRemainingSec.toLong()),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = FontFamily.Monospace),
                            color = AlertCrimson
                        )
                        LinearProgressIndicator(
                            progress = { (180 - waitRemainingSec) / 180f },
                            modifier = Modifier.fillMaxWidth(),
                            color = AlertCrimson
                        )
                        Text(
                            text = "Nếu chỉ là cảm giác bồn chồn nhất thời, hãy bấm \"Quay lại học\" ngay bây giờ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceElevated, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Bước 2/2 • Gõ chính xác chuỗi xác nhận (không cho phép dán):",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = challengeTarget,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            color = FocusEmerald
                        )

                        CompositionLocalProvider(LocalTextToolbar provides DisabledClipboardToolbar) {
                            OutlinedTextField(
                                value = typedInput,
                                onValueChange = { candidate ->
                                    // Chặn dán từ thanh clipboard bàn phím (nhảy nhiều hơn 2 ký tự cùng lúc)
                                    if (candidate.length - typedInput.length <= 2) {
                                        typedInput = candidate
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = false,
                                placeholder = { Text("Gõ từng ký tự phân biệt hoa thường & dấu gạch ngang...") },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Ascii
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Quay lại học")
                    }

                    Button(
                        onClick = onUnlocked3Min,
                        enabled = waitRemainingSec <= 0 && typedInput == challengeTarget,
                        colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mở tạm 3 phút")
                    }
                }
            }
        }
    }
}

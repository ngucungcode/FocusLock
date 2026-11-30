package com.focuslock.fl.ui.profiles

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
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
import com.focuslock.fl.data.WhitelistProfileEntity
import com.focuslock.fl.domain.InstalledAppInfo
import com.focuslock.fl.domain.SystemAllowlistEvaluator
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.BorderSubtle
import com.focuslock.fl.ui.theme.FocusEmerald
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextMuted
import com.focuslock.fl.ui.theme.TextPrimary
import com.focuslock.fl.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen() {
    val context = LocalContext.current
    val app = FocusLockApp.instance
    val scope = rememberCoroutineScope()

    val profiles by app.repository.profilesFlow.collectAsState(initial = emptyList())
    val sessionState by app.sessionStore.state.collectAsState()

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var editingProfile by remember { mutableStateOf<WhitelistProfileEntity?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            SystemAllowlistEvaluator.querySelectableApps(context)
        }
    }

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
                Text("Hồ Sơ Whitelist", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Thiết lập từng nhóm ứng dụng & trang web học tập theo đúng mục đích.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            FilledTonalButton(
                enabled = !sessionState.isCommitmentLocked,
                onClick = {
                    editingProfile = WhitelistProfileEntity(
                        name = "",
                        allowedPackagesCsv = "",
                        allowedDomainsCsv = "vi.wikipedia.org,dictionary.cambridge.org",
                        enableStudyBrowser = true
                    )
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Tạo mới")
            }
        }

        feedbackBanner?.let { msg ->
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

        profiles.forEach { profile ->
            val pkgCount = profile.allowedPackagesSet().size
            val domainCount = profile.allowedDomainsSet().size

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "$pkgCount ứng dụng cho phép • " +
                                    if (profile.enableStudyBrowser) "Trình duyệt Học tập ($domainCount tên miền)" else "Tắt Trình duyệt web",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FocusEmerald
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        val lockMsg = app.repository.checkProfileEditLockReason(profile.id)
                                        if (lockMsg != null) {
                                            feedbackBanner = lockMsg
                                        } else {
                                            feedbackBanner = null
                                            editingProfile = profile
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa", tint = TextSecondary)
                            }
                            if (!profile.isDefault) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            app.repository.deleteProfileSafely(profile)
                                                .onFailure { feedbackBanner = it.message }
                                                .onSuccess { feedbackBanner = null }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Xoá", tint = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    editingProfile?.let { currentEditing ->
        ProfileEditorSheet(
            initial = currentEditing,
            installedApps = installedApps,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                scope.launch {
                    app.repository.saveProfileSafely(updated)
                        .onSuccess {
                            feedbackBanner = null
                            editingProfile = null
                        }
                        .onFailure { err ->
                            feedbackBanner = err.message
                        }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditorSheet(
    initial: WhitelistProfileEntity,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (WhitelistProfileEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var selectedPackages by remember { mutableStateOf(initial.allowedPackagesSet()) }
    var enableBrowser by remember { mutableStateOf(initial.enableStudyBrowser) }
    var domainsText by remember { mutableStateOf(initial.allowedDomainsCsv) }
    var appSearchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, appSearchQuery, selectedPackages) {
        val q = appSearchQuery.trim().lowercase()
        installedApps
            .filter { q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
            .sortedWith(compareByDescending<InstalledAppInfo> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial.id == 0L) "Tạo Hồ Sơ Whitelist Mới" else "Chỉnh Sửa Hồ Sơ Whitelist",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Tên hồ sơ (VD: Luyện đề Toán, Đọc tài liệu)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bật Trình duyệt Học tập Nội bộ", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Text("Chỉ mở các tên miền bên dưới, tự chặn sạch mạng xã hội", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Switch(checked = enableBrowser, onCheckedChange = { enableBrowser = it })
            }

            if (enableBrowser) {
                OutlinedTextField(
                    value = domainsText,
                    onValueChange = { domainsText = it },
                    label = { Text("Tên miền cho phép (cách nhau bằng dấu phẩy)") },
                    placeholder = { Text("vi.wikipedia.org, dictionary.cambridge.org") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = BorderSubtle)

            Text(
                text = "Chọn ứng dụng cho phép (${selectedPackages.size} đã chọn)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )

            OutlinedTextField(
                value = appSearchQuery,
                onValueChange = { appSearchQuery = it },
                placeholder = { Text("Tìm tên ứng dụng...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 250.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { appInfo ->
                    val checked = appInfo.packageName in selectedPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedPackages = if (checked) {
                                    selectedPackages - appInfo.packageName
                                } else {
                                    selectedPackages + appInfo.packageName
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedPackages = if (isChecked) {
                                    selectedPackages + appInfo.packageName
                                } else {
                                    selectedPackages - appInfo.packageName
                                }
                            }
                        )
                        Column {
                            Text(appInfo.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            Text(appInfo.packageName, style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        }
                    }
                }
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
                        val finalName = name.trim().ifEmpty { "Hồ sơ học tập" }
                        onSave(
                            initial.copy(
                                name = finalName,
                                allowedPackagesCsv = selectedPackages.joinToString(","),
                                allowedDomainsCsv = domainsText,
                                enableStudyBrowser = enableBrowser
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu hồ sơ")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

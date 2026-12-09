package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminConfig
import com.example.data.ThemePalette
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SmokeBorderMuted
import com.example.ui.theme.SmokeElevated
import com.example.ui.theme.SmokeSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.primaryAccent

@Composable
fun AdminPanelScreen(
    initialConfig: AdminConfig,
    initialGitHubToken: String,
    isSavingToCloud: Boolean,
    onSaveToCloud: (AdminConfig, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var githubRepoUrl by remember(initialConfig) { mutableStateOf(initialConfig.githubRepoUrl) }
    var serverUrl by remember(initialConfig) { mutableStateOf(initialConfig.serverUrl) }
    var appLink by remember(initialConfig) { mutableStateOf(initialConfig.appLink) }
    var apkDownloadLink by remember(initialConfig) { mutableStateOf(initialConfig.apkDownloadLink) }
    var portText by remember(initialConfig) { mutableStateOf(initialConfig.port.toString()) }
    var mainFileName by remember(initialConfig) { mutableStateOf(initialConfig.mainFileName) }

    var noticeEnabled by remember(initialConfig) { mutableStateOf(initialConfig.noticeEnabled) }
    var noticeTitle by remember(initialConfig) { mutableStateOf(initialConfig.noticeTitle) }
    var noticeMessage by remember(initialConfig) { mutableStateOf(initialConfig.noticeMessage) }
    var noticeButtonLink by remember(initialConfig) { mutableStateOf(initialConfig.noticeButtonLink) }

    var updateEnabled by remember(initialConfig) { mutableStateOf(initialConfig.updateEnabled) }
    var latestVersion by remember(initialConfig) { mutableStateOf(initialConfig.latestVersion) }
    var updateMessage by remember(initialConfig) { mutableStateOf(initialConfig.updateMessage) }

    var floatingDefault by remember(initialConfig) { mutableStateOf(initialConfig.floatingWindowDefault) }
    var appLogoUrl by remember(initialConfig) { mutableStateOf(initialConfig.appLogoUrl) }
    var appName by remember(initialConfig) { mutableStateOf(initialConfig.appName) }
    var themeColorKey by remember(initialConfig) { mutableStateOf(initialConfig.themeColorKey) }
    var adminPin by remember(initialConfig) { mutableStateOf(initialConfig.adminPin) }
    var githubToken by remember(initialGitHubToken) { mutableStateOf(initialGitHubToken) }

    val buildUpdatedConfig = {
        val parsedPort = (portText.toIntOrNull() ?: AdminConfig.DEFAULT_PORT).coerceIn(1, 65535)
        val resolvedServerUrl = serverUrl.trim().ifBlank {
            AdminConfig.buildServerUrlForPort(parsedPort)
        }
        AdminConfig(
            githubRepoUrl = githubRepoUrl,
            serverUrl = resolvedServerUrl,
            appLink = appLink,
            mainFileName = mainFileName,
            port = parsedPort,
            noticeEnabled = noticeEnabled,
            noticeTitle = noticeTitle,
            noticeMessage = noticeMessage,
            noticeButtonLink = noticeButtonLink,
            updateEnabled = updateEnabled,
            latestVersion = latestVersion,
            updateMessage = updateMessage,
            apkDownloadLink = apkDownloadLink,
            floatingWindowDefault = floatingDefault,
            appLogoUrl = appLogoUrl,
            appName = appName,
            themeColorKey = themeColorKey,
            adminPin = adminPin
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SmokeElevated)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }

                Text(
                    text = "ADMIN PANEL",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. LINK & PORT SETTINGS at top
                AdminSectionCard(title = "LINK & PORT SETTINGS", accent = NeonCyan) {
                    AdminTextField(
                        value = githubRepoUrl,
                        onValueChange = { githubRepoUrl = it },
                        label = "GitHub Repo Link",
                        placeholder = "https://github.com/IMSIF4T-ARCH/SIF4T-X-DIABLO",
                        tag = "admin_github_url_input"
                    )
                    AdminTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = "Server URL / Localhost Link",
                        placeholder = "http://127.0.0.1:8080",
                        tag = "admin_server_url_input"
                    )
                    AdminTextField(
                        value = appLink,
                        onValueChange = { appLink = it },
                        label = "App Link / Share Link",
                        placeholder = "https://sif4t-x-diablo.netlify.app",
                        tag = "admin_app_link_input"
                    )
                    AdminTextField(
                        value = apkDownloadLink,
                        onValueChange = { apkDownloadLink = it },
                        label = "Update Download Link",
                        placeholder = "https://.../app.apk",
                        tag = "admin_apk_link_input"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AdminTextField(
                            value = portText,
                            onValueChange = { raw ->
                                val digits = raw.filter { ch -> ch.isDigit() }.take(5)
                                portText = digits
                                if (digits.isNotBlank()) {
                                    val portVal = (digits.toIntOrNull() ?: AdminConfig.DEFAULT_PORT)
                                        .coerceIn(1, 65535)
                                    serverUrl = AdminConfig.buildServerUrlForPort(portVal)
                                }
                            },
                            label = "Port Number",
                            placeholder = "8080",
                            keyboardType = KeyboardType.Number,
                            tag = "admin_port_input"
                        )
                        val displayPort = portText.ifBlank { AdminConfig.DEFAULT_PORT.toString() }
                        Text(
                            text = "Server will run on: http://127.0.0.1:$displayPort",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonGreen,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    AdminTextField(
                        value = mainFileName,
                        onValueChange = { mainFileName = it },
                        label = "Main File Name",
                        placeholder = "main.py",
                        tag = "admin_main_file_input"
                    )
                }

                AdminSectionCard(title = "NOTICE DIALOG", accent = NeonPink) {
                    AdminSwitchRow(
                        label = "Enable Launch Notice",
                        checked = noticeEnabled,
                        onCheckedChange = { noticeEnabled = it },
                        tag = "admin_notice_switch"
                    )
                    AdminTextField(
                        value = noticeTitle,
                        onValueChange = { noticeTitle = it },
                        label = "Notice Title",
                        tag = "admin_notice_title_input"
                    )
                    AdminTextField(
                        value = noticeMessage,
                        onValueChange = { noticeMessage = it },
                        label = "Notice Message",
                        singleLine = false,
                        tag = "admin_notice_message_input"
                    )
                    AdminTextField(
                        value = noticeButtonLink,
                        onValueChange = { noticeButtonLink = it },
                        label = "Notice Button Link (Optional)",
                        placeholder = "https://...",
                        tag = "admin_notice_link_input"
                    )
                }

                AdminSectionCard(title = "UPDATE DIALOG", accent = NeonGreen) {
                    AdminSwitchRow(
                        label = "Enable Update Check",
                        checked = updateEnabled,
                        onCheckedChange = { updateEnabled = it },
                        tag = "admin_update_switch"
                    )
                    AdminTextField(
                        value = latestVersion,
                        onValueChange = { latestVersion = it },
                        label = "Latest Version",
                        placeholder = "v1.0",
                        tag = "admin_latest_version_input"
                    )
                    AdminTextField(
                        value = updateMessage,
                        onValueChange = { updateMessage = it },
                        label = "Update Message",
                        singleLine = false,
                        tag = "admin_update_message_input"
                    )
                }

                AdminSectionCard(title = "BRANDING, THEME & CLOUD AUTH", accent = NeonPurple) {
                    AdminSwitchRow(
                        label = "Floating Window Default ON",
                        checked = floatingDefault,
                        onCheckedChange = { floatingDefault = it },
                        tag = "admin_floating_default_switch"
                    )
                    AdminTextField(
                        value = appName,
                        onValueChange = { appName = it },
                        label = "App Name",
                        placeholder = "SIF4T X DIABLO",
                        tag = "admin_app_name_input"
                    )
                    AdminTextField(
                        value = appLogoUrl,
                        onValueChange = { appLogoUrl = it },
                        label = "App Logo URL (Optional)",
                        placeholder = "https://.../logo.png",
                        tag = "admin_logo_url_input"
                    )

                    Text(
                        text = "Theme Color",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePalette.entries.forEach { palette ->
                            val selected = themeColorKey == palette.key
                            val chipColor = palette.primaryAccent()
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) chipColor.copy(alpha = 0.2f) else SmokeElevated)
                                    .border(
                                        1.5.dp,
                                        if (selected) chipColor else SmokeBorderMuted,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { themeColorKey = palette.key }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = palette.label,
                                    color = if (selected) chipColor else TextSecondary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    AdminTextField(
                        value = adminPin,
                        onValueChange = { adminPin = it.filter { ch -> ch.isDigit() }.take(8) },
                        label = "Admin PIN (Default 121314)",
                        keyboardType = KeyboardType.NumberPassword,
                        isPassword = true,
                        tag = "admin_pin_change_input"
                    )

                    AdminTextField(
                        value = githubToken,
                        onValueChange = { githubToken = it },
                        label = "GitHub Token (For Cloud Save)",
                        placeholder = "ghp_...",
                        isPassword = true,
                        tag = "admin_github_token_input"
                    )
                }

                // Bottom [ SAVE TO CLOUD ] button
                Button(
                    onClick = { onSaveToCloud(buildUpdatedConfig(), githubToken) },
                    enabled = !isSavingToCloud,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = PureBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_save_to_cloud_button")
                ) {
                    if (isSavingToCloud) {
                        CircularProgressIndicator(
                            color = PureBlack,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("SAVING TO CLOUD...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SAVE TO CLOUD", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AdminSectionCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SmokeSurface)
            .border(
                1.dp,
                Brush.linearGradient(listOf(accent.copy(alpha = 0.7f), SmokeBorderMuted)),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontSize = 13.sp
        )
        content()
    }
}

@Composable
private fun AdminSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureBlack,
                checkedTrackColor = NeonGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SmokeElevated
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun AdminTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, color = TextSecondary.copy(alpha = 0.6f)) }
        } else null,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NeonCyan,
            unfocusedBorderColor = SmokeBorderMuted,
            focusedLabelColor = NeonCyan,
            unfocusedLabelColor = TextSecondary,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = NeonCyan
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}

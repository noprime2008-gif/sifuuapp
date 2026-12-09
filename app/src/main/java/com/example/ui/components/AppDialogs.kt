package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.AdminConfig
import com.example.runtime.RunnerUiState
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonRedActive
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SmokeBorderMuted
import com.example.ui.theme.SmokeSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminPinDialog(
    errorText: String?,
    onVerify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokeSurface)
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(NeonCyan, NeonPink)),
                    RoundedCornerShape(20.dp)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ADMIN ACCESS",
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan
            )
            Text(
                text = "Enter administrator PIN to configure runner settings.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(8) },
                label = { Text("PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                isError = errorText != null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = SmokeBorderMuted,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_pin_dialog_input")
            )
            if (errorText != null) {
                Text(
                    text = errorText,
                    color = NeonRedActive,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("CANCEL", color = TextSecondary)
                }
                Button(
                    onClick = { onVerify(pin) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = PureBlack),
                    modifier = Modifier.testTag("admin_pin_unlock_button")
                ) {
                    Text("UNLOCK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun NoticeDialog(
    title: String,
    message: String,
    buttonLink: String,
    onOpenLink: (String) -> Unit,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokeSurface)
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(NeonGreen, NeonCyan)),
                    RoundedCornerShape(20.dp)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title.ifBlank { "Notice" },
                style = MaterialTheme.typography.titleLarge,
                color = NeonGreen
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (buttonLink.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onOpenLink(buttonLink) },
                        border = BorderStroke(1.dp, NeonCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("OPEN LINK")
                    }
                }
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = PureBlack),
                    modifier = Modifier.testTag("notice_close_button")
                ) {
                    Text("CLOSE", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun UpdateDialog(
    latestVersion: String,
    message: String,
    apkLink: String,
    onUpdateClick: (String) -> Unit,
    onLaterClick: () -> Unit
) {
    Dialog(onDismissRequest = onLaterClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokeSurface)
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(NeonPink, NeonCyan)),
                    RoundedCornerShape(20.dp)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "UPDATE AVAILABLE (v$latestVersion)",
                style = MaterialTheme.typography.titleMedium,
                color = NeonPink
            )
            Text(
                text = message.ifBlank { "A newer version is ready to install." },
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onLaterClick,
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text("LATER", color = TextSecondary)
                }
                Button(
                    onClick = { onUpdateClick(apkLink) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = TextPrimary),
                    modifier = Modifier.testTag("update_now_button")
                ) {
                    Text("UPDATE", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SessionInfoDialog(
    config: AdminConfig,
    runnerState: RunnerUiState,
    isInstalled: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokeSurface)
                .border(1.5.dp, NeonCyan, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = config.appName,
                style = MaterialTheme.typography.titleLarge,
                color = NeonCyan
            )
            InfoRow("Version", "v${BuildConfig.VERSION_NAME}")
            InfoRow("Status", runnerState.status.label)
            InfoRow("Server URL", config.serverUrl)
            InfoRow("Target Port", config.port.toString())
            InfoRow("Entrypoint", config.mainFileName)
            InfoRow("Workspace", if (isInstalled) "Installed" else "Not Synced")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = PureBlack)
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun NoInternetBlockingDialog(
    onRetry: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokeSurface)
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(NeonRedActive, NeonPink)),
                    RoundedCornerShape(20.dp)
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "NO INTERNET",
                style = MaterialTheme.typography.titleLarge,
                color = NeonRedActive
            )
            Text(
                text = "No Internet - Please turn on internet",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = PureBlack
                    ),
                    modifier = Modifier.testTag("retry_internet_button")
                ) {
                    Text("RETRY", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
    }
}

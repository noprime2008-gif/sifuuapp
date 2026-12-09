package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.AdminConfig
import com.example.runtime.RunnerStatus
import com.example.runtime.RunnerUiState
import com.example.ui.theme.DotGreen
import com.example.ui.theme.DotRed
import com.example.ui.theme.DotYellow
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRedActive
import com.example.ui.theme.NeonRedDim
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SmokeElevated
import com.example.ui.theme.SmokeSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.headerGradientColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeaderCard(
    config: AdminConfig,
    isConnected: Boolean,
    runnerStatus: RunnerStatus,
    onLogoLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "rainbow_border")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rainbow_shift"
    )

    val rainbowBrush = Brush.linearGradient(
        colors = config.themePalette.headerGradientColors(),
        start = Offset(shift, 0f),
        end = Offset(shift + 500f, 320f)
    )

    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rainbowBrush)
            .padding(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(SmokeElevated, SmokeSurface)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Circular app logo avatar (5x long press opens Admin Panel login)
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(rainbowBrush)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(PureBlack)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLogoLongPress()
                        }
                    )
                    .testTag("header_logo"),
                contentAlignment = Alignment.Center
            ) {
                if (config.appLogoUrl.isNotBlank()) {
                    AsyncImage(
                        model = config.appLogoUrl,
                        contentDescription = "${config.appName} logo",
                        placeholder = painterResource(id = R.drawable.img_app_logo_custom),
                        error = painterResource(id = R.drawable.img_app_logo_custom),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_logo_custom),
                        contentDescription = "${config.appName} logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Center: Title + Green pill "● Connected"
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = config.appName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                StatusPill(
                    label = if (isConnected) "● Connected" else "● Offline",
                    accentColor = if (isConnected) NeonGreen else NeonRedActive
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: VIP badge circle + Blue pill "● Ready"
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(NeonGold, NeonPink, NeonPurple))
                        )
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(SmokeSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "VIP",
                        color = NeonGold,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                val readyText = when (runnerStatus) {
                    RunnerStatus.RUNNING -> "● Active"
                    RunnerStatus.INSTALLING -> "● Syncing"
                    RunnerStatus.STARTING -> "● Booting"
                    else -> "● Ready"
                }
                StatusPill(
                    label = readyText,
                    accentColor = if (runnerStatus == RunnerStatus.RUNNING) NeonGreen else NeonBlue
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    accentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
fun LiveConsoleCard(
    runnerState: RunnerUiState,
    configServerUrl: String,
    isInstalled: Boolean,
    onCopyClick: () -> Unit,
    onUserIconClick: () -> Unit,
    onOpenWebsiteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val consoleBorderBrush = Brush.linearGradient(
        colors = listOf(NeonCyan, NeonPink)
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(consoleBorderBrush)
            .padding(1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.5.dp))
                .background(SmokeSurface)
        ) {
            // Top bar: 3 dots (red, yellow, green), "LIVE CONSOLE", right side status, copy icon, user icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SmokeElevated)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(DotRed))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(DotYellow))
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(DotGreen))
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = "LIVE CONSOLE",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val badgeColor = when (runnerState.status) {
                    RunnerStatus.RUNNING -> NeonGreen
                    RunnerStatus.INSTALLING, RunnerStatus.STARTING -> NeonCyan
                    RunnerStatus.STOPPED -> NeonRedActive
                    RunnerStatus.IDLE -> TextSecondary
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = runnerState.status.label,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = onCopyClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .testTag("console_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy status or URL",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onUserIconClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .testTag("console_user_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Session info",
                        tint = NeonPink,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Console body: NEVER show terminal logs, pip logs, python errors, git logs.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureBlack.copy(alpha = 0.85f))
                    .padding(horizontal = 18.dp, vertical = 26.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                when (runnerState.status) {
                    RunnerStatus.INSTALLING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Installing... Please Wait",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonCyan,
                                fontSize = 15.sp
                            )
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = NeonCyan,
                                trackColor = SmokeElevated,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    RunnerStatus.STARTING -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Starting server...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonGreen,
                                fontSize = 15.sp
                            )
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = NeonGreen,
                                trackColor = SmokeElevated,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }

                    RunnerStatus.RUNNING -> {
                        val url = runnerState.localhostUrl?.takeIf { it.isNotBlank() } ?: configServerUrl
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Server Running at: $url",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonGreen,
                                fontSize = 14.sp
                            )

                            Button(
                                onClick = onOpenWebsiteClick,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan.copy(alpha = 0.16f),
                                    contentColor = NeonCyan
                                ),
                                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonPink))),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_website_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "OPEN WEBSITE",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    RunnerStatus.STOPPED -> {
                        Text(
                            text = "Stopped",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonRedActive,
                            fontSize = 15.sp
                        )
                    }

                    RunnerStatus.IDLE -> {
                        val readyText = runnerState.errorNotice
                            ?: if (isInstalled) "Terminal Ready - Tap START." else "Terminal Ready - Tap START."
                        Text(
                            text = readyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (runnerState.errorNotice != null) NeonRedActive else TextPrimary,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ControlButtonsSection(
    isInstalled: Boolean,
    runnerStatus: RunnerStatus,
    floatingEnabled: Boolean,
    onInstallOrPullClick: () -> Unit,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onRestartClick: () -> Unit,
    onFloatingToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBusy = runnerStatus == RunnerStatus.INSTALLING || runnerStatus == RunnerStatus.STARTING
    val isRunning = runnerStatus == RunnerStatus.RUNNING

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Install or Git Pull action button
        OutlinedButton(
            onClick = onInstallOrPullClick,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.5.dp,
                if (isInstalled) NeonPurple.copy(alpha = 0.8f) else NeonBlue
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isInstalled) NeonPurple.copy(alpha = 0.10f) else NeonBlue.copy(alpha = 0.14f),
                contentColor = if (isInstalled) NeonPurple else NeonBlue
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("install_button")
        ) {
            Icon(
                imageVector = if (isInstalled) Icons.Default.Sync else Icons.Default.CloudDownload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isInstalled) "UPDATE PROJECT (GIT PULL)" else "INSTALL",
                style = MaterialTheme.typography.labelLarge
            )
        }

        // 3 buttons in one row: [ ▶ START ] Green, [ ■ STOP ] Red dim, [ ⟳ RESTART ] Cyan
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onStartClick,
                enabled = !isBusy && !isRunning,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (!isRunning) NeonGreen else NeonGreen.copy(alpha = 0.35f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = NeonGreen.copy(alpha = 0.10f),
                    contentColor = NeonGreen,
                    disabledContentColor = NeonGreen.copy(alpha = 0.45f)
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("start_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "START",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onStopClick,
                enabled = isRunning || runnerStatus == RunnerStatus.STARTING,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (isRunning) NeonRedActive else NeonRedDim),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isRunning) NeonRedActive.copy(alpha = 0.12f) else NeonRedDim.copy(alpha = 0.12f),
                    contentColor = if (isRunning) NeonRedActive else NeonRedDim,
                    disabledContentColor = NeonRedDim
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("stop_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "STOP",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onRestartClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, NeonCyan),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = NeonCyan.copy(alpha = 0.10f),
                    contentColor = NeonCyan
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("restart_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "RESTART",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }

        // Below buttons: Floating Window ON/OFF switch + Text "Version v1.0"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SmokeSurface)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Switch(
                    checked = floatingEnabled,
                    onCheckedChange = onFloatingToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureBlack,
                        checkedTrackColor = NeonGreen,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SmokeElevated
                    ),
                    modifier = Modifier.testTag("floating_window_switch")
                )
                Text(
                    text = "Floating Window",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontSize = 14.sp
                )
            }

            Text(
                text = "Version v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}

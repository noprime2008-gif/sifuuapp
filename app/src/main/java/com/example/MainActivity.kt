package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppScreen
import com.example.ui.LaunchSyncState
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AdminPinDialog
import com.example.ui.components.ControlButtonsSection
import com.example.ui.components.HeaderCard
import com.example.ui.components.LiveConsoleCard
import com.example.ui.components.NoInternetBlockingDialog
import com.example.ui.components.NoticeDialog
import com.example.ui.components.SessionInfoDialog
import com.example.ui.components.UpdateDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.WebViewScreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PureBlack
import com.example.ui.theme.Sif4tDiabloTheme
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentExtras(intent)

        setContent {
            val adminConfig by viewModel.adminConfig.collectAsStateWithLifecycle()
            val runnerState by viewModel.runnerState.collectAsStateWithLifecycle()
            val launchSyncState by viewModel.launchSyncState.collectAsStateWithLifecycle()
            val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
            val isInstalled by viewModel.isProjectInstalled.collectAsStateWithLifecycle()
            val isConnected by viewModel.isNetworkConnected.collectAsStateWithLifecycle()
            val floatingEnabled by viewModel.floatingEnabled.collectAsStateWithLifecycle()
            val githubToken by viewModel.githubToken.collectAsStateWithLifecycle()
            val isSavingToCloud by viewModel.isSavingToCloud.collectAsStateWithLifecycle()
            val showPinDialog by viewModel.showPinDialog.collectAsStateWithLifecycle()
            val pinError by viewModel.pinError.collectAsStateWithLifecycle()
            val showSessionInfo by viewModel.showSessionInfoDialog.collectAsStateWithLifecycle()
            val showNotice by viewModel.showNoticeDialog.collectAsStateWithLifecycle()
            val showUpdate by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
            val reloadNonce by viewModel.webViewReloadNonce.collectAsStateWithLifecycle()

            val context = LocalContext.current

            val notificationPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* Foreground notification works gracefully even if denied */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.ToastMessage -> {
                            Toast.makeText(context, event.text, Toast.LENGTH_SHORT).show()
                        }
                        is UiEvent.RequestOverlayAndBatteryPermissions -> {
                            requestOverlayAndBatteryExemption()
                        }
                    }
                }
            }

            Sif4tDiabloTheme(palette = adminConfig.themePalette) {
                when (launchSyncState) {
                    LaunchSyncState.SYNCING -> {
                        SyncingConfigScreen()
                    }

                    LaunchSyncState.NO_INTERNET -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(PureBlack)
                        ) {
                            SmokeBackdrop()
                            NoInternetBlockingDialog(
                                onRetry = viewModel::syncCloudConfigOnLaunch
                            )
                        }
                    }

                    LaunchSyncState.READY -> {
                        when (currentScreen) {
                            AppScreen.DASHBOARD -> {
                                DashboardScreen(
                                    adminConfig = adminConfig,
                                    runnerState = runnerState,
                                    isInstalled = isInstalled,
                                    isConnected = isConnected,
                                    floatingEnabled = floatingEnabled,
                                    onLogoLongPress = viewModel::onLogoLongPressed,
                                    onCopyClick = {
                                        val textToCopy = runnerState.localhostUrl
                                            ?.takeIf { it.isNotBlank() }
                                            ?: adminConfig.serverUrl
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Localhost URL", textToCopy))
                                        Toast.makeText(context, "Copied: $textToCopy", Toast.LENGTH_SHORT).show()
                                    },
                                    onUserIconClick = { viewModel.toggleSessionInfoDialog(true) },
                                    onOpenWebsiteClick = viewModel::openWebsite,
                                    onInstallOrPullClick = viewModel::installOrPullProject,
                                    onStartClick = { viewModel.startServer(autoOpenWebView = true) },
                                    onStopClick = viewModel::stopServer,
                                    onRestartClick = viewModel::restartServer,
                                    onFloatingToggle = viewModel::setFloatingWindowEnabled
                                )
                            }

                            AppScreen.WEBVIEW -> {
                                WebViewScreen(
                                    localhostUrl = adminConfig.serverUrl.ifBlank {
                                        runnerState.localhostUrl.orEmpty()
                                    },
                                    runnerStatus = runnerState.status,
                                    reloadNonce = reloadNonce,
                                    onReloadClick = viewModel::reloadWebView,
                                    onStopClick = viewModel::stopServer,
                                    onRestartClick = viewModel::restartServer,
                                    onBackToConsole = viewModel::closeWebView
                                )
                            }

                            AppScreen.ADMIN_PANEL -> {
                                AdminPanelScreen(
                                    initialConfig = adminConfig,
                                    initialGitHubToken = githubToken,
                                    isSavingToCloud = isSavingToCloud,
                                    onSaveToCloud = viewModel::saveAdminConfigToCloud,
                                    onBack = viewModel::closeAdminPanel
                                )
                            }
                        }

                        if (showPinDialog) {
                            AdminPinDialog(
                                errorText = pinError,
                                onVerify = viewModel::submitAdminPin,
                                onDismiss = viewModel::dismissPinDialog
                            )
                        }

                        if (showSessionInfo) {
                            SessionInfoDialog(
                                config = adminConfig,
                                runnerState = runnerState,
                                isInstalled = isInstalled,
                                onDismiss = { viewModel.toggleSessionInfoDialog(false) }
                            )
                        }

                        if (showNotice) {
                            NoticeDialog(
                                title = adminConfig.noticeTitle,
                                message = adminConfig.noticeMessage,
                                buttonLink = adminConfig.noticeButtonLink,
                                onOpenLink = { url -> openExternalUrl(url) },
                                onClose = viewModel::dismissNoticeDialog
                            )
                        } else if (showUpdate) {
                            UpdateDialog(
                                latestVersion = adminConfig.latestVersion,
                                message = adminConfig.updateMessage,
                                apkLink = adminConfig.apkDownloadLink,
                                onUpdateClick = { url ->
                                    openExternalUrl(url)
                                    viewModel.dismissUpdateDialog()
                                },
                                onLaterClick = viewModel::dismissUpdateDialog
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshConnectivity()
        viewModel.syncFloatingServiceIfPermitted()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
            intent.removeExtra(EXTRA_AUTO_START)
            viewModel.handleFloatingAutoStart()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestOverlayAndBatteryExemption() {
        if (!Settings.canDrawOverlays(this)) {
            val overlayIntent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(overlayIntent) }
            Toast.makeText(this, "Grant 'Display over other apps' for Floating START", Toast.LENGTH_LONG).show()
            return
        }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            val batteryIntent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(batteryIntent) }
        }
    }

    private fun openExternalUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            Toast.makeText(this, "No link configured", Toast.LENGTH_SHORT).show()
            return
        }
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
        }.onFailure {
            Toast.makeText(this, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "extra_auto_start"
    }
}

@Composable
private fun SmokeBackdrop() {
    Image(
        painter = painterResource(id = R.drawable.img_smoke_bg_1796796980531),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .alpha(0.45f)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.55f),
                        Color.Black.copy(alpha = 0.25f),
                        Color.Black.copy(alpha = 0.85f)
                    )
                )
            )
    )
}

@Composable
private fun SyncingConfigScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
        contentAlignment = Alignment.Center
    ) {
        SmokeBackdrop()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                color = NeonCyan,
                strokeWidth = 3.dp,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Syncing Config...",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    adminConfig: com.example.data.AdminConfig,
    runnerState: com.example.runtime.RunnerUiState,
    isInstalled: Boolean,
    isConnected: Boolean,
    floatingEnabled: Boolean,
    onLogoLongPress: () -> Unit,
    onCopyClick: () -> Unit,
    onUserIconClick: () -> Unit,
    onOpenWebsiteClick: () -> Unit,
    onInstallOrPullClick: () -> Unit,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onRestartClick: () -> Unit,
    onFloatingToggle: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        SmokeBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderCard(
                config = adminConfig,
                isConnected = isConnected,
                runnerStatus = runnerState.status,
                onLogoLongPress = onLogoLongPress
            )

            LiveConsoleCard(
                runnerState = runnerState,
                configServerUrl = adminConfig.serverUrl,
                isInstalled = isInstalled,
                onCopyClick = onCopyClick,
                onUserIconClick = onUserIconClick,
                onOpenWebsiteClick = onOpenWebsiteClick
            )

            ControlButtonsSection(
                isInstalled = isInstalled,
                runnerStatus = runnerState.status,
                floatingEnabled = floatingEnabled,
                onInstallOrPullClick = onInstallOrPullClick,
                onStartClick = onStartClick,
                onStopClick = onStopClick,
                onRestartClick = onRestartClick,
                onFloatingToggle = onFloatingToggle
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

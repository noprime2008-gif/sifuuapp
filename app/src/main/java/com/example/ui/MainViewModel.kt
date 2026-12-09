package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AdminConfig
import com.example.data.AdminPrefsRepository
import com.example.data.CloudConfigManager
import com.example.data.CloudFetchResult
import com.example.data.CloudSaveResult
import com.example.runtime.GitHubRepoManager
import com.example.runtime.HiddenLogManager
import com.example.runtime.RunnerStatus
import com.example.runtime.RunnerUiState
import com.example.runtime.ServerStateHolder
import com.example.runtime.SyncResult
import com.example.service.FloatingOverlayService
import com.example.service.RunnerForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppScreen {
    DASHBOARD,
    WEBVIEW,
    ADMIN_PANEL
}

enum class LaunchSyncState {
    SYNCING,
    NO_INTERNET,
    READY
}

sealed class UiEvent {
    data class ToastMessage(val text: String) : UiEvent()
    data object RequestOverlayAndBatteryPermissions : UiEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefsRepo = AdminPrefsRepository(appContext)
    private val logManager = HiddenLogManager(appContext)
    private val repoManager = GitHubRepoManager(appContext, prefsRepo, logManager)
    private val cloudConfigManager = CloudConfigManager(logManager)

    val adminConfig: StateFlow<AdminConfig> = prefsRepo.config
    val runnerState: StateFlow<RunnerUiState> = ServerStateHolder.state

    private val _launchSyncState = MutableStateFlow(LaunchSyncState.SYNCING)
    val launchSyncState: StateFlow<LaunchSyncState> = _launchSyncState.asStateFlow()

    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _isProjectInstalled = MutableStateFlow(prefsRepo.isProjectInstalled(appContext))
    val isProjectInstalled: StateFlow<Boolean> = _isProjectInstalled.asStateFlow()

    private val _isNetworkConnected = MutableStateFlow(checkNetworkConnected())
    val isNetworkConnected: StateFlow<Boolean> = _isNetworkConnected.asStateFlow()

    private val _floatingEnabled = MutableStateFlow(prefsRepo.isFloatingWindowEnabled())
    val floatingEnabled: StateFlow<Boolean> = _floatingEnabled.asStateFlow()

    private val _githubToken = MutableStateFlow(prefsRepo.getGitHubToken())
    val githubToken: StateFlow<String> = _githubToken.asStateFlow()

    private val _isSavingToCloud = MutableStateFlow(false)
    val isSavingToCloud: StateFlow<Boolean> = _isSavingToCloud.asStateFlow()

    private val _showPinDialog = MutableStateFlow(false)
    val showPinDialog: StateFlow<Boolean> = _showPinDialog.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _showSessionInfoDialog = MutableStateFlow(false)
    val showSessionInfoDialog: StateFlow<Boolean> = _showSessionInfoDialog.asStateFlow()

    private val _showNoticeDialog = MutableStateFlow(false)
    val showNoticeDialog: StateFlow<Boolean> = _showNoticeDialog.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _webViewReloadNonce = MutableStateFlow(0)
    val webViewReloadNonce: StateFlow<Int> = _webViewReloadNonce.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var logoPressCount = 0
    private var logoResetJob: Job? = null
    private var hasCheckedStartupDialogs = false
    private var pendingAutoOpenWebView = false

    init {
        viewModelScope.launch {
            ServerStateHolder.state.collect { state ->
                if (state.status == RunnerStatus.RUNNING && pendingAutoOpenWebView) {
                    pendingAutoOpenWebView = false
                    _currentScreen.value = AppScreen.WEBVIEW
                }
            }
        }
        syncCloudConfigOnLaunch()
    }

    fun syncCloudConfigOnLaunch() {
        viewModelScope.launch {
            _launchSyncState.value = LaunchSyncState.SYNCING
            val connected = checkNetworkConnected()
            _isNetworkConnected.value = connected
            if (!connected) {
                _launchSyncState.value = LaunchSyncState.NO_INTERNET
                return@launch
            }

            when (val result = cloudConfigManager.fetchConfig(prefsRepo.getCurrentConfig())) {
                is CloudFetchResult.Success -> {
                    prefsRepo.saveConfig(result.config)
                    prefsRepo.markCloudConfigCached()
                    _floatingEnabled.value = prefsRepo.isFloatingWindowEnabled()
                    _launchSyncState.value = LaunchSyncState.READY
                    syncFloatingServiceIfPermitted()
                    checkStartupDialogs()
                }
                is CloudFetchResult.Failed -> {
                    _floatingEnabled.value = prefsRepo.isFloatingWindowEnabled()
                    _launchSyncState.value = LaunchSyncState.READY
                    syncFloatingServiceIfPermitted()
                    _events.emit(UiEvent.ToastMessage("Using Old Config"))
                    checkStartupDialogs()
                }
            }
        }
    }

    fun refreshConnectivity() {
        _isNetworkConnected.value = checkNetworkConnected()
        _isProjectInstalled.value = prefsRepo.isProjectInstalled(appContext)
    }

    private fun checkStartupDialogs() {
        if (hasCheckedStartupDialogs) return
        hasCheckedStartupDialogs = true
        val cfg = prefsRepo.getCurrentConfig()
        if (cfg.noticeEnabled) {
            _showNoticeDialog.value = true
        } else if (shouldShowUpdateDialog(cfg)) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissNoticeDialog() {
        _showNoticeDialog.value = false
        val cfg = prefsRepo.getCurrentConfig()
        if (shouldShowUpdateDialog(cfg)) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    private fun shouldShowUpdateDialog(cfg: AdminConfig): Boolean {
        return cfg.updateEnabled && isNewerVersion(cfg.latestVersion, BuildConfig.VERSION_NAME)
    }

    fun onLogoLongPressed() {
        logoPressCount++
        logoResetJob?.cancel()
        if (logoPressCount >= 5) {
            logoPressCount = 0
            _pinError.value = null
            _showPinDialog.value = true
        } else {
            logoResetJob = viewModelScope.launch {
                delay(6000L)
                logoPressCount = 0
            }
        }
    }

    fun dismissPinDialog() {
        _showPinDialog.value = false
        _pinError.value = null
    }

    fun submitAdminPin(pin: String) {
        if (prefsRepo.verifyPin(pin)) {
            _showPinDialog.value = false
            _pinError.value = null
            _currentScreen.value = AppScreen.ADMIN_PANEL
        } else {
            _pinError.value = "Invalid PIN"
        }
    }

    fun closeAdminPanel() {
        _currentScreen.value = AppScreen.DASHBOARD
    }

    fun saveAdminConfigToCloud(newConfig: AdminConfig, tokenInput: String) {
        if (_isSavingToCloud.value) return
        viewModelScope.launch {
            _isSavingToCloud.value = true
            prefsRepo.saveGitHubToken(tokenInput)
            _githubToken.value = tokenInput.trim()

            // Always update local cache fallback immediately
            prefsRepo.saveConfig(newConfig)
            prefsRepo.markCloudConfigCached()
            _floatingEnabled.value = prefsRepo.isFloatingWindowEnabled()

            when (val res = cloudConfigManager.saveConfigToGitHub(newConfig, tokenInput)) {
                is CloudSaveResult.Success -> {
                    _isSavingToCloud.value = false
                    _events.emit(UiEvent.ToastMessage("Saved - All phones will get update on next launch"))
                    _currentScreen.value = AppScreen.DASHBOARD
                }
                is CloudSaveResult.Error -> {
                    _isSavingToCloud.value = false
                    _events.emit(UiEvent.ToastMessage(res.reason))
                }
            }
        }
    }

    fun toggleSessionInfoDialog(show: Boolean) {
        _showSessionInfoDialog.value = show
    }

    fun installOrPullProject() {
        if (runnerState.value.status == RunnerStatus.INSTALLING) return
        val repoUrl = adminConfig.value.githubRepoUrl.trim()
        if (repoUrl.isBlank()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ToastMessage("Set GitHub Repo URL in Admin Panel (long-press logo 5x)"))
            }
            return
        }

        viewModelScope.launch {
            ServerStateHolder.setInstalling()
            when (val res = repoManager.installOrUpdate(repoUrl)) {
                is SyncResult.Success -> {
                    _isProjectInstalled.value = prefsRepo.isProjectInstalled(appContext)
                    ServerStateHolder.setIdle()
                    _events.emit(UiEvent.ToastMessage("Project ${res.message}"))
                }
                is SyncResult.Error -> {
                    _isProjectInstalled.value = prefsRepo.isProjectInstalled(appContext)
                    ServerStateHolder.setIdle(res.reason)
                    _events.emit(UiEvent.ToastMessage(res.reason))
                }
            }
        }
    }

    fun startServer(autoOpenWebView: Boolean = true) {
        if (runnerState.value.status == RunnerStatus.INSTALLING) return
        viewModelScope.launch {
            val cfg = adminConfig.value
            if (!prefsRepo.isProjectInstalled(appContext) && cfg.githubRepoUrl.isNotBlank()) {
                ServerStateHolder.setInstalling()
                val syncResult = repoManager.installOrUpdate(cfg.githubRepoUrl)
                _isProjectInstalled.value = prefsRepo.isProjectInstalled(appContext)
                if (syncResult is SyncResult.Error) {
                    ServerStateHolder.setIdle(syncResult.reason)
                    _events.emit(UiEvent.ToastMessage(syncResult.reason))
                    return@launch
                }
            }

            pendingAutoOpenWebView = autoOpenWebView
            val intent = Intent(appContext, RunnerForegroundService::class.java).apply {
                action = RunnerForegroundService.ACTION_START
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun stopServer() {
        pendingAutoOpenWebView = false
        val intent = Intent(appContext, RunnerForegroundService::class.java).apply {
            action = RunnerForegroundService.ACTION_STOP
        }
        appContext.startService(intent)
        if (_currentScreen.value == AppScreen.WEBVIEW) {
            _currentScreen.value = AppScreen.DASHBOARD
        }
    }

    fun restartServer() {
        if (runnerState.value.status == RunnerStatus.INSTALLING) return
        pendingAutoOpenWebView = true
        val intent = Intent(appContext, RunnerForegroundService::class.java).apply {
            action = RunnerForegroundService.ACTION_RESTART
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun openWebsite() {
        if (runnerState.value.status == RunnerStatus.RUNNING) {
            _currentScreen.value = AppScreen.WEBVIEW
        }
    }

    fun closeWebView() {
        _currentScreen.value = AppScreen.DASHBOARD
    }

    fun reloadWebView() {
        _webViewReloadNonce.value += 1
    }

    fun handleFloatingAutoStart() {
        if (_launchSyncState.value != LaunchSyncState.READY) return
        if (runnerState.value.status != RunnerStatus.RUNNING &&
            runnerState.value.status != RunnerStatus.STARTING &&
            runnerState.value.status != RunnerStatus.INSTALLING
        ) {
            startServer(autoOpenWebView = true)
        } else if (runnerState.value.status == RunnerStatus.RUNNING) {
            _currentScreen.value = AppScreen.WEBVIEW
        }
    }

    fun setFloatingWindowEnabled(enabled: Boolean) {
        if (enabled) {
            if (!Settings.canDrawOverlays(appContext)) {
                _floatingEnabled.value = false
                prefsRepo.setFloatingWindowEnabled(false)
                viewModelScope.launch {
                    _events.emit(UiEvent.RequestOverlayAndBatteryPermissions)
                }
                return
            }
            _floatingEnabled.value = true
            prefsRepo.setFloatingWindowEnabled(true)
            val showIntent = Intent(appContext, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_SHOW
            }
            appContext.startService(showIntent)
            viewModelScope.launch {
                _events.emit(UiEvent.RequestOverlayAndBatteryPermissions)
            }
        } else {
            _floatingEnabled.value = false
            prefsRepo.setFloatingWindowEnabled(false)
            val hideIntent = Intent(appContext, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_HIDE
            }
            appContext.startService(hideIntent)
        }
    }

    fun syncFloatingServiceIfPermitted() {
        val enabled = prefsRepo.isFloatingWindowEnabled()
        if (enabled && Settings.canDrawOverlays(appContext)) {
            _floatingEnabled.value = true
            val showIntent = Intent(appContext, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_SHOW
            }
            appContext.startService(showIntent)
        } else if (enabled && !Settings.canDrawOverlays(appContext)) {
            _floatingEnabled.value = false
        }
    }

    private fun checkNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        fun isNewerVersion(remote: String, local: String): Boolean {
            val remoteParts = remote.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val localParts = local.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
            return false
        }
    }
}

package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdminPrefsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<AdminConfig> = _config.asStateFlow()

    fun getCurrentConfig(): AdminConfig = _config.value

    private fun loadConfig(): AdminConfig {
        if (!prefs.getBoolean(KEY_PIN_MIGRATED_121314, false)) {
            val existingPin = prefs.getString(KEY_ADMIN_PIN, null)
            val editor = prefs.edit().putBoolean(KEY_PIN_MIGRATED_121314, true)
            if (existingPin == "1122") {
                editor.putString(KEY_ADMIN_PIN, AdminConfig.DEFAULT_PIN)
            }
            editor.apply()
        }
        val storedPort = prefs.getInt(KEY_PORT, AdminConfig.DEFAULT_PORT).coerceIn(1, 65535)
        val storedServerUrl = prefs.getString(KEY_SERVER_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: AdminConfig.buildServerUrlForPort(storedPort)

        return AdminConfig(
            githubRepoUrl = prefs.getString(KEY_GITHUB_URL, AdminConfig.DEFAULT_GITHUB_URL)
                ?: AdminConfig.DEFAULT_GITHUB_URL,
            serverUrl = storedServerUrl,
            appLink = prefs.getString(KEY_APP_LINK, AdminConfig.DEFAULT_APP_LINK)
                ?: AdminConfig.DEFAULT_APP_LINK,
            mainFileName = (prefs.getString(KEY_MAIN_FILE, AdminConfig.DEFAULT_MAIN_FILE)
                ?: AdminConfig.DEFAULT_MAIN_FILE).ifBlank { AdminConfig.DEFAULT_MAIN_FILE },
            port = storedPort,
            noticeEnabled = prefs.getBoolean(KEY_NOTICE_ENABLED, true),
            noticeTitle = prefs.getString(KEY_NOTICE_TITLE, "Notice") ?: "Notice",
            noticeMessage = prefs.getString(KEY_NOTICE_MESSAGE, "") ?: "",
            noticeButtonLink = prefs.getString(KEY_NOTICE_LINK, "") ?: "",
            updateEnabled = prefs.getBoolean(KEY_UPDATE_ENABLED, false),
            latestVersion = prefs.getString(KEY_LATEST_VERSION, "v1.0") ?: "v1.0",
            updateMessage = prefs.getString(
                KEY_UPDATE_MESSAGE,
                "A new update is available. Tap UPDATE to download the latest APK."
            ) ?: "",
            apkDownloadLink = prefs.getString(KEY_APK_LINK, "") ?: "",
            floatingWindowDefault = prefs.getBoolean(KEY_FLOATING_DEFAULT, false),
            appLogoUrl = prefs.getString(KEY_APP_LOGO_URL, "") ?: "",
            appName = (prefs.getString(KEY_APP_NAME, "SIF4T X DIABLO") ?: "SIF4T X DIABLO")
                .ifBlank { "SIF4T X DIABLO" },
            themeColorKey = prefs.getString(KEY_THEME_COLOR, ThemePalette.RAINBOW.key)
                ?: ThemePalette.RAINBOW.key,
            adminPin = (prefs.getString(KEY_ADMIN_PIN, AdminConfig.DEFAULT_PIN)
                ?: AdminConfig.DEFAULT_PIN).ifBlank { AdminConfig.DEFAULT_PIN }
        )
    }

    fun saveConfig(newConfig: AdminConfig) {
        val sanitizedPort = newConfig.port.coerceIn(1, 65535)
        val sanitizedMain = newConfig.mainFileName.trim().ifBlank { AdminConfig.DEFAULT_MAIN_FILE }
        val sanitizedServerUrl = newConfig.serverUrl.trim().ifBlank {
            AdminConfig.buildServerUrlForPort(sanitizedPort)
        }
        val sanitizedName = newConfig.appName.trim().ifBlank { "SIF4T X DIABLO" }
        val sanitizedPin = newConfig.adminPin.trim().ifBlank { AdminConfig.DEFAULT_PIN }

        val normalized = newConfig.copy(
            githubRepoUrl = newConfig.githubRepoUrl.trim(),
            serverUrl = sanitizedServerUrl,
            appLink = newConfig.appLink.trim(),
            mainFileName = sanitizedMain,
            port = sanitizedPort,
            noticeTitle = newConfig.noticeTitle.trim(),
            noticeMessage = newConfig.noticeMessage.trim(),
            noticeButtonLink = newConfig.noticeButtonLink.trim(),
            latestVersion = newConfig.latestVersion.trim().ifBlank { "v1.0" },
            updateMessage = newConfig.updateMessage.trim(),
            apkDownloadLink = newConfig.apkDownloadLink.trim(),
            appLogoUrl = newConfig.appLogoUrl.trim(),
            appName = sanitizedName,
            adminPin = sanitizedPin
        )

        prefs.edit()
            .putString(KEY_GITHUB_URL, normalized.githubRepoUrl)
            .putString(KEY_SERVER_URL, normalized.serverUrl)
            .putString(KEY_APP_LINK, normalized.appLink)
            .putString(KEY_MAIN_FILE, normalized.mainFileName)
            .putInt(KEY_PORT, normalized.port)
            .putBoolean(KEY_NOTICE_ENABLED, normalized.noticeEnabled)
            .putString(KEY_NOTICE_TITLE, normalized.noticeTitle)
            .putString(KEY_NOTICE_MESSAGE, normalized.noticeMessage)
            .putString(KEY_NOTICE_LINK, normalized.noticeButtonLink)
            .putBoolean(KEY_UPDATE_ENABLED, normalized.updateEnabled)
            .putString(KEY_LATEST_VERSION, normalized.latestVersion)
            .putString(KEY_UPDATE_MESSAGE, normalized.updateMessage)
            .putString(KEY_APK_LINK, normalized.apkDownloadLink)
            .putBoolean(KEY_FLOATING_DEFAULT, normalized.floatingWindowDefault)
            .putString(KEY_APP_LOGO_URL, normalized.appLogoUrl)
            .putString(KEY_APP_NAME, normalized.appName)
            .putString(KEY_THEME_COLOR, normalized.themeColorKey)
            .putString(KEY_ADMIN_PIN, normalized.adminPin)
            .apply()

        _config.value = normalized
    }

    fun getGitHubToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "") ?: ""

    fun saveGitHubToken(token: String) {
        prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).apply()
    }

    fun hasCachedCloudConfig(): Boolean = prefs.getBoolean(KEY_CLOUD_CACHED, false)

    fun markCloudConfigCached() {
        prefs.edit().putBoolean(KEY_CLOUD_CACHED, true).apply()
    }

    fun verifyPin(enteredPin: String): Boolean {
        return enteredPin.trim() == _config.value.adminPin
    }

    fun isFloatingWindowEnabled(): Boolean {
        return if (prefs.contains(KEY_FLOATING_USER_STATE)) {
            prefs.getBoolean(KEY_FLOATING_USER_STATE, _config.value.floatingWindowDefault)
        } else {
            _config.value.floatingWindowDefault
        }
    }

    fun setFloatingWindowEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_USER_STATE, enabled).apply()
    }

    fun isProjectInstalled(context: Context): Boolean {
        val workspaceDir = java.io.File(context.filesDir, WORKSPACE_DIR)
        return prefs.getBoolean(KEY_PROJECT_INSTALLED, false) && workspaceDir.exists() &&
            (workspaceDir.listFiles()?.isNotEmpty() == true)
    }

    fun markProjectInstalled(commitSha: String, repoUrl: String) {
        prefs.edit()
            .putBoolean(KEY_PROJECT_INSTALLED, true)
            .putString(KEY_INSTALLED_COMMIT, commitSha)
            .putString(KEY_INSTALLED_REPO_URL, repoUrl)
            .apply()
    }

    fun getInstalledCommitSha(): String = prefs.getString(KEY_INSTALLED_COMMIT, "") ?: ""

    fun getInstalledRepoUrl(): String = prefs.getString(KEY_INSTALLED_REPO_URL, "") ?: ""

    fun setServerDesiredRunning(running: Boolean) {
        prefs.edit().putBoolean(KEY_SERVER_DESIRED_RUNNING, running).apply()
    }

    fun isServerDesiredRunning(): Boolean = prefs.getBoolean(KEY_SERVER_DESIRED_RUNNING, false)

    companion object {
        private const val PREFS_NAME = "sif4t_diablo_admin_prefs"
        const val WORKSPACE_DIR = "workspace"

        private const val KEY_GITHUB_URL = "github_repo_url"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_APP_LINK = "app_link"
        private const val KEY_MAIN_FILE = "main_file_name"
        private const val KEY_PORT = "server_port"
        private const val KEY_NOTICE_ENABLED = "notice_enabled"
        private const val KEY_NOTICE_TITLE = "notice_title"
        private const val KEY_NOTICE_MESSAGE = "notice_message"
        private const val KEY_NOTICE_LINK = "notice_button_link"
        private const val KEY_UPDATE_ENABLED = "update_enabled"
        private const val KEY_LATEST_VERSION = "latest_version"
        private const val KEY_UPDATE_MESSAGE = "update_message"
        private const val KEY_APK_LINK = "apk_download_link"
        private const val KEY_FLOATING_DEFAULT = "floating_window_default"
        private const val KEY_FLOATING_USER_STATE = "floating_window_user_state"
        private const val KEY_APP_LOGO_URL = "app_logo_url"
        private const val KEY_APP_NAME = "app_name"
        private const val KEY_THEME_COLOR = "theme_color_key"
        private const val KEY_ADMIN_PIN = "admin_pin"
        private const val KEY_PIN_MIGRATED_121314 = "pin_migrated_121314"
        private const val KEY_GITHUB_TOKEN = "github_cloud_token"
        private const val KEY_CLOUD_CACHED = "cloud_config_cached"
        private const val KEY_PROJECT_INSTALLED = "project_installed"
        private const val KEY_INSTALLED_COMMIT = "installed_commit"
        private const val KEY_INSTALLED_REPO_URL = "installed_repo_url"
        private const val KEY_SERVER_DESIRED_RUNNING = "server_desired_running"
    }
}

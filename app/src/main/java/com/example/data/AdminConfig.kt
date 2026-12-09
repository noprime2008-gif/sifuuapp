package com.example.data

enum class ThemePalette(val key: String, val label: String) {
    RAINBOW("RAINBOW", "Neon Rainbow"),
    CYAN("CYAN", "Cyber Cyan"),
    GREEN("GREEN", "Toxic Green"),
    CRIMSON("CRIMSON", "Crimson Neon"),
    PURPLE("PURPLE", "Electric Violet");

    companion object {
        fun fromKey(key: String?): ThemePalette {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RAINBOW
        }
    }
}

data class AdminConfig(
    val githubRepoUrl: String = DEFAULT_GITHUB_URL,
    val serverUrl: String = DEFAULT_SERVER_URL,
    val appLink: String = DEFAULT_APP_LINK,
    val mainFileName: String = DEFAULT_MAIN_FILE,
    val port: Int = DEFAULT_PORT,
    val noticeEnabled: Boolean = false,
    val noticeTitle: String = "Notice",
    val noticeMessage: String = "",
    val noticeButtonLink: String = "",
    val updateEnabled: Boolean = false,
    val latestVersion: String = "v1.0",
    val updateMessage: String = "A new update is available. Tap UPDATE to download the latest APK.",
    val apkDownloadLink: String = "",
    val floatingWindowDefault: Boolean = false,
    val appLogoUrl: String = "",
    val appName: String = "SIF4T X DIABLO",
    val themeColorKey: String = ThemePalette.RAINBOW.key
) {
    val themePalette: ThemePalette
        get() = ThemePalette.fromKey(themeColorKey)

    companion object {
        const val DEFAULT_GITHUB_URL = "https://github.com/noprime2008-gif/sifuuapp.git"
        const val DEFAULT_PORT = 8080
        const val DEFAULT_SERVER_URL = "http://127.0.0.1:$DEFAULT_PORT"
        const val DEFAULT_APP_LINK = "https://sif4t-x-diablo.netlify.app"
        const val DEFAULT_MAIN_FILE = "main.py"

        const val FIREBASE_CONFIG_PATH = "sif4t_config"
        const val DEFAULT_RTDB_URL =
            "https://gen-lang-client-0250337593-default-rtdb.firebaseio.com"

        fun buildServerUrlForPort(port: Int): String = "http://127.0.0.1:$port"
    }
}

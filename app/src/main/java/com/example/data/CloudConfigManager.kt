package com.example.data

import android.util.Base64
import com.example.runtime.HiddenLogManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

sealed class CloudFetchResult {
    data class Success(val config: AdminConfig) : CloudFetchResult()
    data class Failed(val reason: String) : CloudFetchResult()
}

sealed class CloudSaveResult {
    data object Success : CloudSaveResult()
    data class Error(val reason: String) : CloudSaveResult()
}

class CloudConfigManager(
    private val logManager: HiddenLogManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchConfig(currentCached: AdminConfig): CloudFetchResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val cacheBustUrl = "${AdminConfig.CLOUD_CONFIG_RAW_URL}?t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(cacheBustUrl)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .header("Pragma", "no-cache")
                .header("User-Agent", "SIF4T-X-DIABLO-App")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    logManager.log("CLOUD", "Fetch config HTTP ${response.code}")
                    return@withContext CloudFetchResult.Failed("HTTP ${response.code}")
                }
                val rawBody = response.body?.string().orEmpty()
                if (rawBody.isBlank()) {
                    logManager.log("CLOUD", "Fetch config returned empty body")
                    return@withContext CloudFetchResult.Failed("Empty response")
                }

                val parsed = parseCloudJson(rawBody, currentCached)
                logManager.log("CLOUD", "Fetched config.json successfully (port=${parsed.port}, server_url=${parsed.serverUrl})")
                CloudFetchResult.Success(parsed)
            }
        } catch (e: Exception) {
            logManager.log("CLOUD", "Fetch config failed: ${e.javaClass.simpleName}: ${e.message}")
            CloudFetchResult.Failed(e.message ?: "Network error")
        }
    }

    suspend fun saveConfigToGitHub(
        config: AdminConfig,
        githubToken: String
    ): CloudSaveResult = withContext(Dispatchers.IO) {
        val token = githubToken.trim()
        if (token.isBlank()) {
            return@withContext CloudSaveResult.Error("GitHub Token required to save config.json to Cloud.")
        }

        return@withContext try {
            val existingSha = fetchExistingFileSha(token)
            val jsonContent = toCloudJsonString(config)
            val encodedContent = Base64.encodeToString(
                jsonContent.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )

            val payload = JSONObject().apply {
                put("message", "Update config.json via SIF4T X DIABLO Admin")
                put("content", encodedContent)
                put("branch", "main")
                if (!existingSha.isNullOrBlank()) {
                    put("sha", existingSha)
                }
            }

            val req = Request.Builder()
                .url(AdminConfig.CLOUD_CONFIG_API_URL)
                .put(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "SIF4T-X-DIABLO-Admin")
                .build()

            client.newCall(req).execute().use { response ->
                if (response.isSuccessful) {
                    logManager.log("CLOUD", "Saved config.json to GitHub Cloud (HTTP ${response.code})")
                    CloudSaveResult.Success
                } else {
                    val errBody = response.body?.string().orEmpty()
                    logManager.log("CLOUD", "GitHub save failed HTTP ${response.code}: $errBody")
                    val msg = runCatching { JSONObject(errBody).optString("message", "") }
                        .getOrDefault("")
                        .ifBlank { "GitHub API error (${response.code})" }
                    CloudSaveResult.Error(msg)
                }
            }
        } catch (e: Exception) {
            logManager.log("CLOUD", "Save config failed: ${e.javaClass.simpleName}: ${e.message}")
            CloudSaveResult.Error("Cloud save failed: ${e.message ?: "Network error"}")
        }
    }

    private fun fetchExistingFileSha(token: String): String? {
        val req = Request.Builder()
            .url("${AdminConfig.CLOUD_CONFIG_API_URL}?ref=main")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SIF4T-X-DIABLO-Admin")
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optString("sha", "").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    fun parseCloudJson(rawJson: String, fallback: AdminConfig): AdminConfig {
        val json = JSONObject(rawJson)
        val parsedPort = json.optInt("port", fallback.port).coerceIn(1, 65535)
        val rawServerUrl = json.optString("server_url", "").trim()
        val resolvedServerUrl = rawServerUrl.ifBlank {
            AdminConfig.buildServerUrlForPort(parsedPort)
        }

        return fallback.copy(
            githubRepoUrl = json.optString("github_url", fallback.githubRepoUrl).trim(),
            serverUrl = resolvedServerUrl,
            appLink = json.optString("app_link", fallback.appLink).trim(),
            port = parsedPort,
            mainFileName = json.optString("main_file", fallback.mainFileName)
                .trim()
                .ifBlank { AdminConfig.DEFAULT_MAIN_FILE },
            noticeEnabled = json.optBoolean("notice_on", fallback.noticeEnabled),
            noticeTitle = json.optString("notice_title", fallback.noticeTitle).trim(),
            noticeMessage = json.optString("notice_message", fallback.noticeMessage).trim(),
            updateEnabled = json.optBoolean("update_on", fallback.updateEnabled),
            latestVersion = json.optString("latest_version", fallback.latestVersion).trim(),
            apkDownloadLink = json.optString("update_link", fallback.apkDownloadLink).trim(),
            floatingWindowDefault = json.optBoolean("floating_default", fallback.floatingWindowDefault)
        )
    }

    fun toCloudJsonString(config: AdminConfig): String {
        val port = config.port.coerceIn(1, 65535)
        val serverUrl = config.serverUrl.trim().ifBlank { AdminConfig.buildServerUrlForPort(port) }
        return JSONObject().apply {
            put("github_url", config.githubRepoUrl.trim())
            put("server_url", serverUrl)
            put("app_link", config.appLink.trim())
            put("port", port)
            put("main_file", config.mainFileName.trim().ifBlank { AdminConfig.DEFAULT_MAIN_FILE })
            put("notice_on", config.noticeEnabled)
            put("notice_title", config.noticeTitle.trim())
            put("notice_message", config.noticeMessage.trim())
            put("update_on", config.updateEnabled)
            put("latest_version", config.latestVersion.trim())
            put("update_link", config.apkDownloadLink.trim())
            put("floating_default", config.floatingWindowDefault)
        }.toString(2)
    }
}

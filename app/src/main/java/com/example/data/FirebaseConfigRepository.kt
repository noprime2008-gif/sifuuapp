package com.example.data

import android.content.Context
import android.net.Uri
import com.example.runtime.HiddenLogManager
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

sealed class RealtimeConfigEvent {
    data class Updated(val config: AdminConfig) : RealtimeConfigEvent()
    data class Cancelled(val reason: String) : RealtimeConfigEvent()
}

class FirebaseConfigRepository(
    context: Context,
    private val logManager: HiddenLogManager
) {
    private val appContext: Context = context.applicationContext
    private val rtdbUrl: String = resolveRtdbUrl(appContext)
    private val restClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun observeConfig(initialFallback: AdminConfig): Flow<RealtimeConfigEvent> = callbackFlow {
        val hasFirebaseApp = runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }
            .getOrDefault(false)

        if (hasFirebaseApp) {
            val database = runCatching { FirebaseDatabase.getInstance(rtdbUrl) }.getOrNull()
            if (database != null) {
                val configRef = database.getReference(AdminConfig.FIREBASE_CONFIG_PATH)
                var latestConfig = initialFallback

                val listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (!snapshot.exists()) {
                            logManager.log("FIREBASE", "/${AdminConfig.FIREBASE_CONFIG_PATH} snapshot does not exist yet; keeping defaults.")
                            trySend(RealtimeConfigEvent.Updated(latestConfig))
                            return
                        }

                        val parsed = parseSnapshot(snapshot, latestConfig)
                        latestConfig = parsed
                        logManager.log(
                            "FIREBASE",
                            "Real-time config updated: port=${parsed.port}, server_url=${parsed.serverUrl}"
                        )
                        trySend(RealtimeConfigEvent.Updated(parsed))
                    }

                    override fun onCancelled(error: DatabaseError) {
                        logManager.log("FIREBASE", "RTDB listener cancelled: ${error.message}")
                        trySend(RealtimeConfigEvent.Cancelled(error.message))
                    }
                }

                configRef.addValueEventListener(listener)
                awaitClose {
                    configRef.removeEventListener(listener)
                }
                return@callbackFlow
            }
        }

        // Fallback when built without google-services.json (FirebaseApp not initialized)
        logManager.log("FIREBASE", "FirebaseApp unavailable; using RTDB REST fallback.")
        val pollJob = launch(Dispatchers.IO) {
            var latestConfig = initialFallback
            var emittedInitial = false
            val endpoint = "${rtdbUrl.trimEnd('/')}/${AdminConfig.FIREBASE_CONFIG_PATH}.json"

            while (isActive) {
                val result = runCatching { fetchViaRest(endpoint, latestConfig) }
                result.onSuccess { fetched ->
                    latestConfig = fetched
                    emittedInitial = true
                    trySend(RealtimeConfigEvent.Updated(fetched))
                }.onFailure { err ->
                    logManager.log("FIREBASE", "RTDB REST fallback error: ${err.message}")
                    if (!emittedInitial) {
                        trySend(RealtimeConfigEvent.Cancelled(err.message ?: "Firebase REST sync failed"))
                    }
                }
                delay(15_000L)
            }
        }

        awaitClose {
            pollJob.cancel()
        }
    }

    private fun fetchViaRest(endpoint: String, previous: AdminConfig): AdminConfig {
        val request = Request.Builder().url(endpoint).get().build()
        restClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string()?.trim().orEmpty()
            if (body.isBlank() || body == "null") {
                return previous
            }
            val json = JSONObject(body)
            return parseJsonObject(json, previous)
        }
    }

    private fun parseJsonObject(json: JSONObject, previous: AdminConfig): AdminConfig {
        val githubUrl = json.readStringOrFallback("github_url", previous.githubRepoUrl)
        val appLink = json.readStringOrFallback("app_link", previous.appLink)
        val mainFile = json.readStringOrFallback("main_file", previous.mainFileName)
            .ifBlank { AdminConfig.DEFAULT_MAIN_FILE }
        val port = json.readPortOrFallback("port", previous.port)

        val rawServerUrl = json.readStringOrFallback("server_url", "")
        val resolvedServerUrl = resolveServerUrl(
            rawServerUrl = rawServerUrl,
            newPort = port,
            previousPort = previous.port
        )

        val noticeOn = json.readBooleanOrFallback("notice_on", previous.noticeEnabled)
        val noticeTitle = json.readStringOrFallback("notice_title", previous.noticeTitle)
        val noticeMessage = json.readStringOrFallback("notice_message", previous.noticeMessage)
        val updateOn = json.readBooleanOrFallback("update_on", previous.updateEnabled)
        val latestVersion = json.readStringOrFallback("latest_version", previous.latestVersion)
        val updateLink = json.readStringOrFallback("update_link", previous.apkDownloadLink)
        val floatingDefault = json.readBooleanOrFallback("floating_default", previous.floatingWindowDefault)

        return previous.copy(
            githubRepoUrl = githubUrl,
            serverUrl = resolvedServerUrl,
            appLink = appLink,
            port = port,
            mainFileName = mainFile,
            noticeEnabled = noticeOn,
            noticeTitle = noticeTitle,
            noticeMessage = noticeMessage,
            updateEnabled = updateOn,
            latestVersion = latestVersion,
            apkDownloadLink = updateLink,
            floatingWindowDefault = floatingDefault
        )
    }

    private fun parseSnapshot(snapshot: DataSnapshot, previous: AdminConfig): AdminConfig {
        val githubUrl = snapshot.readString("github_url", previous.githubRepoUrl)
        val appLink = snapshot.readString("app_link", previous.appLink)
        val mainFile = snapshot.readString("main_file", previous.mainFileName)
            .ifBlank { AdminConfig.DEFAULT_MAIN_FILE }
        val port = snapshot.readPort("port", previous.port)

        val rawServerUrl = snapshot.readString("server_url", "")
        val resolvedServerUrl = resolveServerUrl(
            rawServerUrl = rawServerUrl,
            newPort = port,
            previousPort = previous.port
        )

        val noticeOn = snapshot.readBoolean("notice_on", previous.noticeEnabled)
        val noticeTitle = snapshot.readString("notice_title", previous.noticeTitle)
        val noticeMessage = snapshot.readString("notice_message", previous.noticeMessage)
        val updateOn = snapshot.readBoolean("update_on", previous.updateEnabled)
        val latestVersion = snapshot.readString("latest_version", previous.latestVersion)
        val updateLink = snapshot.readString("update_link", previous.apkDownloadLink)
        val floatingDefault = snapshot.readBoolean("floating_default", previous.floatingWindowDefault)

        return previous.copy(
            githubRepoUrl = githubUrl,
            serverUrl = resolvedServerUrl,
            appLink = appLink,
            port = port,
            mainFileName = mainFile,
            noticeEnabled = noticeOn,
            noticeTitle = noticeTitle,
            noticeMessage = noticeMessage,
            updateEnabled = updateOn,
            latestVersion = latestVersion,
            apkDownloadLink = updateLink,
            floatingWindowDefault = floatingDefault
        )
    }

    private fun resolveServerUrl(
        rawServerUrl: String,
        newPort: Int,
        previousPort: Int
    ): String {
        val trimmed = rawServerUrl.trim()
        if (trimmed.isBlank() || newPort != previousPort) {
            return AdminConfig.buildServerUrlForPort(newPort)
        }
        val uriPort = runCatching { Uri.parse(trimmed).port }.getOrDefault(-1)
        val isLoopback = trimmed.contains("127.0.0.1") || trimmed.contains("localhost")
        return if (isLoopback && uriPort != newPort) {
            AdminConfig.buildServerUrlForPort(newPort)
        } else {
            trimmed
        }
    }

    private fun JSONObject.readStringOrFallback(key: String, fallback: String): String {
        if (!has(key) || isNull(key)) return fallback
        return opt(key)?.toString()?.trim() ?: fallback
    }

    private fun JSONObject.readPortOrFallback(key: String, fallback: Int): Int {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        val parsed = when (value) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        } ?: fallback
        return parsed.coerceIn(1, 65535)
    }

    private fun JSONObject.readBooleanOrFallback(key: String, fallback: Boolean): Boolean {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return when (value) {
            is Boolean -> value
            is String -> value.trim().equals("true", ignoreCase = true)
            is Number -> value.toInt() != 0
            else -> fallback
        }
    }

    private fun DataSnapshot.readString(key: String, fallback: String): String {
        val value = child(key).value ?: return fallback
        return value.toString().trim()
    }

    private fun DataSnapshot.readPort(key: String, fallback: Int): Int {
        val value = child(key).value ?: return fallback
        val parsed = when (value) {
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        } ?: fallback
        return parsed.coerceIn(1, 65535)
    }

    private fun DataSnapshot.readBoolean(key: String, fallback: Boolean): Boolean {
        val value = child(key).value ?: return fallback
        return when (value) {
            is Boolean -> value
            is String -> value.trim().equals("true", ignoreCase = true)
            is Number -> value.toInt() != 0
            else -> fallback
        }
    }

    private fun resolveRtdbUrl(context: Context): String {
        val resId = context.resources.getIdentifier(
            "firebase_database_url",
            "string",
            context.packageName
        )
        if (resId != 0) {
            val fromRes = context.getString(resId).trim()
            if (fromRes.isNotBlank()) return fromRes
        }
        return AdminConfig.DEFAULT_RTDB_URL
    }
}


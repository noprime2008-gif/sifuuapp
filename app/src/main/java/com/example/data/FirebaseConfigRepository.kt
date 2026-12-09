package com.example.data

import android.content.Context
import android.net.Uri
import com.example.runtime.HiddenLogManager
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed class RealtimeConfigEvent {
    data class Updated(val config: AdminConfig) : RealtimeConfigEvent()
    data class Cancelled(val reason: String) : RealtimeConfigEvent()
}

class FirebaseConfigRepository(
    context: Context,
    private val logManager: HiddenLogManager
) {
    private val rtdbUrl: String = resolveRtdbUrl(context)

    fun observeConfig(initialFallback: AdminConfig): Flow<RealtimeConfigEvent> = callbackFlow {
        val database = runCatching { FirebaseDatabase.getInstance(rtdbUrl) }.getOrElse { err ->
            logManager.log("FIREBASE", "RTDB init error: ${err.message}")
            trySend(RealtimeConfigEvent.Cancelled(err.message ?: "Firebase init failed"))
            close()
            return@callbackFlow
        }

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

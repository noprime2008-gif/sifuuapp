package com.example.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AdminPrefsRepository
import com.example.runtime.EmbeddedLocalServer
import com.example.runtime.HiddenLogManager
import com.example.runtime.ServerStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

class RunnerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefsRepo: AdminPrefsRepository
    private lateinit var logManager: HiddenLogManager

    private var wakeLock: PowerManager.WakeLock? = null
    private var pythonProcess: Process? = null
    private var embeddedServer: EmbeddedLocalServer? = null
    private var startJob: Job? = null
    private var isManualStop = false

    override fun onCreate() {
        super.onCreate()
        prefsRepo = AdminPrefsRepository(this)
        logManager = HiddenLogManager(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServerAndSelf(manual = true)
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                isManualStop = false
                startForegroundNotification()
                restartServer()
                return START_STICKY
            }
            else -> {
                isManualStop = false
                startForegroundNotification()
                startServer()
                return START_STICKY
            }
        }
    }

    private fun startForegroundNotification() {
        val appName = prefsRepo.getCurrentConfig().appName
        val notification = buildNotification(appName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        acquireWakeLock()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SIF4T:RunnerWakeLock").apply {
            setReferenceCounted(false)
            acquire(6L * 60L * 60L * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun startServer() {
        startJob?.cancel()
        startJob = serviceScope.launch {
            prefsRepo.setServerDesiredRunning(true)
            ServerStateHolder.setStarting()

            stopInternalProcesses()

            val config = prefsRepo.getCurrentConfig()
            val workspaceDir = File(filesDir, AdminPrefsRepository.WORKSPACE_DIR)
            if (!workspaceDir.exists()) workspaceDir.mkdirs()

            val mainFile = File(workspaceDir, config.mainFileName)
            val parsedUriPort = runCatching { android.net.Uri.parse(config.serverUrl).port }
                .getOrDefault(-1)
            val port = if (parsedUriPort in 1..65535) parsedUriPort else config.port
            val localhostUrl = config.serverUrl.ifBlank {
                com.example.data.AdminConfig.buildServerUrlForPort(port)
            }

            val pythonBin = findPythonExecutable()
            if (pythonBin != null && mainFile.exists()) {
                logManager.log("PYTHON", "Starting $pythonBin ${config.mainFileName} on port $port")
                val launched = launchNativePython(pythonBin, workspaceDir, config.mainFileName, port)
                if (launched && waitForLocalPort(port)) {
                    logManager.log("SERVER", "Native Python server listening at $localhostUrl")
                    ServerStateHolder.setRunning(localhostUrl)
                    return@launch
                } else {
                    logManager.log("PYTHON", "Native Python process did not bind port $port; switching to embedded runtime.")
                    stopNativePython()
                }
            } else {
                logManager.log("SERVER", "Launching embedded localhost runtime on $localhostUrl")
            }

            try {
                val server = EmbeddedLocalServer(
                    workspaceDir = workspaceDir,
                    mainFileName = config.mainFileName,
                    appName = config.appName,
                    port = port,
                    logManager = logManager
                )
                server.start()
                embeddedServer = server
                if (waitForLocalPort(port)) {
                    ServerStateHolder.setRunning(localhostUrl)
                } else {
                    ServerStateHolder.setIdle("Unable to start localhost server on port $port")
                }
            } catch (e: Exception) {
                logManager.log("SERVER", "Failed to start server: ${e.message}")
                ServerStateHolder.setIdle("Port $port unavailable")
            }
        }
    }

    private fun restartServer() {
        startJob?.cancel()
        startJob = serviceScope.launch {
            ServerStateHolder.setStarting()
            stopInternalProcesses()
            delay(250)
            startServer()
        }
    }

    private fun launchNativePython(pythonBin: String, workspaceDir: File, mainFileName: String, port: Int): Boolean {
        return try {
            val pb = ProcessBuilder(pythonBin, mainFileName)
                .directory(workspaceDir)
                .redirectErrorStream(true)
            pb.environment()["PORT"] = port.toString()
            pb.environment()["FLASK_RUN_PORT"] = port.toString()
            pb.environment()["PYTHONUNBUFFERED"] = "1"

            val proc = pb.start()
            pythonProcess = proc

            serviceScope.launch {
                runCatching {
                    proc.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            if (isActive) logManager.log("PYTHON_OUT", line)
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            logManager.log("PYTHON", "Failed launching native python: ${e.message}")
            false
        }
    }

    private suspend fun waitForLocalPort(port: Int): Boolean {
        repeat(20) {
            val open = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 150)
                    true
                }
            }.getOrDefault(false)
            if (open) return true
            delay(150)
        }
        return false
    }

    private fun findPythonExecutable(): String? {
        val candidates = listOf(
            File(applicationInfo.nativeLibraryDir, "libpython3.so").absolutePath,
            "/data/data/com.termux/files/usr/bin/python3",
            "/system/bin/python3",
            "/usr/bin/python3"
        )
        return candidates.firstOrNull { path ->
            val f = File(path)
            f.exists() && f.canExecute()
        }
    }

    private fun stopInternalProcesses() {
        stopNativePython()
        runCatching { embeddedServer?.stop() }
        embeddedServer = null
    }

    private fun stopNativePython() {
        runCatching {
            pythonProcess?.let { proc ->
                proc.destroy()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && proc.isAlive) {
                    proc.destroyForcibly()
                }
            }
        }
        pythonProcess = null
    }

    private fun stopServerAndSelf(manual: Boolean) {
        isManualStop = manual
        prefsRepo.setServerDesiredRunning(false)
        startJob?.cancel()
        stopInternalProcesses()
        releaseWakeLock()
        ServerStateHolder.setStopped(manualStop = manual)
        logManager.log("SERVER", "Server stopped (manual=$manual)")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!isManualStop && prefsRepo.isServerDesiredRunning()) {
            scheduleRestart()
        }
    }

    override fun onDestroy() {
        val shouldRestart = !isManualStop && prefsRepo.isServerDesiredRunning()
        stopInternalProcesses()
        releaseWakeLock()
        serviceScope.cancel()
        if (shouldRestart) {
            scheduleRestart()
        }
        super.onDestroy()
    }

    private fun scheduleRestart() {
        runCatching {
            val restartIntent = Intent(applicationContext, ServiceRestartReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                applicationContext,
                RESTART_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 1000L,
                pending
            )
            logManager.log("KEEP_ALIVE", "Scheduled automatic service restart.")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SIF4T X DIABLO Runner Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the local server running in the background"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(appName: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, RunnerForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$appName is Running")
            .setContentText("Background runner active")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "STOP", stopPending)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.action.START_RUNNER"
        const val ACTION_STOP = "com.example.action.STOP_RUNNER"
        const val ACTION_RESTART = "com.example.action.RESTART_RUNNER"

        private const val CHANNEL_ID = "sif4t_runner_channel"
        private const val NOTIFICATION_ID = 4101
        private const val RESTART_REQUEST_CODE = 4102
    }
}

package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.AdminPrefsRepository

class ServiceRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = AdminPrefsRepository(context)
        if (prefs.isServerDesiredRunning()) {
            val serviceIntent = Intent(context, RunnerForegroundService::class.java).apply {
                action = RunnerForegroundService.ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
            }
        }
    }
}

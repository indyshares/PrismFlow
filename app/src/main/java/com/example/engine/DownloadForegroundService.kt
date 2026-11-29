package com.example.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.FluxDlApplication
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppLanguage
import com.example.ui.withAppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_ALL -> {
                serviceScope.launch {
                    (application as? FluxDlApplication)?.queueManager?.pauseAll()
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_UPDATE, null -> {
                val activeCount = intent?.getIntExtra(EXTRA_ACTIVE_COUNT, 1) ?: 1
                val pressure = intent?.getStringExtra(EXTRA_PRESSURE) ?: "Optimal"
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT).orEmpty()
                val progress = intent?.getIntExtra(EXTRA_PROGRESS, -1) ?: -1

                val notification = buildNotification(
                    activeCount = activeCount,
                    pressure = pressure,
                    title = title,
                    statusText = statusText,
                    progress = progress
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val loc = localizedContext()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    loc.getString(R.string.notif_channel_downloads_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = loc.getString(R.string.notif_channel_downloads_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun localizedContext() = runCatching {
        val repo = (application as? FluxDlApplication)?.settingsRepository
        val lang = repo?.let { runBlocking { it.settingsFlow.first().appLanguage } } ?: AppLanguage.SYSTEM
        withAppLanguage(lang)
    }.getOrDefault(this)

    private fun buildNotification(
        activeCount: Int,
        pressure: String,
        title: String,
        statusText: String,
        progress: Int
    ): Notification {
        val loc = localizedContext()
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseAllIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeProgress = progress.coerceIn(0, 100)
        val isIndeterminate = progress < 0
        val pctDisplay = if (isIndeterminate) 0 else safeProgress

        val notifTitle = when {
            activeCount <= 1 && title.isNotBlank() -> loc.getString(R.string.notif_title_single, title)
            activeCount > 1 -> loc.getString(R.string.notif_title_multi, activeCount, pctDisplay)
            else -> loc.getString(R.string.app_name)
        }

        val resolvedStatus = statusText.ifBlank { loc.getString(R.string.engine_booting) }
        val summaryBody = if (isIndeterminate) {
            "$resolvedStatus • RAM: $pressure"
        } else {
            loc.getString(R.string.notif_status_line, resolvedStatus, pctDisplay, pressure)
        }

        val detailBigText = buildString {
            if (activeCount > 1 && title.isNotBlank()) {
                append(title)
                append('\n')
            }
            append(summaryBody)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(notifTitle)
            .setContentText(summaryBody)
            .setSubText(if (isIndeterminate) null else "$pctDisplay%")
            .setProgress(100, if (isIndeterminate) 0 else safeProgress, isIndeterminate)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailBigText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                loc.getString(R.string.notif_action_pause_all),
                pauseAllIntent
            )

        return builder.build()
    }

    companion object {
        const val CHANNEL_ID = "fluxdl_downloads"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.action.START_FGS"
        const val ACTION_UPDATE = "com.example.action.UPDATE_FGS"
        const val ACTION_STOP = "com.example.action.STOP_FGS"
        const val ACTION_PAUSE_ALL = "com.example.action.PAUSE_ALL_FGS"
        const val EXTRA_ACTIVE_COUNT = "active_count"
        const val EXTRA_PRESSURE = "pressure"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_STATUS_TEXT = "extra_status_text"
        const val EXTRA_PROGRESS = "extra_progress"
    }
}

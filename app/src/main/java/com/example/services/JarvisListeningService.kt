package com.example.services

import android.Manifest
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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.JarvisApplication
import com.example.MainActivity
import com.example.R
import com.example.domain.AssistantState
import com.example.permissions.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground microphone service enabling background wake-phrase listening
 * within Android 14+ foregroundServiceType="microphone" rules.
 */
class JarvisListeningService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startedForeground = false

    private val controller by lazy {
        (application as JarvisApplication).jarvisController
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        serviceScope.launch {
            controller.snapshot.collect { snap ->
                if (startedForeground) {
                    updateNotification(snap.state, snap.statusDetail)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                controller.stopListening(fromUser = true)
                stopSelfCleanly()
                return START_NOT_STICKY
            }

            ACTION_SLEEP -> {
                controller.sleep()
                return START_STICKY
            }

            ACTION_WAKE -> {
                controller.wakeManually()
                return START_STICKY
            }

            else -> {
                if (!PermissionHelper.isGranted(this, Manifest.permission.RECORD_AUDIO)) {
                    controller.reportServiceLimitation(
                        "Microphone permission must be granted before starting background listening.",
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                val notification = buildNotification(
                    controller.snapshot.value.state,
                    controller.snapshot.value.statusDetail,
                )

                val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    0
                }

                val started = runCatching {
                    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
                    true
                }.getOrElse { error ->
                    controller.reportServiceLimitation(
                        "Android restricted background microphone start (${error.javaClass.simpleName}). Open JARVIS to resume listening.",
                    )
                    false
                }

                if (!started) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startedForeground = true
                controller.setBackgroundServiceRunning(true)
                controller.startListening(fromUser = true)
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        controller.setBackgroundServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopSelfCleanly() {
        controller.setBackgroundServiceRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        startedForeground = false
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(state: AssistantState, detail: String?) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(state, detail))
    }

    private fun buildNotification(state: AssistantState, detail: String?): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, JarvisListeningService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleSleepAction = if (state == AssistantState.SLEEPING) {
            val wakeIntent = Intent(this, JarvisListeningService::class.java).apply { action = ACTION_WAKE }
            val wakePending = PendingIntent.getService(
                this,
                2,
                wakeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            NotificationCompat.Action.Builder(0, getString(R.string.notification_action_wake), wakePending).build()
        } else {
            val sleepIntent = Intent(this, JarvisListeningService::class.java).apply { action = ACTION_SLEEP }
            val sleepPending = PendingIntent.getService(
                this,
                2,
                sleepIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            NotificationCompat.Action.Builder(0, getString(R.string.notification_action_sleep), sleepPending).build()
        }

        val statusText = when (state) {
            AssistantState.LISTENING_FOR_WAKE -> getString(R.string.status_listening)
            AssistantState.WAKE_DETECTED -> getString(R.string.status_wake_detected)
            AssistantState.AWAITING_COMMAND -> getString(R.string.status_awaiting_command)
            AssistantState.PROCESSING -> getString(R.string.status_processing)
            AssistantState.AWAITING_CONFIRMATION -> getString(R.string.status_awaiting_confirmation)
            AssistantState.SPEAKING -> getString(R.string.status_speaking)
            AssistantState.SLEEPING -> getString(R.string.status_sleeping)
            AssistantState.PAUSED -> getString(R.string.status_paused)
            AssistantState.ERROR -> getString(R.string.status_error)
            AssistantState.INITIALIZING -> getString(R.string.status_initializing)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(detail?.takeIf { it.isNotBlank() } ?: statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(toggleSleepAction)
            .addAction(0, getString(R.string.notification_action_stop), stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "jarvis_voice_listening_channel"
        const val NOTIFICATION_ID = 7001
        const val ACTION_START = "com.example.action.START_LISTENING"
        const val ACTION_STOP = "com.example.action.STOP_LISTENING"
        const val ACTION_SLEEP = "com.example.action.SLEEP_JARVIS"
        const val ACTION_WAKE = "com.example.action.WAKE_JARVIS"

        fun start(context: Context) {
            val intent = Intent(context, JarvisListeningService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisListeningService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}

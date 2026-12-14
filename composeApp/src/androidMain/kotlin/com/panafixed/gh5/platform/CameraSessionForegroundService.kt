package com.panafixed.gh5.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.panafixed.gh5.MainActivity

class CameraSessionForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannel()

        when (intent?.action) {
            ACTION_DISCONNECT -> {
                cancelStillConnectedReminder(this)
                onNotificationDisconnect?.invoke(false)
                if (onNotificationDisconnect == null) {
                    releaseWakeLock()
                    stopSelf(startId)
                }
                return START_NOT_STICKY
            }
            ACTION_DISCONNECT_POWER_OFF -> {
                cancelStillConnectedReminder(this)
                onNotificationDisconnect?.invoke(true)
                if (onNotificationDisconnect == null) {
                    releaseWakeLock()
                    stopSelf(startId)
                }
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: DEFAULT_TITLE
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: ""
        val rawProgress = intent?.getIntExtra(EXTRA_PROGRESS_PERCENT, NO_PROGRESS) ?: NO_PROGRESS
        val progressPercent = rawProgress.takeIf { it in 0..100 }
        val keepCpuAwake = intent?.getBooleanExtra(EXTRA_KEEP_CPU_AWAKE, false) ?: false
        val disconnectLabel = intent?.getStringExtra(EXTRA_DISCONNECT_LABEL)?.takeIf { it.isNotBlank() } ?: "Disconnect"
        val powerOffLabel = intent?.getStringExtra(EXTRA_POWER_OFF_LABEL) ?: ""

        val notification = buildNotification(
            title = title,
            subtitle = subtitle,
            progressPercent = progressPercent,
            disconnectLabel = disconnectLabel,
            powerOffLabel = powerOffLabel
        )

        val promoted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fullType = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            runCatching {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fullType)
            }.recoverCatching {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            }
        } else {
            runCatching { startForeground(NOTIFICATION_ID, notification) }
        }
        if (promoted.isFailure) {
            android.util.Log.w("PanaFixed", "Camera foreground service unavailable", promoted.exceptionOrNull())
            releaseWakeLock()
            stopSelf(startId)
            return START_NOT_STICKY
        }

        updateWakeLock(keepCpuAwake)

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        releaseWakeLock()
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Camera Session & Transfers",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps camera Wi-Fi connection and background transfers active"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
            ensureDoneNotificationChannel(this)
        }
    }

    private fun buildNotification(
        title: String,
        subtitle: String,
        progressPercent: Int?,
        disconnectLabel: String,
        powerOffLabel: String
    ): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val disconnectIntent = Intent(this, CameraSessionForegroundService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPendingIntent = PendingIntent.getService(
            this,
            10,
            disconnectIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val powerOffIntent = Intent(this, CameraSessionForegroundService::class.java).apply {
            action = ACTION_DISCONNECT_POWER_OFF
        }
        val powerOffPendingIntent = PendingIntent.getService(
            this,
            11,
            powerOffIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val smallIcon = if (progressPercent != null) {
            android.R.drawable.stat_sys_download
        } else {
            android.R.drawable.stat_sys_download_done
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, disconnectLabel, disconnectPendingIntent)
            .apply {
                if (powerOffLabel.isNotBlank()) {
                    addAction(0, powerOffLabel, powerOffPendingIntent)
                }
            }

        if (progressPercent != null) {
            builder.setProgress(100, progressPercent.coerceIn(0, 100), false)
        } else {
            builder.setProgress(0, 0, false)
        }

        return builder.build()
    }

    private fun updateWakeLock(keepCpuAwake: Boolean) {
        if (keepCpuAwake) {
            val lock = wakeLock ?: run {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                    setReferenceCounted(false)
                }.also { wakeLock = it }
            }
            runCatching {
                lock.acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        runCatching {
            if (lock.isHeld) {
                lock.release()
            }
        }
        wakeLock = null
    }

    companion object {
        private const val CHANNEL_ID = "panafixed_session"
        private const val CHANNEL_ID_DONE = "panafixed_transfer_done"
        private const val CHANNEL_ID_REMINDER = "panafixed_still_connected"
        private const val NOTIFICATION_ID = 4102
        private const val NOTIFICATION_ID_DONE = 2002
        private const val NOTIFICATION_ID_REMINDER = 4103
        private const val NOTIFICATION_ID_CONNECT_RESULT = 4104
        private const val WAKE_LOCK_TAG = "panafixed:bg_transfer"
        private const val WAKE_LOCK_TIMEOUT_MS = 30L * 60L * 1000L
        private const val DEFAULT_TITLE = "PanaFixed"
        private const val NO_PROGRESS = -1

        private const val ACTION_DISCONNECT = "com.panafixed.gh5.action.DISCONNECT"
        private const val ACTION_DISCONNECT_POWER_OFF = "com.panafixed.gh5.action.DISCONNECT_POWER_OFF"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_PROGRESS_PERCENT = "extra_progress_percent"
        private const val EXTRA_KEEP_CPU_AWAKE = "extra_keep_cpu_awake"
        private const val EXTRA_DISCONNECT_LABEL = "extra_disconnect_label"
        private const val EXTRA_POWER_OFF_LABEL = "extra_power_off_label"

        @Volatile
        internal var onNotificationDisconnect: ((powerOff: Boolean) -> Unit)? = null

        private fun ensureDoneNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID_DONE) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID_DONE,
                        "Completed transfers",
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                    manager.createNotificationChannel(channel)
                }
            }
        }

        private fun ensureReminderNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID_REMINDER) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID_REMINDER,
                        "Camera Connection Reminder",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Reminds you when the camera is still connected after leaving the app"
                        setSound(null, null)
                        enableVibration(false)
                        setShowBadge(false)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        fun notifyStillConnectedIfBackground(
            context: Context,
            title: String,
            message: String,
            disconnectLabel: String,
            powerOffLabel: String
        ) {
            if (MainActivity.isInForeground) return
            val appContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            runCatching {
                ensureReminderNotificationChannel(appContext)
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return@runCatching
                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                val contentPendingIntent = PendingIntent.getActivity(
                    appContext,
                    2,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val disconnectPendingIntent = PendingIntent.getService(
                    appContext,
                    12,
                    Intent(appContext, CameraSessionForegroundService::class.java).apply {
                        action = ACTION_DISCONNECT
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val powerOffPendingIntent = PendingIntent.getService(
                    appContext,
                    13,
                    Intent(appContext, CameraSessionForegroundService::class.java).apply {
                        action = ACTION_DISCONNECT_POWER_OFF
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID_REMINDER)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(contentPendingIntent)
                    .addAction(0, disconnectLabel, disconnectPendingIntent)
                    .addAction(0, powerOffLabel, powerOffPendingIntent)
                    .build()
                manager.notify(NOTIFICATION_ID_REMINDER, notification)
            }
        }

        fun cancelStillConnectedReminder(context: Context) {
            runCatching {
                val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.cancel(NOTIFICATION_ID_REMINDER)
            }
        }

        fun notifyConnectionResultIfBackground(context: Context, title: String, message: String) {
            if (MainActivity.isInForeground) return
            val appContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            runCatching {
                ensureReminderNotificationChannel(appContext)
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return@runCatching
                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                val contentPendingIntent = PendingIntent.getActivity(
                    appContext,
                    3,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID_REMINDER)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(contentPendingIntent)
                    .build()
                manager.notify(NOTIFICATION_ID_CONNECT_RESULT, notification)
            }
        }

        fun cancelConnectionResultNotification(context: Context) {
            runCatching {
                val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.cancel(NOTIFICATION_ID_CONNECT_RESULT)
            }
        }

        fun notifyTransferCompleteIfBackground(context: Context, title: String, message: String) {
            if (MainActivity.isInForeground) return
            val appContext = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            runCatching {
                ensureDoneNotificationChannel(appContext)
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return@runCatching
                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                val contentPendingIntent = PendingIntent.getActivity(
                    appContext,
                    1,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID_DONE)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setAutoCancel(true)
                    .setContentIntent(contentPendingIntent)
                    .build()
                manager.notify(NOTIFICATION_ID_DONE, notification)
            }
        }

        fun update(
            context: Context,
            active: Boolean,
            title: String,
            subtitle: String,
            progressPercent: Int?,
            keepCpuAwake: Boolean,
            disconnectLabel: String = "Disconnect",
            powerOffLabel: String = "Disconnect & Turn Off"
        ) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, CameraSessionForegroundService::class.java)
            if (active) {
                intent.putExtra(EXTRA_TITLE, title)
                intent.putExtra(EXTRA_SUBTITLE, subtitle)
                intent.putExtra(EXTRA_PROGRESS_PERCENT, progressPercent?.coerceIn(0, 100) ?: NO_PROGRESS)
                intent.putExtra(EXTRA_KEEP_CPU_AWAKE, keepCpuAwake)
                intent.putExtra(EXTRA_DISCONNECT_LABEL, disconnectLabel)
                intent.putExtra(EXTRA_POWER_OFF_LABEL, powerOffLabel)
                runCatching {
                    ContextCompat.startForegroundService(appContext, intent)
                }
            } else {
                runCatching {
                    appContext.stopService(intent)
                }
            }
        }
    }
}

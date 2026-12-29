package com.example.dailylist.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.dailylist.MainActivity
import com.example.dailylist.R

class TaskAlarmRingService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val autoStopHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopSelf() }

    override fun onCreate() {
        super.onCreate()
        ensureAlarmChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TaskAlarmScheduler.ACTION_STOP_ALARM) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val taskId = intent?.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_ID).orEmpty()
        val taskTitle = intent?.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "Scheduled Task"
        val taskTime = intent?.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_TIME).orEmpty()

        val notification = buildNotification(taskId, taskTitle, taskTime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startRinging()
        startVibrating()

        autoStopHandler.removeCallbacks(autoStopRunnable)
        autoStopHandler.postDelayed(autoStopRunnable, AUTO_STOP_MS)

        return START_NOT_STICKY
    }

    private fun startRinging() {
        stopRinging()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@TaskAlarmRingService, alarmUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
        }
    }

    private fun stopRinging() {
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun startVibrating() {
        stopVibrating()
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        vibrator = vib
        val pattern = longArrayOf(0, 500, 350, 500, 700)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        }
    }

    private fun stopVibrating() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAlarmAndSelf() {
        autoStopHandler.removeCallbacks(autoStopRunnable)
        stopRinging()
        stopVibrating()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        autoStopHandler.removeCallbacks(autoStopRunnable)
        stopRinging()
        stopVibrating()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureAlarmChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Task Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings when a scheduled task time arrives"
                setSound(null, null) // Sound is handled by MediaPlayer on USAGE_ALARM
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        taskId: String,
        taskTitle: String,
        taskTime: String
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TaskAlarmReceiver::class.java).apply {
            action = TaskAlarmScheduler.ACTION_STOP_ALARM
        }
        val stopPending = PendingIntent.getBroadcast(
            this,
            NOTIFICATION_ID + 1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(this, TaskAlarmReceiver::class.java).apply {
            action = TaskAlarmScheduler.ACTION_COMPLETE_TASK
            putExtra(TaskAlarmScheduler.EXTRA_TASK_ID, taskId)
        }
        val donePending = PendingIntent.getBroadcast(
            this,
            taskId.hashCode() + 2,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (taskTime.isNotBlank()) "Scheduled for $taskTime" else "Time for your task"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(taskTitle)
            .setContentText(bodyText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openPending)
            .setFullScreenIntent(openPending, true)
            .addAction(0, "Stop", stopPending)
            .apply {
                if (taskId.isNotBlank()) {
                    addAction(0, "Mark Done", donePending)
                }
            }
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "daily_list_task_alarms"
        private const val NOTIFICATION_ID = 5201
        private const val AUTO_STOP_MS = 60_000L
    }
}

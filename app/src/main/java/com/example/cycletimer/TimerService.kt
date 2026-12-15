package com.example.cycletimer

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.CountDownTimer
import android.os.IBinder
import androidx.core.app.NotificationCompat

class TimerService : Service() {
    private var timer: CountDownTimer? = null
    private val prefs by lazy { getSharedPreferences("cycle_timer", Context.MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startCountdown(intent.getLongExtra(EXTRA_DURATION, 0L))
            ACTION_STOP -> stopCountdown()
            else -> {
                val remaining = prefs.getLong(KEY_REMAINING, 0L)
                if (remaining > 0L) startCountdown(remaining)
                else stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(duration: Long) {
        if (duration <= 0L) { stopCountdown(); return }
        timer?.cancel()
        prefs.edit().putLong(KEY_REMAINING, duration).putBoolean(KEY_RUNNING, true).apply()
        startForeground(NOTIFICATION_ID, notification("Timer running"))
        timer = object : CountDownTimer(duration, 1000L) {
            override fun onTick(millis: Long) {
                prefs.edit().putLong(KEY_REMAINING, millis).apply()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification("Remaining: ${format(millis)}"))
            }
            override fun onFinish() {
                prefs.edit().putLong(KEY_REMAINING, 0L).putBoolean(KEY_RUNNING, false).apply()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification("Timer completed"))
                stopForeground(false)
                stopSelf()
            }
        }.start()
    }

    private fun stopCountdown() {
        timer?.cancel()
        timer = null
        prefs.edit().putBoolean(KEY_RUNNING, false).apply()
        stopForeground(true)
        stopSelf()
    }

    private fun notification(message: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Cycle Timer")
            .setContentText(message)
            .setContentIntent(open)
            .setOngoing(prefs.getBoolean(KEY_RUNNING, false))
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Timer status", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun format(ms: Long): String {
        val s = ms / 1000
        return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.cycletimer.START"
        const val ACTION_STOP = "com.example.cycletimer.STOP"
        const val EXTRA_DURATION = "duration"
        const val KEY_REMAINING = "remaining"
        const val KEY_RUNNING = "running"
        const val CHANNEL_ID = "cycle_timer_channel"
        const val NOTIFICATION_ID = 101
    }
}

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
            ACTION_START -> {
                val duration = intent.getLongExtra(EXTRA_DURATION, 0L)
                startCountdown(duration)
            }
            ACTION_PAUSE -> pauseCountdown()
            ACTION_RESUME -> {
                val remaining = prefs.getLong(KEY_REMAINING, 0L)
                if (remaining > 0L) startCountdown(remaining) else stopSelf()
            }
            ACTION_STOP -> stopCountdown()
            else -> {
                val remaining = prefs.getLong(KEY_REMAINING, 0L)
                if (prefs.getBoolean(KEY_RUNNING, false) && remaining > 0L) {
                    startCountdown(remaining)
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startCountdown(duration: Long) {
        if (duration <= 0L) {
            stopCountdown()
            return
        }

        timer?.cancel()
        val endAt = System.currentTimeMillis() + duration
        prefs.edit()
            .putLong(KEY_END_AT, endAt)
            .putLong(KEY_REMAINING, duration)
            .putBoolean(KEY_RUNNING, true)
            .putBoolean(KEY_PAUSED, false)
            .apply()

        startForeground(NOTIFICATION_ID, notification("Timer running"))
        runTimer(endAt)
    }

    private fun runTimer(endAt: Long) {
        timer?.cancel()
        val initial = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
        timer = object : CountDownTimer(initial, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)
                prefs.edit().putLong(KEY_REMAINING, remaining).apply()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification("Remaining: ${format(remaining)}"))
            }

            override fun onFinish() {
                val repeat = prefs.getBoolean(KEY_REPEAT, true)
                if (repeat && prefs.getBoolean(KEY_RUNNING, false)) {
                    val interval = prefs.getInt("interval", 180).toLong() * 60_000L
                    if (interval > 0L) {
                        val nextEnd = System.currentTimeMillis() + interval
                        prefs.edit()
                            .putLong(KEY_END_AT, nextEnd)
                            .putLong(KEY_REMAINING, interval)
                            .putBoolean(KEY_RUNNING, true)
                            .putBoolean(KEY_PAUSED, false)
                            .apply()
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(NOTIFICATION_ID, notification("New cycle started"))
                        runTimer(nextEnd)
                        return
                    }
                }

                prefs.edit()
                    .putLong(KEY_REMAINING, 0L)
                    .putBoolean(KEY_RUNNING, false)
                    .putBoolean(KEY_PAUSED, false)
                    .apply()
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, notification("Timer completed"))
                stopForeground(false)
                stopSelf()
            }
        }.start()
    }

    private fun pauseCountdown() {
        timer?.cancel()
        timer = null
        val remaining = (prefs.getLong(KEY_END_AT, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)
        prefs.edit()
            .putLong(KEY_REMAINING, remaining)
            .putBoolean(KEY_RUNNING, false)
            .putBoolean(KEY_PAUSED, remaining > 0L)
            .apply()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification("Timer paused"))
        stopForeground(false)
        stopSelf()
    }

    private fun stopCountdown() {
        timer?.cancel()
        timer = null
        prefs.edit()
            .putLong(KEY_REMAINING, 0L)
            .putLong(KEY_END_AT, 0L)
            .putBoolean(KEY_RUNNING, false)
            .putBoolean(KEY_PAUSED, false)
            .apply()
        stopForeground(true)
        stopSelf()
    }

    private fun notification(message: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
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
            val channel = NotificationChannel(
                CHANNEL_ID, "Timer status", NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun format(ms: Long): String {
        val s = ms / 1000L
        return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.cycletimer.START"
        const val ACTION_PAUSE = "com.example.cycletimer.PAUSE"
        const val ACTION_RESUME = "com.example.cycletimer.RESUME"
        const val ACTION_STOP = "com.example.cycletimer.STOP"
        const val EXTRA_DURATION = "duration"
        const val KEY_REMAINING = "remaining"
        const val KEY_RUNNING = "running"
        const val KEY_PAUSED = "paused"
        const val KEY_REPEAT = "repeat"
        const val KEY_END_AT = "end_at"
        const val CHANNEL_ID = "cycle_timer_channel"
        const val NOTIFICATION_ID = 101
    }
}

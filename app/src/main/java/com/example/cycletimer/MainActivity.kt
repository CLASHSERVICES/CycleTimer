package com.example.cycletimer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cycle_timer", Context.MODE_PRIVATE) }
    private lateinit var intervalInput: EditText
    private lateinit var repeatCheck: CheckBox
    private lateinit var status: TextView
    private lateinit var countdown: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            updateDisplay()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
        intervalInput.setText(prefs.getInt("interval", 180).toString())
        repeatCheck.isChecked = prefs.getBoolean(TimerService.KEY_REPEAT, true)
        handler.post(refresh)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 55)
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 30, 28, 24)
        }

        root.addView(TextView(this).apply {
            text = "Cycle Timer 1.2"
            textSize = 27f
            gravity = Gravity.CENTER
        }, params())

        root.addView(TextView(this).apply {
            text = "Independent timer for this Android device"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }, params())

        root.addView(TextView(this).apply {
            text = "Timer interval (minutes)"
            textSize = 16f
        }, params())

        intervalInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            isSingleLine = true
            textSize = 20f
            hint = "120, 180, 240 ..."
        }
        root.addView(intervalInput, params())

        repeatCheck = CheckBox(this).apply {
            text = "Repeat automatically when timer finishes"
            textSize = 15f
            setPadding(0, 8, 0, 8)
        }
        root.addView(repeatCheck, params())

        root.addView(Button(this).apply {
            text = "Save settings"
            setOnClickListener { saveSettings() }
        }, params())

        countdown = TextView(this).apply {
            textSize = 36f
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 12)
        }
        root.addView(countdown, params())

        status = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }
        root.addView(status, params())

        root.addView(Button(this).apply {
            text = "Start / Restart timer"
            setOnClickListener { startTimer() }
        }, params())

        root.addView(Button(this).apply {
            text = "Pause timer"
            setOnClickListener { sendServiceAction(TimerService.ACTION_PAUSE) }
        }, params())

        root.addView(Button(this).apply {
            text = "Resume timer"
            setOnClickListener { resumeTimer() }
        }, params())

        root.addView(Button(this).apply {
            text = "Stop timer"
            setOnClickListener { sendServiceAction(TimerService.ACTION_STOP) }
        }, params())

        root.addView(TextView(this).apply {
            text = "The timer manages its own countdown and notifications. It does not control other apps or automate account activity."
            textSize = 12f
            setPadding(0, 24, 0, 0)
        }, params())

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun params() = LinearLayout.LayoutParams(-1, -2)

    private fun saveSettings(): Boolean {
        val minutes = intervalInput.text.toString().toLongOrNull()
        if (minutes == null || minutes !in 1..10080) {
            Toast.makeText(this, "Enter a value from 1 to 10080 minutes", Toast.LENGTH_LONG).show()
            return false
        }
        prefs.edit()
            .putInt("interval", minutes.toInt())
            .putBoolean(TimerService.KEY_REPEAT, repeatCheck.isChecked)
            .apply()
        Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        updateDisplay()
        return true
    }

    private fun startTimer() {
        if (!saveSettings()) return
        val minutes = prefs.getInt("interval", 180)
        val intent = Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_DURATION, minutes * 60_000L)
        }
        startServiceCompat(intent)
        updateDisplay()
    }

    private fun resumeTimer() {
        val remaining = prefs.getLong(TimerService.KEY_REMAINING, 0L)
        if (remaining <= 0L) {
            Toast.makeText(this, "There is no paused time to resume", Toast.LENGTH_SHORT).show()
            return
        }
        sendServiceAction(TimerService.ACTION_RESUME)
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, TimerService::class.java).apply { this.action = action }
        startServiceCompat(intent)
        handler.postDelayed({ updateDisplay() }, 300L)
    }

    private fun startServiceCompat(intent: Intent) {
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    private fun updateDisplay() {
        val remaining = prefs.getLong(TimerService.KEY_REMAINING, 0L)
        val sec = remaining / 1000L
        countdown.text = String.format(
            Locale.getDefault(), "%02d:%02d:%02d",
            sec / 3600, (sec % 3600) / 60, sec % 60
        )
        status.text = when {
            prefs.getBoolean(TimerService.KEY_RUNNING, false) -> "Timer running"
            prefs.getBoolean(TimerService.KEY_PAUSED, false) -> "Timer paused"
            remaining == 0L -> "Ready / completed"
            else -> "Timer stopped"
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }
}

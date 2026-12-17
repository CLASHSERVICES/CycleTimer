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
            text = "Cycle Timer"
            textSize = 27f
            gravity = Gravity.CENTER
        }, params())
        root.addView(TextView(this).apply {
            text = "Independent timer for this Android device"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }, params())

        root.addView(TextView(this).apply { text = "Repeat interval (minutes)"; textSize = 16f }, params())
        intervalInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            isSingleLine = true
            textSize = 20f
            hint = "120, 180, 240 ..."
        }
        root.addView(intervalInput, params())

        root.addView(Button(this).apply {
            text = "Save interval"
            setOnClickListener { saveInterval() }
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
            text = "Start timer"
            setOnClickListener { startTimer() }
        }, params())
        root.addView(Button(this).apply {
            text = "Stop timer"
            setOnClickListener { stopTimer() }
        }, params())

        root.addView(TextView(this).apply {
            text = "The timer runs independently on this device and shows a persistent notification. It does not control other apps or automate marketplace/account activity."
            textSize = 12f
            setPadding(0, 24, 0, 0)
        }, params())
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun params() = LinearLayout.LayoutParams(-1, -2)

    private fun saveInterval() {
        val minutes = intervalInput.text.toString().toLongOrNull()
        if (minutes == null || minutes !in 1..10080) {
            Toast.makeText(this, "Enter a value from 1 to 10080 minutes", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putInt("interval", minutes.toInt()).apply()
        Toast.makeText(this, "Interval saved", Toast.LENGTH_SHORT).show()
        updateDisplay()
    }

    private fun startTimer() {
        val minutes = prefs.getInt("interval", 180)
        val intent = Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_DURATION, minutes * 60_000L)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        status.text = "Running"
    }

    private fun stopTimer() {
        startService(Intent(this, TimerService::class.java).apply { action = TimerService.ACTION_STOP })
        status.text = "Stopped"
        updateDisplay()
    }

    private fun updateDisplay() {
        val remaining = prefs.getLong(TimerService.KEY_REMAINING, 0L)
        val sec = remaining / 1000L
        countdown.text = String.format(Locale.getDefault(), "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        if (prefs.getBoolean(TimerService.KEY_RUNNING, false)) status.text = "Timer running"
        else if (remaining == 0L) status.text = "Ready / completed"
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }
}

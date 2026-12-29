package com.regainstudy.focus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

class ReGainApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val timerChannel = NotificationChannel(
                CHANNEL_FOCUS_TIMER,
                "Active Study Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows your running Pomodoro or Deep Focus timer and ambient audio controls"
                setShowBadge(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_FOCUS_ALERTS,
                "Session Milestones & Blocker Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a study session completes or a distraction is blocked"
            }

            nm.createNotificationChannel(timerChannel)
            nm.createNotificationChannel(alertsChannel)
        }
    }

    companion object {
        const val CHANNEL_FOCUS_TIMER = "focus_timer_channel"
        const val CHANNEL_FOCUS_ALERTS = "focus_alerts_channel"
    }
}

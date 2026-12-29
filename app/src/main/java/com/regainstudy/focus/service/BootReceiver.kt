package com.regainstudy.focus.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.regainstudy.focus.data.FocusRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Ensure repository initializes cleanly on boot; AccessibilityService restarts automatically if enabled
            FocusRepository.getInstance(context)
        }
    }
}

package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class SolioBootReceiver : BroadcastReceiver() {
    private val TAG = "SolioBootReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Device booted. Rescheduling Solio reminders...")
            NotificationScheduler.scheduleReminder(context)
        }
    }
}

package com.andalushospital.warddoctor.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires scheduled ward notifications (Vitals rounds, Paperwork/Charting reminders, Critical Alerts,
 * and Timed Clinical Tasks) on the exact category channel & distinct alert sound even when the app is closed.
 */
class WardAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val category = WardNotificationCategory.fromId(intent.getStringExtra(WardNotificationManager.EXTRA_CATEGORY))
        val title = intent.getStringExtra(WardNotificationManager.EXTRA_TITLE) ?: category.titleAr
        val body = intent.getStringExtra(WardNotificationManager.EXTRA_BODY) ?: category.subtitleAr
        val notifId = intent.getIntExtra(WardNotificationManager.EXTRA_NOTIF_ID, (System.currentTimeMillis() % 100_000L).toInt())
        val rev = intent.getIntExtra(WardNotificationManager.EXTRA_REV, 1)
        val vibrate = intent.getBooleanExtra(WardNotificationManager.EXTRA_VIBRATE, true)

        val prefs = WardNotificationPrefs(
            masterEnabled = true,
            vibrationEnabled = vibrate,
            channelRevision = rev
        )
        WardNotificationManager.showNotification(
            context = context,
            category = category,
            notificationId = notifId,
            title = title,
            body = body,
            prefs = prefs
        )
    }
}

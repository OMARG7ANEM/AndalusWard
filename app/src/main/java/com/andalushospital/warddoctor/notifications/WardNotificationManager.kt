package com.andalushospital.warddoctor.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.andalushospital.warddoctor.MainActivity
import com.andalushospital.warddoctor.R
import com.andalushospital.warddoctor.data.entity.WardTaskEntity
import com.andalushospital.warddoctor.data.model.TaskCategory

enum class WardBuiltInTone(
    val spec: String,
    val rawResName: String,
    val labelAr: String,
    val labelEn: String
) {
    VITALS("builtin:tone_vitals", "tone_vitals", "نغمة الفيتله — نبضة مونيتور", "Vitals Monitor Pulse"),
    PAPERWORK("builtin:tone_paperwork", "tone_paperwork", "نغمة التشييت — رنة هادئة", "Paperwork Soft Chime"),
    CRITICAL("builtin:tone_critical", "tone_critical", "نغمة الحالات الخطيرة — إنذار مميز", "Critical Escalation Alarm"),
    TASK("builtin:tone_task", "tone_task", "نغمة المواعيد — جرس متابعة", "Follow-Up Clinical Bell"),
    SYSTEM("system", "", "نغمة الهاتف الافتراضية", "Phone Default Sound"),
    SILENT("silent", "", "صامت (إشعار مرئي فقط)", "Silent (Visual Only)");

    companion object {
        fun fromSpec(spec: String): WardBuiltInTone? =
            entries.firstOrNull { it.spec.equals(spec.trim(), ignoreCase = true) }
    }
}

enum class WardNotificationCategory(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val defaultTone: WardBuiltInTone,
    val vibrationPattern: LongArray
) {
    VITALS(
        id = "vitals",
        titleAr = "العلامات الحيوية (الفيتله)",
        titleEn = "Vitals Round & Checks",
        subtitleAr = "لفة الفيتله كل 4 ساعات ومتابعة الضغط والأكسجين",
        subtitleEn = "Vitals rounds & BP / SpO2 rechecks",
        defaultTone = WardBuiltInTone.VITALS,
        vibrationPattern = longArrayOf(0, 180, 120, 180)
    ),
    PAPERWORK(
        id = "paperwork",
        titleAr = "التشييت والأوراق",
        titleEn = "Paper Charting & Sheets",
        subtitleAr = "تشييت Drug Sheet و Once وأوراق الدخول والتقارير",
        subtitleEn = "Drug Sheet, Once Sheet, Admission & Reports",
        defaultTone = WardBuiltInTone.PAPERWORK,
        vibrationPattern = longArrayOf(0, 140, 100, 120)
    ),
    CRITICAL(
        id = "critical",
        titleAr = "الحالات الخطيرة والحرجة",
        titleEn = "Critical & Urgent Alerts",
        subtitleAr = "تنبيهات NEWS2 المرتفعة، هبوط الأكسجين/الضغط والمهام العاجلة",
        subtitleEn = "High NEWS2, critical vitals & urgent follow-ups",
        defaultTone = WardBuiltInTone.CRITICAL,
        vibrationPattern = longArrayOf(0, 320, 140, 320, 140, 420)
    ),
    TASK(
        id = "task",
        titleAr = "مواعيد ومهام الدور",
        titleEn = "Timed Ward Tasks & Orders",
        subtitleAr = "مواعيد التحاليل والأشعة ونقل الدم والاتصال بالأطباء",
        subtitleEn = "Labs, radiology, blood & doctor callback reminders",
        defaultTone = WardBuiltInTone.TASK,
        vibrationPattern = longArrayOf(0, 200, 120, 200)
    );

    companion object {
        fun fromId(raw: String?): WardNotificationCategory =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: TASK
    }
}

data class WardNotificationPrefs(
    val masterEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val vitalsEnabled: Boolean = true,
    val paperworkEnabled: Boolean = true,
    val criticalEnabled: Boolean = true,
    val taskEnabled: Boolean = true,
    val vitalsSoundSpec: String = WardBuiltInTone.VITALS.spec,
    val paperworkSoundSpec: String = WardBuiltInTone.PAPERWORK.spec,
    val criticalSoundSpec: String = WardBuiltInTone.CRITICAL.spec,
    val taskSoundSpec: String = WardBuiltInTone.TASK.spec,
    val channelRevision: Int = 1
) {
    fun isCategoryEnabled(category: WardNotificationCategory): Boolean =
        masterEnabled && when (category) {
            WardNotificationCategory.VITALS -> vitalsEnabled
            WardNotificationCategory.PAPERWORK -> paperworkEnabled
            WardNotificationCategory.CRITICAL -> criticalEnabled
            WardNotificationCategory.TASK -> taskEnabled
        }

    fun soundSpecFor(category: WardNotificationCategory): String = when (category) {
        WardNotificationCategory.VITALS -> vitalsSoundSpec.ifBlank { category.defaultTone.spec }
        WardNotificationCategory.PAPERWORK -> paperworkSoundSpec.ifBlank { category.defaultTone.spec }
        WardNotificationCategory.CRITICAL -> criticalSoundSpec.ifBlank { category.defaultTone.spec }
        WardNotificationCategory.TASK -> taskSoundSpec.ifBlank { category.defaultTone.spec }
    }
}

/**
 * Full-featured Ward Clinical Notification & Distinct Alert Sound Engine:
 * - 4 dedicated Android Notification Channels (Vitals, Paperwork, Critical, Timed Tasks), each with
 *   its own distinct built-in clinical chime (res/raw WAV) OR any custom phone ringtone picked by the doctor.
 * - Uses versioned channel IDs (`andalus_<cat>_v<rev>`) so changing sounds in Settings takes effect
 *   IMMEDIATELY on Android 8–16 without uninstalling!
 * - Schedules exact AlarmManager reminders that fire reliably even when the app is closed.
 */
object WardNotificationManager {
    const val EXTRA_CATEGORY = "extra_ward_notif_category"
    const val EXTRA_TITLE = "extra_ward_notif_title"
    const val EXTRA_BODY = "extra_ward_notif_body"
    const val EXTRA_NOTIF_ID = "extra_ward_notif_id"
    const val EXTRA_REV = "extra_ward_notif_rev"
    const val EXTRA_VIBRATE = "extra_ward_notif_vibrate"

    private const val VITALS_ROUND_REQ_CODE = 77001

    private var activeMediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null

    fun channelId(category: WardNotificationCategory, revision: Int): String =
        "andalus_${category.id}_v${revision.coerceAtLeast(1)}"

    fun categoryForTask(task: WardTaskEntity): WardNotificationCategory = when {
        task.isUrgent -> WardNotificationCategory.CRITICAL
        task.category == TaskCategory.PAPERWORK -> WardNotificationCategory.PAPERWORK
        task.category == TaskCategory.VITALS_FOLLOWUP || task.category == TaskCategory.POST_OP_CHECK ->
            WardNotificationCategory.VITALS
        else -> WardNotificationCategory.TASK
    }

    fun isCustomPhoneTone(spec: String): Boolean = spec.startsWith("uri:")

    fun customToneUriString(spec: String): String =
        spec.removePrefix("uri:").substringBefore("|").trim()

    fun customToneLabel(spec: String, ar: Boolean): String {
        val label = spec.removePrefix("uri:").substringAfter("|", "").trim()
        return label.ifBlank { if (ar) "نغمة مخصصة من الهاتف" else "Custom Phone Tone" }
    }

    fun buildCustomToneSpec(uri: Uri, title: String): String =
        "uri:${uri}|${title.replace("|", " ").trim()}"

    fun soundDisplayLabel(spec: String, ar: Boolean): String {
        WardBuiltInTone.fromSpec(spec)?.let { return if (ar) it.labelAr else it.labelEn }
        if (isCustomPhoneTone(spec)) return "♪ ${customToneLabel(spec, ar)}"
        return if (ar) "نغمة مخصصة" else "Custom Tone"
    }

    fun resolveSoundUri(context: Context, spec: String): Uri? {
        val clean = spec.trim()
        if (clean.equals(WardBuiltInTone.SILENT.spec, ignoreCase = true)) return null
        if (clean.equals(WardBuiltInTone.SYSTEM.spec, ignoreCase = true) || clean.isBlank()) {
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
        val builtIn = WardBuiltInTone.fromSpec(clean)
        if (builtIn != null && builtIn.rawResName.isNotBlank()) {
            val resId = context.resources.getIdentifier(builtIn.rawResName, "raw", context.packageName)
            if (resId != 0) {
                return Uri.parse("android.resource://${context.packageName}/$resId")
            }
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
        if (isCustomPhoneTone(clean)) {
            val uriStr = customToneUriString(clean)
            if (uriStr.isNotBlank()) return runCatching { Uri.parse(uriStr) }.getOrNull()
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannels(context: Context, prefs: WardNotificationPrefs, ar: Boolean = true) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val rev = prefs.channelRevision.coerceAtLeast(1)

        // Clean up superseded channel revisions for our 4 categories
        runCatching {
            nm.notificationChannels.forEach { ch ->
                val id = ch.id ?: return@forEach
                val matchesOurs = WardNotificationCategory.entries.any { cat ->
                    id.startsWith("andalus_${cat.id}_v") && id != channelId(cat, rev)
                }
                if (matchesOurs) {
                    nm.deleteNotificationChannel(id)
                }
            }
        }

        WardNotificationCategory.entries.forEach { cat ->
            val id = channelId(cat, rev)
            if (nm.getNotificationChannel(id) != null) return@forEach

            val soundSpec = prefs.soundSpecFor(cat)
            val soundUri = resolveSoundUri(context, soundSpec)
            val importance = if (cat == WardNotificationCategory.CRITICAL) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_HIGH
            }
            val channel = NotificationChannel(
                id,
                if (ar) cat.titleAr else cat.titleEn,
                importance
            ).apply {
                description = if (ar) cat.subtitleAr else cat.subtitleEn
                enableLights(true)
                enableVibration(prefs.vibrationEnabled)
                if (prefs.vibrationEnabled) vibrationPattern = cat.vibrationPattern
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                if (soundUri != null) {
                    val audioAttrs = AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(
                            if (cat == WardNotificationCategory.CRITICAL) AudioAttributes.USAGE_ALARM
                            else AudioAttributes.USAGE_NOTIFICATION_EVENT
                        )
                        .build()
                    setSound(soundUri, audioAttrs)
                } else {
                    setSound(null, null)
                }
            }
            runCatching { nm.createNotificationChannel(channel) }
        }
    }

    fun openSystemChannelSettings(context: Context, category: WardNotificationCategory, prefs: WardNotificationPrefs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        ensureChannels(context, prefs)
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId(category, prefs.channelRevision))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** Immediately plays the chosen sound (built-in WAV or custom phone ringtone) so the doctor can audition it. */
    fun previewSound(context: Context, soundSpec: String) {
        stopPreview()
        val uri = resolveSoundUri(context, soundSpec) ?: return
        runCatching {
            if (uri.scheme == "android.resource") {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .build()
                    )
                    setDataSource(context, uri)
                    setOnCompletionListener {
                        runCatching { it.release() }
                        if (activeMediaPlayer === it) activeMediaPlayer = null
                    }
                    prepare()
                    start()
                }
                activeMediaPlayer = mp
            } else {
                val rt = RingtoneManager.getRingtone(context, uri)
                activeRingtone = rt
                rt?.play()
            }
        }
    }

    fun stopPreview() {
        runCatching {
            activeMediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
            activeMediaPlayer = null
        }
        runCatching {
            activeRingtone?.stop()
            activeRingtone = null
        }
    }

    fun showNotification(
        context: Context,
        category: WardNotificationCategory,
        notificationId: Int,
        title: String,
        body: String,
        prefs: WardNotificationPrefs,
        ar: Boolean = true
    ): Boolean {
        if (!prefs.isCategoryEnabled(category)) return false
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context, prefs, ar = ar)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = resolveSoundUri(context, prefs.soundSpecFor(category))
        val priority = if (category == WardNotificationCategory.CRITICAL) {
            NotificationCompat.PRIORITY_MAX
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val builder = NotificationCompat.Builder(context, channelId(category, prefs.channelRevision))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setCategory(
                if (category == WardNotificationCategory.CRITICAL) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_REMINDER
            )
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (soundUri != null) builder.setSound(soundUri) else builder.setSilent(true)
            if (prefs.vibrationEnabled) builder.setVibrate(category.vibrationPattern)
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun sendTestNotification(context: Context, category: WardNotificationCategory, prefs: WardNotificationPrefs, ar: Boolean): Boolean {
        val (title, body) = when (category) {
            WardNotificationCategory.VITALS -> if (ar) {
                "🩺 موعد الفيتله — الدور الخامس" to "حان وقت لفة العلامات الحيوية (الضغط، النبض، الأكسجين، الوعي)"
            } else {
                "🩺 Vitals Round Due — 5th Floor" to "Time to record BP, Pulse, SpO2 & GCS for active rooms"
            }
            WardNotificationCategory.PAPERWORK -> if (ar) {
                "📋 تذكير التشييت — غرفة 504" to "مطلوب تشييت Drug Sheet وورقة Once في ملف المريض الورقي"
            } else {
                "📋 Paperwork Reminder — Room 504" to "Transcribe Drug Sheet & Once Sheet onto patient paper file"
            }
            WardNotificationCategory.CRITICAL -> if (ar) {
                "🚨 تنبيه حالة حرجة — غرفة 501" to "قراءة حرجة تحتاج تقييماً فورياً وتبليغ الاستشاري!"
            } else {
                "🚨 Critical Case Alert — Room 501" to "High-risk clinical alert — evaluate immediately & notify Consultant!"
            }
            WardNotificationCategory.TASK -> if (ar) {
                "⏰ موعد مهمة متابعة — غرفة 502" to "متابعة نتيجة التحاليل وتبليغ الطبيب المعالج"
            } else {
                "⏰ Ward Follow-Up Due — Room 502" to "Check pending lab result & update attending physician"
            }
        }
        return showNotification(
            context = context,
            category = category,
            notificationId = 88000 + category.ordinal,
            title = title,
            body = body,
            prefs = prefs,
            ar = ar
        )
    }

    fun scheduleTaskReminder(context: Context, task: WardTaskEntity, prefs: WardNotificationPrefs, ar: Boolean = true) {
        val dueAt = task.dueAt ?: return
        if (task.isCompleted || task.id <= 0L) return
        val category = categoryForTask(task)
        if (!prefs.isCategoryEnabled(category)) return

        val now = System.currentTimeMillis()
        val triggerAt = dueAt.coerceAtLeast(now + 2_000L)
        val roomTag = task.roomNumber?.let { if (ar) "غرفة $it — " else "Room $it — " }.orEmpty()
        val titlePrefix = when (category) {
            WardNotificationCategory.CRITICAL -> "🚨 "
            WardNotificationCategory.VITALS -> "🩺 "
            WardNotificationCategory.PAPERWORK -> "📋 "
            WardNotificationCategory.TASK -> "⏰ "
        }
        val title = "$titlePrefix$roomTag${task.title}"
        val body = task.details.ifBlank {
            if (ar) "موعد مهمة: ${category.titleAr}" else "Scheduled reminder: ${category.titleEn}"
        }
        val reqCode = (100_000 + (task.id % 500_000L)).toInt()
        scheduleAlarmIntent(context, reqCode, triggerAt, category, title, body, prefs)
    }

    fun cancelTaskReminder(context: Context, taskId: Long) {
        if (taskId <= 0L) return
        val reqCode = (100_000 + (taskId % 500_000L)).toInt()
        cancelAlarmIntent(context, reqCode)
    }

    fun scheduleVitalsRoundReminder(
        context: Context,
        intervalHours: Int,
        floorTitle: String,
        prefs: WardNotificationPrefs,
        ar: Boolean = true
    ) {
        if (!prefs.isCategoryEnabled(WardNotificationCategory.VITALS)) {
            cancelAlarmIntent(context, VITALS_ROUND_REQ_CODE)
            return
        }
        val triggerAt = System.currentTimeMillis() + intervalHours.coerceIn(1, 12) * 3_600_000L
        val title = if (ar) "🩺 موعد لفة الفيتله — $floorTitle" else "🩺 Vitals Round Due — $floorTitle"
        val body = if (ar) {
            "مرّت $intervalHours ساعات — افتح لفة العلامات الحيوية لتسجيل الضغط والأكسجين للغرف"
        } else {
            "$intervalHours hours elapsed — open Vitals Round to check active rooms"
        }
        scheduleAlarmIntent(context, VITALS_ROUND_REQ_CODE, triggerAt, WardNotificationCategory.VITALS, title, body, prefs)
    }

    private fun scheduleAlarmIntent(
        context: Context,
        requestCode: Int,
        triggerAtMs: Long,
        category: WardNotificationCategory,
        title: String,
        body: String,
        prefs: WardNotificationPrefs
    ) {
        ensureChannels(context, prefs)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, WardAlarmReceiver::class.java).apply {
            putExtra(EXTRA_CATEGORY, category.id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_NOTIF_ID, requestCode)
            putExtra(EXTRA_REV, prefs.channelRevision)
            putExtra(EXTRA_VIBRATE, prefs.vibrationEnabled)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else true
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
        }
    }

    private fun cancelAlarmIntent(context: Context, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, WardAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching {
            am.cancel(pi)
            pi.cancel()
        }
    }
}

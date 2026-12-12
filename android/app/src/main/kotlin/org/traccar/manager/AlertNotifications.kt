package org.traccar.manager

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build

object AlertNotifications {
    const val CHANNEL = "elite_vehicle_alerts"
    // Ongoing background-connection notice. Minimum importance: no status-bar icon, collapsed in the shade.
    // (Channel importance can't be lowered after creation, so this replaces "elite_alert_connection".)
    const val CONNECTION = "elite_alert_status"
    // Critical alerts ring on the alarm stream and repeat until the user stops them.
    const val CRITICAL = "elite_critical_alerts"
    const val ACTION_OPEN_ALERTS = "ELITE_ALERTS"
    const val EXTRA_EVENT_ID = "eventId"

    // Keep in sync with CRITICAL_EVENT_TYPES in traccar-web/src/common/util/criticalAlerts.js.
    private val CRITICAL_TYPES = setOf("geofenceExit")
    private const val VEHICLE_TAG = "elite-vehicle-alert"
    private const val CRITICAL_TAG = "elite-critical-alert"
    private val VIBRATION = longArrayOf(0, 800, 400, 800, 400, 800)
    private val seen = LinkedHashSet<String>()

    fun isCritical(type: String) = type in CRITICAL_TYPES

    private fun alarmSound(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.critical_alarm}")

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Vehicle alerts", NotificationManager.IMPORTANCE_HIGH))
            manager.deleteNotificationChannel("elite_alert_connection")
            manager.createNotificationChannel(NotificationChannel(CONNECTION, "Background alert status", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Shown while Elite Auto Tracker listens for vehicle alerts in the background"
                setShowBadge(false)
            })
            manager.createNotificationChannel(NotificationChannel(CRITICAL, "Critical vehicle alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alarm for critical events such as a vehicle leaving its geofence"
                setSound(alarmSound(context), alarmAttributes)
                enableVibration(true)
                vibrationPattern = VIBRATION
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            })
        }
    }

    fun builder(context: Context, channel: String): Notification.Builder =
        if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, channel) else Notification.Builder(context)

    fun open(context: Context, id: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("elite-alert://event/${id ?: "home"}")
            action = if (id == null) "ELITE_HOME" else "ELITE_ALERT"
            if (id != null) putExtra(EXTRA_EVENT_ID, id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(context, id?.hashCode() ?: 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Opens the app on the Alerts page; MainActivity silences the alarm when it receives this. */
    private fun openAlerts(context: Context, id: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse("elite-alert://alerts/$id")
            action = ACTION_OPEN_ALERTS
            putExtra(EXTRA_EVENT_ID, id)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun stopAlarm(context: Context, id: String): PendingIntent {
        val intent = Intent(context, AlertActionReceiver::class.java).apply {
            data = Uri.parse("elite-alert://stop/$id")
            action = AlertActionReceiver.ACTION_STOP
            putExtra(EXTRA_EVENT_ID, id)
        }
        return PendingIntent.getBroadcast(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun accept(manager: NotificationManager, id: String): Boolean {
        if (!manager.areNotificationsEnabled() || id.toLongOrNull() == null || !seen.add(id)) return false
        if (seen.size > 200) seen.remove(seen.first())
        return true
    }

    @Synchronized fun show(context: Context, id: String, title: String, body: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!accept(manager, id)) return
        manager.notify(VEHICLE_TAG, id.hashCode(), builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title).setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setColor(android.graphics.Color.rgb(36, 104, 232)).setContentIntent(open(context, id))
            .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_EVENT).build())
    }

    @Suppress("DEPRECATION")
    @Synchronized fun showCritical(context: Context, id: String, body: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!accept(manager, id)) return
        val icon = Icon.createWithResource(context, R.drawable.ic_stat_notify)
        val builder = builder(context, CRITICAL).setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Critical alert").setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setColor(android.graphics.Color.rgb(211, 47, 47))
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openAlerts(context, id))
            .setOngoing(true)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(icon, "Stop alert", stopAlarm(context, id)).build())
            .addAction(Notification.Action.Builder(icon, "See alert", openAlerts(context, id)).build())
        if (Build.VERSION.SDK_INT < 26) {
            // Before Android 8 the sound and priority are set per notification instead of per channel.
            builder.setPriority(Notification.PRIORITY_MAX).setSound(alarmSound(context), alarmAttributes)
                .setVibrate(VIBRATION)
        }
        val notification = builder.build()
        // Repeat the alarm sound until the notification is stopped, opened or dismissed.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.notify(CRITICAL_TAG, id.hashCode(), notification)
    }

    fun dismissCritical(context: Context, id: String?) {
        if (id != null) context.getSystemService(NotificationManager::class.java).cancel(CRITICAL_TAG, id.hashCode())
    }

    @Synchronized fun clear(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancelAll()
        seen.clear()
    }
}

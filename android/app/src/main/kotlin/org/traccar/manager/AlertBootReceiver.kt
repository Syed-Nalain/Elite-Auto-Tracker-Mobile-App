package org.traccar.manager

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class AlertBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && AlertCredentials.read(context) != null) {
            try {
                val service = Intent(context, VehicleAlertService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
            } catch (_: Exception) { /* Android may require the user to reopen the app. */ }
        }
    }
}

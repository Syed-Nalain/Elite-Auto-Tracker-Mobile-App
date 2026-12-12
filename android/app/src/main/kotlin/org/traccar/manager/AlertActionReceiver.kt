package org.traccar.manager

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the "Stop alert" button on critical alert notifications. */
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP) {
            AlertNotifications.dismissCritical(context, intent.getStringExtra(AlertNotifications.EXTRA_EVENT_ID))
        }
    }

    companion object {
        const val ACTION_STOP = "org.traccar.manager.STOP_CRITICAL_ALERT"
    }
}

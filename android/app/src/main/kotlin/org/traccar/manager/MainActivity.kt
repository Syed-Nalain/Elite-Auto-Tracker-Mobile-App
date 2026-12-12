package org.traccar.manager

import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import android.content.Intent
import android.os.Build
import android.net.Uri

class MainActivity : FlutterFragmentActivity() {
    private var bridge: MethodChannel? = null
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        bridge = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "elite/notifications")
        bridge?.setMethodCallHandler { call, result ->
            when (call.method) {
                "initialize" -> { AlertNotifications.initialize(this); result.success(null) }
                "initialRoute" -> {
                    val route = intent?.let { routeFor(it) }
                    intent?.action = "ELITE_HOME"
                    result.success(route)
                }
                "start" -> {
                    val url = call.argument<String>("url")
                    val token = call.argument<String>("token")
                    if (url.isNullOrBlank() || token.isNullOrBlank() || Uri.parse(url).scheme !in listOf("http", "https")) {
                        result.error("INVALID_SERVER", "A signed-in server connection is required", null)
                    } else {
                        try {
                            if (AlertCredentials.read(this) != (url to token)) AlertNotifications.clear(this)
                            AlertCredentials.save(this, url, token)
                            val service = Intent(this, VehicleAlertService::class.java)
                            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
                            result.success(null)
                        } catch (_: Exception) { result.error("ALERT_SERVICE", "Unable to start background alerts. Reopen the app to retry.", null) }
                    }
                }
                "stop" -> {
                    AlertCredentials.clear(this)
                    stopService(Intent(this, VehicleAlertService::class.java))
                    AlertNotifications.clear(this)
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFor(intent)?.let { bridge?.invokeMethod("openRoute", it) }
    }

    /** Every alert notification opens the Alerts section; opening a critical alert also silences its alarm. */
    private fun routeFor(intent: Intent): String? = when (intent.action) {
        AlertNotifications.ACTION_OPEN_ALERTS -> {
            AlertNotifications.dismissCritical(this, intent.getStringExtra(AlertNotifications.EXTRA_EVENT_ID))
            "/alerts"
        }
        "ELITE_ALERT" -> "/alerts"
        else -> null
    }
}

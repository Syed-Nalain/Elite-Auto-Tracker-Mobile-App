package org.traccar.manager

import android.app.Service
import android.app.Notification
import android.content.Intent
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.text.Html
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class VehicleAlertService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder().pingInterval(30, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var running = false
    private var retryDelay = 2000L
    private var configuration: Pair<String, String>? = null

    private fun status(text: String): Notification = AlertNotifications.builder(this, AlertNotifications.CONNECTION)
        .setSmallIcon(R.drawable.ic_stat_notify).setContentTitle("Elite Auto Tracker")
        .setContentText(text).setContentIntent(AlertNotifications.open(this)).setOngoing(true)
        .setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE).build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val saved = AlertCredentials.read(this)
        if (saved == null || !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) {
            stopSelf(); return START_NOT_STICKY
        }
        if (running && configuration == saved) return START_STICKY
        configuration = saved
        running = true
        AlertNotifications.initialize(this)
        startForeground(700001, status("Connecting vehicle alerts…"))
        connect()
        return START_STICKY
    }

    private fun connect() {
        if (!running) return
        socket?.cancel()
        val (base, token) = configuration ?: return
        val endpoint = base.trimEnd('/').replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/api/socket"
        try {
            socket = client.newWebSocket(Request.Builder().url(endpoint).header("Authorization", "Bearer $token").build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (!running || socket !== webSocket) { webSocket.close(1000, null); return }
                    retryDelay = 2000
                    getSystemService(android.app.NotificationManager::class.java).notify(700001, status("Vehicle alerts are on"))
                }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (!running || socket !== webSocket) return
                    try {
                        val events = JSONObject(text).optJSONArray("events") ?: return
                        for (index in 0 until events.length()) {
                            val event = events.getJSONObject(index)
                            val raw = event.optJSONObject("attributes")?.optString("message").orEmpty()
                            val body = if (raw.isBlank()) "Vehicle alert: ${event.optString("type")}" else Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
                            val id = event.getLong("id").toString()
                            if (AlertNotifications.isCritical(event.optString("type"))) {
                                AlertNotifications.showCritical(this@VehicleAlertService, id, body)
                            } else {
                                AlertNotifications.show(this@VehicleAlertService, id, "Elite Auto Tracker", body)
                            }
                        }
                    } catch (_: Exception) { /* Discard malformed server messages; never log credentials. */ }
                }
                override fun onFailure(webSocket: WebSocket, error: Throwable, response: Response?) {
                    if (!running || socket !== webSocket) return
                    if (response?.code == 401 || response?.code == 403) {
                        if (AlertCredentials.read(this@VehicleAlertService) == configuration) {
                            AlertCredentials.clear(this@VehicleAlertService); stopSelf()
                        }
                        return
                    }
                    reconnect()
                }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (running && socket === webSocket) reconnect()
                }
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }
            })
        } catch (_: Exception) { reconnect() }
    }

    private fun reconnect() {
        getSystemService(android.app.NotificationManager::class.java).notify(700001, status("Reconnecting vehicle alerts…"))
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ connect() }, retryDelay)
        retryDelay = (retryDelay * 2).coerceAtMost(60000)
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        socket?.cancel()
        client.dispatcher.executorService.shutdown()
        super.onDestroy()
    }
}

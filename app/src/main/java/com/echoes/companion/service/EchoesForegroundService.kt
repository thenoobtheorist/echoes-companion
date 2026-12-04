package com.echoes.companion.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.echoes.companion.MainActivity
import com.echoes.companion.network.EchoesServerManager
import com.echoes.companion.network.InboundCommand
import com.echoes.companion.telecom.CallStateMonitor
import com.echoes.companion.telecom.OutboundDialer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class EchoesForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var serverManager: EchoesServerManager
    private lateinit var callStateMonitor: CallStateMonitor
    private lateinit var outboundDialer: OutboundDialer

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        outboundDialer = OutboundDialer(this)
        serverManager = EchoesServerManager(this) { command ->
            when (command) {
                is InboundCommand.DialCall -> outboundDialer.placeCall(command.number)
                is InboundCommand.DismissNotification -> EchoesServiceBridge.dismissNotification(command.id)
            }
        }
        callStateMonitor = CallStateMonitor(this) { state, number, contactName ->
            EchoesServiceBridge.postCallStateEvent(state, number, contactName)
        }

        serviceScope.launch {
            serverManager.connectionState.collect { state ->
                EchoesServiceBridge.updateConnectionState(state)
                updateForegroundNotification(
                    macName = state.connectedMacHostname,
                    ip = state.localIp
                )
            }
        }

        serviceScope.launch {
            EchoesServiceBridge.outboundJson.collect { json ->
                serverManager.sendJson(json)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(macName = null, ip = "Starting...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        serverManager.start()
        callStateMonitor.start()
        return START_STICKY
    }

    override fun onDestroy() {
        callStateMonitor.stop()
        serverManager.destroy()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Echoes Continuity Bridge",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Maintains local mDNS discovery and TCP continuity with your Mac."
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun updateForegroundNotification(macName: String?, ip: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(macName, ip))
    }

    private fun buildNotification(macName: String?, ip: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = if (macName != null) {
            "Connected to $macName • $ip:49152"
        } else {
            "Broadcasting _echoes._tcp on $ip:49152"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Echoes Companion Active")
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "echoes_sync_channel"
        private const val NOTIFICATION_ID = 49152
        const val ACTION_START = "com.echoes.companion.action.START"
        const val ACTION_STOP = "com.echoes.companion.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, EchoesForegroundService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EchoesForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

package com.capji.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.capji.vpn.R
import com.capji.vpn.activities.MainActivity
import com.capji.vpn.data.Countries
import com.capji.vpn.data.Format
import com.capji.vpn.data.SettingsStore
import java.util.Locale

/**
 * Persistent foreground notification for WireGuard sessions (the OpenVPN engine shows its own, with the
 * same content): country/profile name, live download/upload speed and a one-tap Disconnect action.
 */
class TunnelNotificationService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var foregroundStarted = false

    private val tick = object : Runnable {
        override fun run() {
            val manager = ConnectionManager.peek()
            if (manager == null || manager.state.value.phase != Phase.CONNECTED) {
                stopSelfCleanly()
                return
            }
            update(manager)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ConnectionManager.peek()?.disconnect()
            stopSelfCleanly()
            return START_NOT_STICKY
        }
        ensureChannel()
        val manager = ConnectionManager.peek()
        val notification = build(manager)
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 1000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun update(manager: ConnectionManager) {
        if (!foregroundStarted) return
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, build(manager))
    }

    private fun stopSelfCleanly() {
        handler.removeCallbacks(tick)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun build(manager: ConnectionManager?): Notification {
        val state = manager?.state?.value
        val traffic = manager?.traffic?.value
        val arabic = when (SettingsStore(this).language) {
            SettingsStore.LANG_AR -> true
            SettingsStore.LANG_EN -> false
            else -> Locale.getDefault().language == "ar"
        }
        val label = state?.label
        val name = when {
            label == null -> getString(R.string.app_name)
            label.countryCode != null -> Countries.flag(label.countryCode) + " " + (if (arabic) label.nameAr else label.nameEn)
            else -> "🔒 " + (if (arabic) label.nameAr else label.nameEn)
        }
        val text = getString(
            R.string.notif_speed,
            Format.speed(traffic?.downBps ?: 0),
            Format.speed(traffic?.upBps ?: 0),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, TunnelNotificationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_capji)
            .setContentTitle(getString(R.string.notif_title, name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_disconnect), stop)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "capji_tunnel"
        private const val NOTIFICATION_ID = 7101
        private const val ACTION_STOP = "com.capji.vpn.action.STOP_TUNNEL"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, TunnelNotificationService::class.java))
        }
    }
}

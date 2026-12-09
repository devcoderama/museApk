package id.devcoderama.museapk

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

/**
 * Foreground service (specialUse) yang menjaga slot akun tetap hangat di background.
 * Opt-in eksplisit pengguna: hanya berjalan bila [setEnabled] dipanggil dengan true.
 */
class KeepAliveService : Service() {

    companion object {
        private const val CHANNEL = "keep_alive"
        private const val KEY_ENABLED = "enabled"
        private const val NOTIF_ID = 7601
        private const val PREFS = "keep_alive"

        internal fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

        internal fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
            if (enabled) {
                start(context)
            } else {
                context.stopService(Intent(context, KeepAliveService::class.java))
            }
        }

        internal fun ensureRunning(context: Context) {
            if (isEnabled(context)) start(context)
        }

        private fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, KeepAliveService::class.java))
            } catch (_: Exception) {
                // startForegroundService bisa gagal bila aplikasi dibatasi background; abaikan.
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
        if (notificationManager != null) {
            val channel = NotificationChannel(
                CHANNEL, "Jaga slot tetap hidup", NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Menjaga slot hangat tetap hidup"
            channel.setShowBadge(false)
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, 0)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopForeground(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(Lang.tr(this, "Multi Muse menjaga slot tetap hidup"))
            .setContentText(
                Lang.tr(this, "Slot hangat dijaga agar tidak ditutup Android. Ketuk untuk membuka.")
            )
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }
}

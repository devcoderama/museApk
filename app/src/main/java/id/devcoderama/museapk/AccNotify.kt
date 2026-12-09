package id.devcoderama.museapk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import id.devcoderama.museapk.R

/**
 * Notifikasi pesan baru per akun. Mengetuk notifikasi membuka activity
 * slot yang bersangkutan.
 */
object AccNotify {
    private val ACCOUNTS: Array<Class<*>> = arrayOf(
        Acc1Activity::class.java,
        Acc2Activity::class.java,
        Acc3Activity::class.java,
        Acc4Activity::class.java,
        Acc5Activity::class.java,
        Acc6Activity::class.java,
        Acc7Activity::class.java,
        Acc8Activity::class.java,
        Acc9Activity::class.java,
        Acc10Activity::class.java
    )
    private const val CH_ACC = "acc_msgs"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CH_ACC) != null) return
        val channel = NotificationChannel(
            CH_ACC,
            Lang.tr(context, "Akun Muse"),
            NotificationManager.IMPORTANCE_HIGH
        )
        channel.description = Lang.tr(context, "Pesan baru di salah satu akun Muse")
        manager.createNotificationChannel(channel)
    }

    fun post(context: Context, slot: Int, title: String, snippet: String?) {
        ensureChannel(context)
        val text = if (!snippet.isNullOrEmpty()) {
            Lang.t(context, "Pesan baru: ", "New message: ") + snippet
        } else {
            Lang.tr(context, "Ada pesan baru di akun ini")
        }
        val intent = Intent(context, ACCOUNTS[slot - 1]).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val notification = Notification.Builder(context, CH_ACC)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    44224 + slot,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setAutoCancel(true)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(slot + 707584, notification)
    }
}

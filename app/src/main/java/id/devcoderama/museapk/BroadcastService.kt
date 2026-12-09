package id.devcoderama.museapk

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/**
 * Foreground service (dataSync) pengirim broadcast: mengirim satu pesan sebagai chat
 * baru ke tiap akun yang dipilih, satu per satu.
 *
 * Alur per slot: siarkan [BaseAccountActivity.ACTION_BROADCAST_RUN] ke proses akun,
 * tunggu ACK (akun sudah menerima tugas), lalu tunggu front-ack (activity akun sudah
 * tampil di depan) sambil mem-poll hasil via [BroadcastStore]. Slot yang gagal karena
 * alasan teknis dicoba sekali lagi; alasan yang sudah pasti (belum login, tidak
 * merespons, terkirim tapi belum terverifikasi, timeout sesudah kirim) tidak diulang.
 * Progres + status jalan tersimpan di SharedPreferences "broadcast_state" sehingga
 * [BroadcastActivity] bisa menampilkan progres meski activity-nya dibuat ulang.
 */
class BroadcastService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Int>()
    private val retriedSlots = HashSet<Int>()
    private val failureSummaries = ArrayList<String>()

    private var attemptStart: Long = 0
    private var awaitingAck: Boolean = false
    private var awaitingFront: Boolean = false
    private var failCount: Int = 0
    private var jobId: Long = 0
    private var launchStart: Long = 0
    private var message: String? = null
    private var okCount: Int = 0
    private var running: Boolean = false
    private var totalSelected: Int = 0
    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeRun: Boolean = false
    private var currentSlot: Int = -1

    /** Poll tiap 500 ms: baca hasil slot, cek ACK/front-ack, dan terapkan timeout. */
    private val pollTick: Runnable = Runnable {
        if (!running || currentSlot < 0) return@Runnable
        BroadcastStore.writeActiveJob(this, jobId)
        val result = BroadcastStore.readResult(this, jobId, currentSlot)
        if (result != null) {
            handleResult(result)
            return@Runnable
        }
        val now = System.currentTimeMillis()
        if (!awaitingAck) {
            if (awaitingFront) {
                if (BroadcastStore.hasFrontAck(this, jobId, currentSlot)) {
                    awaitingFront = false
                } else if (now - launchStart > FRONT_WAIT_MS) {
                    awaitingFront = false
                    handleResult("FAIL\tslot tidak merespons")
                    return@Runnable
                }
            } else if (now - attemptStart > WATCHDOG_MS) {
                handleResult("FAIL\ttimeout")
                return@Runnable
            }
        } else if (BroadcastStore.hasAck(this, jobId, currentSlot) ||
            now - attemptStart > ACK_WAIT_MS
        ) {
            awaitingAck = false
            awaitingFront = true
            launchStart = now
            attemptStart = now
            launchCovered(currentSlot)
        }
        handler.postDelayed(pollTick, POLL_MS)
    }

    /** Ringkasan status jalan yang dibaca [BroadcastActivity] dari SharedPreferences. */
    internal class Snapshot {
        var fail: Int = 0
        var jobId: Long = 0
        var ok: Int = 0
        var running: Boolean = false
        var total: Int = 0
        var wake: Boolean = false
        var current: Int = -1
        var failures: String = ""
        var result: String = ""
    }

    companion object {
        private val ACCOUNTS = arrayOf(
            Acc1Activity::class.java, Acc2Activity::class.java, Acc3Activity::class.java,
            Acc4Activity::class.java, Acc5Activity::class.java, Acc6Activity::class.java,
            Acc7Activity::class.java, Acc8Activity::class.java, Acc9Activity::class.java,
            Acc10Activity::class.java
        )
        private const val ACK_WAIT_MS = 700L
        private const val CH_FG = "broadcast_fg"
        private const val FG_ID = 2913
        private const val FRONT_WAIT_MS = 8000L
        private const val HEARTBEAT_STALE_MS = 20000L
        private const val POLL_MS = 500L
        private const val PREFS = "broadcast_state"
        private const val WATCHDOG_MS = 115000L

        /** Memulai satu job broadcast. False bila pesan/slot kosong atau job sedang jalan. */
        internal fun start(
            context: Context,
            message: String,
            slots: List<Int>,
            wake: Boolean
        ): Boolean {
            if (message.trim().isEmpty() || slots.isEmpty() || snapshot(context).running) {
                return false
            }
            val job = System.currentTimeMillis()
            BroadcastStore.writeActiveJob(context, job)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("running", true)
                .putBoolean("wake", wake)
                .putLong("job", job)
                .putString("message", message)
                .putString("queue", "")
                .putString("retried", "")
                .putString("failures", "")
                .putInt("current", -1)
                .putInt("total", slots.size)
                .putInt("ok", 0)
                .putInt("fail", 0)
                .putString("result", "")
                .apply()
            val intent = Intent(context, BroadcastService::class.java)
            intent.putExtra("message", message)
            intent.putExtra("slots", slots.toIntArray())
            intent.putExtra("wake", wake)
            intent.putExtra("job", job)
            context.startForegroundService(intent)
            return true
        }

        internal fun snapshot(context: Context): Snapshot {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val snap = Snapshot()
            snap.running = prefs.getBoolean("running", false)
            if (snap.running) {
                val activeJob = BroadcastStore.readActiveJob(context)
                val job = prefs.getLong("job", 0L)
                val fresh = activeJob != null && activeJob[0] == job &&
                    System.currentTimeMillis() - activeJob[1] < HEARTBEAT_STALE_MS
                if (!fresh) {
                    clearPersistedRun(context)
                    snap.running = false
                }
            }
            snap.current = if (snap.running) prefs.getInt("current", -1) else -1
            snap.wake = prefs.getBoolean("wake", false)
            snap.jobId = prefs.getLong("job", 0L)
            snap.ok = prefs.getInt("ok", 0)
            snap.total = prefs.getInt("total", 0)
            snap.fail = prefs.getInt("fail", 0)
            snap.failures = prefs.getString("failures", "") ?: ""
            snap.result = prefs.getString("result", "") ?: ""
            return snap
        }

        internal fun clearPersistedRun(context: Context) {
            BroadcastStore.clearActiveJob(context)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("running", false)
                .putString("message", "")
                .putString("queue", "")
                .putString("retried", "")
                .putString("failures", "")
                .putInt("current", -1)
                .apply()
        }

        internal fun isActiveJob(context: Context, job: Long): Boolean {
            if (job == 0L) return false
            val activeJob = BroadcastStore.readActiveJob(context) ?: return false
            return activeJob[0] == job &&
                System.currentTimeMillis() - activeJob[1] < HEARTBEAT_STALE_MS
        }
    }

    override fun onCreate() {
        super.onCreate()
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
        if (notificationManager != null) {
            val channel = NotificationChannel(
                CH_FG, "Broadcast Multi Muse", NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Progres pengiriman Broadcast di background"
            channel.setShowBadge(false)
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        if (intent == null || !intent.hasExtra("message") ||
            !isActiveJob(this, intent.getLongExtra("job", 0L))
        ) {
            clearPersistedRun(this)
            stopSelf()
            return START_NOT_STICKY
        }
        message = intent.getStringExtra("message")
        wakeRun = intent.getBooleanExtra("wake", false)
        jobId = intent.getLongExtra("job", System.currentTimeMillis())
        queue.clear()
        val slots = intent.getIntArrayExtra("slots")
        if (slots != null) {
            for (slot in slots) queue.add(slot)
        }
        retriedSlots.clear()
        failureSummaries.clear()
        totalSelected = queue.size
        okCount = 0
        failCount = 0
        currentSlot = -1
        if (totalSelected == 0 || message.isNullOrBlank()) {
            clearPersistedRun(this)
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        acquireWakeLock()
        startForegroundWith(progressNotification())
        saveState("")
        nextSlot()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollTick)
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun nextSlot() {
        if (!running) return
        if (queue.isEmpty()) {
            finishRun()
        } else {
            currentSlot = queue.removeFirstOrNull() ?: return
            attemptSlot(currentSlot)
        }
    }

    private fun attemptSlot(slot: Int) {
        currentSlot = slot
        BroadcastStore.clearResult(this, jobId, slot)
        BroadcastStore.clearAck(this, jobId, slot)
        BroadcastStore.clearFrontAck(this, jobId, slot)
        BroadcastStore.clearClaim(this, jobId, slot)
        attemptStart = System.currentTimeMillis()
        awaitingAck = true
        awaitingFront = false
        saveState("")
        val intent = Intent(BaseAccountActivity.ACTION_BROADCAST_RUN)
        intent.putExtra(BaseAccountActivity.EXTRA_CLOSE_SLOT, slot)
        intent.putExtra(BaseAccountActivity.EXTRA_BROADCAST_MESSAGE, message)
        intent.putExtra(BaseAccountActivity.EXTRA_BROADCAST_JOB, jobId)
        intent.setPackage(packageName)
        sendBroadcast(intent)
        handler.removeCallbacks(pollTick)
        handler.postDelayed(pollTick, POLL_MS)
    }

    /** Membuka activity akun secara tersembunyi (tanpa animasi) sesudah ACK diterima. */
    private fun launchCovered(slot: Int) {
        val intent = Intent(this, ACCOUNTS[slot - 1])
        intent.putExtra(BaseAccountActivity.EXTRA_BROADCAST_MESSAGE, message)
        intent.putExtra(BaseAccountActivity.EXTRA_BROADCAST_JOB, jobId)
        intent.putExtra(BaseAccountActivity.EXTRA_BROADCAST_HIDDEN, true)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        try {
            startActivity(intent, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())
        } catch (_: Exception) {
            // Activity akun gagal dibuka; watchdog akan mencatatnya sebagai timeout.
        }
    }

    private fun handleResult(result: String?) {
        val slot = currentSlot
        val ok = result != null && result.startsWith("OK")
        val reason = if (result != null && result.startsWith("FAIL")) {
            val tab = result.indexOf('\t')
            if (tab >= 0 && tab + 1 < result.length) result.substring(tab + 1) else ""
        } else {
            ""
        }
        val noRetry = !ok && (reason == "belum login" ||
            reason == "slot tidak merespons" ||
            reason.startsWith("terkirim belum terverifikasi") ||
            reason.startsWith("timeout sesudah kirim"))
        if (!ok && !noRetry && retriedSlots.add(slot)) {
            // Gagal teknis: coba sekali lagi sesudah jeda singkat.
            currentSlot = -1
            saveState("")
            handler.postDelayed({ if (running) attemptSlot(slot) }, 600)
            return
        }
        currentSlot = -1
        if (ok) {
            okCount++
        } else {
            failCount++
            failureSummaries.add(slotName(slot) + if (reason.isEmpty()) "" else ": $reason")
        }
        saveState("")
        updateNotification()
        handler.postDelayed({ nextSlot() }, 350)
    }

    private fun finishRun() {
        running = false
        currentSlot = -1
        val summary = StringBuilder()
        summary.append(if (wakeRun) "Bangunkan selesai: " else "Broadcast selesai: ")
        if (failCount == 0) {
            summary.append("semua ").append(totalSelected).append(" akun terkirim.")
        } else {
            summary.append(okCount).append(" terkirim, ").append(failCount)
                .append(" gagal dari ").append(totalSelected).append(" akun")
            if (failureSummaries.isNotEmpty()) {
                summary.append(" (")
                summary.append(failureSummaries.joinToString(", "))
                summary.append(")")
            }
            summary.append(".")
        }
        saveState(summary.toString())
        releaseWakeLock()
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
        notificationManager?.notify(FG_ID, resultNotification(summary.toString()))
        if (BroadcastStore.presenceAgeMs(this, jobId) < 3000) {
            // Pengguna masih melihat layar broadcast: kembalikan ke BroadcastActivity.
            val intent = Intent(this, BroadcastActivity::class.java)
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            try {
                startActivity(intent, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())
            } catch (_: Exception) {
            }
        }
        stopForeground(false)
        stopSelf()
    }

    private fun slotName(slot: Int): String {
        val prefs: SharedPreferences =
            getSharedPreferences("slot_names", Context.MODE_PRIVATE)
        return Lang.slotDisplay(this, prefs.getString("name_$slot", null), slot)
    }

    private fun saveState(result: String) {
        BroadcastStore.writeProgress(this, jobId, okCount, totalSelected)
        if (running) {
            BroadcastStore.writeActiveJob(this, jobId)
        } else {
            BroadcastStore.clearActiveJob(this)
        }
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("running", running)
            .putBoolean("wake", wakeRun)
            .putLong("job", jobId)
            .putString("message", if (!running || message == null) "" else message)
            .putString("queue", queue.joinToString(","))
            .putString("retried", retriedSlots.joinToString(","))
            .putString("failures", failureSummaries.joinToString("\n"))
            .putInt("current", currentSlot)
            .putInt("total", totalSelected)
            .putInt("ok", okCount)
            .putInt("fail", failCount)
            .putString("result", result)
            .apply()
    }

    private fun openBroadcastIntent(): PendingIntent {
        val intent = Intent(this, BroadcastActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun progressNotification(): Notification {
        return Notification.Builder(this, CH_FG)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(Lang.tr(this, if (wakeRun) "Bangunkan Semua" else "Broadcast"))
            .setContentText(
                "$okCount" + Lang.t(this, " dari ", " of ") + "$totalSelected" +
                    Lang.t(this, " terkirim", " sent")
            )
            .setProgress(totalSelected, okCount, false)
            .setContentIntent(openBroadcastIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun resultNotification(summary: String): Notification {
        return Notification.Builder(this, CH_FG)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(Lang.tr(this, if (wakeRun) "Bangunkan Semua" else "Broadcast"))
            .setContentText(Lang.tr(this, summary))
            .setStyle(Notification.BigTextStyle().bigText(Lang.tr(this, summary)))
            .setContentIntent(openBroadcastIntent())
            .setAutoCancel(true)
            .build()
    }

    private fun startForegroundWith(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(FG_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(FG_ID, notification)
        }
    }

    private fun updateNotification() {
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager?
        if (notificationManager != null && running) {
            notificationManager.notify(FG_ID, progressNotification())
        }
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager?
            if (powerManager != null) {
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "museapk:broadcast"
                )
                wakeLock?.setReferenceCounted(false)
                wakeLock?.acquire(900000L)
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }
}

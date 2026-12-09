package id.devcoderama.museapk

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files

/**
 * Penyimpanan file antar-proses untuk pekerjaan broadcast: hasil per slot,
 * ack, progres, presence, job aktif, dan klaim percobaan kirim.
 * Semua state disimpan sebagai file teks kecil di direktori "broadcast".
 */
object BroadcastStore {

    private fun broadcastDir(context: Context): File =
        File(context.filesDir, "broadcast").also { it.mkdirs() }

    // ---- Hasil per slot ----

    fun resultFile(context: Context, jobId: Long, slot: Int): File =
        File(broadcastDir(context), "result_${jobId}_$slot.txt")

    fun writeResult(context: Context, jobId: Long, slot: Int, ok: Boolean, detail: String?) {
        val target = resultFile(context, jobId, slot)
        val tmp = File(target.parent, "${target.name}.tmp")
        val text = if (ok) "OK" else "FAIL\t${detail ?: ""}"
        try {
            FileOutputStream(tmp).use { out ->
                out.write(text.toByteArray(StandardCharsets.UTF_8))
            }
            tmp.renameTo(target)
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    fun readResult(context: Context, jobId: Long, slot: Int): String? {
        val file = resultFile(context, jobId, slot)
        if (!file.isFile || file.length() == 0L) return null
        return try {
            String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim()
                .takeIf { it.isNotEmpty() }
        } catch (_: IOException) {
            null
        }
    }

    fun clearResult(context: Context, jobId: Long, slot: Int) {
        resultFile(context, jobId, slot).delete()
    }

    // ---- Ack (slot menerima tugas) ----

    fun ackFile(context: Context, jobId: Long, slot: Int): File =
        File(broadcastDir(context), "ack_${jobId}_$slot.txt")

    fun writeAck(context: Context, jobId: Long, slot: Int) {
        try {
            FileOutputStream(ackFile(context, jobId, slot)).use { out ->
                out.write("ACK".toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: IOException) {
        }
    }

    fun hasAck(context: Context, jobId: Long, slot: Int): Boolean {
        val file = ackFile(context, jobId, slot)
        return file.isFile && file.length() > 0
    }

    fun clearAck(context: Context, jobId: Long, slot: Int) {
        ackFile(context, jobId, slot).delete()
    }

    // ---- Front ack (slot dibawa ke depan) ----

    fun frontAckFile(context: Context, jobId: Long, slot: Int): File =
        File(broadcastDir(context), "front_${jobId}_$slot.txt")

    fun writeFrontAck(context: Context, jobId: Long, slot: Int) {
        try {
            FileOutputStream(frontAckFile(context, jobId, slot)).use { out ->
                out.write("FRONT".toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: IOException) {
        }
    }

    fun hasFrontAck(context: Context, jobId: Long, slot: Int): Boolean {
        val file = frontAckFile(context, jobId, slot)
        return file.isFile && file.length() > 0
    }

    fun clearFrontAck(context: Context, jobId: Long, slot: Int) {
        frontAckFile(context, jobId, slot).delete()
    }

    // ---- Progres ("done total") ----

    fun progressFile(context: Context, jobId: Long): File =
        File(broadcastDir(context), "progress_$jobId.txt")

    fun writeProgress(context: Context, jobId: Long, done: Int, total: Int) {
        try {
            FileOutputStream(progressFile(context, jobId)).use { out ->
                out.write("$done $total".toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: IOException) {
        }
    }

    fun readProgress(context: Context, jobId: Long): IntArray? {
        val file = progressFile(context, jobId)
        if (!file.isFile || file.length() == 0L) return null
        return try {
            val parts = String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .trim().split(" ")
            if (parts.size == 2) intArrayOf(parts[0].toInt(), parts[1].toInt()) else null
        } catch (_: Exception) {
            null
        }
    }

    // ---- Presence (service masih hidup) ----

    fun presenceFile(context: Context, jobId: Long): File =
        File(broadcastDir(context), "presence_$jobId.txt")

    fun writePresence(context: Context, jobId: Long) {
        try {
            FileOutputStream(presenceFile(context, jobId)).use { out ->
                out.write(System.currentTimeMillis().toString().toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: IOException) {
        }
    }

    fun presenceAgeMs(context: Context, jobId: Long): Long {
        val file = presenceFile(context, jobId)
        if (!file.isFile || file.length() == 0L) return Long.MAX_VALUE
        return try {
            val writtenAt = String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .trim().toLong()
            maxOf(0L, System.currentTimeMillis() - writtenAt)
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
    }

    // ---- Job aktif ("jobId startedAt") ----

    fun activeJobFile(context: Context): File =
        File(broadcastDir(context), "active_job.txt")

    fun writeActiveJob(context: Context, jobId: Long) {
        try {
            FileOutputStream(activeJobFile(context)).use { out ->
                out.write("$jobId ${System.currentTimeMillis()}".toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: IOException) {
        }
    }

    fun readActiveJob(context: Context): LongArray? {
        val file = activeJobFile(context)
        if (!file.isFile || file.length() == 0L) return null
        return try {
            val parts = String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .trim().split(" ")
            if (parts.size == 2) longArrayOf(parts[0].toLong(), parts[1].toLong()) else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearActiveJob(context: Context) {
        activeJobFile(context).delete()
    }

    // ---- Klaim (sekali pakai, createNewFile atomik) ----

    fun claimFile(context: Context, jobId: Long, slot: Int): File =
        File(broadcastDir(context), "claim_${jobId}_$slot.txt")

    fun claimAttempt(context: Context, jobId: Long, slot: Int): Boolean {
        return try {
            claimFile(context, jobId, slot).createNewFile()
        } catch (_: IOException) {
            false
        }
    }

    fun clearClaim(context: Context, jobId: Long, slot: Int) {
        claimFile(context, jobId, slot).delete()
    }
}

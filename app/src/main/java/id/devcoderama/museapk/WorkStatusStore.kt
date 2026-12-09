package id.devcoderama.museapk

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files

/**
 * Menandai slot yang sedang menjalani probe pemakaian, lewat file penanda
 * berisi timestamp. Penanda dianggap segar selama [PROBE_FRESH_MS].
 */
object WorkStatusStore {
    private const val PROBE_FRESH_MS = 75_000L

    private fun probeFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "activity").also { it.mkdirs() }
        return File(dir, "probe_$slot.txt")
    }

    fun markProbeRunning(context: Context, slot: Int) {
        try {
            FileOutputStream(probeFile(context, slot)).use { out ->
                out.write(System.currentTimeMillis().toString().toByteArray(StandardCharsets.UTF_8))
            }
        } catch (_: Exception) {
        }
    }

    fun clearProbeRunning(context: Context, slot: Int) {
        probeFile(context, slot).delete()
    }

    fun probeRunning(context: Context, slot: Int): Boolean {
        val file = probeFile(context, slot)
        if (!file.isFile || file.length() == 0L) return false
        return try {
            val writtenAt = String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .trim().toLong()
            val age = System.currentTimeMillis() - writtenAt
            age in 0 until PROBE_FRESH_MS
        } catch (_: Exception) {
            false
        }
    }
}

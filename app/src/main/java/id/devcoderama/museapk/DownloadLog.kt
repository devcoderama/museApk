package id.devcoderama.museapk

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Log unduhan lintas akun: maksimal [MAX_ENTRIES] entri terakhir,
 * dipisah [SEPARATOR], ditulis atomik lewat file .tmp.
 */
object DownloadLog {
    private val LOCK = Any()
    private const val MAX_ENTRIES = 30
    private const val SEPARATOR = "\n-----\n"

    fun logFile(context: Context): File {
        val dir = File(context.filesDir, "downloads").also { it.mkdirs() }
        return File(dir, "download-log.txt")
    }

    fun record(context: Context, slot: Int, detail: String) {
        synchronized(LOCK) {
            try {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val entry = "[$timestamp] Akun $slot\n$detail"
                val entries = readEntries(context).toMutableList()
                entries.add(entry)
                while (entries.size > MAX_ENTRIES) entries.removeAt(0)
                writeEntries(context, entries)
            } catch (_: Exception) {
            }
        }
    }

    fun readAll(context: Context): String {
        synchronized(LOCK) {
            return readEntries(context).joinToString(SEPARATOR)
        }
    }

    private fun readEntries(context: Context): List<String> {
        val file = logFile(context)
        if (!file.isFile || file.length() == 0L) return emptyList()
        return try {
            val content = StringBuilder()
            InputStreamReader(FileInputStream(file), "UTF-8").use { reader ->
                val buffer = CharArray(4096)
                while (content.length <= 500_000) {
                    val read = reader.read(buffer)
                    if (read == -1) break
                    content.append(buffer, 0, read)
                }
            }
            content.toString().split(SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeEntries(context: Context, entries: List<String>) {
        val target = logFile(context)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val text = entries.joinToString(SEPARATOR)
        FileOutputStream(tmp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        }
        tmp.renameTo(target)
    }

    /** Versi URL yang aman ditulis ke log (tanpa query dan data mentah). */
    fun urlForLog(url: String?): String {
        if (url.isNullOrEmpty()) return "-"
        return try {
            when {
                url.startsWith("data:") -> {
                    val semi = url.indexOf(';')
                    val comma = url.indexOf(',')
                    val cut = when {
                        semi < 0 -> comma
                        comma >= 0 && comma < semi -> comma
                        else -> semi
                    }
                    if (cut > 5) url.substring(0, cut) else "data:"
                }
                url.startsWith("blob:") -> "blob:" + urlForLog(url.substring(5))
                else -> {
                    val uri = Uri.parse(url)
                    val scheme = uri.scheme ?: return "(tanpa skema)"
                    val host = uri.host ?: return "$scheme:…"
                    val last = uri.lastPathSegment
                    "$scheme://$host" + if (last != null) "/$last" else "/"
                }
            }
        } catch (_: Exception) {
            "(url tidak terbaca)"
        }
    }

    fun bytes(size: Long): String =
        if (size < 0) "tidak diketahui" else "$size byte"
}

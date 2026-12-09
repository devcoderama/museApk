package id.devcoderama.museapk

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Penyimpanan per slot akun berbasis file di direktori files aplikasi:
 * avatar, penanda tertaut/dibuka, status hangat (warm), statistik buka,
 * pemakaian/kuota, baseline & jejak pengawas pesan, dan jumlah belum dibaca.
 */
object SlotStore {
    private const val WARM_FRESH_MS = 80_000L

    // ---- Avatar ----

    fun avatarFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "avatars").also { it.mkdirs() }
        return File(dir, "avatar_$slot.png")
    }

    fun hasAvatar(context: Context, slot: Int): Boolean {
        val file = avatarFile(context, slot)
        return file.isFile && file.length() > 0
    }

    fun customAvatarFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "avatars").also { it.mkdirs() }
        return File(dir, "custom_avatar_$slot.png")
    }

    fun hasCustomAvatar(context: Context, slot: Int): Boolean {
        val file = customAvatarFile(context, slot)
        return file.isFile && file.length() > 0
    }

    /** Avatar custom diutamakan; kalau tidak ada, avatar akun; kalau tidak ada, null. */
    fun displayAvatarFile(context: Context, slot: Int): File? {
        if (hasCustomAvatar(context, slot)) return customAvatarFile(context, slot)
        if (hasAvatar(context, slot)) return avatarFile(context, slot)
        return null
    }

    fun deleteCustomAvatar(context: Context, slot: Int) {
        customAvatarFile(context, slot).delete()
    }

    fun saveAvatarBytes(context: Context, slot: Int, bytes: ByteArray) {
        writeBytesAtomically(avatarFile(context, slot), "avatar_$slot.tmp", bytes)
    }

    fun saveCustomAvatarBytes(context: Context, slot: Int, bytes: ByteArray): Boolean =
        writeBytesAtomically(customAvatarFile(context, slot), "custom_avatar_$slot.tmp", bytes)

    private fun writeBytesAtomically(target: File, tmpName: String, bytes: ByteArray): Boolean {
        val tmp = File(target.parent, tmpName)
        return try {
            FileOutputStream(tmp).use { out -> out.write(bytes) }
            if (!tmp.renameTo(target)) {
                tmp.delete()
                false
            } else {
                true
            }
        } catch (_: IOException) {
            tmp.delete()
            false
        }
    }

    // ---- Status tertaut / dibuka ----

    fun hasAccount(context: Context, slot: Int): Boolean =
        marker(context, "hasaccount_$slot").isFile

    fun isLinked(context: Context, slot: Int): Boolean =
        hasAccount(context, slot) || hasAvatar(context, slot) || lastOpened(context, slot) > 0

    fun linkedSlots(context: Context, maxSlot: Int): List<Int> =
        (1..maxSlot).filter { isLinked(context, it) }

    fun lastOpened(context: Context, slot: Int): Long {
        val file = marker(context, "lastopen_$slot")
        return if (file.isFile) file.lastModified() else 0L
    }

    fun markHasAccount(context: Context, slot: Int) {
        touch(marker(context, "hasaccount_$slot"))
    }

    fun markOpened(context: Context, slot: Int) {
        touch(marker(context, "lastopen_$slot"))
    }

    fun clear(context: Context, slot: Int) {
        avatarFile(context, slot).delete()
        customAvatarFile(context, slot).delete()
        marker(context, "hasaccount_$slot").delete()
        marker(context, "lastopen_$slot").delete()
        warmFile(context, slot).delete()
        marker(context, "opens_$slot").delete()
        usageFile(context, slot).delete()
        probeLogFile(context, slot).delete()
        probeShotFile(context, slot).delete()
        probeTextFile(context, slot).delete()
        accBaselineFile(context, slot).delete()
        accSeenFile(context, slot).delete()
        marker(context, "unread_$slot").delete()
    }

    // ---- Pemakaian / kuota ----

    class Usage {
        var at: Long = 0L
        var expiry: String? = null
        var extra: String? = null
        var plan: String? = null
        var reset: String? = null
        var weekly: String? = null
    }

    fun usageFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "usage").also { it.mkdirs() }
        return File(dir, "usage_$slot.txt")
    }

    fun saveUsage(context: Context, slot: Int, usage: Usage) {
        val text = buildString {
            append("at=").append(usage.at).append('\n')
            usage.plan?.let { append("plan=").append(cleanValue(it)).append('\n') }
            usage.weekly?.let { append("weekly=").append(cleanValue(it)).append('\n') }
            usage.reset?.let { append("reset=").append(cleanValue(it)).append('\n') }
            usage.extra?.let { append("extra=").append(cleanValue(it)).append('\n') }
            usage.expiry?.let { append("expiry=").append(cleanValue(it)).append('\n') }
        }
        val target = usageFile(context, slot)
        val tmp = File(target.parent, "usage_$slot.tmp")
        try {
            FileOutputStream(tmp).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
            tmp.renameTo(target)
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    fun readUsage(context: Context, slot: Int): Usage? {
        val file = usageFile(context, slot)
        if (!file.isFile) return null
        return try {
            BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8")).use { reader ->
                val usage = Usage()
                var found = false
                var line = reader.readLine()
                while (line != null) {
                    val eq = line.indexOf('=')
                    if (eq > 0) {
                        val key = line.substring(0, eq)
                        val value = line.substring(eq + 1).trim()
                        if (value.isNotEmpty()) {
                            when (key) {
                                "at" -> usage.at = value.toLongOrNull() ?: 0L
                                "plan" -> usage.plan = value
                                "weekly" -> usage.weekly = value
                                "reset" -> usage.reset = value
                                "extra" -> usage.extra = value
                                "expiry" -> usage.expiry = value
                            }
                            found = true
                        }
                    }
                    line = reader.readLine()
                }
                if (found) usage else null
            }
        } catch (_: IOException) {
            null
        }
    }

    // ---- Status hangat (warm) ----

    fun warmFile(context: Context, slot: Int): File = marker(context, "warm_$slot")

    fun markWarmStart(context: Context, slot: Int) {
        writeLong(warmFile(context, slot), System.currentTimeMillis())
    }

    fun markWarmSince(context: Context, slot: Int) {
        val file = warmFile(context, slot)
        if (file.isFile) writeLong(file, System.currentTimeMillis())
    }

    fun touchWarm(context: Context, slot: Int) {
        val file = warmFile(context, slot)
        if (file.isFile) file.setLastModified(System.currentTimeMillis())
    }

    fun clearWarm(context: Context, slot: Int) {
        warmFile(context, slot).delete()
    }

    fun isWarm(context: Context, slot: Int): Boolean {
        val file = warmFile(context, slot)
        return file.isFile && System.currentTimeMillis() - file.lastModified() < WARM_FRESH_MS
    }

    fun warmSince(context: Context, slot: Int): Long = readLong(warmFile(context, slot))

    fun warmSlots(context: Context, maxSlot: Int): List<Int> =
        (1..maxSlot).filter { isWarm(context, it) }

    // ---- Statistik buka ----

    fun recordOpen(context: Context, slot: Int) {
        val slotFile = marker(context, "opens_$slot")
        writeLong(slotFile, readLong(slotFile) + 1)
        val day = dayFile(context, dayKey(System.currentTimeMillis()))
        writeLong(day, readLong(day) + 1)
    }

    fun openCount(context: Context, slot: Int): Int =
        readLong(marker(context, "opens_$slot")).toInt()

    fun totalOpens(context: Context, maxSlot: Int): Int =
        (1..maxSlot).sumOf { openCount(context, it) }

    /** Jumlah buka 7 hari terakhir, indeks 0 = 6 hari lalu, indeks 6 = hari ini. */
    fun opensLast7Days(context: Context): IntArray {
        val now = System.currentTimeMillis()
        return IntArray(7) { i ->
            readLong(dayFile(context, dayKey(now - (6 - i).toLong() * 86_400_000L))).toInt()
        }
    }

    private fun dayFile(context: Context, day: String): File {
        val dir = File(context.filesDir, "stats").also { it.mkdirs() }
        return File(dir, "opens_$day")
    }

    private fun dayKey(timeMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

    // ---- Notifikasi pesan akun ----

    fun accNotifyEnabled(context: Context): Boolean =
        marker(context, "accnotify_on").isFile

    fun setAccNotifyEnabled(context: Context, enabled: Boolean) {
        val file = marker(context, "accnotify_on")
        if (enabled) touch(file) else file.delete()
    }

    // ---- Baseline & jejak pengawas pesan (accwatch) ----

    fun accBaselineFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "accwatch").also { it.mkdirs() }
        return File(dir, "baseline_$slot.txt")
    }

    fun readAccBaseline(context: Context, slot: Int): String? {
        val file = accBaselineFile(context, slot)
        if (!file.isFile) return null
        return try {
            BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8")).use { reader ->
                val content = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    val read = reader.read(buffer)
                    if (read == -1) break
                    content.append(buffer, 0, read)
                }
                content.toString().takeIf { it.isNotEmpty() }
            }
        } catch (_: IOException) {
            null
        }
    }

    fun writeAccBaseline(context: Context, slot: Int, text: String) {
        val target = accBaselineFile(context, slot)
        val tmp = File(target.parent, "baseline_$slot.tmp")
        try {
            FileOutputStream(tmp).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
            tmp.renameTo(target)
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    fun clearAccBaselines(context: Context, maxSlot: Int) {
        for (slot in 1..maxSlot) accBaselineFile(context, slot).delete()
    }

    fun accSeenFile(context: Context, slot: Int): File {
        val dir = File(context.filesDir, "accwatch").also { it.mkdirs() }
        return File(dir, "seen_$slot.txt")
    }

    /** Format file: satu baris per entri, "kunci<TAB>nilai". */
    fun readAccSeen(context: Context, slot: Int): Map<String, String>? {
        val file = accSeenFile(context, slot)
        if (!file.isFile) return null
        return try {
            BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8")).use { reader ->
                val seen = LinkedHashMap<String, String>()
                var line = reader.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab > 0) seen[line.substring(0, tab)] = line.substring(tab + 1)
                    line = reader.readLine()
                }
                seen
            }
        } catch (_: IOException) {
            null
        }
    }

    fun writeAccSeen(context: Context, slot: Int, seen: Map<String, String>) {
        val target = accSeenFile(context, slot)
        val tmp = File(target.parent, "seen_$slot.tmp")
        try {
            val text = buildString {
                for ((key, value) in seen) {
                    append(key).append('\t').append(cleanValue(value)).append('\n')
                }
            }
            FileOutputStream(tmp).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
            tmp.renameTo(target)
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    // ---- Belum dibaca ----

    fun unreadCount(context: Context, slot: Int): Int =
        readLong(marker(context, "unread_$slot")).toInt()

    fun setUnreadCount(context: Context, slot: Int, count: Int) {
        val file = marker(context, "unread_$slot")
        if (count <= 0) file.delete() else writeLong(file, count.toLong())
    }

    // ---- Artefak probe pemakaian ----

    private fun probeFile(context: Context, name: String): File {
        val dir = File(context.filesDir, "probe").also { it.mkdirs() }
        return File(dir, name)
    }

    fun probeLogFile(context: Context, slot: Int): File =
        probeFile(context, "probelog_$slot.txt")

    fun probeShotFile(context: Context, slot: Int): File =
        probeFile(context, "probeshot_$slot.png")

    fun probeTextFile(context: Context, slot: Int): File =
        probeFile(context, "probetext_$slot.txt")

    // ---- Util internal ----

    private fun cleanValue(value: String): String =
        value.replace('\n', ' ').replace('\r', ' ').trim()

    private fun readLong(file: File): Long {
        if (!file.isFile) return 0L
        return try {
            BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8")).use { reader ->
                reader.readLine()?.trim()?.toLongOrNull() ?: 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun writeLong(file: File, value: Long) {
        val tmp = File(file.parent, "${file.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(value.toString().toByteArray(Charsets.UTF_8))
            }
            tmp.renameTo(file)
        } catch (_: IOException) {
            tmp.delete()
        }
    }

    private fun marker(context: Context, name: String): File {
        val dir = File(context.filesDir, "slots").also { it.mkdirs() }
        return File(dir, name)
    }

    private fun touch(file: File) {
        try {
            if (!file.exists()) file.createNewFile()
            file.setLastModified(System.currentTimeMillis())
        } catch (_: IOException) {
        }
    }
}

package id.devcoderama.museapk

import android.content.Context

/**
 * Penyimpanan proxy: satu proxy global (semua akun) + satu proxy per slot akun (1..10).
 *
 * Proxy efektif sebuah slot = proxy slot itu bila aktif, bila tidak proxy global
 * bila aktif, bila tidak keduanya berarti tanpa proxy. Disimpan di SharedPreferences
 * "proxy_store" (bukan di SlotStore, supaya pengaturannya terpusat dan tidak
 * tercampur data slot lain).
 */
object ProxyStore {

    private const val PREFS = "proxy_store"

    enum class ProxyType { HTTP, SOCKS }

    data class ProxySetting(
        val enabled: Boolean = false,
        val host: String = "",
        val port: Int = 8080,
        val type: ProxyType = ProxyType.HTTP,
    ) {
        /** Layak dipakai: aktif, host terisi, port valid. */
        val isUsable: Boolean get() = enabled && host.isNotBlank() && port in 1..65535

        fun describe(): String =
            if (!isUsable) "Mati" else "${type.name} $host:$port"
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getGlobal(context: Context): ProxySetting {
        val p = prefs(context)
        return ProxySetting(
            enabled = p.getBoolean("global_enabled", false),
            host = p.getString("global_host", "") ?: "",
            port = p.getInt("global_port", 8080),
            type = runCatching {
                ProxyType.valueOf(p.getString("global_type", "HTTP") ?: "HTTP")
            }.getOrDefault(ProxyType.HTTP),
        )
    }

    fun setGlobal(context: Context, setting: ProxySetting) {
        prefs(context).edit()
            .putBoolean("global_enabled", setting.enabled)
            .putString("global_host", setting.host.trim())
            .putInt("global_port", setting.port)
            .putString("global_type", setting.type.name)
            .apply()
    }

    fun getSlot(context: Context, slot: Int): ProxySetting {
        val p = prefs(context)
        val key = "slot_$slot"
        return ProxySetting(
            enabled = p.getBoolean(key + "_enabled", false),
            host = p.getString(key + "_host", "") ?: "",
            port = p.getInt(key + "_port", 8080),
            type = runCatching {
                ProxyType.valueOf(p.getString(key + "_type", "HTTP") ?: "HTTP")
            }.getOrDefault(ProxyType.HTTP),
        )
    }

    fun setSlot(context: Context, slot: Int, setting: ProxySetting) {
        val key = "slot_$slot"
        prefs(context).edit()
            .putBoolean(key + "_enabled", setting.enabled)
            .putString(key + "_host", setting.host.trim())
            .putInt(key + "_port", setting.port)
            .putString(key + "_type", setting.type.name)
            .apply()
    }

    /** Proxy efektif untuk [slot]: proxy slot bila aktif, bila tidak proxy global. */
    fun effectiveForSlot(context: Context, slot: Int): ProxySetting? {
        val slotSetting = getSlot(context, slot)
        if (slotSetting.isUsable) return slotSetting
        val global = getGlobal(context)
        if (global.isUsable) return global
        return null
    }

    /** Ringkasan sumber proxy sebuah slot untuk ditampilkan di Pengaturan. */
    fun describeForSlot(context: Context, slot: Int): String {
        val slotSetting = getSlot(context, slot)
        if (slotSetting.isUsable) return "Slot: ${slotSetting.describe()}"
        val global = getGlobal(context)
        if (global.isUsable) return "Global: ${global.describe()}"
        return "Tanpa proxy"
    }
}

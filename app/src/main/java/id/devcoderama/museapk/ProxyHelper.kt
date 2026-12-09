package id.devcoderama.museapk

import android.content.Context
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature

/**
 * Menerapkan proxy ke WebView proses ini.
 *
 * Cara utama: [ProxyController.setProxyOverride] (androidx.webkit, API resmi) —
 * harus dipanggil SEBELUM WebView dibuat di proses ini. Tiap slot akun jalan di
 * proses sendiri (:accN), jadi memanggil ini di awal [BaseAccountActivity.onCreate]
 * sama dengan "proxy per akun". [MuseTalkActivity] (proses utama) memakai proxy
 * global.
 *
 * Bila WebView perangkat tidak mendukung proxy override, fallback memakai system
 * properties (best effort — tidak semua WebView menghormatinya). Bila tidak ada
 * proxy yang aktif, override dibersihkan.
 */
object ProxyHelper {

    /** Terapkan proxy efektif untuk slot [slot] (slot dulu, lalu global). */
    fun applyForSlot(context: Context, slot: Int) {
        apply(ProxyStore.effectiveForSlot(context, slot))
    }

    /** Terapkan proxy global (dipakai proses utama, mis. Muse Talk). */
    fun applyGlobal(context: Context) {
        val global = ProxyStore.getGlobal(context)
        apply(if (global.isUsable) global else null)
    }

    fun apply(setting: ProxyStore.ProxySetting?) {
        if (setting == null || !setting.isUsable) {
            clear()
            return
        }
        if (applyViaWebKit(setting)) return
        applyViaSystemProperties(setting)
    }

    fun clear() {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                ProxyController.getInstance().clearProxyOverride({ it.run() }, {})
            }
        } catch (_: Exception) {
        }
        clearSystemProperties()
    }

    /** True bila WebView perangkat mendukung proxy override resmi. */
    fun isWebKitProxySupported(): Boolean = try {
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
    } catch (_: Exception) {
        false
    }

    private fun applyViaWebKit(setting: ProxyStore.ProxySetting): Boolean {
        if (!isWebKitProxySupported()) return false
        return try {
            val scheme = if (setting.type == ProxyStore.ProxyType.SOCKS) "socks" else "http"
            val config = ProxyConfig.Builder()
                .addProxyRule("$scheme://${setting.host}:${setting.port}")
                .build()
            ProxyController.getInstance().setProxyOverride(config, { it.run() }, {})
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun applyViaSystemProperties(setting: ProxyStore.ProxySetting) {
        if (setting.type == ProxyStore.ProxyType.SOCKS) {
            System.setProperty("socksProxyHost", setting.host)
            System.setProperty("socksProxyPort", setting.port.toString())
        } else {
            System.setProperty("http.proxyHost", setting.host)
            System.setProperty("http.proxyPort", setting.port.toString())
            System.setProperty("https.proxyHost", setting.host)
            System.setProperty("https.proxyPort", setting.port.toString())
        }
    }

    private fun clearSystemProperties() {
        System.clearProperty("http.proxyHost")
        System.clearProperty("http.proxyPort")
        System.clearProperty("https.proxyHost")
        System.clearProperty("https.proxyPort")
        System.clearProperty("socksProxyHost")
        System.clearProperty("socksProxyPort")
    }
}

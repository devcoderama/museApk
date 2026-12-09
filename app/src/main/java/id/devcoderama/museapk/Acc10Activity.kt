package id.devcoderama.museapk

/**
 * Slot akun 10: berjalan di prosesnya sendiri (":acc10", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc10Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 10
}

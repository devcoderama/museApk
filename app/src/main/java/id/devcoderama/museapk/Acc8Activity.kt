package id.devcoderama.museapk

/**
 * Slot akun 8: berjalan di prosesnya sendiri (":acc8", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc8Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 8
}

package id.devcoderama.museapk

/**
 * Slot akun 7: berjalan di prosesnya sendiri (":acc7", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc7Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 7
}

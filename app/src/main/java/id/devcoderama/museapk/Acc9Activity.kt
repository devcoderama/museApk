package id.devcoderama.museapk

/**
 * Slot akun 9: berjalan di prosesnya sendiri (":acc9", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc9Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 9
}

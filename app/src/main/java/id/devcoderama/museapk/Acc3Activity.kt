package id.devcoderama.museapk

/**
 * Slot akun 3: berjalan di prosesnya sendiri (":acc3", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc3Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 3
}

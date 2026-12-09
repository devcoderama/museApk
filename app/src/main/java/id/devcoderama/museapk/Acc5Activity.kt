package id.devcoderama.museapk

/**
 * Slot akun 5: berjalan di prosesnya sendiri (":acc5", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc5Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 5
}

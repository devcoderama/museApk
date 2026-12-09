package id.devcoderama.museapk

/**
 * Slot akun 6: berjalan di prosesnya sendiri (":acc6", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc6Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 6
}

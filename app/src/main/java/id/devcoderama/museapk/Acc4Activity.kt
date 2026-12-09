package id.devcoderama.museapk

/**
 * Slot akun 4: berjalan di prosesnya sendiri (":acc4", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc4Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 4
}

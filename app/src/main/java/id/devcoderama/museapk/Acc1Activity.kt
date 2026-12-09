package id.devcoderama.museapk

/**
 * Slot akun 1: berjalan di prosesnya sendiri (":acc1", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc1Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 1
}

package id.devcoderama.museapk

/**
 * Slot akun 2: berjalan di prosesnya sendiri (":acc2", lihat AndroidManifest)
 * sehingga WebView + cookie store-nya terisolasi dari slot lain.
 */
class Acc2Activity : BaseAccountActivity() {
    override fun accountNumber(): Int = 2
}

package id.devcoderama.museapk

import android.view.View

/**
 * Satu halaman tab di [MainActivity]: halaman akun, monitor, sesi, atau pengaturan.
 * Kontrak ini dipertahankan apa adanya dari sumber aslinya.
 */
internal interface TabPage {
    fun view(): View
    fun onShow()
    fun onHide()
}

package id.devcoderama.museapk

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Menyimpan mode tampilan daftar akun (grid/list) dan wallpaper launcher
 * sebagai file kecil di direktori files aplikasi.
 */
object LauncherStore {
    const val LAYOUT_GRID = 0
    const val LAYOUT_LIST = 1

    private fun dir(context: Context): File =
        File(context.filesDir, "launcher").also { it.mkdirs() }

    fun layoutMode(context: Context): Int {
        return try {
            val file = File(dir(context), "layout.txt")
            if (!file.isFile) return LAYOUT_GRID
            FileInputStream(file).use { input ->
                if (input.read() == '1'.code) LAYOUT_LIST else LAYOUT_GRID
            }
        } catch (_: Exception) {
            LAYOUT_GRID
        }
    }

    fun setLayoutMode(context: Context, mode: Int) {
        try {
            FileOutputStream(File(dir(context), "layout.txt")).use { out ->
                out.write(if (mode == LAYOUT_LIST) '1'.code else '0'.code)
            }
        } catch (_: Exception) {
        }
    }

    fun wallpaperFile(context: Context): File = File(dir(context), "wallpaper.jpg")

    fun hasWallpaper(context: Context): Boolean {
        val file = wallpaperFile(context)
        return file.isFile && file.length() > 0
    }
}

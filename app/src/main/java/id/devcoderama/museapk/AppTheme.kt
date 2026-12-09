package id.devcoderama.museapk

import android.R
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.ColorDrawable
import android.util.DisplayMetrics
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Switch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Palet warna + mode tema aplikasi.
 *
 * Tiga varian: Aurora terang, Aurora gelap, dan Obsidian Lime (selalu gelap).
 * Mode (terang/gelap/ikuti sistem) dan gaya disimpan sebagai satu byte
 * di files/theme/mode.txt dan files/theme/style.txt.
 */
internal class AppTheme private constructor(
    val dark: Boolean,
    val style: Int
) {
    val accent: Int
    val accentEnd: Int
    val activityBg: Int
    val amber: Int
    val avatarRing: Int
    val barTrack: Int
    val bg: Int
    val cardBg: Int
    val cardStroke: Int
    val checkOffStroke: Int
    val chipKerjaBg: Int
    val chipMenungguBg: Int
    val chipSantaiBg: Int
    val credit: Int
    val dot: Int
    val glassFill: Int
    val glassStroke: Int
    val glow: Int
    val green: Int
    val hairline: Int
    val inputStroke: Int
    val onAccent: Int
    val onAccentFill: Int
    val onAccentMuted: Int
    val onAccentStroke: Int
    val pillGlassFill: Int
    val pillGlassStroke: Int
    val pillSolidBg: Int
    val pillSolidText: Int
    val red: Int
    val ringStroke: Int
    val sheetFill: Int
    val sheetStroke: Int
    val subtitle: Int
    val switchOff: Int
    val textFaint: Int
    val textMuted: Int
    val textPrimary: Int
    val tileGlassFill: Int
    val tileGlassStroke: Int
    val violetSoft: Int
    val wordmarkAccent: Int

    init {
        when {
            style == STYLE_OBSIDIAN_LIME -> {
                bg = -16118776
                glow = -14932970
                cardBg = -14933994
                cardStroke = 869728063
                glassFill = -652468202
                glassStroke = 869728063
                inputStroke = 1087831871
                textPrimary = -657173
                textMuted = -3681608
                textFaint = -7694978
                subtitle = -3681608
                hairline = 785841983
                avatarRing = 1507262271
                violetSoft = -2687169
                credit = -1714234174
                dot = -1193869505
                ringStroke = 869728063
                green = -2687169
                amber = -675766
                red = -495247
                activityBg = -16118776
                barTrack = 869728063
                switchOff = -12959182
                checkOffStroke = -10063780
                chipKerjaBg = 1294611992
                chipMenungguBg = 1295658004
                chipSantaiBg = 1293822744
                pillSolidBg = -2687169
                pillSolidText = -16118776
                pillGlassFill = -434364394
                pillGlassStroke = 1087831871
                tileGlassFill = glassFill
                tileGlassStroke = glassStroke
                wordmarkAccent = -2687169
                accent = -2687169
                accentEnd = -4659666
                onAccent = -16118776
                onAccentMuted = -653652984
                onAccentFill = 604638216
                onAccentStroke = 1074400264
                sheetFill = -434759150
                sheetStroke = 1087831871
            }
            dark -> {
                bg = -15462369
                glow = -14016184
                cardBg = -14344648
                cardStroke = 956301311
                glassFill = 570425343
                glassStroke = 956301311
                inputStroke = 956301311
                textPrimary = -1
                textMuted = -1191182337
                textFaint = -2130706433
                subtitle = -1191182337
                hairline = 788529151
                avatarRing = 1308622847
                violetSoft = -4743937
                credit = -2130706433
                dot = -1929379841
                ringStroke = 956301311
                green = -11870592
                amber = -675766
                red = -495247
                activityBg = -15462369
                barTrack = 872415231
                switchOff = 1090519039
                checkOffStroke = 1728053247
                chipKerjaBg = 1294869586
                chipMenungguBg = 1295658004
                chipSantaiBg = 1293365277
                pillSolidBg = -1
                pillSolidText = -14871488
                pillGlassFill = 620756991
                pillGlassStroke = 1308622847
                tileGlassFill = glassFill
                tileGlassStroke = glassStroke
                wordmarkAccent = -5796870
                accent = VIOLET
                accentEnd = VIOLET_END
                onAccent = -1
                onAccentMuted = -637534209
                onAccentFill = 620756991
                onAccentStroke = 1509949439
                sheetFill = -869587902
                sheetStroke = 1509949439
            }
            else -> {
                bg = -724486
                glow = -1054977
                cardBg = -1
                cardStroke = -2501908
                inputStroke = -2501908
                glassFill = -1493172225
                glassStroke = -2501908
                textPrimary = -14410950
                textMuted = -9542780
                textFaint = -6647632
                subtitle = -8753516
                hairline = -2501908
                avatarRing = -1448714
                violetSoft = -8626986
                credit = -6647632
                dot = -4608300
                ringStroke = -2501908
                green = -14705323
                amber = -2525434
                red = -2349530
                activityBg = -724486
                barTrack = -1843470
                switchOff = -3159836
                checkOffStroke = -4608300
                chipKerjaBg = -922882
                chipMenungguBg = -134173
                chipSantaiBg = -1181714
                pillSolidBg = -14871488
                pillSolidText = -1
                pillGlassFill = -1711276033
                pillGlassStroke = -3160342
                tileGlassFill = 1207959551
                tileGlassStroke = -2501908
                wordmarkAccent = VIOLET
                accent = VIOLET
                accentEnd = VIOLET_END
                onAccent = -1
                onAccentMuted = -637534209
                onAccentFill = 620756991
                onAccentStroke = 1509949439
                sheetFill = -419430401
                sheetStroke = -2501908
            }
        }
    }

    fun isObsidianLime(): Boolean = style == STYLE_OBSIDIAN_LIME

    fun styleNotificationSwitch(switch: Switch) {
        val states = arrayOf(
            intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(R.attr.state_checked),
            intArrayOf()
        )
        switch.thumbTintList = ColorStateList(states, intArrayOf(-6381922, -1, -9079435))
        switch.trackTintList = ColorStateList(states, intArrayOf(-10395295, accent, -12434878))
    }

    companion object {
        const val MODE_DARK = 1
        const val MODE_LIGHT = 0
        const val MODE_SYSTEM = 2
        const val STYLE_AURORA = 0
        const val STYLE_OBSIDIAN_LIME = 1
        const val VIOLET = -9683735
        const val VIOLET_END = -7643914
        private const val MAX_DENSITY_DPI = 400

        fun of(context: Context): AppTheme = AppTheme(isDark(context), getStyle(context))

        /** Context dengan fontScale dipatok 1.0 dan densityDpi dibatasi 400. */
        fun pinnedContext(context: Context): Context {
            return try {
                val resources: Resources = context.resources
                val metrics: DisplayMetrics = resources.displayMetrics
                val config = Configuration(resources.configuration)
                config.fontScale = 1.0f
                config.densityDpi = minOf(
                    if (config.densityDpi > 0) config.densityDpi else MAX_DENSITY_DPI,
                    MAX_DENSITY_DPI
                )
                val scale = config.densityDpi / 160.0f
                config.screenWidthDp = Math.round(metrics.widthPixels / scale)
                config.screenHeightDp = Math.round(metrics.heightPixels / scale)
                config.smallestScreenWidthDp = minOf(config.screenWidthDp, config.screenHeightDp)
                context.createConfigurationContext(config)
            } catch (e: Exception) {
                context
            }
        }

        private fun modeFile(context: Context): File {
            val dir = File(context.filesDir, "theme").apply { mkdirs() }
            return File(dir, "mode.txt")
        }

        fun getMode(context: Context): Int {
            return try {
                val file = modeFile(context)
                if (!file.isFile) return MODE_SYSTEM
                FileInputStream(file).use { input ->
                    val byte = input.read()
                    if (byte in 48..50) byte - 48 else MODE_SYSTEM
                }
            } catch (e: Exception) {
                MODE_SYSTEM
            }
        }

        fun setMode(context: Context, mode: Int) {
            try {
                FileOutputStream(modeFile(context)).use { it.write(mode + 48) }
            } catch (e: Exception) {
                // Mode gagal tersimpan; tema berjalan tetap memakai nilai lama.
            }
        }

        private fun styleFile(context: Context): File {
            val dir = File(context.filesDir, "theme").apply { mkdirs() }
            return File(dir, "style.txt")
        }

        fun getStyle(context: Context): Int {
            return try {
                val file = styleFile(context)
                if (!file.isFile) return STYLE_AURORA
                FileInputStream(file).use { input ->
                    if (input.read() == 49) STYLE_OBSIDIAN_LIME else STYLE_AURORA
                }
            } catch (e: Exception) {
                STYLE_AURORA
            }
        }

        fun setStyle(context: Context, style: Int) {
            try {
                FileOutputStream(styleFile(context)).use { it.write(style + 48) }
            } catch (e: Exception) {
                // Gaya gagal tersimpan; tema berjalan tetap memakai nilai lama.
            }
        }

        fun styleLabel(style: Int): String =
            if (style == STYLE_OBSIDIAN_LIME) "Obsidian Lime" else "Aurora"

        fun isDark(context: Context): Boolean {
            if (getStyle(context) == STYLE_OBSIDIAN_LIME) return true
            val mode = getMode(context)
            if (mode == MODE_DARK) return true
            return mode != MODE_LIGHT &&
                context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        }

        fun modeLabel(mode: Int): String = when (mode) {
            MODE_LIGHT -> "Terang"
            MODE_DARK -> "Gelap"
            else -> "Ikuti sistem"
        }

        fun nextMode(mode: Int): Int = when (mode) {
            MODE_LIGHT -> MODE_DARK
            MODE_SYSTEM -> MODE_LIGHT
            else -> MODE_SYSTEM
        }

        /** Samakan warna chrome jendela (status bar / nav bar) dengan latar tema. */
        @Suppress("DEPRECATION")
        fun applyChrome(activity: Activity) {
            val theme = of(activity)
            val window = activity.window
            window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            window.attributes = attrs
            window.setBackgroundDrawable(ColorDrawable(theme.bg))
            window.statusBarColor = theme.bg
            window.navigationBarColor = theme.bg
            var flags = activity.window.decorView.systemUiVisibility and
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION.inv() and
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN.inv() and
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE.inv()
            flags = if (theme.dark) {
                flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and
                    View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            } else {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                    View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            activity.window.decorView.systemUiVisibility = flags
        }

        fun dialogContext(activity: Activity): Context {
            val style = if (isDark(activity)) {
                R.style.Theme_Material_Dialog
            } else {
                R.style.Theme_Material_Light_Dialog
            }
            return ContextThemeWrapper(activity, style)
        }

        /** Paksa refresh rate tertinggi untuk ukuran layar ini, bila tersedia. */
        fun applyHighRefresh(window: Window?) {
            if (window == null) return
            try {
                val display: Display = window.windowManager.defaultDisplay ?: return
                val current = display.mode
                var best = current
                for (candidate in display.supportedModes) {
                    if (candidate.physicalWidth == current.physicalWidth &&
                        candidate.physicalHeight == current.physicalHeight &&
                        candidate.refreshRate > best.refreshRate
                    ) {
                        best = candidate
                    }
                }
                val attrs = window.attributes
                attrs.preferredDisplayModeId = best.modeId
                attrs.preferredRefreshRate = best.refreshRate
                window.attributes = attrs
            } catch (e: Exception) {
                // Perangkat tidak mendukung preferredDisplayModeId; abaikan.
            }
        }
    }
}

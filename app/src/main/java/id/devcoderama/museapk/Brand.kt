package id.devcoderama.museapk

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.InputStream
import java.util.Locale

/**
 * Identitas aplikasi: nama, label pembuat, dan dialog "Tentang".
 *
 * Catatan: file Java aslinya tidak berisi konstanta warna apa pun — palet
 * visual hidup di [AppTheme], bukan di sini. Yang dipertahankan di sini
 * adalah konstanta brand + helper tampilan wordmark/footer/dialog.
 */
object Brand {
    const val APP_NAME = "Multi Muse"
    const val BASE_NAME = "Multi Muse"
    const val BY_LABEL = "by devcoderama"
    const val CERT_LINE =
        "Aplikasi ini adalah karya asli devcoderama dan teridentifikasi melalui sertifikat penanda tangan digitalnya."
    const val FOOTER_LABEL = "Multi Muse by devcoderama"
    const val MADE_BY_LABEL = "Dibuat oleh devcoderama"
    const val OWNER = "devcoderama"

    private var glyphDark: Bitmap? = null
    private var glyphLight: Bitmap? = null

    /**
     * Bitmap logo "M" dari aset (gelap/terang), di-cache dan di-downsample
     * sampai lebarnya <= 512px. Mengembalikan null bila aset tidak ada.
     */
    fun glyphBitmap(context: Context, dark: Boolean): Bitmap? {
        val cached = if (dark) glyphDark else glyphLight
        if (cached != null) return cached
        val assetName = if (dark) "logo_m_dark_alpha.png" else "logo_m_light_alpha.png"
        var bitmap: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetName).use { input: InputStream ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 512) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(assetName).use { input: InputStream ->
                bitmap = BitmapFactory.decodeStream(input, null, options)
            }
        } catch (_: Exception) {
        }
        if (dark) glyphDark = bitmap else glyphLight = bitmap
        return bitmap
    }

    // Internal karena parameternya AppTheme yang juga internal di modul ini.
    internal fun wordmark(appTheme: AppTheme): CharSequence = BASE_NAME.uppercase(Locale.US)

    fun footerLabel(context: Context): CharSequence {
        val theme = AppTheme.of(context)
        val name = BASE_NAME.uppercase(Locale.US)
        val full = "$name $BY_LABEL"
        return SpannableString(full).apply {
            setSpan(ForegroundColorSpan(theme.textMuted), 0, name.length, 33)
            setSpan(ForegroundColorSpan(theme.textFaint), name.length, full.length, 33)
        }
    }

    fun brandRow(
        context: Context,
        text: CharSequence,
        onClick: View.OnClickListener?
    ): LinearLayout {
        val density = context.resources.displayMetrics.density
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 17 // Gravity.CENTER
            setPadding(0, dp(density, 4), 0, dp(density, 4))
            if (onClick != null) {
                setOnClickListener(onClick)
                isClickable = true
            }
            addView(TextView(context).apply {
                setText(text)
                setTextColor(AppTheme.of(context).textFaint)
                textSize = 11f
                letterSpacing = 0.18f
                setSingleLine(true)
                gravity = 17
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
        }
    }

    fun showAbout(activity: Activity) {
        val density = activity.resources.displayMetrics.density
        val theme = AppTheme.of(activity)
        val box = FormStyle.box(activity, theme, false).apply {
            gravity = 1 // Gravity.CENTER_HORIZONTAL
            val padX = dp(density, 24)
            setPadding(padX, dp(density, 14), padX, padX)
        }
        val tileSize = dp(density, 64)
        val tile = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(tileSize, tileSize)
            background = CardDrawable.glassTile(theme, dp(density, 16).toFloat(), dp(density, 1).toFloat())
        }
        val logoPadding = dp(density, 13)
        tile.addView(
            ImageView(activity).apply {
                glyphBitmap(activity, theme.dark)?.let { setImageBitmap(it) }
                setPadding(logoPadding, logoPadding, logoPadding, logoPadding)
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        box.addView(tile)

        box.addView(TextView(activity).apply {
            text = wordmark(theme)
            setTextColor(theme.textPrimary)
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            letterSpacing = 0.2f
            gravity = 17
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(density, 12) }
        })

        val version = try {
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        } catch (_: Exception) {
            "3.4"
        }
        box.addView(TextView(activity).apply {
            text = Lang.tr(activity, "Versi $version")
            setTextColor(theme.textMuted)
            textSize = 13f
            gravity = 17
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(density, 4) }
        })
        box.addView(TextView(activity).apply {
            text = Lang.tr(activity, MADE_BY_LABEL)
            setTextColor(theme.textPrimary)
            textSize = 13f
            gravity = 17
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(density, 10) }
        })
        box.addView(TextView(activity).apply {
            text = Lang.tr(activity, CERT_LINE)
            setTextColor(theme.textMuted)
            textSize = 12f
            gravity = 17
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(density, 8) }
        })

        val okButton = FormStyle.primaryButton(activity, theme, "OK")
        (okButton.layoutParams as LinearLayout.LayoutParams).topMargin = dp(density, 18)
        box.addView(okButton)

        val dialog = AlertDialog.Builder(AppTheme.dialogContext(activity))
            .setView(box)
            .create()
        okButton.setOnClickListener { dialog.dismiss() }
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(0))
            val attrs = window.attributes
            attrs.windowAnimations = R.style.SheetScaleAnim
            window.attributes = attrs
        }
        dialog.show()
        AppTheme.applyHighRefresh(dialog.window)
    }

    private fun roundedBitmap(bitmap: Bitmap, radius: Int): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val rect = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        val r = radius.toFloat()
        canvas.drawRoundRect(rect, r, r, paint)
        return out
    }

    private fun dp(density: Float, value: Int): Int = Math.round(value * density)
}

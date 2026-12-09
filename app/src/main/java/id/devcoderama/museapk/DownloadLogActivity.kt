package id.devcoderama.museapk

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Menampilkan 30 percobaan unduhan terakhir dari semua akun ([DownloadLog.readAll])
 * dalam panel monospace yang bisa digulir, dengan tombol salin.
 */
class DownloadLogActivity : Activity() {

    private lateinit var content: LinearLayout
    private var createdDark: Boolean = false
    private var createdStyle: Int = 0
    private var density: Float = 1f
    private lateinit var scroll: ScrollView
    private lateinit var theme: AppTheme

    override fun attachBaseContext(context: Context) {
        super.attachBaseContext(AppTheme.pinnedContext(context))
    }

    override fun finish() {
        super.finish()
        NavAnim.pop(this)
    }

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        density = resources.displayMetrics.density
        theme = AppTheme.of(this)
        createdDark = theme.dark
        createdStyle = theme.style

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = AuroraBackground(theme, true)
        root.setPadding(dp(20), dp(24), dp(20), dp(16))
        setContentView(root)
        AppTheme.applyChrome(this)
        AppTheme.applyHighRefresh(window)

        // Baris header: tombol kembali + judul.
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        root.addView(header)

        val back = TextView(this)
        back.text = "‹"
        back.setTextColor(theme.textPrimary)
        back.textSize = 22f
        back.gravity = Gravity.CENTER
        back.setPadding(0, 0, 0, dp(3))
        val backBg = GradientDrawable()
        backBg.shape = GradientDrawable.OVAL
        backBg.setColor(theme.pillGlassFill)
        backBg.setStroke(dp(1), theme.pillGlassStroke)
        back.background = backBg
        back.layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        back.setOnClickListener { finish() }
        header.addView(back)

        val titleBox = LinearLayout(this)
        titleBox.orientation = LinearLayout.VERTICAL
        val titleParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        titleParams.leftMargin = dp(14)
        titleBox.layoutParams = titleParams

        val title = TextView(this)
        title.text = Lang.tr(this, "Log Unduhan")
        title.setTextColor(theme.textPrimary)
        title.textSize = 20f
        title.typeface = Typeface.DEFAULT_BOLD
        title.isSingleLine = true
        titleBox.addView(title)

        val subtitle = TextView(this)
        subtitle.text = Lang.tr(this, "30 percobaan unduhan terakhir, semua akun")
        subtitle.setTextColor(theme.textMuted)
        subtitle.textSize = 12f
        subtitle.isSingleLine = true
        val subtitleParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        subtitleParams.topMargin = dp(1)
        subtitle.layoutParams = subtitleParams
        titleBox.addView(subtitle)
        header.addView(titleBox)

        scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isHorizontalScrollBarEnabled = false
        val scrollParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        scrollParams.topMargin = dp(14)
        scroll.layoutParams = scrollParams
        content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        scroll.addView(content)
        root.addView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val current = AppTheme.of(this)
        if (current.dark != createdDark || current.style != createdStyle) {
            recreate()
        } else {
            buildContent()
        }
    }

    private fun buildContent() {
        content.removeAllViews()
        val all = DownloadLog.readAll(this)
        if (all.isEmpty()) {
            val empty = TextView(this)
            empty.text = Lang.tr(this, "Belum ada percobaan unduhan tercatat.")
            empty.setTextColor(theme.textMuted)
            empty.textSize = 13.5f
            empty.gravity = Gravity.CENTER
            empty.setPadding(dp(24), dp(48), dp(24), dp(20))
            content.addView(empty)
            return
        }

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        actions.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val copy = pillButton(Lang.tr(this, "Salin"))
        copy.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager?
            clipboard?.setPrimaryClip(ClipData.newPlainText("log unduhan", all))
            Toast.makeText(this, Lang.tr(this, "Log disalin"), Toast.LENGTH_SHORT).show()
        }
        actions.addView(copy)
        content.addView(actions)

        val logScroll = ScrollView(this)
        logScroll.isVerticalScrollBarEnabled = false
        logScroll.isHorizontalScrollBarEnabled = false
        logScroll.background = CardDrawable.glass(theme, dp(16).toFloat(), dp(1).toFloat())
        val logParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(480)
        )
        logParams.topMargin = dp(10)
        logScroll.layoutParams = logParams
        val logView = TextView(this)
        logView.text = all
        logView.setTextColor(theme.textPrimary)
        logView.textSize = 11f
        logView.typeface = Typeface.MONOSPACE
        logView.setPadding(dp(12), dp(10), dp(12), dp(10))
        logScroll.addView(logView)
        content.addView(logScroll)
        // Tampilkan entri terbaru (paling bawah) begitu panel selesai di-layout.
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun pillButton(text: String): TextView {
        val button = TextView(this)
        button.text = Lang.tr(this, text)
        button.setTextColor(theme.textPrimary)
        button.textSize = 12.5f
        button.typeface = Typeface.DEFAULT_BOLD
        button.gravity = Gravity.CENTER
        button.setPadding(dp(16), dp(7), dp(16), dp(7))
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.RECTANGLE
        bg.cornerRadius = dp(22).toFloat()
        bg.setColor(theme.pillGlassFill)
        bg.setStroke(dp(1), theme.pillGlassStroke)
        button.background = bg
        return button
    }

    private fun dp(value: Int): Int = Math.round(value * density)
}

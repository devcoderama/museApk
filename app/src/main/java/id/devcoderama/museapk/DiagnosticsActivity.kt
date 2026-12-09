package id.devcoderama.museapk

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader

/**
 * Menampilkan hasil probe pemakaian sebuah akun: tangkapan layar probe + isi log
 * probe (dari [SlotStore.probeLogFile]/[SlotStore.probeShotFile]), dengan tombol
 * untuk menjalankan ulang probe dan menyalin log.
 */
class DiagnosticsActivity : Activity() {

    companion object {
        private val ACCOUNTS = arrayOf(
            Acc1Activity::class.java, Acc2Activity::class.java, Acc3Activity::class.java,
            Acc4Activity::class.java, Acc5Activity::class.java, Acc6Activity::class.java,
            Acc7Activity::class.java, Acc8Activity::class.java, Acc9Activity::class.java,
            Acc10Activity::class.java
        )
        private const val PREFS = "slot_names"

        /** Extra intent: nomor slot (1-10) yang didiagnostik. */
        const val EXTRA_SLOT = "id.devcoderama.museapk.DIAG_SLOT"
    }

    private lateinit var content: LinearLayout
    private var createdDark: Boolean = false
    private var createdStyle: Int = 0
    private var density: Float = 1f
    private var slot: Int = 1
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
        slot = intent.getIntExtra(EXTRA_SLOT, 1)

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
        title.text = slotName(slot)
        title.setTextColor(theme.textPrimary)
        title.textSize = 20f
        title.typeface = Typeface.DEFAULT_BOLD
        title.isSingleLine = true
        titleBox.addView(title)

        val subtitle = TextView(this)
        subtitle.text = Lang.tr(this, "Diagnostik probe pemakaian")
        subtitle.setTextColor(theme.textMuted)
        subtitle.textSize = 12f
        subtitle.isSingleLine = true
        val subtitleParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        subtitleParams.topMargin = dp(1)
        subtitle.layoutParams = subtitleParams
        titleBox.addView(subtitle)
        header.addView(titleBox)

        val scroll = ScrollView(this)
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
        val probeLog = SlotStore.probeLogFile(this, slot)
        val logText = if (probeLog.isFile) readTextFile(probeLog) else null
        if (logText == null) {
            val empty = TextView(this)
            empty.text = Lang.tr(this, "Probe belum pernah dijalankan untuk akun ini.")
            empty.setTextColor(theme.textMuted)
            empty.textSize = 13.5f
            empty.gravity = Gravity.CENTER
            empty.setPadding(dp(24), dp(48), dp(24), dp(20))
            content.addView(empty)
            val run = runButton(Lang.tr(this, "Jalankan probe"))
            run.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            content.addView(run)
            return
        }

        content.addView(sectionLabel(Lang.tr(this, "Tangkapan probe")))
        val shotFile = SlotStore.probeShotFile(this, slot)
        val shot = if (shotFile.isFile) {
            BitmapFactory.decodeFile(shotFile.absolutePath)
        } else {
            null
        }
        if (shot != null) {
            val image = ImageView(this)
            image.setImageBitmap(shot)
            image.adjustViewBounds = true
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            image.background = CardDrawable.glass(theme, dp(16).toFloat(), dp(1).toFloat())
            val imageParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            imageParams.topMargin = dp(8)
            image.layoutParams = imageParams
            content.addView(image)
        } else {
            val none = TextView(this)
            none.text = Lang.tr(this, "Tidak ada tangkapan tersimpan.")
            none.setTextColor(theme.textFaint)
            none.textSize = 12.5f
            val noneParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            noneParams.topMargin = dp(8)
            none.layoutParams = noneParams
            content.addView(none)
        }

        val actions = LinearLayout(this)
        actions.orientation = LinearLayout.HORIZONTAL
        actions.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        val actionsParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        actionsParams.topMargin = dp(14)
        actions.layoutParams = actionsParams
        actions.addView(runButton(Lang.tr(this, "Jalankan lagi")))
        val gap = View(this)
        gap.layoutParams = LinearLayout.LayoutParams(dp(10), ViewGroup.LayoutParams.WRAP_CONTENT)
        actions.addView(gap)
        val copy = pillButton(Lang.tr(this, "Salin log"))
        copy.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager?
            clipboard?.setPrimaryClip(ClipData.newPlainText("probelog", logText))
            Toast.makeText(this, Lang.tr(this, "Log disalin"), Toast.LENGTH_SHORT).show()
        }
        actions.addView(copy)
        content.addView(actions)

        content.addView(sectionLabel(Lang.tr(this, "Log probe")))
        val logScroll = ScrollView(this)
        logScroll.isVerticalScrollBarEnabled = false
        logScroll.isHorizontalScrollBarEnabled = false
        logScroll.background = CardDrawable.glass(theme, dp(16).toFloat(), dp(1).toFloat())
        val logParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(320)
        )
        logParams.topMargin = dp(8)
        logScroll.layoutParams = logParams
        val logView = TextView(this)
        logView.text = logText
        logView.setTextColor(theme.textPrimary)
        logView.textSize = 11f
        logView.typeface = Typeface.MONOSPACE
        logView.setPadding(dp(12), dp(10), dp(12), dp(10))
        logScroll.addView(logView)
        content.addView(logScroll)
    }

    private fun sectionLabel(text: String): TextView {
        val label = TextView(this)
        label.text = Lang.tr(this, text)
        label.setTextColor(theme.textMuted)
        label.textSize = 12f
        label.typeface = Typeface.DEFAULT_BOLD
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(16)
        label.layoutParams = params
        return label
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

    /** Tombol yang membuka kembali activity akun dengan mode probe pemakaian. */
    private fun runButton(text: String): TextView {
        val button = pillButton(text)
        button.setOnClickListener {
            val intent = Intent(this, ACCOUNTS[slot - 1])
            intent.putExtra(BaseAccountActivity.EXTRA_PROBE_USAGE, true)
            intent.putExtra(BaseAccountActivity.EXTRA_PROBE_RETURN, true)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            NavAnim.push(this)
        }
        return button
    }

    private fun slotName(slot: Int): String {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Lang.slotDisplay(this, prefs.getString("name_$slot", null), slot)
    }

    /** Membaca file teks (maks ~200 KB) atau null bila gagal dibaca. */
    private fun readTextFile(file: File): String? {
        return try {
            val sb = StringBuilder()
            InputStreamReader(FileInputStream(file), Charsets.UTF_8).use { reader ->
                val buf = CharArray(4096)
                while (sb.length <= 200000) {
                    val read = reader.read(buf)
                    if (read == -1) break
                    sb.append(buf, 0, read)
                }
            }
            sb.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun dp(value: Int): Int = Math.round(value * density)
}

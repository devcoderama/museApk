package id.devcoderama.museapk

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Layar broadcast: tulis satu pesan, pilih akun tujuan (hanya akun yang sudah login
 * yang ditampilkan), lalu kirim lewat [BroadcastService] yang bekerja satu per satu
 * di background. Progres disinkronkan dari service tiap 500 ms ([stateTick]);
 * sesudah job selesai tampil overlay hasil yang menutup sendiri.
 * Tombol "Bangunkan Semua" mengirim pesan bangun ke semua akun yang terdaftar.
 */
class BroadcastActivity : Activity() {

    companion object {
        private val ACCOUNTS = arrayOf(
            Acc1Activity::class.java, Acc2Activity::class.java, Acc3Activity::class.java,
            Acc4Activity::class.java, Acc5Activity::class.java, Acc6Activity::class.java,
            Acc7Activity::class.java, Acc8Activity::class.java, Acc9Activity::class.java,
            Acc10Activity::class.java
        )
        private const val FIELD_MAX_DP = 140
        private const val FIELD_MIN_DP = 46

        /** Mode ResultMark: 0 = sukses, 1 = sebagian, 2 = gagal. */
        private const val RESULT_MODE_OK = 0
        private const val RESULT_MODE_PARTIAL = 1
        private const val RESULT_MODE_FAIL = 2
    }

    private lateinit var broadcastMark: LoadingMark
    private lateinit var counterText: TextView
    private var createdDark: Boolean = false
    private var createdStyle: Int = 0
    private var density: Float = 1f
    private var listedCount: Int = 0
    private lateinit var messageInput: EditText
    private lateinit var noteText: TextView
    private var okCount: Int = 0
    private lateinit var prefs: SharedPreferences
    private lateinit var resultDetail: TextView
    private lateinit var resultMark: ResultMark
    private lateinit var resultOverlay: LinearLayout
    private var resultShowingJob: Long = 0
    private lateinit var resultTitle: TextView
    private lateinit var selectAllSwitch: SwitchView
    private lateinit var sendButton: TextView
    private var sending: Boolean = false
    private lateinit var sendingOverlay: LinearLayout
    private lateinit var sendingProgress: TextView
    private lateinit var slotList: LinearLayout
    private lateinit var theme: AppTheme
    private var totalSelected: Int = 0
    private lateinit var wakeButton: TextView

    private val templateChips = ArrayList<TextView>()
    private val slotChecks = HashMap<Int, CheckView>()
    private val rowStatus = HashMap<Int, TextView>()
    private val handler = Handler(Looper.getMainLooper())

    private val dismissResult = Runnable { hideResultOverlay() }

    private val stateTick: Runnable = Runnable {
        syncFromService()
        handler.postDelayed(stateTick, 500)
    }

    private fun wakeMessage(): String = Lang.t(
        this,
        "Bangun, cek Muse Talk ya, ada pesan baru di sana.",
        "Wake up, please check Muse Talk, there is a new message there."
    )

    private fun templates(): Array<Array<String>> = arrayOf(
        arrayOf(
            Lang.t(this, "Cek Muse Talk", "Check Muse Talk"),
            Lang.t(this, "Cek Muse Talk ya, ada pesan baru di sana.", "Please check Muse Talk, there is a new message there.")
        ),
        arrayOf(
            Lang.t(this, "Lapor Progres", "Report Progress"),
            Lang.t(this, "Lapor progres terakhir kamu di Muse Talk ya.", "Please report your latest progress in Muse Talk.")
        ),
        arrayOf(
            Lang.t(this, "Cek Stok", "Check Stock"),
            Lang.t(this, "Cek Stok Konten ya, ada yang nunggu ACC owner.", "Please check Content Stock, something is awaiting owner ACC.")
        )
    )

    override fun attachBaseContext(context: Context) {
        super.attachBaseContext(AppTheme.pinnedContext(context))
    }

    override fun finish() {
        super.finish()
        NavAnim.pop(this)
    }

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        prefs = getSharedPreferences("slot_names", Context.MODE_PRIVATE)
        density = resources.displayMetrics.density
        theme = AppTheme.of(this)
        createdDark = theme.dark
        createdStyle = theme.style
        window.setBackgroundDrawable(AuroraBackground(theme, true))

        val frame = FrameLayout(this)
        frame.background = AuroraBackground(theme, true)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(20), dp(24), dp(20), dp(16))
        frame.addView(root, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        setContentView(frame)
        AppTheme.applyChrome(this)
        AppTheme.applyHighRefresh(window)

        // Header: tombol kembali + judul.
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
        val titleBoxParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        titleBoxParams.leftMargin = dp(14)
        titleBox.layoutParams = titleBoxParams
        val title = TextView(this)
        title.text = Lang.tr(this, "BROADCAST")
        title.setTextColor(theme.textPrimary)
        title.textSize = 18f
        title.typeface = Typeface.create(Typeface.DEFAULT, 600, false)
        title.letterSpacing = 0.16f
        title.isSingleLine = true
        titleBox.addView(title)
        val subtitle = TextView(this)
        subtitle.text = Lang.tr(this, "SATU PESAN KE BANYAK AKUN")
        subtitle.setTextColor(theme.subtitle)
        subtitle.textSize = 10.5f
        subtitle.typeface = Typeface.DEFAULT_BOLD
        subtitle.letterSpacing = 0.22f
        subtitle.isSingleLine = true
        subtitle.ellipsize = TextUtils.TruncateAt.END
        val subtitleParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        subtitleParams.topMargin = dp(5)
        subtitle.layoutParams = subtitleParams
        titleBox.addView(subtitle)
        header.addView(titleBox)

        // Baris chip template pesan.
        val chipsRow = LinearLayout(this)
        chipsRow.orientation = LinearLayout.HORIZONTAL
        val chipsParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        chipsParams.topMargin = dp(10)
        chipsRow.layoutParams = chipsParams
        val templateData = templates()
        for (i in templateData.indices) {
            val templateText = templateData[i][1]
            val chip = TextView(this)
            chip.text = templateData[i][0]
            chip.setTextColor(theme.textPrimary)
            chip.textSize = 12.5f
            chip.typeface = Typeface.DEFAULT_BOLD
            chip.gravity = Gravity.CENTER
            chip.isSingleLine = true
            chip.ellipsize = TextUtils.TruncateAt.END
            chip.setPadding(dp(8), 0, dp(8), 0)
            val chipBg = GradientDrawable()
            chipBg.setColor(theme.pillGlassFill)
            chipBg.setStroke(dp(1), theme.pillGlassStroke)
            chipBg.cornerRadius = dp(100).toFloat()
            chip.background = chipBg
            val chipParams = LinearLayout.LayoutParams(0, dp(34), 1f)
            if (i > 0) chipParams.leftMargin = dp(8)
            chip.layoutParams = chipParams
            chip.setOnClickListener {
                if (!sending) {
                    messageInput.setText(templateText)
                    messageInput.setSelection(templateText.length)
                }
            }
            templateChips.add(chip)
            chipsRow.addView(chip)
        }

        // Kolom pesan (tinggi menyesuaikan isi, 46-140 dp).
        messageInput = EditText(this)
        messageInput.hint = Lang.tr(this, "Tulis pesan broadcast…")
        messageInput.setHintTextColor(theme.textFaint)
        messageInput.textSize = 14.5f
        messageInput.setTextColor(theme.textPrimary)
        messageInput.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        messageInput.minLines = 1
        messageInput.gravity = Gravity.TOP or Gravity.START
        messageInput.setPadding(dp(16), dp(12), dp(16), dp(12))
        messageInput.isVerticalScrollBarEnabled = false
        messageInput.background = CardDrawable.glass(theme, dp(18).toFloat(), dp(1).toFloat())
        val inputParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(FIELD_MIN_DP)
        )
        inputParams.topMargin = dp(16)
        messageInput.layoutParams = inputParams
        messageInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                adjustFieldHeight()
                updateSummary()
            }
        })
        messageInput.post { adjustFieldHeight() }
        root.addView(messageInput)
        root.addView(chipsRow)

        // Baris "Pilih akun tujuan" + penghitung + sakelar pilih semua.
        val pickRow = LinearLayout(this)
        pickRow.orientation = LinearLayout.HORIZONTAL
        pickRow.gravity = Gravity.CENTER_VERTICAL
        val pickParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        pickParams.topMargin = dp(18)
        pickRow.layoutParams = pickParams
        val pickLabel = TextView(this)
        pickLabel.text = Lang.tr(this, "Pilih akun tujuan")
        pickLabel.setTextColor(theme.textPrimary)
        pickLabel.textSize = 13.5f
        pickLabel.typeface = Typeface.DEFAULT_BOLD
        pickLabel.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        pickRow.addView(pickLabel)
        counterText = TextView(this)
        counterText.setTextColor(theme.textMuted)
        counterText.textSize = 12f
        val counterParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        counterParams.rightMargin = dp(10)
        counterText.layoutParams = counterParams
        pickRow.addView(counterText)
        selectAllSwitch = SwitchView(this)
        selectAllSwitch.layoutParams = LinearLayout.LayoutParams(dp(44), dp(26))
        selectAllSwitch.setOnClickListener {
            if (sending || listedCount == 0) return@setOnClickListener
            val select = !allSelected()
            for (check in slotChecks.values) check.setChecked(select)
            updateSummary()
        }
        pickRow.addView(selectAllSwitch)
        root.addView(pickRow)

        // Daftar slot.
        val scroll = ScrollView(this)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isHorizontalScrollBarEnabled = false
        scroll.setFillViewport(false)
        val scrollParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )
        scrollParams.topMargin = dp(12)
        scroll.layoutParams = scrollParams
        slotList = LinearLayout(this)
        slotList.orientation = LinearLayout.VERTICAL
        scroll.addView(slotList)
        root.addView(scroll)

        // Tombol kirim.
        sendButton = TextView(this)
        sendButton.setTextColor(theme.pillSolidText)
        sendButton.textSize = 15f
        sendButton.typeface = Typeface.DEFAULT_BOLD
        sendButton.gravity = Gravity.CENTER
        sendButton.isSingleLine = true
        val sendBg = GradientDrawable()
        sendBg.setColor(theme.pillSolidBg)
        sendBg.cornerRadius = dp(100).toFloat()
        sendButton.background = sendBg
        sendButton.elevation = dp(6).toFloat()
        sendButton.outlineAmbientShadowColor = 0x40000000
        sendButton.outlineSpotShadowColor = 0x40000000
        val sendParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        )
        sendParams.topMargin = dp(12)
        sendButton.layoutParams = sendParams
        sendButton.setOnClickListener { startSend() }
        root.addView(sendButton)

        // Tombol bangunkan semua.
        wakeButton = TextView(this)
        wakeButton.text = Lang.tr(this, "Bangunkan Semua")
        wakeButton.setTextColor(theme.textPrimary)
        wakeButton.textSize = 14.5f
        wakeButton.typeface = Typeface.DEFAULT_BOLD
        wakeButton.gravity = Gravity.CENTER
        wakeButton.isSingleLine = true
        val wakeBg = GradientDrawable()
        wakeBg.setColor(theme.pillGlassFill)
        wakeBg.setStroke(dp(1), theme.pillGlassStroke)
        wakeBg.cornerRadius = dp(100).toFloat()
        wakeButton.background = wakeBg
        val wakeParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(FIELD_MIN_DP)
        )
        wakeParams.topMargin = dp(10)
        wakeButton.layoutParams = wakeParams
        wakeButton.setOnClickListener { startWake() }
        root.addView(wakeButton)

        noteText = TextView(this)
        noteText.text = Lang.tr(this, "Pesan dikirim sebagai chat baru di tiap akun, satu per satu")
        noteText.setTextColor(theme.textFaint)
        noteText.textSize = 11f
        noteText.gravity = Gravity.CENTER
        val noteParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        noteParams.topMargin = dp(10)
        noteText.layoutParams = noteParams
        root.addView(noteText)

        // Overlay "Mengirim…".
        sendingOverlay = LinearLayout(this)
        sendingOverlay.orientation = LinearLayout.VERTICAL
        sendingOverlay.gravity = Gravity.CENTER
        sendingOverlay.background = AuroraBackground(theme, true)
        sendingOverlay.isClickable = true
        sendingOverlay.isFocusable = true
        sendingOverlay.visibility = View.GONE
        broadcastMark = LoadingMark(this)
        val markParams = LinearLayout.LayoutParams(dp(84), dp(84))
        markParams.gravity = Gravity.CENTER_HORIZONTAL
        broadcastMark.layoutParams = markParams
        broadcastMark.visibility = View.GONE
        sendingOverlay.addView(broadcastMark)
        val sendingTitle = TextView(this)
        sendingTitle.text = Lang.tr(this, "Mengirim…")
        sendingTitle.setTextColor(theme.textPrimary)
        sendingTitle.textSize = 19f
        sendingTitle.typeface = Typeface.DEFAULT_BOLD
        sendingTitle.gravity = Gravity.CENTER
        val sendingTitleParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        sendingTitleParams.topMargin = dp(22)
        sendingTitleParams.gravity = Gravity.CENTER_HORIZONTAL
        sendingTitle.layoutParams = sendingTitleParams
        sendingOverlay.addView(sendingTitle)
        sendingProgress = TextView(this)
        sendingProgress.setTextColor(theme.textMuted)
        sendingProgress.textSize = 14.5f
        sendingProgress.gravity = Gravity.CENTER
        val sendingProgressParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        sendingProgressParams.topMargin = dp(8)
        sendingProgressParams.gravity = Gravity.CENTER_HORIZONTAL
        sendingProgress.layoutParams = sendingProgressParams
        sendingOverlay.addView(sendingProgress)
        frame.addView(sendingOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // Overlay hasil.
        resultOverlay = LinearLayout(this)
        resultOverlay.orientation = LinearLayout.VERTICAL
        resultOverlay.gravity = Gravity.CENTER
        resultOverlay.background = AuroraBackground(theme, true)
        resultOverlay.setPadding(dp(36), dp(24), dp(36), dp(24))
        resultOverlay.isClickable = true
        resultOverlay.isFocusable = true
        resultOverlay.visibility = View.GONE
        resultOverlay.setOnClickListener { hideResultOverlay() }
        resultMark = ResultMark(this)
        val resultMarkParams = LinearLayout.LayoutParams(dp(96), dp(96))
        resultMarkParams.gravity = Gravity.CENTER_HORIZONTAL
        resultMark.layoutParams = resultMarkParams
        resultOverlay.addView(resultMark)
        resultTitle = TextView(this)
        resultTitle.setTextColor(theme.textPrimary)
        resultTitle.textSize = 20f
        resultTitle.typeface = Typeface.DEFAULT_BOLD
        resultTitle.gravity = Gravity.CENTER
        val resultTitleParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        resultTitleParams.topMargin = dp(24)
        resultTitleParams.gravity = Gravity.CENTER_HORIZONTAL
        resultTitle.layoutParams = resultTitleParams
        resultOverlay.addView(resultTitle)
        resultDetail = TextView(this)
        resultDetail.setTextColor(theme.textMuted)
        resultDetail.textSize = 14.5f
        resultDetail.gravity = Gravity.CENTER
        resultDetail.setLineSpacing(0f, 1.25f)
        val resultDetailParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        resultDetailParams.topMargin = dp(10)
        resultDetailParams.gravity = Gravity.CENTER_HORIZONTAL
        resultDetail.layoutParams = resultDetailParams
        resultOverlay.addView(resultDetail)
        val dismissHint = TextView(this)
        dismissHint.text = Lang.tr(this, "Ketuk untuk tutup")
        dismissHint.setTextColor(theme.textFaint)
        dismissHint.textSize = 11.5f
        dismissHint.gravity = Gravity.CENTER
        val dismissParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dismissParams.topMargin = dp(26)
        dismissParams.gravity = Gravity.CENTER_HORIZONTAL
        dismissHint.layoutParams = dismissParams
        resultOverlay.addView(dismissHint)
        frame.addView(resultOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        buildSlotRows()
        updateSummary()
    }

    /** Menyesuaikan tinggi kolom pesan dengan jumlah baris (46-140 dp). */
    private fun adjustFieldHeight() {
        val layout: Layout? = messageInput.layout
        val lines = maxOf(1, layout?.lineCount ?: 1)
        val height = maxOf(
            dp(FIELD_MIN_DP),
            minOf(
                dp(FIELD_MAX_DP),
                messageInput.paddingTop + messageInput.paddingBottom + lines * messageInput.lineHeight
            )
        )
        val params = messageInput.layoutParams
        if (params != null && params.height != height) {
            params.height = height
            messageInput.layoutParams = params
        }
    }

    override fun onResume() {
        super.onResume()
        val current = AppTheme.of(this)
        if (current.dark != createdDark || current.style != createdStyle) {
            recreate()
            return
        }
        syncFromService()
        if (!sending) {
            buildSlotRows()
            updateSummary()
        }
        handler.removeCallbacks(stateTick)
        handler.post(stateTick)
    }

    override fun onPause() {
        handler.removeCallbacks(stateTick)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(stateTick)
        handler.removeCallbacks(dismissResult)
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (resultOverlay.visibility == View.VISIBLE) {
            hideResultOverlay()
        } else {
            super.onBackPressed()
        }
    }

    /** Menarik status job dari service dan memperbarui overlay pengiriman/hasil. */
    private fun syncFromService() {
        val snap = BroadcastService.snapshot(this)
        if (snap.running) {
            sending = true
            okCount = snap.ok
            totalSelected = snap.total
            setInputsEnabled(false)
            sendButton.text = Lang.tr(this, "Mengirim…")
            updateSendingProgress()
            handler.removeCallbacks(dismissResult)
            resultOverlay.visibility = View.GONE
            resultShowingJob = 0L
            sendingOverlay.visibility = View.VISIBLE
            broadcastMark.visibility = View.VISIBLE
            return
        }
        val wasSending = sending
        sending = false
        broadcastMark.visibility = View.GONE
        sendingOverlay.visibility = View.GONE
        val showResult = snap.jobId != 0L && snap.result.isNotEmpty() &&
            prefs.getLong("broadcast_shown_job", 0L) != snap.jobId
        if (wasSending || showResult) {
            if (snap.result.isNotEmpty()) {
                noteText.text = Lang.tr(this, snap.result)
            }
            setInputsEnabled(true)
            updateSummary()
            if (snap.result.isNotEmpty() && resultShowingJob != snap.jobId) {
                prefs.edit().putLong("broadcast_shown_job", snap.jobId).apply()
                showResultOverlay(snap)
            }
        }
    }

    private fun showResultOverlay(snap: BroadcastService.Snapshot) {
        resultShowingJob = snap.jobId
        val allOk = snap.fail == 0 && snap.ok > 0
        val partial = snap.ok > 0 && snap.fail > 0
        // Mode ResultMark: 0 = sukses, 1 = sebagian, 2 = gagal.
        resultMark.setMode(when {
            allOk -> 0
            partial -> 1
            else -> 2
        })
        val failures = snap.failures.trim()
        if (allOk) {
            resultTitle.text = Lang.tr(this, if (snap.wake) "Semua akun dibangunkan" else "Semua pesan terkirim")
            resultDetail.text = Lang.tr(this, "${snap.total} dari ${snap.total} akun menerima pesan.")
        } else if (partial) {
            resultTitle.text = Lang.tr(this, "Sebagian terkirim")
            resultDetail.text = Lang.tr(
                this,
                "${snap.ok} terkirim, ${snap.fail} gagal dari ${snap.total} akun." +
                    if (failures.isEmpty()) "" else "\n$failures"
            )
        } else {
            resultTitle.text = Lang.tr(
                this, if (snap.wake) "Gagal membangunkan akun" else "Pesan gagal terkirim"
            )
            resultDetail.text = Lang.tr(
                this,
                "0 terkirim, ${snap.fail} gagal dari ${snap.total} akun." +
                    if (failures.isEmpty()) "" else "\n$failures"
            )
        }
        resultOverlay.alpha = 0f
        resultOverlay.visibility = View.VISIBLE
        resultOverlay.animate().alpha(1f).setDuration(220).start()
        resultMark.play()
        handler.removeCallbacks(dismissResult)
        handler.postDelayed(dismissResult, if (allOk) 2800 else 5000)
    }

    private fun hideResultOverlay() {
        handler.removeCallbacks(dismissResult)
        if (resultOverlay.visibility != View.VISIBLE) return
        resultShowingJob = 0L
        resultOverlay.animate().alpha(0f).setDuration(200).withEndAction {
            resultOverlay.visibility = View.GONE
            resultOverlay.alpha = 1f
        }.start()
    }

    /** Membangun ulang baris slot dari akun yang sudah login ([SlotStore.isLinked]). */
    private fun buildSlotRows() {
        slotList.removeAllViews()
        slotChecks.clear()
        rowStatus.clear()
        listedCount = 0
        var first = true
        for (slot in 1..ACCOUNTS.size) {
            if (!SlotStore.isLinked(this, slot)) continue
            listedCount++
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(14), 0, dp(14), 0)
            row.background = CardDrawable.glass(theme, dp(18).toFloat(), dp(1).toFloat())
            val rowParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)
            )
            if (!first) rowParams.topMargin = dp(8)
            row.layoutParams = rowParams

            val avatarSize = dp(36)
            val avatar = ImageView(this)
            avatar.layoutParams = LinearLayout.LayoutParams(avatarSize, avatarSize)
            val avatarFile: File? = SlotStore.displayAvatarFile(this, slot)
            val bitmap = avatarFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
            if (bitmap != null) {
                avatar.setImageBitmap(circleBitmap(bitmap, avatarSize))
            } else {
                avatar.setImageDrawable(PlaceholderDrawable(avatarSize, theme.dark))
            }
            row.addView(avatar)

            val textBox = LinearLayout(this)
            textBox.orientation = LinearLayout.VERTICAL
            val textParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            textParams.leftMargin = dp(12)
            textBox.layoutParams = textParams
            val name = TextView(this)
            name.text = slotName(slot)
            name.setTextColor(theme.textPrimary)
            name.textSize = 14.5f
            name.typeface = Typeface.DEFAULT_BOLD
            name.isSingleLine = true
            name.ellipsize = TextUtils.TruncateAt.END
            textBox.addView(name)
            val status = TextView(this)
            status.text = Lang.tr(this, "Siap kirim")
            status.setTextColor(theme.green)
            status.textSize = 11f
            status.isSingleLine = true
            status.ellipsize = TextUtils.TruncateAt.END
            val statusParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            statusParams.topMargin = dp(1)
            status.layoutParams = statusParams
            textBox.addView(status)
            rowStatus[slot] = status
            row.addView(textBox)

            val check = CheckView(this)
            check.layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
            check.setOnClickListener {
                if (!sending) {
                    check.setChecked(!check.isChecked())
                    updateSummary()
                }
            }
            slotChecks[slot] = check
            row.addView(check)
            row.setOnClickListener {
                if (!sending) {
                    check.setChecked(!check.isChecked())
                    updateSummary()
                }
            }
            slotList.addView(row)
            first = false
        }
        if (listedCount == 0) {
            val empty = TextView(this)
            empty.text = Lang.tr(this, "Belum ada akun yang masuk")
            empty.setTextColor(theme.textMuted)
            empty.textSize = 13f
            empty.gravity = Gravity.CENTER
            empty.setPadding(0, dp(28), 0, dp(28))
            slotList.addView(empty)
        }
    }

    private fun slotName(slot: Int): String =
        Lang.slotDisplay(this, prefs.getString("name_$slot", null), slot)

    private fun allSelected(): Boolean {
        if (slotChecks.isEmpty()) return false
        return slotChecks.values.all { it.isChecked() }
    }

    private fun selectedSlots(): List<Int> {
        val selected = ArrayList<Int>()
        for (slot in 1..ACCOUNTS.size) {
            val check = slotChecks[slot]
            if (check != null && check.isChecked()) selected.add(slot)
        }
        return selected
    }

    private fun listedSlots(): List<Int> {
        val listed = ArrayList<Int>()
        for (slot in 1..ACCOUNTS.size) {
            if (slotChecks.containsKey(slot)) listed.add(slot)
        }
        return listed
    }

    private fun updateSummary() {
        if (sending) return
        val selected = selectedSlots().size
        counterText.text = Lang.tr(this, "$selected dipilih")
        selectAllSwitch.setOn(listedCount > 0 && selected == listedCount)
        selectAllSwitch.isEnabled = listedCount > 0
        sendButton.text = Lang.tr(this, if (selected > 0) "Kirim ke $selected akun" else "Kirim")
        val canSend = listedCount > 0 && hasMessage()
        sendButton.isEnabled = canSend
        sendButton.alpha = if (canSend) 1f else 0.55f
        val canWake = listedCount > 0
        wakeButton.isEnabled = canWake
        wakeButton.alpha = if (canWake) 1f else 0.55f
    }

    private fun setInputsEnabled(enabled: Boolean) {
        messageInput.isEnabled = enabled
        for (chip in templateChips) chip.isEnabled = enabled
        selectAllSwitch.isEnabled = enabled && listedCount > 0
        val canSend = enabled && listedCount > 0 && hasMessage()
        sendButton.isEnabled = canSend
        sendButton.alpha = if (canSend) 1f else 0.55f
        wakeButton.isEnabled = enabled && listedCount > 0
        wakeButton.alpha = if (!enabled || listedCount <= 0) 0.55f else 1f
    }

    private fun hasMessage(): Boolean =
        messageInput.text.toString().trim().isNotEmpty()

    private fun startSend() {
        if (sending) return
        val text = messageInput.text.toString().trim()
        if (text.isEmpty()) {
            Toast.makeText(this, Lang.tr(this, "Tulis pesan dulu"), Toast.LENGTH_SHORT).show()
            return
        }
        val selected = selectedSlots()
        if (selected.isEmpty()) {
            Toast.makeText(this, Lang.tr(this, "Pilih minimal satu akun"), Toast.LENGTH_SHORT).show()
        } else {
            startRun(text, selected, wake = false)
        }
    }

    private fun startWake() {
        if (sending) return
        val listed = listedSlots()
        if (listed.isEmpty()) {
            Toast.makeText(this, Lang.tr(this, "Belum ada akun yang masuk"), Toast.LENGTH_SHORT).show()
        } else {
            startRun(wakeMessage(), listed, wake = true)
        }
    }

    private fun startRun(text: String, slots: List<Int>, wake: Boolean) {
        if (text.trim().isEmpty() || slots.isEmpty()) return
        sending = true
        okCount = 0
        totalSelected = slots.size
        setInputsEnabled(false)
        sendButton.text = Lang.tr(this, "Mengirim…")
        updateSendingProgress()
        sendingOverlay.visibility = View.VISIBLE
        broadcastMark.visibility = View.VISIBLE
        if (!BroadcastService.start(this, text, slots, wake)) {
            syncFromService()
        }
    }

    private fun updateSendingProgress() {
        sendingProgress.text = Lang.tr(this, "$okCount dari $totalSelected terkirim")
    }

    /** Memotong [bitmap] menjadi lingkaran dengan cincin warna tema. */
    private fun circleBitmap(bitmap: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = theme.avatarRing
        val half = sizePx / 2f
        canvas.drawCircle(half, half, half, paint)
        val inner = sizePx - maxOf(2, sizePx / 28) * 2
        val innerF = inner.toFloat()
        val scale = maxOf(innerF / bitmap.width, innerF / bitmap.height)
        val scaledWidth = Math.round(bitmap.width * scale)
        val scaledHeight = Math.round(bitmap.height * scale)
        val scaled = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
        val cropX = maxOf(0, (scaledWidth - inner) / 2)
        val cropY = maxOf(0, (scaledHeight - inner) / 2)
        val cropped = Bitmap.createBitmap(
            scaled, cropX, cropY,
            minOf(inner, scaledWidth - cropX), minOf(inner, scaledHeight - cropY)
        )
        paint.shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawCircle(half, half, innerF / 2f, paint)
        return out
    }

    private fun dp(value: Int): Int = Math.round(value * density)

    /** Tanda hasil animasi: centang (sukses), seru (sebagian), atau silang (gagal). */
    private inner class ResultMark(context: Context) : View(context) {
        private var animator: ValueAnimator? = null
        private var mode: Int = RESULT_MODE_OK
        private val paint = Paint(RESULT_MODE_PARTIAL)
        private var progress: Float = 0f

        fun setMode(mode: Int) {
            this.mode = mode
            progress = 0f
            invalidate()
        }

        fun play() {
            animator?.cancel()
            progress = 0f
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 650
                interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
                addUpdateListener { valueAnimator ->
                    progress = (valueAnimator.animatedValue as Float)
                    invalidate()
                }
                start()
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            animator = null
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            if (width <= 0f || height <= 0f) return
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(width, height) / 2f
            val color = when (mode) {
                RESULT_MODE_OK -> this@BroadcastActivity.theme.green
                RESULT_MODE_PARTIAL -> this@BroadcastActivity.theme.amber
                else -> this@BroadcastActivity.theme.red
            }
            paint.style = Paint.Style.FILL
            paint.color = color
            paint.alpha = (progress * 34f).toInt()
            canvas.drawCircle(cx, cy, 0.92f * radius, paint)
            val stroke = maxOf(3f, radius * 0.075f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = color
            paint.alpha = 255
            canvas.drawArc(
                RectF(cx - radius + stroke, cy - radius + stroke, cx + radius - stroke, cy + radius - stroke),
                -90f, progress * 360f, false, paint
            )
            val glyphProgress = maxOf(0f, minOf(1f, (progress - 0.35f) / 0.65f))
            if (glyphProgress <= 0f) return
            paint.strokeWidth = maxOf(3.5f, 0.1f * radius)
            when (mode) {
                RESULT_MODE_PARTIAL -> {
                    val top = cy - 0.44f * radius
                    canvas.drawLine(cx, top, cx, top + ((0.14f * radius + cy - top) * glyphProgress), paint)
                    if (glyphProgress > 0.75f) {
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(cx, cy + radius * 0.4f, maxOf(3f, radius * 0.075f), paint)
                    }
                }
                RESULT_MODE_FAIL -> {
                    val arm = radius * 0.34f
                    if (glyphProgress < 0.5f) {
                        val fromX = cx - arm
                        val fromY = cy - arm
                        val len = arm * 2f * (glyphProgress / 0.5f)
                        canvas.drawLine(fromX, fromY, fromX + len, fromY + len, paint)
                    } else {
                        val fromX = cx - arm
                        val fromY = cy - arm
                        val toX = cx + arm
                        canvas.drawLine(fromX, fromY, toX, cy + arm, paint)
                        val len = arm * 2f * ((glyphProgress - 0.5f) / 0.5f)
                        canvas.drawLine(toX, fromY, toX - len, fromY + len, paint)
                    }
                }
                else -> { // RESULT_MODE_OK: centang dua ruas.
                    val p1x = cx - 0.42f * radius
                    val p1y = cy + 0.02f * radius
                    val p2x = cx - 0.13f * radius
                    val p2y = cy + 0.32f * radius
                    val p3x = cx + 0.46f * radius
                    val p3y = cy - radius * 0.34f
                    if (glyphProgress < 0.4f) {
                        val t = glyphProgress / 0.4f
                        canvas.drawLine(p1x, p1y, p1x + (p2x - p1x) * t, p1y + (p2y - p1y) * t, paint)
                    } else {
                        val t = (glyphProgress - 0.4f) / 0.6f
                        canvas.drawLine(p1x, p1y, p2x, p2y, paint)
                        canvas.drawLine(p2x, p2y, p2x + (p3x - p2x) * t, p2y + (p3y - p2y) * t, paint)
                    }
                }
            }
        }
    }

    /** Kotak centang kustom untuk memilih slot. */
    private inner class CheckView(context: Context) : View(context) {
        private var checked: Boolean = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun isChecked(): Boolean = checked

        fun setChecked(checked: Boolean) {
            if (this.checked != checked) {
                this.checked = checked
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            val corner = height * 0.32f
            if (!checked) {
                paint.style = Paint.Style.FILL
                paint.color = this@BroadcastActivity.theme.cardBg
                canvas.drawRoundRect(0f, 0f, width, height, corner, corner, paint)
                paint.style = Paint.Style.STROKE
                paint.color = this@BroadcastActivity.theme.checkOffStroke
                paint.strokeWidth = maxOf(1.5f, 0.07f * height)
                val half = paint.strokeWidth / 2f
                canvas.drawRoundRect(half, half, width - half, height - half, corner, corner, paint)
                return
            }
            paint.style = Paint.Style.FILL
            paint.color = this@BroadcastActivity.theme.accent
            canvas.drawRoundRect(0f, 0f, width, height, corner, corner, paint)
            paint.style = Paint.Style.STROKE
            paint.color = this@BroadcastActivity.theme.onAccent
            paint.strokeWidth = maxOf(2f, 0.1f * height)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            val path = Path()
            path.moveTo(0.27f * width, 0.53f * height)
            path.lineTo(0.43f * width, 0.69f * height)
            path.lineTo(width * 0.74f, height * 0.33f)
            canvas.drawPath(path, paint)
        }
    }

    /** Sakelar "pilih semua" kustom. */
    private inner class SwitchView(context: Context) : View(context) {
        private var on: Boolean = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun setOn(on: Boolean) {
            if (this.on != on) {
                this.on = on
                invalidate()
            }
        }

        fun isOn(): Boolean = on

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            paint.style = Paint.Style.FILL
            paint.color = if (on) this@BroadcastActivity.theme.accent else this@BroadcastActivity.theme.switchOff
            if (!isEnabled) {
                paint.alpha = FIELD_MAX_DP // 140: redup saat nonaktif
            }
            val half = height / 2f
            canvas.drawRoundRect(0f, 0f, width, height, half, half, paint)
            paint.alpha = 255
            val knob = height - dpF(6f)
            val knobX = if (on) width - knob - dpF(3f) else dpF(3f)
            paint.color = -1 // putih
            val knobRadius = knob / 2f
            canvas.drawCircle(knobX + knobRadius, half, knobRadius, paint)
        }

        private fun dpF(value: Float): Float =
            value * resources.displayMetrics.density
    }
}

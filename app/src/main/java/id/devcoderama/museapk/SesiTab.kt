package id.devcoderama.museapk

import android.app.Activity
import android.content.Context
import android.content.Intent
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
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tab Sesi: kartu ringkasan, daftar tab akun yang masih hangat di RAM,
 * dan daftar cookie login yang tersimpan. Daftar dibangun ulang tiap 5 detik
 * selama tab tampil.
 */
internal class SesiTab(
    private val host: Activity,
    private val theme: AppTheme,
    private val density: Float
) : TabPage {

    private val root: FrameLayout
    private val list: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private val refreshTick: Runnable = Runnable {
        buildList()
        handler.postDelayed(refreshTick, REFRESH_MS)
    }

    init {
        root = FrameLayout(host)

        val header = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            val titles = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                addView(TextView(host).apply {
                    text = Lang.tr(host, "SESI")
                    setTextColor(theme.textPrimary)
                    textSize = 18.0f
                    typeface = Typeface.create(Typeface.DEFAULT, 600, false)
                    letterSpacing = 0.16f
                    setSingleLine(true)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "TAB HANGAT & COOKIE LOGIN")
                    setTextColor(theme.subtitle)
                    textSize = 10.5f
                    typeface = Typeface.DEFAULT_BOLD
                    letterSpacing = 0.22f
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                        topMargin = dp(5)
                    }
                })
            }
            addView(titles)
        }

        val scrollView = ScrollView(host).apply {
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            GlassEdge.scrollFade(this, density)
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        list = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(108), dp(20), dp(112))
        }
        scrollView.addView(list)
        root.addView(scrollView)

        header.setPadding(dp(20), dp(24), dp(20), dp(26))
        header.background = GlassEdge.headerScrim(theme)
        header.isClickable = false
        header.layoutParams = FrameLayout.LayoutParams(-1, -2).apply { gravity = 48 }
        root.addView(header)
    }

    override fun view(): View = root

    override fun onShow() {
        buildList()
        handler.removeCallbacks(refreshTick)
        handler.postDelayed(refreshTick, REFRESH_MS)
    }

    override fun onHide() {
        handler.removeCallbacks(refreshTick)
    }

    private fun buildList() {
        list.removeAllViews()
        list.addView(buildHeaderCard())

        val ramCard = buildRamCard(SlotStore.warmSlots(host, SLOT_COUNT))
        ramCard.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        }
        list.addView(ramCard)

        val linked = SlotStore.linkedSlots(host, SLOT_COUNT)
        val sectionHead = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(18)
                bottomMargin = dp(SLOT_COUNT)
            }
            addView(TextView(host).apply {
                text = Lang.tr(host, "Cookie Login Tersimpan")
                setTextColor(theme.textPrimary)
                textSize = 15.5f
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
            })
            addView(TextView(host).apply {
                text = Lang.tr(host, linked.size.toString() + " profil")
                setTextColor(theme.textMuted)
                textSize = 11.0f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(SLOT_COUNT), dp(4), dp(SLOT_COUNT), dp(4))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(theme.pillGlassFill)
                    setStroke(dp(1), theme.pillGlassStroke)
                }
            })
        }
        list.addView(sectionHead)

        if (linked.isEmpty()) {
            list.addView(TextView(host).apply {
                text = Lang.tr(host, "Belum ada akun tertaut. Tambahkan akun dulu dari halaman utama.")
                setTextColor(theme.textMuted)
                textSize = 13.5f
                gravity = 17
                setPadding(dp(24), dp(32), dp(24), dp(32))
            })
        }
        linked.forEachIndexed { index, slot ->
            val row = buildCookieRow(slot)
            if (index > 0) {
                row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(SLOT_COUNT)
                }
            }
            list.addView(row)
        }
    }

    private fun buildHeaderCard(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Sesi & Memori")
                    setTextColor(theme.textPrimary)
                    textSize = 17.0f
                    typeface = Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                })
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = 16
                    setPadding(dp(SLOT_COUNT), dp(4), dp(SLOT_COUNT), dp(4))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(12).toFloat()
                        setColor(theme.pillGlassFill)
                        setStroke(dp(1), theme.pillGlassStroke)
                    }
                    addView(View(host).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(theme.green)
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(7), dp(7))
                    })
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "LIVE")
                        setTextColor(theme.textPrimary)
                        textSize = 10.5f
                        typeface = Typeface.DEFAULT_BOLD
                        letterSpacing = 0.08f
                        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                            leftMargin = dp(6)
                        }
                    })
                })
            })
            addView(TextView(host).apply {
                text = Lang.tr(host, "Kelola tab aktif di RAM & cookie login")
                setTextColor(theme.textMuted)
                textSize = 12.5f
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(3)
                }
            })
        }
    }

    private fun buildRamCard(warm: List<Int>): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())

            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "Tab Aktif di RAM")
                        setTextColor(theme.textPrimary)
                        textSize = 15.0f
                        typeface = Typeface.DEFAULT_BOLD
                    })
                    addView(TextView(host).apply {
                        text = Lang.tr(host, warm.size.toString() + " WebView terbuka")
                        setTextColor(theme.textMuted)
                        textSize = 12.0f
                        layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                            topMargin = dp(2)
                        }
                    })
                })
                if (warm.isNotEmpty()) {
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "Bebaskan")
                        setTextColor(theme.pillSolidText)
                        textSize = 12.5f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = 17
                        setPadding(dp(14), dp(7), dp(14), dp(7))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(18).toFloat()
                            setColor(theme.pillSolidBg)
                        }
                        setOnClickListener {
                            BaseAccountActivity.requestCloseSlot(host, 0)
                            handler.postDelayed({ buildList() }, 700L)
                        }
                    })
                }
            })

            addView(TextView(host).apply {
                text = Lang.tr(host, "Menutup tab RAM melepaskan memori WebView tanpa menghapus cookie login akun.")
                setTextColor(theme.textMuted)
                textSize = 12.0f
                setLineSpacing(0.0f, 1.25f)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(8)
                }
            })

            if (warm.isEmpty()) {
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Tidak ada tab yang hangat saat ini. Tab yang kau tinggalkan tanpa menutup akan muncul di sini.")
                    setTextColor(theme.textFaint)
                    textSize = 12.5f
                    setLineSpacing(0.0f, 1.25f)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(SLOT_COUNT)
                    }
                })
            }
            for (slot in warm) {
                val row = buildWarmRow(slot)
                row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(SLOT_COUNT)
                }
                addView(row)
            }
        }
    }

    private fun buildWarmRow(slot: Int): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            setPadding(dp(12), dp(SLOT_COUNT), dp(12), dp(SLOT_COUNT))
            background = CardDrawable.glass(theme, dp(16).toFloat(), dp(1).toFloat())
            addView(avatarView(slot, dp(44)))
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f).apply {
                    leftMargin = dp(12)
                }
                addView(TextView(host).apply {
                    text = slotName(slot)
                    setTextColor(theme.textPrimary)
                    textSize = 15.0f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Warm di RAM • " + formatDuration(SlotStore.warmSince(host, slot)))
                    setTextColor(theme.green)
                    textSize = 12.0f
                    setSingleLine(true)
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                        topMargin = dp(2)
                    }
                })
            })
            addView(circleButton(Glyph.OPEN, theme.onAccent, theme.accent).apply {
                setOnClickListener { openSlot(slot) }
            })
            addView(circleButton(Glyph.CLOSE, theme.textMuted, -1).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    leftMargin = dp(8)
                }
                setOnClickListener {
                    BaseAccountActivity.requestCloseSlot(host, slot)
                    handler.postDelayed({ buildList() }, 700L)
                }
            })
        }
    }

    private fun buildCookieRow(slot: Int): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = CardDrawable.glass(theme, dp(18).toFloat(), dp(1).toFloat())
            setOnClickListener { openSlot(slot) }
            addView(LinearLayout(host).apply {
                gravity = 17
                background = CardDrawable.glass(theme, dp(14).toFloat(), dp(1).toFloat())
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
                addView(Glyph(host, Glyph.LOCK, theme.textPrimary).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
                })
            })
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f).apply {
                    leftMargin = dp(12)
                }
                addView(TextView(host).apply {
                    text = slotName(slot)
                    setTextColor(theme.textPrimary)
                    textSize = 15.0f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(host).apply {
                    val opens = SlotStore.openCount(host, slot)
                    val lastOpened = SlotStore.lastOpened(host, slot)
                    val suffix = if (lastOpened > 0) " • Dibuka " + formatOpened(lastOpened) else ""
                    text = Lang.tr(host, opens.toString() + "x dibuka" + suffix)
                    setTextColor(theme.textMuted)
                    textSize = 12.0f
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                        topMargin = dp(2)
                    }
                })
            })
        }
    }

    private fun openSlot(slot: Int) {
        val intent = Intent(host, ACCOUNTS[slot - 1])
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        host.startActivity(intent)
        NavAnim.push(host)
    }

    private fun circleButton(kind: Int, glyphColor: Int, fillColor: Int): View {
        return FrameLayout(host).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (fillColor >= 0) {
                    setColor(fillColor)
                } else {
                    setColor(theme.pillGlassFill)
                    setStroke(dp(1), theme.pillGlassStroke)
                }
            }
            val size = dp(18)
            addView(Glyph(host, kind, glyphColor).apply {
                layoutParams = FrameLayout.LayoutParams(size, size).apply {
                    gravity = 17
                }
            })
            isClickable = true
        }
    }

    private fun avatarView(slot: Int, sizePx: Int): ImageView {
        return ImageView(host).apply {
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            val file: File? = SlotStore.displayAvatarFile(host, slot)
            val bitmap = file?.let { BitmapFactory.decodeFile(it.absolutePath) }
            if (bitmap != null) {
                setImageBitmap(circleBitmap(bitmap, sizePx))
            } else {
                setImageDrawable(PlaceholderDrawable(sizePx, theme.dark))
            }
        }
    }

    private fun slotName(slot: Int): String {
        val saved = host.getSharedPreferences(PREFS, 0).getString("name_$slot", null)
        return Lang.slotDisplay(host, saved, slot)
    }

    /** Durasi sejak [since] (epoch ms) dalam bentuk "baru saja" / "12m" / "2j 5m" / "3 hari". */
    private fun formatDuration(since: Long): String {
        if (since <= 0) return Lang.tr(host, "baru saja") ?: "baru saja"
        val minutes = (System.currentTimeMillis() - since) / 60000
        if (minutes < 1) return Lang.tr(host, "baru saja") ?: "baru saja"
        if (minutes < 60) return minutes.toString() + "m"
        val hours = minutes / 60
        if (hours >= 24) return Lang.tr(host, (hours / 24).toString() + " hari") ?: (hours / 24).toString() + " hari"
        val rest = minutes % 60
        val text = if (rest > 0) "$hours" + "j " + "$rest" + "m" else "$hours" + "j"
        return Lang.tr(host, text) ?: text
    }

    private fun formatOpened(whenMs: Long): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = whenMs }
        return if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(whenMs))
        } else {
            SimpleDateFormat("d MMM, HH:mm", Lang.locale(host)).format(Date(whenMs))
        }
    }

    /** Potong [bitmap] jadi lingkaran dengan cincin warna tema di tepinya. */
    private fun circleBitmap(bitmap: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = theme.avatarRing
        val half = sizePx / 2.0f
        canvas.drawCircle(half, half, half, paint)
        val inner = sizePx - (maxOf(2, sizePx / 28) * 2)
        val innerF = inner.toFloat()
        val scale = maxOf(innerF / bitmap.width, innerF / bitmap.height)
        val scaledW = Math.round(bitmap.width * scale)
        val scaledH = Math.round(bitmap.height * scale)
        val scaled = Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
        val cropX = maxOf(0, (scaledW - inner) / 2)
        val cropY = maxOf(0, (scaledH - inner) / 2)
        val cropped = Bitmap.createBitmap(
            scaled, cropX, cropY,
            minOf(inner, scaledW - cropX), minOf(inner, scaledH - cropY)
        )
        paint.shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawCircle(half, half, innerF / 2.0f, paint)
        return out
    }

    private fun dp(value: Int): Int = Math.round(value * density)

    companion object {
        private val ACCOUNTS = arrayOf<Class<*>>(
            Acc1Activity::class.java, Acc2Activity::class.java, Acc3Activity::class.java,
            Acc4Activity::class.java, Acc5Activity::class.java, Acc6Activity::class.java,
            Acc7Activity::class.java, Acc8Activity::class.java, Acc9Activity::class.java,
            Acc10Activity::class.java
        )
        private const val PREFS = "slot_names"
        private const val REFRESH_MS = 5000L
        private const val SLOT_COUNT = 10
    }

    /** Ikon garis yang digambar tangan: buka (panah), tutup (X), gembok. */
    private class Glyph(context: Context, private val kind: Int, private val color: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            if (width <= 0f || height <= 0f) return
            paint.color = color
            paint.strokeCap = Paint.Cap.ROUND
            when (kind) {
                CLOSE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = maxOf(1.8f, 0.1f * width)
                    val left = width * 0.24f
                    val top = height * 0.24f
                    val right = width * 0.76f
                    val bottom = height * 0.76f
                    canvas.drawLine(left, top, right, bottom, paint)
                    canvas.drawLine(right, top, left, bottom, paint)
                }
                OPEN -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = maxOf(1.8f, 0.09f * width)
                    paint.strokeJoin = Paint.Join.ROUND
                    val path = Path().apply {
                        moveTo(width * 0.38f, height * 0.14f)
                        lineTo(width * 0.86f, height * 0.14f)
                        lineTo(width * 0.86f, height * 0.62f)
                    }
                    canvas.drawPath(path, paint)
                    canvas.drawLine(width * 0.84f, height * 0.16f, width * 0.38f, height * 0.62f, paint)
                    val path2 = Path().apply {
                        moveTo(width * 0.62f, height * 0.86f)
                        lineTo(width * 0.14f, height * 0.86f)
                        lineTo(width * 0.14f, height * 0.38f)
                    }
                    canvas.drawPath(path2, paint)
                }
                else -> { // LOCK
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = maxOf(1.8f, width * 0.1f)
                    canvas.drawArc(
                        RectF(0.28f * width, 0.1f * height, 0.72f * width, 0.52f * height),
                        180.0f, 180.0f, false, paint
                    )
                    paint.style = Paint.Style.FILL
                    val rect = RectF(0.16f * width, 0.44f * height, 0.84f * width, height * 0.9f)
                    val radius = width * 0.08f
                    canvas.drawRoundRect(rect, radius, radius, paint)
                }
            }
        }

        companion object {
            const val CLOSE = 1
            const val LOCK = 2
            const val OPEN = 0
        }
    }
}

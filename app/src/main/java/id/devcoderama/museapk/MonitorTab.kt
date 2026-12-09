package id.devcoderama.museapk

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.SpannableString
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tab Monitor: ringkasan sesi (profil, login, tab hangat, total dibuka,
 * grafik aktivitas 7 hari), sakelar notifikasi pesan akun, kartu log unduhan,
 * dan kartu per akun berisi pemakaian/kuota terakhir yang dibaca
 * (disimpan [SlotStore] oleh probe pemakaian; pemakaian mentah diurai
 * [UsageParser] di sisi activity akun, bukan di sini).
 */
internal class MonitorTab(
    private val host: Activity,
    private val theme: AppTheme,
    private val density: Float
) : TabPage {

    private val cardList: LinearLayout
    private val root: FrameLayout
    private var pendingAccNotify = false

    init {
        root = FrameLayout(host)

        val header = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            val titles = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                addView(TextView(host).apply {
                    text = Lang.tr(host, "MONITOR")
                    setTextColor(theme.textPrimary)
                    textSize = 18.0f
                    typeface = Typeface.create(Typeface.DEFAULT, 600, false)
                    letterSpacing = 0.16f
                    setSingleLine(true)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "AKUN TERTAUT DI PERANGKAT INI")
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
        cardList = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(108), dp(20), dp(112))
        }
        scrollView.addView(cardList)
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
    }

    override fun onHide() {
    }

    private fun buildList() {
        cardList.removeAllViews()
        cardList.addView(buildStatsCard())

        val notifyCard = buildNotifyCard()
        notifyCard.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        }
        cardList.addView(notifyCard)

        val logCard = buildDownloadLogCard()
        logCard.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        }
        cardList.addView(logCard)

        val linked = SlotStore.linkedSlots(host, SLOT_COUNT)
        for (slot in linked) {
            val card = buildCard(slot)
            card.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
            cardList.addView(card)
        }
        if (linked.isEmpty()) {
            cardList.addView(TextView(host).apply {
                text = Lang.tr(host, "Belum ada akun tertaut. Tambahkan akun dulu dari halaman utama.")
                setTextColor(theme.textMuted)
                textSize = 13.5f
                gravity = 17
                setPadding(dp(24), dp(64), dp(24), dp(64))
            })
        }
    }

    private fun buildNotifyCard(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Notifikasi pesan akun")
                    setTextColor(theme.textPrimary)
                    textSize = 15.0f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Suara bawaan HP saat ada pesan baru di akun yang tabnya sedang hangat")
                    setTextColor(theme.textMuted)
                    textSize = 12.0f
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(2)
                    }
                })
            })
            addView(Switch(host).apply {
                theme.styleNotificationSwitch(this)
                isChecked = SlotStore.accNotifyEnabled(host)
                layoutParams = LinearLayout.LayoutParams(-2, -2)
                setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                    if (checked) enableAccNotify() else SlotStore.setAccNotifyEnabled(host, false)
                }
            })
        }
    }

    private fun buildDownloadLogCard(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Log Unduhan")
                    setTextColor(theme.textPrimary)
                    textSize = 15.0f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Riwayat unduhan dari semua akun, lengkap dengan sebab gagalnya")
                    setTextColor(theme.textMuted)
                    textSize = 12.0f
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(2)
                    }
                })
            })
            addView(TextView(host).apply {
                text = "›"
                setTextColor(theme.textMuted)
                textSize = 22.0f
                gravity = 17
                setPadding(dp(6), 0, 0, dp(3))
            })
            setOnClickListener {
                host.startActivity(Intent(host, DownloadLogActivity::class.java))
                NavAnim.push(host)
            }
        }
    }

    private fun enableAccNotify() {
        if (Build.VERSION.SDK_INT >= 33 &&
            host.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0
        ) {
            pendingAccNotify = true
            host.requestPermissions(
                arrayOf("android.permission.POST_NOTIFICATIONS"), REQ_ACC_NOTIFY
            )
        } else {
            applyAccNotifyOn()
        }
    }

    private fun applyAccNotifyOn() {
        SlotStore.setAccNotifyEnabled(host, true)
        SlotStore.clearAccBaselines(host, SLOT_COUNT)
    }

    /** Dipanggil MainActivity dari onRequestPermissionsResult untuk REQ_ACC_NOTIFY. */
    fun onAccNotifyPermissionResult(grantResults: IntArray) {
        if (!pendingAccNotify) return
        pendingAccNotify = false
        if (grantResults.isNotEmpty() && grantResults[0] == 0) {
            applyAccNotifyOn()
        } else {
            Toast.makeText(
                host,
                Lang.tr(host, "Izin notifikasi ditolak, notifikasi akun tetap mati"),
                Toast.LENGTH_SHORT
            ).show()
        }
        buildList()
    }

    private fun buildStatsCard(): View {
        val linkedCount = SlotStore.linkedSlots(host, SLOT_COUNT).size
        var loggedIn = 0
        for (slot in 1..SLOT_COUNT) {
            if (SlotStore.hasAccount(host, slot)) loggedIn++
        }
        val warmCount = SlotStore.warmSlots(host, SLOT_COUNT).size
        val totalOpens = SlotStore.totalOpens(host, SLOT_COUNT)
        val opens7 = SlotStore.opensLast7Days(host)
        val weekTotal = opens7.sum()
        val maxOpens = maxOf(1, opens7.maxOrNull() ?: 0)

        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())

            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Ringkasan Sesi")
                    setTextColor(theme.textPrimary)
                    textSize = 15.0f
                    typeface = Typeface.DEFAULT_BOLD
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, weekTotal.toString() + " sesi minggu ini")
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
            })

            addView(statRow().apply {
                addView(statBox("Profil", linkedCount.toString() + " Akun"))
                val loginBox = statBox("Login", "$loggedIn/$linkedCount")
                (loginBox.layoutParams as LinearLayout.LayoutParams).leftMargin = dp(8)
                addView(loginBox)
            })
            addView(statRow().apply {
                (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
                addView(statBox("Tab Hangat", warmCount.toString() + " Warm"))
                val totalBox = statBox("Total Dibuka", totalOpens.toString() + "x")
                (totalBox.layoutParams as LinearLayout.LayoutParams).leftMargin = dp(8)
                addView(totalBox)
            })

            addView(TextView(host).apply {
                text = Lang.tr(host, "Aktivitas Sesi 7 Hari")
                setTextColor(theme.textPrimary)
                textSize = 13.0f
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(14)
                }
            })

            val dayNames = arrayOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
            val calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(8)
                }
                for (day in 0 until 7) {
                    val count = opens7[day]
                    val barHeightDp = if (count == 0) 4 else maxOf(8, Math.round(count * 52.0f / maxOpens))
                    addView(LinearLayout(host).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = 1
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                        addView(FrameLayout(host).apply {
                            layoutParams = LinearLayout.LayoutParams(-1, dp(72))
                            // Garis dasar setebal 1dp di bawah.
                            addView(View(host).apply {
                                setBackgroundColor(theme.barTrack)
                                layoutParams = FrameLayout.LayoutParams(-1, maxOf(1, dp(1))).apply {
                                    gravity = 80
                                }
                            })
                            // Batang nilai.
                            addView(View(host).apply {
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.RECTANGLE
                                    cornerRadius = dp(4).toFloat()
                                    setColor(if (count == 0) theme.barTrack else theme.accent)
                                }
                                layoutParams = FrameLayout.LayoutParams(dp(16), dp(barHeightDp)).apply {
                                    gravity = 81
                                }
                            })
                            // Angka di atas batang.
                            addView(TextView(host).apply {
                                text = count.toString()
                                setTextColor(if (count != 0) theme.textMuted else theme.textFaint)
                                textSize = 9.5f
                                gravity = 17
                                layoutParams = FrameLayout.LayoutParams(-1, dp(14)).apply {
                                    gravity = 81
                                    bottomMargin = dp(barHeightDp + 3)
                                }
                            })
                        })
                        addView(TextView(host).apply {
                            text = Lang.tr(host, dayNames[calendar.get(Calendar.DAY_OF_WEEK) - 1])
                            setTextColor(theme.textMuted)
                            textSize = 9.5f
                            gravity = 17
                            setSingleLine(true)
                            layoutParams = LinearLayout.LayoutParams(-1, dp(16)).apply {
                                topMargin = dp(5)
                            }
                        })
                    })
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                }
            })
        }
    }

    private fun statRow(): LinearLayout {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(SLOT_COUNT)
            }
        }
    }

    private fun statBox(label: String, value: String): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = CardDrawable.glass(theme, dp(14).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
            addView(TextView(host).apply {
                text = Lang.tr(host, label)
                setTextColor(theme.textMuted)
                textSize = 11.0f
                setSingleLine(true)
            })
            addView(TextView(host).apply {
                text = Lang.tr(host, value)
                setTextColor(theme.textPrimary)
                textSize = 15.0f
                typeface = Typeface.DEFAULT_BOLD
                setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                    topMargin = dp(1)
                }
            })
        }
    }

    private fun buildCard(slot: Int): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())

            val avatarPx = dp(52)
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                addView(ImageView(host).apply {
                    layoutParams = LinearLayout.LayoutParams(avatarPx, avatarPx)
                    val file: File? = SlotStore.displayAvatarFile(host, slot)
                    val bitmap = file?.let { BitmapFactory.decodeFile(it.absolutePath) }
                    if (bitmap != null) {
                        setImageBitmap(circleBitmap(bitmap, avatarPx))
                    } else {
                        setImageDrawable(PlaceholderDrawable(avatarPx, theme.dark))
                    }
                })
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f).apply {
                        leftMargin = dp(12)
                    }
                    addView(TextView(host).apply {
                        text = slotName(slot)
                        setTextColor(theme.textPrimary)
                        textSize = 16.0f
                        typeface = Typeface.DEFAULT_BOLD
                        setSingleLine(true)
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    addView(LinearLayout(host).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = 16
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = dp(3)
                        }
                        addView(View(host).apply {
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(theme.green)
                            }
                            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8))
                        })
                        addView(TextView(host).apply {
                            text = Lang.tr(host, "Sudah masuk")
                            setTextColor(theme.green)
                            textSize = 12.0f
                            typeface = Typeface.DEFAULT_BOLD
                            setSingleLine(true)
                            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                                leftMargin = dp(6)
                            }
                        })
                    })
                    addView(TextView(host).apply {
                        val lastOpened = SlotStore.lastOpened(host, slot)
                        val detail = if (lastOpened > 0) {
                            "Terakhir dibuka: " + formatLastOpened(lastOpened)
                        } else {
                            "Terakhir dibuka: belum tercatat"
                        }
                        text = Lang.tr(host, detail)
                        setTextColor(theme.textMuted)
                        textSize = 12.0f
                        setSingleLine(true)
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = dp(3)
                        }
                    })
                })
            })

            // Blok pemakaian/kuota terakhir yang tersimpan.
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(SLOT_COUNT)
                }
                val usage = SlotStore.readUsage(host, slot)
                if (usage != null) {
                    addView(usageLine("Paket", usage.plan))
                    val weeklyText = usage.weekly?.let { "$it terpakai" }
                    addView(usageLine("Pemakaian mingguan", weeklyText))
                    weeklyBar(usage.weekly)?.let { addView(it) }
                    addView(usageLine("Reset", usage.reset))
                    var extraText = usage.extra
                    if (usage.expiry != null) {
                        extraText = if (extraText != null) "$extraText · ${usage.expiry}" else usage.expiry
                    }
                    addView(usageLine("Token ekstra tersisa", extraText))
                    addView(TextView(host).apply {
                        text = Lang.tr(
                            host,
                            "Terakhir diperbarui: " + if (usage.at > 0) formatLastOpened(usage.at) else "-"
                        )
                        setTextColor(theme.textFaint)
                        textSize = 11.5f
                        setSingleLine(true)
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = dp(4)
                        }
                    })
                } else {
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "Buka akun untuk membaca pemakaian")
                        setTextColor(theme.textMuted)
                        textSize = 12.5f
                        setSingleLine(true)
                    })
                }
            })

            addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 8388613 // Gravity.END
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(SLOT_COUNT)
                }
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Diagnostik")
                    setTextColor(theme.textMuted)
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = 16
                    setPadding(dp(4), dp(7), dp(SLOT_COUNT), dp(7))
                    setOnClickListener {
                        val intent = Intent(host, DiagnosticsActivity::class.java)
                        intent.putExtra(DiagnosticsActivity.EXTRA_SLOT, slot)
                        host.startActivity(intent)
                        NavAnim.push(host)
                    }
                })
                addView(View(host).apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Perbarui")
                    setTextColor(theme.textPrimary)
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = 17
                    setPadding(dp(16), dp(7), dp(16), dp(7))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(22).toFloat()
                        setColor(theme.pillGlassFill)
                        setStroke(dp(1), theme.pillGlassStroke)
                    }
                    setOnClickListener {
                        val intent = Intent(host, ACCOUNTS[slot - 1])
                        intent.putExtra(BaseAccountActivity.EXTRA_PROBE_USAGE, true)
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        host.startActivity(intent)
                        NavAnim.push(host)
                    }
                })
            })
        }
    }

    /**
     * Batang pemakaian mingguan. Angka persen diambil dari teks "NN% ..." —
     * warna merah bila >= 90%, kuning >= 50%, aksen bila di bawahnya.
     */
    private fun weeklyBar(weekly: String?): View? {
        if (weekly == null) return null
        return try {
            val digits = weekly.replace(Regex("[^0-9]"), "")
            if (digits.isEmpty()) return null
            val percent = maxOf(0, minOf(100, digits.toInt()))
            val barColor = when {
                percent >= 90 -> theme.red
                percent >= 50 -> theme.amber
                else -> theme.accent
            }
            object : View(host) {
                private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                override fun onDraw(canvas: Canvas) {
                    val width = width.toFloat()
                    val height = height.toFloat()
                    if (width <= 0f || height <= 0f) return
                    val radius = height / 2.0f
                    paint.color = theme.barTrack
                    canvas.drawRoundRect(0.0f, 0.0f, width, height, radius, radius, paint)
                    if (percent > 0) {
                        paint.color = barColor
                        val fillWidth = minOf(maxOf(percent * width / 100.0f, height), width)
                        canvas.drawRoundRect(0.0f, 0.0f, fillWidth, height, radius, radius, paint)
                    }
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(6)).apply {
                    topMargin = dp(5)
                }
            }
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun usageLine(label: String, value: String?): TextView {
        val labelText = Lang.tr(host, label) ?: label
        val valueText = if (value.isNullOrEmpty()) "-" else Lang.tr(host, value) ?: value
        val full = SpannableString("$labelText: $valueText")
        full.setSpan(
            ForegroundColorSpan(theme.textMuted), 0, labelText.length + 2,
            SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        full.setSpan(
            ForegroundColorSpan(theme.textPrimary), labelText.length + 2, full.length,
            SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return TextView(host).apply {
            text = full
            textSize = 12.5f
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(2)
            }
        }
    }

    private fun slotName(slot: Int): String {
        val saved = host.getSharedPreferences(PREFS, 0).getString("name_$slot", null)
        return Lang.slotDisplay(host, saved, slot)
    }

    private fun formatLastOpened(whenMs: Long): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = whenMs }
        if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(whenMs))
        }
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            return Lang.tr(host, "kemarin") ?: "kemarin"
        }
        return SimpleDateFormat("d MMM yyyy", Lang.locale(host)).format(Date(whenMs))
    }

    private fun circleBitmap(bitmap: Bitmap, sizePx: Int): Bitmap {
        val size = if (sizePx <= 0) dp(52) else sizePx
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = theme.avatarRing
        val half = size / 2.0f
        canvas.drawCircle(half, half, half, paint)
        val inner = size - (maxOf(2, size / 28) * 2)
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
        const val REQ_ACC_NOTIFY = 1859
        private const val SLOT_COUNT = 10
    }
}

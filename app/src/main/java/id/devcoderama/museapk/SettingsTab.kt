package id.devcoderama.museapk

import android.app.Dialog
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tab Pengaturan: bahasa, tampilan daftar akun, wallpaper, tema,
 * jaga slot tetap hidup (KeepAliveService), jaringan (proxy + cek IP),
 * dan tentang aplikasi.
 */
internal class SettingsTab(
    private val host: MainActivity,
    private var theme: AppTheme,
    private val density: Float
) : TabPage {

    private val content: LinearLayout
    private val root: FrameLayout
    private val scrollView: ScrollView
    private var headerOverlay: View? = null
    private var pendingKeepAlive = false
    private var lastCheckedIp: String? = null

    init {
        root = FrameLayout(host)
        scrollView = ScrollView(host).apply {
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            setFillViewport(true)
            GlassEdge.scrollFade(this, density)
        }
        content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(86), dp(20), dp(118))
        }
        scrollView.addView(content)
        root.addView(scrollView)
        buildContent()
    }

    override fun view(): View = root

    override fun onShow() {
        buildContent()
    }

    override fun onHide() {
    }

    private fun buildContent() {
        theme = AppTheme.of(host)
        content.removeAllViews()
        content.addView(buildLanguageSection())
        content.addView(buildLayoutSection())
        content.addView(buildWallpaperSection())
        content.addView(buildThemeSection())
        content.addView(buildKeepAliveSection())
        content.addView(buildNetworkSection())
        content.addView(buildAboutSection())
        refreshHeaderOverlay()
    }

    private fun refreshHeaderOverlay() {
        headerOverlay?.let { root.removeView(it) }
        val topBar = buildTopBar().apply {
            setPadding(dp(20), dp(24), dp(20), dp(26))
            background = GlassEdge.headerScrim(theme)
            isClickable = false
            layoutParams = FrameLayout.LayoutParams(-1, -2).apply { gravity = 48 }
        }
        headerOverlay = topBar
        root.addView(topBar)
    }

    private fun buildTopBar(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            addView(LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                addView(TextView(host).apply {
                    text = Lang.tr(host, "PENGATURAN")
                    setTextColor(theme.textPrimary)
                    textSize = 18.0f
                    typeface = Typeface.create(Typeface.DEFAULT, 600, false)
                    letterSpacing = 0.16f
                    setSingleLine(true)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "TAMPILAN, WALLPAPER, DAN TEMA")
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
            })
        }
    }

    private fun sectionLabel(text: String, first: Boolean): TextView {
        return TextView(host).apply {
            setText(Lang.tr(host, text))
            setTextColor(theme.textMuted)
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.14f
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(if (first) 22 else 20)
                bottomMargin = dp(8)
            }
        }
    }

    private fun cardTitle(text: String): TextView {
        return TextView(host).apply {
            setText(Lang.tr(host, text))
            setTextColor(theme.textMuted)
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
        }
    }

    /** Kontrol segmen; pilihan aktif memakai latar solid, sisanya teks redup. */
    private fun segmented(options: Array<String>, selected: Int, onPick: SegmentPick): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = CardDrawable.glass(theme, dp(13).toFloat(), dp(1).toFloat())
            options.forEachIndexed { index, option ->
                addView(TextView(host).apply {
                    text = Lang.tr(host, option)
                    gravity = 17
                    textSize = 13.0f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                    layoutParams = LinearLayout.LayoutParams(0, dp(36), 1.0f)
                    if (index == selected) {
                        background = GradientDrawable().apply {
                            setColor(theme.pillSolidBg)
                            cornerRadius = dp(10).toFloat()
                        }
                        setTextColor(theme.pillSolidText)
                        elevation = dp(2).toFloat()
                    } else {
                        setTextColor(theme.textMuted)
                    }
                    isClickable = true
                    setOnClickListener { onPick.onPick(index) }
                })
            }
        }
    }

    private fun buildLanguageSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(sectionLabel("BAHASA", true))
            addView(card().apply {
                addView(segmented(
                    arrayOf("Bahasa Indonesia", "English"),
                    Lang.get(host),
                    SegmentPick { index ->
                        if (index == Lang.get(host)) return@SegmentPick
                        Lang.set(host, index)
                        Toast.makeText(
                            host,
                            Lang.t(host, "Bahasa: Bahasa Indonesia", "Language: English"),
                            Toast.LENGTH_SHORT
                        ).show()
                        host.onSettingsThemeChanged()
                    }
                ))
            })
        }
    }

    private fun buildLayoutSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(card().apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(22)
                }
                addView(cardTitle(Lang.tr(host, "Tampilan Daftar Akun") ?: "Tampilan Daftar Akun"))
                val segment = segmented(
                    arrayOf("Grid", "List"),
                    if (LauncherStore.layoutMode(host) == LauncherStore.LAYOUT_LIST) 1 else 0,
                    SegmentPick { index ->
                        val mode = if (index == 1) LauncherStore.LAYOUT_LIST else LauncherStore.LAYOUT_GRID
                        if (mode == LauncherStore.layoutMode(host)) return@SegmentPick
                        LauncherStore.setLayoutMode(host, mode)
                        Toast.makeText(
                            host,
                            Lang.tr(host, if (mode == 1) "Tampilan list" else "Tampilan grid"),
                            Toast.LENGTH_SHORT
                        ).show()
                        buildContent()
                    }
                )
                segment.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(10)
                }
                addView(segment)
            })
        }
    }

    private fun buildWallpaperSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(card().apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(20)
                }
                addView(cardTitle(Lang.tr(host, "Wallpaper") ?: "Wallpaper"))
                // Grid 3 kolom; tiap sel rasio 3:4, lebar minimal 56dp.
                val cellW = maxOf(
                    dp(56),
                    (host.resources.displayMetrics.widthPixels - dp(40) - dp(28) - dp(18)) / 3
                )
                val cellH = cellW * 4 / 3
                addView(GridLayout(host).apply {
                    columnCount = 3
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(10)
                    }
                    BUILTIN_WALLPAPERS.forEach { asset ->
                        addView(ImageView(host).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            builtinThumb(asset, cellW, cellH)?.let { setImageBitmap(it) }
                            layoutParams = GridLayout.LayoutParams().apply {
                                width = cellW
                                height = cellH
                                setMargins(dp(3), dp(3), dp(3), dp(3))
                            }
                            isClickable = true
                            setOnClickListener { setBuiltinWallpaper(asset) }
                        })
                    }
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Custom Wallpaper")
                    setTextColor(theme.textPrimary)
                    textSize = 14.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setSingleLine(true)
                    gravity = 17
                    setPadding(dp(22), dp(11), dp(22), dp(11))
                    background = CardDrawable.glass(theme, dp(24).toFloat(), dp(1).toFloat())
                    isClickable = true
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                        gravity = 1
                        topMargin = dp(12)
                    }
                    setOnClickListener {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "image/*"
                        }
                        host.startActivityForResult(intent, REQ_PICK_WALLPAPER)
                    }
                })
                if (LauncherStore.hasWallpaper(host)) {
                    addView(menuRow(Lang.tr(host, "Hapus wallpaper") ?: "Hapus wallpaper", theme.red).apply {
                        setOnClickListener { removeWallpaper() }
                    })
                }
            })
        }
    }

    private fun menuRow(text: String, color: Int): TextView {
        return TextView(host).apply {
            setText(Lang.tr(host, text))
            setTextColor(color)
            textSize = 14.5f
            setPadding(0, dp(12), 0, dp(12))
            isClickable = true
        }
    }

    private fun showThemeToast(styleName: String) {
        themeToast?.cancel()
        themeToast = Toast.makeText(host, Lang.tr(host, "Tema: $styleName"), Toast.LENGTH_SHORT)
        themeToast?.show()
    }

    private fun buildThemeSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(sectionLabel(Lang.tr(host, "TEMA") ?: "TEMA", false))
            addView(card().apply {
                addView(segmented(STYLE_LABELS, AppTheme.getStyle(host), SegmentPick { index ->
                    if (index == AppTheme.getStyle(host)) return@SegmentPick
                    AppTheme.setStyle(host, index)
                    showThemeToast(AppTheme.styleLabel(AppTheme.getStyle(host)))
                    host.onSettingsThemeChanged()
                }))
                if (AppTheme.getStyle(host) == AppTheme.STYLE_AURORA) {
                    val modeSegment = segmented(THEME_LABELS, AppTheme.getMode(host), SegmentPick { index ->
                        if (index == AppTheme.getMode(host)) return@SegmentPick
                        AppTheme.setMode(host, index)
                        showThemeToast(AppTheme.modeLabel(AppTheme.getMode(host)))
                        host.onSettingsThemeChanged()
                    })
                    modeSegment.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                        topMargin = dp(10)
                    }
                    addView(modeSegment)
                }
            })
        }
    }

    private fun buildKeepAliveSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(sectionLabel(Lang.tr(host, "SLOT TETAP HIDUP") ?: "SLOT TETAP HIDUP", false))
            addView(card().apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "Jaga slot tetap hidup")
                        setTextColor(theme.textPrimary)
                        textSize = 15.0f
                        typeface = Typeface.DEFAULT_BOLD
                        setSingleLine(true)
                    })
                    addView(TextView(host).apply {
                        text = Lang.tr(host, "Membantu Android tidak menutup slot hangat di latar belakang. Baterai lebih boros saat menyala.")
                        setTextColor(theme.textMuted)
                        textSize = 12.0f
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                            topMargin = dp(2)
                        }
                    })
                })
                addView(Switch(host).apply {
                    theme.styleNotificationSwitch(this)
                    isChecked = KeepAliveService.isEnabled(host)
                    layoutParams = LinearLayout.LayoutParams(-2, -2)
                    setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
                        if (checked) {
                            enableKeepAlive()
                        } else {
                            KeepAliveService.setEnabled(host, false)
                            Toast.makeText(
                                host,
                                Lang.tr(host, "Mode jaga slot tetap hidup mati"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                })
            })
        }
    }

    private fun enableKeepAlive() {
        if (Build.VERSION.SDK_INT >= 33 &&
            host.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0
        ) {
            pendingKeepAlive = true
            host.requestPermissions(
                arrayOf("android.permission.POST_NOTIFICATIONS"), REQ_KEEP_ALIVE
            )
        } else {
            KeepAliveService.setEnabled(host, true)
            Toast.makeText(
                host,
                Lang.tr(host, "Mode jaga slot tetap hidup menyala"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /** Dipanggil MainActivity dari onRequestPermissionsResult untuk REQ_KEEP_ALIVE. */
    fun onKeepAlivePermissionResult(grantResults: IntArray) {
        if (!pendingKeepAlive) return
        pendingKeepAlive = false
        if (grantResults.isNotEmpty() && grantResults[0] == 0) {
            KeepAliveService.setEnabled(host, true)
            Toast.makeText(
                host,
                Lang.tr(host, "Mode jaga slot tetap hidup menyala"),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                host,
                Lang.tr(host, "Izin notifikasi ditolak, mode tetap mati"),
                Toast.LENGTH_SHORT
            ).show()
        }
        buildContent()
    }

    /** Bagian jaringan: proxy per akun, proxy global, dan cek IP — semua terbuka. */
    private fun buildNetworkSection(): View {
        val global = ProxyStore.getGlobal(host)
        val rows = listOf(
            Triple(
                "VPN & Cek IP",
                lastCheckedIp?.let { "IP publik: $it" } ?: "Ketuk untuk memeriksa IP publik",
                ::showIpCheckDialog
            ),
            Triple(
                "Proxy Semua Akun",
                if (global.isUsable) global.describe() else "Mati — ketuk untuk mengatur",
                ::showGlobalProxyDialog
            ),
            Triple(
                "Proxy per Akun",
                "Atur proxy berbeda untuk tiap slot akun",
                ::showSlotPickerDialog
            ),
        )
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(sectionLabel("JARINGAN", false))
            addView(card().apply {
                setPadding(dp(14), dp(4), dp(14), dp(4))
                rows.forEachIndexed { index, (label, subtitle, onClick) ->
                    if (index > 0) {
                        addView(View(host).apply {
                            setBackgroundColor(theme.hairline)
                            layoutParams = LinearLayout.LayoutParams(-1, dp(1))
                        })
                    }
                    addView(LinearLayout(host).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = 16
                        setPadding(0, dp(13), 0, dp(13))
                        isClickable = true
                        setOnClickListener { onClick() }
                        addView(LinearLayout(host).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                            addView(TextView(host).apply {
                                text = Lang.tr(host, label)
                                setTextColor(theme.textPrimary)
                                textSize = 14.5f
                            })
                            addView(TextView(host).apply {
                                text = subtitle
                                setTextColor(theme.textMuted)
                                textSize = 12f
                                layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                                    topMargin = dp(3)
                                }
                            })
                        })
                        addView(TextView(host).apply {
                            text = "›"
                            setTextColor(theme.textMuted)
                            textSize = 22f
                        })
                    })
                }
            })
        }
    }

    /** Dialog "Cek IP": IP publik saat ini + proxy yang sedang aktif. */
    private fun showIpCheckDialog() {
        val dialog = Dialog(host)
        val sheet = FormStyle.box(host, theme, topSheet = false)
        sheet.addView(FormStyle.title(host, theme, "VPN & CEK IP"))
        val statusView = TextView(host).apply {
            text = Lang.tr(host, "Memeriksa IP publik…")
            setTextColor(theme.textMuted)
            textSize = 13.5f
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        sheet.addView(statusView)
        val closeButton = FormStyle.primaryButton(host, theme, "Tutup")
        closeButton.setOnClickListener { dialog.dismiss() }
        sheet.addView(closeButton)
        showSheetDialog(dialog, sheet)
        fetchPublicIp { ip ->
            host.runOnUiThread {
                lastCheckedIp = ip
                val global = ProxyStore.getGlobal(host)
                val proxyLine = if (global.isUsable) {
                    "Proxy aktif: ${global.describe()}"
                } else {
                    "Proxy aktif: tidak ada (koneksi langsung)"
                }
                val ipLine = if (ip != null) {
                    "IP publik: $ip"
                } else {
                    "IP publik: gagal diperiksa — cek koneksi internet"
                }
                statusView.text = "$ipLine\n$proxyLine\n\n" +
                    "Catatan: VPN tunnel belum tersedia di Multi Muse — " +
                    "IP di atas adalah IP keluar saat ini."
                buildContent()
            }
        }
    }

    /** Ambil IP publik dari api.ipify.org di thread latar. */
    private fun fetchPublicIp(onResult: (String?) -> Unit) {
        Thread {
            var ip: String? = null
            try {
                val connection = URL("https://api.ipify.org").openConnection() as HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.inputStream.bufferedReader().use { reader ->
                    ip = reader.readText().trim().takeIf { it.isNotEmpty() }
                }
                connection.disconnect()
            } catch (_: Exception) {
                ip = null
            }
            onResult(ip)
        }.start()
    }

    /** Dialog proxy global (dipakai semua slot yang tidak punya proxy sendiri). */
    private fun showGlobalProxyDialog() {
        showProxyFormDialog("Proxy Semua Akun", ProxyStore.getGlobal(host)) { saved ->
            ProxyStore.setGlobal(host, saved)
        }
    }

    /** Dialog daftar 10 slot; ketuk satu slot untuk mengatur proxy-nya. */
    private fun showSlotPickerDialog() {
        val dialog = Dialog(host)
        val sheet = FormStyle.box(host, theme, topSheet = false)
        sheet.addView(FormStyle.title(host, theme, "PROXY PER AKUN"))
        val global = ProxyStore.getGlobal(host)
        val globalNote = if (global.isUsable) {
            "Proxy global: ${global.describe()}"
        } else {
            "Proxy global: mati"
        }
        sheet.addView(TextView(host).apply {
            text = "$globalNote — slot tanpa proxy sendiri memakai proxy global."
            setTextColor(theme.textMuted)
            textSize = 12.5f
            setPadding(dp(2), 0, dp(2), dp(10))
        })
        val listColumn = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
        }
        (1..10).forEach { slot ->
            val setting = ProxyStore.getSlot(host, slot)
            listColumn.addView(LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                setPadding(0, dp(11), 0, dp(11))
                isClickable = true
                setOnClickListener {
                    dialog.dismiss()
                    showProxyFormDialog("Proxy Akun $slot", setting) { saved ->
                        ProxyStore.setSlot(host, slot, saved)
                    }
                }
                addView(LinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                    addView(TextView(host).apply {
                        text = "Akun $slot"
                        setTextColor(theme.textPrimary)
                        textSize = 14.5f
                    })
                    addView(TextView(host).apply {
                        text = if (setting.isUsable) setting.describe() else "Tanpa proxy (pakai global)"
                        setTextColor(theme.textMuted)
                        textSize = 12f
                    })
                })
                addView(TextView(host).apply {
                    text = "›"
                    setTextColor(theme.textMuted)
                    textSize = 22f
                })
            })
            if (slot < 10) {
                listColumn.addView(View(host).apply {
                    setBackgroundColor(theme.hairline)
                    layoutParams = LinearLayout.LayoutParams(-1, dp(1))
                })
            }
        }
        sheet.addView(ScrollView(host).apply {
            addView(listColumn)
            layoutParams = LinearLayout.LayoutParams(-1, dp(380))
        })
        val closeButton = FormStyle.secondaryButton(host, theme, "Tutup", danger = false)
        closeButton.setOnClickListener { dialog.dismiss() }
        sheet.addView(closeButton)
        showSheetDialog(dialog, sheet)
    }

    /**
     * Form proxy (dipakai global + per slot): sakelar aktif, host, port,
     * tipe HTTP/SOCKS, tombol Simpan dan Matikan proxy.
     */
    private fun showProxyFormDialog(
        titleText: String,
        current: ProxyStore.ProxySetting,
        onSave: (ProxyStore.ProxySetting) -> Unit
    ) {
        val dialog = Dialog(host)
        val sheet = FormStyle.box(host, theme, topSheet = false)
        sheet.addView(FormStyle.title(host, theme, titleText))
        var typeIndex = if (current.type == ProxyStore.ProxyType.SOCKS) 1 else 0
        val enableSwitch = Switch(host).apply {
            isChecked = current.enabled
            theme.styleNotificationSwitch(this)
        }
        sheet.addView(LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = 16
            setPadding(dp(2), dp(4), dp(2), dp(12))
            addView(TextView(host).apply {
                text = Lang.tr(host, "Aktif")
                setTextColor(theme.textPrimary)
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
            })
            addView(enableSwitch)
        })
        val hostInput = FormStyle.input(
            host, theme, "Host proxy (mis. 127.0.0.1)", current.host.ifBlank { null }
        )
        sheet.addView(hostInput)
        val portInput = proxyNumberInput(
            "Port (mis. 8080)", if (current.port == 0) null else current.port.toString()
        )
        sheet.addView(portInput)
        lateinit var httpPill: TextView
        lateinit var socksPill: TextView
        fun pillBackground(): GradientDrawable = GradientDrawable().apply {
            setColor(theme.pillSolidBg)
            cornerRadius = dp(10).toFloat()
        }
        fun refreshTypePills() {
            httpPill.background = if (typeIndex == 0) pillBackground() else null
            httpPill.setTextColor(if (typeIndex == 0) theme.pillSolidText else theme.textMuted)
            socksPill.background = if (typeIndex == 1) pillBackground() else null
            socksPill.setTextColor(if (typeIndex == 1) theme.pillSolidText else theme.textMuted)
        }
        val typeRow = LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = CardDrawable.glass(theme, dp(13).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
            httpPill = TextView(host).apply {
                text = "HTTP"
                gravity = 17
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1.0f)
                isClickable = true
                setOnClickListener { typeIndex = 0; refreshTypePills() }
            }
            addView(httpPill)
            socksPill = TextView(host).apply {
                text = "SOCKS"
                gravity = 17
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setSingleLine(true)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1.0f)
                isClickable = true
                setOnClickListener { typeIndex = 1; refreshTypePills() }
            }
            addView(socksPill)
        }
        sheet.addView(typeRow)
        refreshTypePills()
        val saveButton = FormStyle.primaryButton(host, theme, "Simpan")
        saveButton.setOnClickListener {
            val hostValue = hostInput.text.toString().trim()
            val portValue = portInput.text.toString().trim().toIntOrNull() ?: 0
            onSave(
                ProxyStore.ProxySetting(
                    enabled = enableSwitch.isChecked,
                    host = hostValue,
                    port = portValue,
                    type = if (typeIndex == 1) ProxyStore.ProxyType.SOCKS else ProxyStore.ProxyType.HTTP
                )
            )
            Toast.makeText(
                host,
                Lang.tr(host, "Proxy disimpan — berlaku saat slot dibuka"),
                Toast.LENGTH_SHORT
            ).show()
            dialog.dismiss()
            buildContent()
        }
        sheet.addView(saveButton)
        val offButton = FormStyle.secondaryButton(host, theme, "Matikan proxy", danger = true)
        offButton.setOnClickListener {
            onSave(ProxyStore.ProxySetting(enabled = false))
            dialog.dismiss()
            buildContent()
        }
        sheet.addView(offButton)
        showSheetDialog(dialog, sheet)
    }

    /** Input angka satu baris (port) dengan gaya yang sama seperti FormStyle.input. */
    private fun proxyNumberInput(hint: String, initial: String?): EditText {
        return EditText(host).apply {
            setHint(Lang.tr(host, hint))
            setHintTextColor(theme.textMuted)
            setTextColor(theme.textPrimary)
            textSize = 13.5f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_NUMBER
            if (!initial.isNullOrEmpty()) {
                setText(initial)
                setSelection(text.length)
            }
            val fill = when {
                theme.isObsidianLime() -> -2145640426
                theme.dark -> 352321535
                else -> -2130706433
            }
            background = CardDrawable(
                fill, dp(14).toFloat(), dp(1).toFloat(), theme.inputStroke
            )
            minHeight = dp(44)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        }
    }

    /** Tampilkan sheet Dialog bawah dengan gaya yang sama seperti sheet lain di aplikasi. */
    private fun showSheetDialog(dialog: Dialog, sheet: LinearLayout) {
        dialog.setContentView(sheet)
        val window = dialog.window
        if (window != null) {
            window.setBackgroundDrawable(ColorDrawable(0))
            val attrs = window.attributes
            attrs.width = host.resources.displayMetrics.widthPixels - dp(32)
            attrs.gravity = Gravity.BOTTOM
            attrs.y = dp(16)
            window.attributes = attrs
            window.setWindowAnimations(android.R.style.Animation_Dialog)
        }
        dialog.show()
    }

    private fun buildAboutSection(): View {
        return LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(sectionLabel(Lang.tr(host, "TENTANG") ?: "TENTANG", false))
            addView(card().apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = 16
                isClickable = true
                setOnClickListener { Brand.showAbout(host) }
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Tentang Multi Muse")
                    setTextColor(theme.textPrimary)
                    textSize = 14.5f
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f)
                })
                addView(TextView(host).apply {
                    text = Lang.tr(host, "Versi " + versionName())
                    setTextColor(theme.textMuted)
                    textSize = 12.0f
                })
                addView(TextView(host).apply {
                    text = "›"
                    setTextColor(theme.violetSoft)
                    textSize = 19.0f
                    gravity = 17
                    layoutParams = LinearLayout.LayoutParams(dp(18), -2).apply {
                        leftMargin = dp(6)
                    }
                })
            })
        }
    }

    private fun versionName(): String {
        return try {
            val info: PackageInfo? = host.packageManager.getPackageInfo(host.packageName, 0)
            info?.versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    private fun removeWallpaper() {
        LauncherStore.wallpaperFile(host).delete()
        Toast.makeText(host, Lang.tr(host, "Wallpaper dihapus"), Toast.LENGTH_SHORT).show()
        host.refreshHostBackground()
        buildContent()
    }

    /** Thumbnail aset bawaan, di-downsample secukupnya lalu dibulatkan sudutnya. */
    private fun builtinThumb(asset: String, targetW: Int, targetH: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            host.assets.open(asset).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetW * 2 &&
                bounds.outHeight / (sample * 2) >= targetH * 2
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = host.assets.open(asset).use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            roundedBitmap(centerCropFill(decoded, targetW, targetH), dp(10))
        } catch (e: Exception) {
            null
        }
    }

    private fun setBuiltinWallpaper(asset: String) {
        val ok = try {
            val decoded = host.assets.open(asset).use { BitmapFactory.decodeStream(it) }
            if (decoded == null) {
                false
            } else {
                val metrics = host.resources.displayMetrics
                saveWallpaperBitmap(centerCropFill(decoded, metrics.widthPixels, metrics.heightPixels))
            }
        } catch (e: Exception) {
            false
        }
        if (ok) {
            Toast.makeText(host, Lang.tr(host, "Wallpaper diganti"), Toast.LENGTH_SHORT).show()
            host.refreshHostBackground()
            buildContent()
        } else {
            Toast.makeText(host, Lang.tr(host, "Gagal memasang wallpaper itu"), Toast.LENGTH_SHORT).show()
        }
    }

    /** Dipanggil MainActivity dari onActivityResult untuk REQ_PICK_WALLPAPER. */
    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQ_PICK_WALLPAPER) return
        val uri: Uri? = data?.data
        if (resultCode != android.app.Activity.RESULT_OK || uri == null) return
        if (saveWallpaperFromUri(uri)) {
            Toast.makeText(host, Lang.tr(host, "Wallpaper diganti"), Toast.LENGTH_SHORT).show()
            host.refreshHostBackground()
            buildContent()
        } else {
            Toast.makeText(host, Lang.tr(host, "Gagal memasang wallpaper itu"), Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveWallpaperFromUri(uri: Uri): Boolean {
        return try {
            val resolver: ContentResolver = host.contentResolver
            val targetW = host.resources.displayMetrics.widthPixels
            val targetH = host.resources.displayMetrics.heightPixels
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val first = resolver.openInputStream(uri) ?: return false
            first.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetW &&
                bounds.outHeight / (sample * 2) >= targetH
            ) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val second = resolver.openInputStream(uri) ?: return false
            val decoded = second.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
            saveWallpaperBitmap(centerCropFill(decoded, targetW, targetH))
        } catch (e: Exception) {
            false
        }
    }

    /** Simpan JPEG 88 lewat file .tmp lalu rename atomik ke file wallpaper. */
    private fun saveWallpaperBitmap(bitmap: Bitmap): Boolean {
        return try {
            val target = LauncherStore.wallpaperFile(host)
            val tmp = File(target.parent, "wallpaper.tmp")
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
                    tmp.delete()
                    return false
                }
            }
            if (tmp.renameTo(target)) true else {
                tmp.delete()
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Potong tengah agar mengisi [targetW] x [targetH] tanpa distorsi. */
    private fun centerCropFill(bitmap: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val targetRatio = targetW.toFloat() / targetH
        val bitmapRatio = bitmap.width.toFloat() / bitmap.height
        var cropW = bitmap.width
        var cropH = bitmap.height
        if (bitmapRatio > targetRatio) {
            cropW = Math.round(bitmap.height * targetRatio)
        } else {
            cropH = Math.round(bitmap.width / targetRatio)
        }
        val cropped = Bitmap.createBitmap(
            bitmap,
            maxOf(0, (bitmap.width - cropW) / 2),
            maxOf(0, (bitmap.height - cropH) / 2),
            cropW, cropH
        )
        return if (cropW > targetW || cropH > targetH) {
            Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        } else {
            cropped
        }
    }

    private fun roundedBitmap(bitmap: Bitmap, radiusPx: Int): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val rect = RectF(0.0f, 0.0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        val radius = radiusPx.toFloat()
        canvas.drawRoundRect(rect, radius, radius, paint)
        return out
    }

    private fun dp(value: Int): Int = Math.round(value * density)

    /** Callback pilihan segmen. */
    private fun interface SegmentPick {
        fun onPick(index: Int)
    }

    companion object {
        const val REQ_KEEP_ALIVE = 43
        const val REQ_PICK_WALLPAPER = 42
        private var themeToast: Toast? = null

        private val BUILTIN_WALLPAPERS = arrayOf(
            "wallpapers/wp1-rumput.jpg", "wallpapers/wp2-van.jpg", "wallpapers/wp3-bulan.jpg",
            "wallpapers/wp4-awan.jpg", "wallpapers/wp5-lavender.jpg"
        )
        private val THEME_LABELS = arrayOf("Terang", "Gelap", "Ikuti sistem")
        private val STYLE_LABELS = arrayOf("Aurora", "Obsidian Lime")
    }
}

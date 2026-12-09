package id.devcoderama.museapk

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Launcher utama: kartu 10 slot akun, tombol Broadcast dan Muse Talk,
 * navigasi bawah 4 tab (Akun, Monitor, Sesi, Pengaturan), plus dialog
 * ganti nama dan avatar custom per slot. UI dibangun sepenuhnya di kode.
 */
class MainActivity : Activity() {

    private var akunHeader: View? = null
    private var akunRoot: FrameLayout? = null
    private var bottomFade: View? = null
    private var bottomNav: BottomNav? = null
    private var compact = false
    private lateinit var content: LinearLayout
    private var createdDark = false
    private var createdStyle = 0
    private var density = 0f
    private var monitorTab: MonitorTab? = null
    private var navHolder: LinearLayout? = null
    private var pages: Array<TabPage>? = null
    private lateinit var prefs: SharedPreferences
    private var rootLayout: FrameLayout? = null
    private var scrollView: ScrollView? = null
    private var sesiTab: SesiTab? = null
    private var settingsTab: SettingsTab? = null
    private var swipeDragging = false
    private var swipeDx = 0f
    private var tabAnimEndAction: Runnable? = null
    private var tabAnimGeneration = 0
    private var tabAnimating = false
    private var tabAnimator: ValueAnimator? = null
    private var tabFrame: SwipeTabFrame? = null
    private lateinit var theme: AppTheme
    private var wallpaperBmp: Bitmap? = null
    private var pendingAvatarIdx = CARD_BG
    private var currentTab = 0
    private var swipeTarget = CARD_BG
    private var swipePrepared = CARD_BG
    private val handler = Handler(Looper.getMainLooper())
    private var lastUnreadSig = ""
    private val unreadPoll: Runnable = Runnable {
        if (currentTab == 0 && !isFinishing && unreadSig() != lastUnreadSig) {
            rebuildAkunContent()
        }
        handler.postDelayed(unreadPoll, 20000L)
    }
    private var lastWorkSig = ""
    private var broadcastCurrentSlot = CARD_BG
    private var renderedTalkUnread = CARD_BG
    private val renderedSlotUnread = IntArray(ACCOUNTS.size)
    private val slotUnreadPrimed = BooleanArray(ACCOUNTS.size)
    private val renderedStatusLabels = arrayOfNulls<String>(ACCOUNTS.size)
    private val statusLabelPrimed = BooleanArray(ACCOUNTS.size)
    private var lastTalkDocRefreshAt = 0L
    private val workPoll: Runnable = Runnable {
        if (currentTab == 0 && !isFinishing) {
            if (!tabAnimating && !swipeDragging && workSig() != lastWorkSig) {
                rebuildAkunContent()
            }
        }
        handler.postDelayed(workPoll, 2000L)
    }
    private var wallpaperStamp = -1L

    override fun attachBaseContext(context: Context) {
        super.attachBaseContext(AppTheme.pinnedContext(context))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        density = resources.displayMetrics.density
        theme = AppTheme.of(this)
        createdDark = theme.dark
        createdStyle = theme.style
        val root = FrameLayout(this).apply { background = makeBackground() }
        rootLayout = root
        val frame = SwipeTabFrame(this, object : SwipeTabFrame.Listener {
            override fun canSwipe(): Boolean = canSwipeTabs()
            override fun onSwipeDrag(dx: Float) = handleSwipeDrag(dx)
            override fun onSwipeEnd(dx: Float, velocityX: Float) = handleSwipeEnd(dx, velocityX)
            override fun onSwipeCancel() = handleSwipeCancel()
        }).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        tabFrame = frame
        root.addView(frame)
        val scroller = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            GlassEdge.scrollFade(this, density)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        scrollView = scroller
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroller.addView(content)
        val akun = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(scroller)
        }
        akunRoot = akun
        frame.addView(akun)
        monitorTab = MonitorTab(this, theme, density)
        sesiTab = SesiTab(this, theme, density)
        settingsTab = SettingsTab(this, theme, density)
        val akunPage = object : TabPage {
            override fun view(): View = akun
            override fun onShow() = showAkunPage()
            override fun onHide() {}
        }
        pages = arrayOf(
            akunPage,
            monitorTab!!,
            sesiTab!!,
            settingsTab!!
        )
        val allPages = pages!!
        for (i in 1 until allPages.size) {
            val view = allPages[i].view()
            view.layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            view.visibility = View.GONE
            frame.addView(view)
        }
        if (savedInstanceState != null) {
            pendingAvatarIdx = savedInstanceState.getInt(STATE_AVATAR_SLOT, CARD_BG)
        }
        val startTab = when {
            sRestoreTab >= 0 -> {
                val tab = sRestoreTab
                sRestoreTab = CARD_BG
                tab
            }
            savedInstanceState == null -> 0
            else -> savedInstanceState.getInt(STATE_TAB, 0)
        }
        currentTab = if (startTab < 0 || startTab >= allPages.size) 0 else startTab
        if (currentTab != 0) {
            akun.visibility = View.GONE
            allPages[currentTab].view().visibility = View.VISIBLE
        }
        clearPageBackgrounds()
        val fade = View(this).apply {
            background = GlassEdge.bottomScrim(theme)
            isClickable = false
            isFocusable = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(148)
            ).apply { gravity = Gravity.BOTTOM }
        }
        bottomFade = fade
        root.addView(fade)
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(SIDE_PAD), dp(8), dp(SIDE_PAD), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.BOTTOM }
        }
        navHolder = holder
        root.addView(holder)
        bottomNav = BottomNav(this, theme, density, currentTab,
            BottomNav.Listener { tab -> selectTab(tab) })
        holder.addView(bottomNav)
        setContentView(root)
        AppTheme.applyChrome(this)
        AppTheme.applyHighRefresh(window)
        buildContent()
        handler.postDelayed(unreadPoll, 20000L)
        handler.postDelayed(workPoll, 2000L)
    }

    override fun onDestroy() {
        handler.removeCallbacks(unreadPoll)
        handler.removeCallbacks(workPoll)
        cancelTabAnimatorOnly()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        AppTheme.applyChrome(this)
        val current = AppTheme.of(this)
        if (current.dark != createdDark || current.style != createdStyle) {
            sRestoreTab = currentTab
            recreate()
            return
        }
        pages?.get(currentTab)?.onShow()
        bottomNav?.refreshBadges()
        handler.removeCallbacks(workPoll)
        handler.postDelayed(workPoll, 2000L)
        KeepAliveService.ensureRunning(this)
    }

    override fun onPause() {
        if (swipeDragging) {
            cancelSwipeImmediately()
        }
        if (tabAnimating) {
            finishTabTransitionImmediately()
        }
        pages?.get(currentTab)?.onHide()
        handler.removeCallbacks(workPoll)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, currentTab)
        outState.putInt(STATE_AVATAR_SLOT, pendingAvatarIdx)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_ACC_NOTIFY) {
            monitorTab?.onAccNotifyPermissionResult(grantResults)
        }
        if (requestCode == REQ_KEEP_ALIVE) {
            settingsTab?.onKeepAlivePermissionResult(grantResults)
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_CUSTOM_AVATAR) {
            val slot = pendingAvatarIdx
            pendingAvatarIdx = CARD_BG
            if (resultCode == Activity.RESULT_OK && data?.data != null && slot >= 0) {
                saveCustomAvatarFromUri(slot, data.data!!)
            }
            return
        }
        settingsTab?.onActivityResult(requestCode, resultCode, data)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (swipeDragging) return
        if (currentTab != 0) {
            selectTab(0)
        } else {
            super.onBackPressed()
        }
    }

    private fun selectTab(tab: Int) {
        val pages = this.pages ?: return
        if (tab < 0 || tab >= pages.size || swipeDragging) return
        if (tabAnimating) {
            finishTabTransitionImmediately()
        }
        if (tab == currentTab) return
        val from = currentTab
        currentTab = tab
        pages[from].onHide()
        pages[tab].onShow()
        val width = tabFrame?.width ?: 0
        if (width <= 0) {
            resetPageView(pages[from].view(), false)
            resetPageView(pages[tab].view(), true)
            bottomNav?.finishSwipe(tab)
            return
        }
        val direction = if (tab > from) 1 else CARD_BG
        setPageLayer(pages[from].view(), true)
        setPageLayer(pages[tab].view(), true)
        positionPages(from, tab, 0.0f, from.toFloat())
        val animator = ValueAnimator.ofFloat(0.0f, 1.0f).apply {
            duration = 340L
            interpolator = NavAnim.EMPHASIZED
            addUpdateListener { valueAnimator ->
                val progress = valueAnimator.animatedValue as Float
                positionPages(
                    from, tab,
                    -direction * width * progress,
                    from + (tab - from) * progress
                )
            }
        }
        startTabAnimator(animator, Runnable {
            resetPageView(pages[from].view(), false)
            resetPageView(pages[tab].view(), true)
            bottomNav?.finishSwipe(tab)
        })
    }

    private fun canSwipeTabs(): Boolean {
        val frame = tabFrame
        return pages != null && bottomNav != null && !tabAnimating &&
            frame != null && frame.width > 0
    }

    private fun handleSwipeDrag(dx: Float) {
        val pages = this.pages ?: return
        if (!canSwipeTabs()) return
        if (!swipeDragging) {
            swipeDragging = true
            setPageLayer(pages[currentTab].view(), true)
        }
        swipeDx = dx
        val target = when {
            dx < 0.0f -> currentTab + 1
            dx > 0.0f -> currentTab - 1
            else -> CARD_BG
        }
        if (target < 0 || target >= pages.size) {
            swipeTarget = CARD_BG
            unprepareSwipeTarget()
            positionPages(currentTab, CARD_BG, dx * 0.35f, currentTab.toFloat())
        } else {
            swipeTarget = target
            prepareSwipeTarget(target)
            positionPages(
                currentTab, target, dx,
                currentTab - dx / (tabFrame?.width ?: 1)
            )
        }
    }

    private fun handleSwipeEnd(dx: Float, velocityX: Float) {
        val pages = this.pages ?: return
        if (!swipeDragging) return
        swipeDragging = false
        swipeDx = dx
        val from = currentTab
        val target = swipeTarget
        val width = (tabFrame?.width ?: 0).toFloat()
        var velocity = velocityX
        val settle = if (target >= 0 && target < pages.size && width > 0.0f) {
            if (target > from) {
                velocity = -velocity
            }
            abs(dx) >= 0.28f * width || velocity > dp(650).toFloat()
        } else {
            false
        }
        val endX = if (settle) -(target - from) * width else 0.0f
        val covered = if (width > 0.0f) abs(endX - dx) / width else 0.0f
        val duration = max(
            180L,
            min(340L, Math.round(covered * 180.0f + 180.0f).toLong())
        )
        settleSwipe(from, target, dx, endX, duration, settle)
    }

    private fun handleSwipeCancel() {
        if (!swipeDragging) return
        swipeDragging = false
        settleSwipe(currentTab, swipeTarget, swipeDx, 0.0f, 240L, false)
    }

    private fun settleSwipe(
        from: Int,
        target: Int,
        startX: Float,
        endX: Float,
        duration: Long,
        settle: Boolean
    ) {
        if (abs(endX - startX) < 1.0f) {
            finishSwipeSettle(from, target, settle)
            return
        }
        val animator = ValueAnimator.ofFloat(startX, endX).apply {
            this.duration = duration
            interpolator = NavAnim.EMPHASIZED
            addUpdateListener { valueAnimator ->
                val value = valueAnimator.animatedValue as Float
                val width = (tabFrame?.width ?: 0).toFloat()
                positionPages(
                    from, target, value,
                    if (width <= 0.0f) from.toFloat() else from - value / width
                )
            }
        }
        startTabAnimator(animator, Runnable { finishSwipeSettle(from, target, settle) })
    }

    private fun finishSwipeSettle(from: Int, target: Int, settled: Boolean) {
        val pages = this.pages ?: return
        swipeTarget = CARD_BG
        swipeDx = 0.0f
        if (!settled || target < 0 || target >= pages.size) {
            resetPageView(pages[from].view(), true)
            unprepareSwipeTarget()
            bottomNav?.finishSwipe(from)
        } else {
            pages[from].onHide()
            currentTab = target
            swipePrepared = CARD_BG
            resetPageView(pages[from].view(), false)
            resetPageView(pages[target].view(), true)
            bottomNav?.finishSwipe(target)
        }
    }

    private fun cancelSwipeImmediately() {
        val pages = this.pages ?: return
        swipeDragging = false
        swipeTarget = CARD_BG
        swipeDx = 0.0f
        resetPageView(pages[currentTab].view(), true)
        unprepareSwipeTarget()
        bottomNav?.finishSwipe(currentTab)
    }

    private fun prepareSwipeTarget(target: Int) {
        val pages = this.pages ?: return
        if (swipePrepared == target) return
        unprepareSwipeTarget()
        swipePrepared = target
        val view = pages[target].view()
        view.visibility = View.VISIBLE
        view.alpha = 1.0f
        setPageLayer(view, true)
        pages[target].onShow()
    }

    private fun unprepareSwipeTarget() {
        val pages = this.pages ?: return
        if (swipePrepared < 0) return
        val prepared = swipePrepared
        swipePrepared = CARD_BG
        if (prepared != currentTab) {
            pages[prepared].onHide()
            resetPageView(pages[prepared].view(), false)
        }
    }

    private fun positionPages(from: Int, to: Int, dx: Float, swipePosition: Float) {
        val pages = this.pages ?: return
        val fromView = pages[from].view()
        fromView.visibility = View.VISIBLE
        fromView.alpha = 1.0f
        fromView.translationX = dx
        if (to >= 0 && to != from) {
            val toView = pages[to].view()
            val direction = if (to > from) 1 else CARD_BG
            toView.visibility = View.VISIBLE
            toView.alpha = 1.0f
            toView.translationX = dx + direction * (tabFrame?.width ?: 0)
        }
        bottomNav?.setSwipeProgress(swipePosition)
    }

    private fun resetPageView(view: View, visible: Boolean) {
        view.visibility = if (visible) View.VISIBLE else View.GONE
        view.alpha = 1.0f
        view.translationX = 0.0f
        setPageLayer(view, false)
    }

    private fun setPageLayer(view: View, hardware: Boolean) {
        view.setLayerType(
            if (hardware) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,
            null
        )
    }

    private fun startTabAnimator(animator: ValueAnimator, endAction: Runnable) {
        cancelTabAnimatorOnly()
        val generation = tabAnimGeneration + 1
        tabAnimGeneration = generation
        tabAnimator = animator
        tabAnimEndAction = endAction
        tabAnimating = true
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (generation == tabAnimGeneration) {
                    tabAnimating = false
                    tabAnimator = null
                    val action = tabAnimEndAction
                    tabAnimEndAction = null
                    action?.run()
                }
            }

            override fun onAnimationCancel(animation: Animator) {
                if (generation == tabAnimGeneration) {
                    tabAnimating = false
                    tabAnimator = null
                }
            }
        })
        animator.start()
    }

    private fun finishTabTransitionImmediately() {
        val action = tabAnimEndAction
        cancelTabAnimatorOnly()
        action?.run()
    }

    private fun cancelTabAnimatorOnly() {
        tabAnimGeneration++
        tabAnimEndAction = null
        tabAnimating = false
        tabAnimator?.let { animator ->
            tabAnimator = null
            animator.cancel()
        }
    }

    private fun showAkunPage() {
        rebuildAkunContent()
    }

    private fun rebuildAkunContent() {
        val scrollY = scrollView?.scrollY ?: 0
        buildContent()
        if (scrollY > 0) {
            scrollView?.post { scrollView?.scrollTo(0, scrollY) }
        }
    }

    fun onSettingsThemeChanged() {
        sRestoreTab = 3
        recreate()
    }

    fun refreshHostBackground() {
        theme = AppTheme.of(this)
        rootLayout?.background = makeBackground()
        clearPageBackgrounds()
    }

    private fun clearPageBackgrounds() {
        val pages = this.pages ?: return
        for (page in pages) {
            page.view().background = null
        }
    }

    private fun buildContent() {
        theme = AppTheme.of(this)
        lastUnreadSig = unreadSig()
        broadcastCurrentSlot = BroadcastService.snapshot(this).current
        lastWorkSig = workSig()
        rootLayout?.background = makeBackground()
        bottomFade?.background = GlassEdge.bottomScrim(theme)
        clearPageBackgrounds()
        bottomNav?.refreshBadges()
        val configuration = resources.configuration
        val screenWidthDp = configuration.screenWidthDp
        compact = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            configuration.screenHeightDp < 500
        val screenWidthPx = resources.displayMetrics.widthPixels
        var sidePad = dp(SIDE_PAD)
        val maxContent = dp(MAX_CONTENT_DP)
        if (screenWidthPx > dp(SIDE_PAD) * 2 + maxContent) {
            sidePad = (screenWidthPx - maxContent) / 2
        }
        val cols = if (screenWidthDp >= 600) 3 else 2
        val gapPx = dp(GAP)
        val cardWidth = (screenWidthPx - sidePad * 2 - (cols - 1) * gapPx) / cols
        val avatarSize = dp(if (cols == 3) 42 else 44)
        content.setPadding(sidePad, dp(if (compact) 132 else 160), sidePad, dp(118))
        content.removeAllViews()
        refreshAkunHeader(sidePad)
        content.addView(buildActionRow())
        val linked = ArrayList<Int>()
        for (index in ACCOUNTS.indices) {
            if (SlotStore.isLinked(this, index + 1)) {
                linked.add(index)
            }
        }
        val hasEmptySlot = linked.size < ACCOUNTS.size
        if (LauncherStore.layoutMode(this) == 1) {
            for (index in linked) {
                content.addView(buildListRow(index))
            }
            if (hasEmptySlot) {
                content.addView(buildAddListRow())
            }
            addSpacer()
        } else {
            val items = ArrayList(linked)
            if (hasEmptySlot) {
                items.add(CARD_BG)
            }
            var start = 0
            while (start < items.size) {
                val end = min(start + cols, items.size)
                content.addView(
                    buildCardRow(items.subList(start, end), cols, cardWidth, gapPx, avatarSize)
                )
                start = end
            }
            addSpacer()
        }
        val brandRow = Brand.brandRow(this, Brand.footerLabel(this)) {
            Brand.showAbout(this)
        }
        val brandParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        brandParams.topMargin = dp(10)
        brandRow.layoutParams = brandParams
        content.addView(brandRow)
    }

    private fun addSpacer() {
        val spacer = View(this)
        spacer.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1.0f
        )
        content.addView(spacer)
    }

    private fun refreshAkunHeader(sidePad: Int) {
        val root = akunRoot ?: return
        akunHeader?.let { root.removeView(it) }
        val header = buildHeader()
        header.setPadding(sidePad, dp(if (compact) 14 else 24), sidePad, dp(26))
        header.background = GlassEdge.headerScrim(theme)
        header.isClickable = false
        header.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.TOP }
        akunHeader = header
        root.addView(header)
    }

    private fun buildHeader(): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val logoSize = if (compact) 46 else 54
        val logoPad = if (compact) 14 else SIDE_PAD
        val tile = FrameLayout(this).apply {
            background = CardDrawable.glassTile(theme, dp(logoPad).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(dp(logoSize), dp(logoSize))
        }
        val logo = ImageView(this).apply {
            val glyph = Brand.glyphBitmap(this@MainActivity, theme.dark)
            if (glyph != null) {
                setImageBitmap(glyph)
            }
            val padding = dp(if (compact) 8 else 10)
            setPadding(padding, padding, padding, padding)
        }
        tile.addView(
            logo,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        column.addView(tile)
        tile.setOnLongClickListener {
            Brand.showAbout(this)
            true
        }
        val wordmark = TextView(this).apply {
            text = Brand.wordmark(theme)
            setTextColor(theme.textPrimary)
            textSize = if (compact) 17.0f else 20.0f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            letterSpacing = 0.2f
            gravity = Gravity.CENTER
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(if (compact) 8 else 11) }
        }
        column.addView(wordmark)
        val tagline = TextView(this).apply {
            text = Lang.tr(this@MainActivity, "SEMUA AKUNMU, SATU TEMPAT")
            setTextColor(theme.subtitle)
            textSize = if (compact) 9.0f else 10.0f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.3f
            gravity = Gravity.CENTER
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(5) }
        }
        column.addView(tagline)
        return column
    }

    private fun buildActionRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { setMargins(0, dp(22), 0, dp(14)) }
        }
        val broadcastButton = buildActionButton(true, GlyphView.PLAY, "Broadcast").apply {
            setOnClickListener {
                startActivity(Intent(this@MainActivity, BroadcastActivity::class.java))
                NavAnim.push(this@MainActivity)
            }
        }
        row.addView(broadcastButton)
        val talkHolder = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1.0f
            ).apply { leftMargin = dp(10) }
        }
        val talkButton = buildActionButton(false, GlyphView.PULSE, "Muse Talk").apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnClickListener {
                startActivity(Intent(this@MainActivity, MuseTalkActivity::class.java))
                NavAnim.push(this@MainActivity)
            }
        }
        talkHolder.addView(talkButton)
        row.addView(talkHolder)
        return row
    }

    private fun buildActionButton(filled: Boolean, glyphKind: Int, label: String): LinearLayout {
        val textColor: Int
        val button = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            isClickable = true
            if (filled) {
                val pill = GradientDrawable().apply {
                    setColor(theme.pillSolidBg)
                    cornerRadius = dp(24).toFloat()
                }
                background = pill
                elevation = dp(4).toFloat()
                outlineAmbientShadowColor = SHADOW_COLOR
                outlineSpotShadowColor = SHADOW_COLOR
                textColor = theme.pillSolidText
            } else {
                background = CardDrawable(
                    theme.pillGlassFill,
                    dp(24).toFloat(),
                    dp(1).toFloat(),
                    theme.pillGlassStroke
                )
                textColor = theme.textPrimary
            }
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1.0f
            )
        }
        val glyph = GlyphView(this, glyphKind, textColor).apply {
            layoutParams = LinearLayout.LayoutParams(dp(15), dp(15))
        }
        button.addView(glyph)
        val labelView = TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(7) }
        }
        button.addView(labelView)
        return button
    }

    private fun wallpaperBitmap(): Bitmap? {
        val file = LauncherStore.wallpaperFile(this)
        if (!file.isFile || file.length() == 0L) {
            wallpaperBmp = null
            wallpaperStamp = -1L
            return null
        }
        val modified = file.lastModified()
        if (wallpaperBmp == null || modified != wallpaperStamp) {
            wallpaperBmp = BitmapFactory.decodeFile(file.absolutePath)
            wallpaperStamp = modified
        }
        return wallpaperBmp
    }

    private fun buildAddListRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            setOnClickListener { openFirstUnused() }
        }
        val size = dp(44)
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(size, size)
            setImageDrawable(AddAccountDrawable(size, theme, density))
        }
        row.addView(icon)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f
            ).apply { leftMargin = dp(12) }
        }
        val title = TextView(this).apply {
            text = Lang.tr(this@MainActivity, "Tambahkan Akun")
            setTextColor(theme.textPrimary)
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
        }
        texts.addView(title)
        val subtitle = TextView(this).apply {
            text = Lang.tr(this@MainActivity, "Ketuk untuk masuk akun baru")
            setTextColor(theme.textMuted)
            textSize = 12.0f
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        texts.addView(subtitle)
        row.addView(texts)
        return row
    }

    private fun activeWorkLabel(index: Int): String? {
        val slot = index + 1
        if (broadcastCurrentSlot == slot) {
            return "Sedang Broadcast"
        }
        if (WorkStatusStore.probeRunning(this, slot)) {
            return "Sinkron Monitor"
        }
        return null
    }

    private fun workSig(): String {
        broadcastCurrentSlot = BroadcastService.snapshot(this).current
        val builder = StringBuilder()
        builder.append(broadcastCurrentSlot).append('|')
        for (index in ACCOUNTS.indices) {
            builder.append(activeWorkLabel(index) ?: "-").append(',')
        }
        return builder.toString()
    }

    private fun buildStatusRow(
        index: Int,
        linked: Boolean,
        centered: Boolean,
        textSizeSp: Float
    ): View {
        val workLabel = if (linked) activeWorkLabel(index) else null
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (centered) Gravity.CENTER else Gravity.CENTER_VERTICAL
        }
        val state = when {
            workLabel == null -> 0
            isWorkingLabel(workLabel) -> 2
            else -> 1
        }
        val indicatorSize = dp(if (centered) 13 else 15)
        val indicator = WorkIndicatorView(this, state, theme).apply {
            layoutParams = LinearLayout.LayoutParams(indicatorSize, indicatorSize)
        }
        row.addView(indicator)
        val label = TextView(this).apply {
            if (workLabel != null) {
                text = Lang.tr(this@MainActivity, workLabel)
                setTextColor(theme.green)
                if (isWorkingLabel(workLabel)) {
                    typeface = Typeface.DEFAULT_BOLD
                }
            } else if (linked) {
                text = Lang.tr(
                    this@MainActivity,
                    "Diam, terakhir " + formatLastOpened(SlotStore.lastOpened(this@MainActivity, index + 1))
                )
                setTextColor(theme.textMuted)
            } else {
                text = Lang.tr(this@MainActivity, "Belum masuk")
                setTextColor(theme.textMuted)
            }
            textSize = textSizeSp
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                if (centered) ViewGroup.LayoutParams.WRAP_CONTENT else 0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                if (centered) 0.0f else 1.0f
            ).apply { leftMargin = dp(5) }
        }
        val rendered = label.text.toString()
        val changed = statusLabelPrimed[index] && renderedStatusLabels[index] != rendered
        renderedStatusLabels[index] = rendered
        statusLabelPrimed[index] = true
        row.addView(label)
        if (changed) {
            MotionFx.textSwapIn(label)
        }
        return row
    }

    private fun unreadSig(): String {
        val builder = StringBuilder()
        for (slot in 1..ACCOUNTS.size) {
            builder.append(SlotStore.unreadCount(this, slot)).append(',')
        }
        return builder.toString()
    }

    private fun avatarWithBadge(imageView: ImageView, slot: Int, size: Int): View {
        val holder = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(size, size)
        }
        imageView.layoutParams = FrameLayout.LayoutParams(size, size)
        holder.addView(imageView)
        val unread = SlotStore.unreadCount(this, slot)
        val slotIndex = slot - 1
        val changed = slotUnreadPrimed[slotIndex] && renderedSlotUnread[slotIndex] != unread
        renderedSlotUnread[slotIndex] = unread
        slotUnreadPrimed[slotIndex] = true
        if (unread > 0) {
            val badge = TextView(this).apply {
                text = if (unread > GAP) "9+" else unread.toString()
                setTextColor(theme.onAccent)
                textSize = 9.0f
                includeFontPadding = false
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setSingleLine(true)
                minWidth = dp(SIDE_PAD)
                setPadding(dp(4), 0, dp(4), 0)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(8).toFloat()
                    setColor(theme.accent)
                }
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(SIDE_PAD)
                ).apply { gravity = Gravity.END or Gravity.TOP }
            }
            holder.addView(badge)
            if (changed) {
                MotionFx.badgePop(badge)
            }
        }
        return holder
    }

    private fun buildListRow(index: Int): View {
        val slot = index + 1
        val linked = SlotStore.isLinked(this, slot)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            setOnClickListener { openAccount(index, false) }
        }
        val size = dp(44)
        val avatar = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(size, size)
            val bitmap = SlotStore.displayAvatarFile(this@MainActivity, slot)
                ?.let { BitmapFactory.decodeFile(it.absolutePath) }
            if (bitmap != null) {
                setImageBitmap(circleBitmapWithRing(bitmap, size))
            } else {
                setImageDrawable(PlaceholderDrawable(size, theme.dark))
            }
            if (linked) {
                contentDescription = Lang.tr(
                    this@MainActivity,
                    "Ganti avatar " + displaySlotName(index)
                )
                setOnClickListener { showAvatarMenu(index) }
            }
        }
        row.addView(avatarWithBadge(avatar, slot, size))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f
            ).apply { leftMargin = dp(10) }
        }
        val name = TextView(this).apply {
            text = displaySlotName(index)
            setTextColor(theme.textPrimary)
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
        }
        texts.addView(name)
        val status = buildStatusRow(index, linked, false, 12.0f).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        texts.addView(status)
        row.addView(texts)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (linked) {
            actions.addView(actionText("Edit", theme.textPrimary) { editName(index) })
            val dot = TextView(this).apply {
                text = "•"
                setTextColor(theme.dot)
                textSize = 11.5f
                setPadding(dp(6), 0, dp(6), 0)
            }
            actions.addView(dot)
            actions.addView(actionText("Reset", theme.red) { confirmReset(index) })
        } else {
            actions.addView(
                actionText("Ketuk untuk masuk", theme.textPrimary) {
                    openAccount(index, false)
                }
            )
        }
        row.addView(actions)
        return row
    }

    private fun buildCardRow(
        items: List<Int>,
        cols: Int,
        cardWidth: Int,
        gap: Int,
        avatarSize: Int
    ): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gap }
        }
        val widthSpec = View.MeasureSpec.makeMeasureSpec(cardWidth, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        var maxHeight = 0
        val cards = ArrayList<View>()
        for (item in items) {
            val card = if (item >= 0) buildCard(item, avatarSize) else buildAddCard(avatarSize)
            card.measure(widthSpec, heightSpec)
            maxHeight = max(maxHeight, card.measuredHeight)
            cards.add(card)
        }
        for ((position, card) in cards.withIndex()) {
            val params = card.layoutParams as LinearLayout.LayoutParams
            params.height = maxHeight
            if (position > 0) {
                params.leftMargin = gap
            }
            card.layoutParams = params
            row.addView(card)
        }
        var count = items.size
        while (count < cols) {
            val filler = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, maxHeight, 1.0f).apply {
                    leftMargin = gap
                }
                visibility = View.INVISIBLE
            }
            row.addView(filler)
            count++
        }
        return row
    }

    private fun buildCard(index: Int, avatarSize: Int): View {
        val slot = index + 1
        val linked = SlotStore.isLinked(this, slot)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10), dp(12), dp(10), dp(GAP))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f
            )
            setOnClickListener { openAccount(index, false) }
        }
        val avatar = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(avatarSize, avatarSize)
            val bitmap = SlotStore.displayAvatarFile(this@MainActivity, slot)
                ?.let { BitmapFactory.decodeFile(it.absolutePath) }
            if (bitmap != null) {
                setImageBitmap(circleBitmapWithRing(bitmap, avatarSize))
            } else {
                setImageDrawable(PlaceholderDrawable(avatarSize, theme.dark))
            }
            if (linked) {
                contentDescription = Lang.tr(
                    this@MainActivity,
                    "Ganti avatar " + displaySlotName(index)
                )
                setOnClickListener { showAvatarMenu(index) }
            }
        }
        card.addView(avatarWithBadge(avatar, slot, avatarSize))
        val name = TextView(this).apply {
            text = displaySlotName(index)
            setTextColor(theme.textPrimary)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        card.addView(name)
        val status = buildStatusRow(index, linked, true, 10.0f).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        }
        card.addView(status)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(20)
            ).apply { topMargin = dp(6) }
        }
        if (linked) {
            actions.addView(actionText("Edit", theme.textPrimary) { editName(index) })
            val dot = TextView(this).apply {
                text = "•"
                setTextColor(theme.dot)
                textSize = 11.5f
                setPadding(dp(6), 0, dp(6), 0)
            }
            actions.addView(dot)
            actions.addView(actionText("Reset", theme.red) { confirmReset(index) })
        } else {
            actions.addView(
                actionText("Ketuk untuk masuk", theme.textPrimary) {
                    openAccount(index, false)
                }
            )
        }
        card.addView(actions)
        return card
    }

    private fun buildAddCard(avatarSize: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(12), dp(10), dp(12))
            background = CardDrawable.glass(theme, dp(20).toFloat(), dp(1).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f
            )
            setOnClickListener { openFirstUnused() }
        }
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(avatarSize, avatarSize)
            setImageDrawable(AddAccountDrawable(avatarSize, theme, density))
        }
        card.addView(icon)
        val title = TextView(this).apply {
            text = Lang.tr(this@MainActivity, "Tambahkan Akun")
            setTextColor(theme.textPrimary)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        card.addView(title)
        return card
    }

    private fun displaySlotName(index: Int): String {
        val slot = index + 1
        return Lang.slotDisplay(
            this,
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("name_$slot", null),
            slot
        )
    }

    private fun actionText(text: String, color: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            this.text = Lang.tr(this@MainActivity, text)
            setTextColor(color)
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setSingleLine(true)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            setOnClickListener { onClick() }
        }
    }

    private fun slotName(index: Int): String {
        val slot = index + 1
        return prefs.getString("name_$slot", "Akun $slot") ?: "Akun $slot"
    }

    private fun glassDialogBox(): LinearLayout {
        return FormStyle.box(this, theme, false)
    }

    private fun glassDialogTitle(text: String): TextView {
        return FormStyle.title(this, theme, text)
    }

    private fun glassDialogText(text: String): TextView {
        return TextView(this).apply {
            this.text = Lang.tr(this@MainActivity, text)
            setTextColor(theme.textMuted)
            textSize = 12.5f
            setLineSpacing(0.0f, 1.25f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(2) }
        }
    }

    private fun glassPillButton(text: String, primary: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            this.text = Lang.tr(this@MainActivity, text)
            textSize = 13.0f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setSingleLine(true)
            if (primary) {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(theme.accent, theme.accentEnd)
                ).apply { cornerRadius = dp(20).toFloat() }
                setTextColor(theme.onAccent)
            } else {
                background = CardDrawable(
                    theme.pillGlassFill,
                    dp(20).toFloat(),
                    dp(1).toFloat(),
                    theme.pillGlassStroke
                )
                setTextColor(theme.textPrimary)
            }
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1.0f)
        }
    }

    private fun glassButtonRow(first: TextView, second: TextView): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            addView(first)
            val secondParams = second.layoutParams as LinearLayout.LayoutParams
            secondParams.leftMargin = dp(8)
            second.layoutParams = secondParams
            addView(second)
        }
    }

    private fun showGlassDialog(box: LinearLayout): AlertDialog {
        val dialog = AlertDialog.Builder(AppTheme.dialogContext(this))
            .setView(box)
            .create()
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(0))
            val attributes = window.attributes
            attributes.windowAnimations = R.style.SheetScaleAnim
            window.attributes = attributes
        }
        dialog.show()
        AppTheme.applyHighRefresh(dialog.window)
        return dialog
    }

    private fun editName(index: Int) {
        val slot = index + 1
        val box = glassDialogBox()
        box.addView(glassDialogTitle("Nama Slot $slot"))
        val input = FormStyle.input(this, theme, "", slotName(index)).apply {
            setSelectAllOnFocus(true)
        }
        box.addView(input)
        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val avatarButtonText = if (SlotStore.hasCustomAvatar(this, slot)) {
            "Ganti Custom Avatar"
        } else {
            "Pasang Custom Avatar"
        }
        val avatarButton = glassPillButton(avatarButtonText, false) {
            dialogHolder[0]?.dismiss()
            openCustomAvatarPicker(index)
        }
        avatarButton.layoutParams = fullWidthPillLp(dp(0))
        box.addView(avatarButton)
        if (SlotStore.hasCustomAvatar(this, slot)) {
            val removeButton = glassPillButton("Hapus Custom Avatar", false) {
                dialogHolder[0]?.dismiss()
                removeCustomAvatar(index)
            }
            removeButton.layoutParams = fullWidthPillLp(dp(8))
            box.addView(removeButton)
        }
        val cancelButton = glassPillButton("Batal", false) {
            dialogHolder[0]?.dismiss()
        }
        val saveButton = glassPillButton("Simpan", true) {
            var name = input.text.toString().trim()
            if (name.isEmpty()) {
                name = "Akun $slot"
            }
            prefs.edit().putString("name_$slot", name).apply()
            dialogHolder[0]?.dismiss()
            buildContent()
        }
        box.addView(glassButtonRow(cancelButton, saveButton))
        dialogHolder[0] = showGlassDialog(box)
        input.requestFocus()
    }

    private fun fullWidthPillLp(topMargin: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(40)
        ).apply { this.topMargin = topMargin }
    }

    private fun showAvatarMenu(index: Int) {
        val slot = index + 1
        val box = glassDialogBox()
        box.addView(glassDialogTitle("Avatar " + displaySlotName(index)))
        val hint = if (SlotStore.hasCustomAvatar(this, slot)) {
            "Slot ini memakai custom avatar. Avatar otomatis akun tidak akan menimpanya."
        } else {
            "Pasang gambar dari galeri sebagai avatar slot ini. Gambar dipotong persegi di tengah."
        }
        box.addView(glassDialogText(hint))
        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val pickButton = glassPillButton("Ganti dari Galeri", true) {
            dialogHolder[0]?.dismiss()
            openCustomAvatarPicker(index)
        }
        pickButton.layoutParams = fullWidthPillLp(dp(8))
        box.addView(pickButton)
        if (SlotStore.hasCustomAvatar(this, slot)) {
            val removeButton = glassPillButton("Hapus Custom Avatar", false) {
                dialogHolder[0]?.dismiss()
                removeCustomAvatar(index)
            }
            removeButton.layoutParams = fullWidthPillLp(dp(8))
            box.addView(removeButton)
        }
        val cancelButton = glassPillButton("Batal", false) {
            dialogHolder[0]?.dismiss()
        }
        cancelButton.layoutParams = fullWidthPillLp(dp(8))
        box.addView(cancelButton)
        dialogHolder[0] = showGlassDialog(box)
    }

    @Suppress("DEPRECATION")
    private fun openCustomAvatarPicker(index: Int) {
        pendingAvatarIdx = index
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }
            startActivityForResult(intent, REQ_PICK_CUSTOM_AVATAR)
        } catch (e: Exception) {
            pendingAvatarIdx = CARD_BG
            Toast.makeText(
                this,
                Lang.tr(this, "Tidak ada pemilih foto"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun removeCustomAvatar(index: Int) {
        SlotStore.deleteCustomAvatar(this, index + 1)
        Toast.makeText(
            this,
            Lang.tr(this, "Custom avatar dihapus"),
            Toast.LENGTH_SHORT
        ).show()
        buildContent()
    }

    private fun saveCustomAvatarFromUri(index: Int, uri: Uri) {
        Thread({
            var saved = false
            try {
                val picked = decodePickedBitmap(uri, 512)
                if (picked != null) {
                    val side = min(picked.width, picked.height)
                    var square = Bitmap.createBitmap(
                        picked,
                        (picked.width - side) / 2,
                        (picked.height - side) / 2,
                        side,
                        side
                    )
                    if (side > 256) {
                        square = Bitmap.createScaledBitmap(square, 256, 256, true)
                    }
                    val output = ByteArrayOutputStream()
                    if (square.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        saved = SlotStore.saveCustomAvatarBytes(
                            this,
                            index + 1,
                            output.toByteArray()
                        )
                    }
                }
            } catch (e: Exception) {
            }
            runOnUiThread {
                if (saved) {
                    Toast.makeText(
                        this,
                        Lang.tr(this, "Custom avatar dipasang"),
                        Toast.LENGTH_SHORT
                    ).show()
                    buildContent()
                } else {
                    Toast.makeText(
                        this,
                        Lang.tr(this, "Gambar gagal diproses"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }, "custom-avatar").start()
    }

    private fun decodePickedBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (true) {
            val doubled = sampleSize * 2
            if (max(bounds.outWidth, bounds.outHeight) / doubled < maxDimension) break
            sampleSize = doubled
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        return try {
            val oriented = resolver.openInputStream(uri)?.use { stream ->
                val orientation = ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                val matrix = Matrix()
                when (orientation) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1.0f, 1.0f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180.0f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1.0f, -1.0f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        matrix.postRotate(90.0f)
                        matrix.postScale(-1.0f, 1.0f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90.0f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        matrix.postRotate(270.0f)
                        matrix.postScale(-1.0f, 1.0f)
                    }
                    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270.0f)
                }
                if (!matrix.isIdentity) {
                    val rotated = Bitmap.createBitmap(
                        decoded, 0, 0, decoded.width, decoded.height, matrix, true
                    )
                    if (rotated != decoded) {
                        decoded.recycle()
                        rotated
                    } else {
                        decoded
                    }
                } else {
                    decoded
                }
            }
            oriented ?: decoded
        } catch (e: Exception) {
            decoded
        }
    }

    private fun confirmReset(index: Int) {
        val box = glassDialogBox()
        box.addView(glassDialogTitle("Reset " + displaySlotName(index) + "?"))
        box.addView(
            glassDialogText(
                "Semua data login, cookie, dan penyimpanan slot ini akan dihapus. Slot lain tidak terpengaruh."
            )
        )
        val dialogHolder = arrayOfNulls<AlertDialog>(1)
        val cancelButton = glassPillButton("Batal", false) {
            dialogHolder[0]?.dismiss()
        }
        val resetButton = glassPillButton("Reset", true) {
            dialogHolder[0]?.dismiss()
            SlotStore.clear(this, index + 1)
            buildContent()
            openAccount(index, true)
        }
        box.addView(glassButtonRow(cancelButton, resetButton))
        dialogHolder[0] = showGlassDialog(box)
    }

    private fun openFirstUnused() {
        for (index in ACCOUNTS.indices) {
            if (!SlotStore.isLinked(this, index + 1)) {
                openAccount(index, false)
                return
            }
        }
    }

    private fun openAccount(index: Int, freshReset: Boolean) {
        if (!freshReset) {
            SlotStore.setUnreadCount(this, index + 1, 0)
        }
        val intent = Intent(this, ACCOUNTS[index])
        if (freshReset) {
            intent.putExtra(BaseAccountActivity.EXTRA_RESET, true)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            Toast.makeText(
                this,
                Lang.tr(this, "Slot " + (index + 1) + " direset"),
                Toast.LENGTH_SHORT
            ).show()
        }
        startActivity(intent)
        NavAnim.push(this)
    }

    private fun formatLastOpened(timestamp: Long): String {
        if (timestamp <= 0) {
            return Lang.tr(this, "baru saja")
        }
        val now = Calendar.getInstance()
        val opened = Calendar.getInstance()
        opened.timeInMillis = timestamp
        if (now.get(Calendar.YEAR) == opened.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == opened.get(Calendar.DAY_OF_YEAR)
        ) {
            return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        }
        now.add(Calendar.DAY_OF_YEAR, CARD_BG)
        if (now.get(Calendar.YEAR) == opened.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == opened.get(Calendar.DAY_OF_YEAR)
        ) {
            return Lang.tr(this, "kemarin")
        }
        return SimpleDateFormat("d MMM yyyy", Lang.locale(this)).format(Date(timestamp))
    }

    private fun makeBackground(): Drawable {
        val wallpaper = wallpaperBitmap()
        if (wallpaper != null) {
            val wallpaperDrawable = BitmapDrawable(resources, wallpaper)
            wallpaperDrawable.gravity = Gravity.FILL
            // Lapisan gelap 50% di atas wallpaper, seperti aplikasi asli:
            // warna bg tema (alpha dipaksa 0x80) bila temanya gelap;
            // bila temanya terang, bg tema hampir putih dan justru
            // me-washout wallpaper — pakai hitam 50% (#80000000).
            val dimColor = if (theme.dark) {
                theme.bg and 0x00FFFFFF or Int.MIN_VALUE
            } else {
                Int.MIN_VALUE
            }
            return LayerDrawable(
                arrayOf<Drawable>(
                    wallpaperDrawable,
                    ColorDrawable(dimColor)
                )
            )
        }
        return AuroraBackground(theme, false)
    }

    private fun circleBitmapWithRing(bitmap: Bitmap, size: Int): Bitmap {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = theme.avatarRing
        val center = size / 2.0f
        canvas.drawCircle(center, center, center, paint)
        val inner = size - max(2, size / 28) * 2
        paint.shader = BitmapShader(
            centerCrop(bitmap, inner),
            Shader.TileMode.CLAMP,
            Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawCircle(center, center, inner / 2.0f, paint)
        return output
    }

    private fun centerCrop(bitmap: Bitmap, size: Int): Bitmap {
        val sizeF = size.toFloat()
        val scale = max(sizeF / bitmap.width, sizeF / bitmap.height)
        val scaledWidth = Math.round(bitmap.width * scale)
        val scaledHeight = Math.round(bitmap.height * scale)
        val scaled = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
        val offsetX = max(0, (scaledWidth - size) / 2)
        val offsetY = max(0, (scaledHeight - size) / 2)
        return Bitmap.createBitmap(
            scaled,
            offsetX,
            offsetY,
            min(size, scaledWidth - offsetX),
            min(size, scaledHeight - offsetY)
        )
    }

    private fun roundedBitmap(bitmap: Bitmap, radius: Int): Bitmap {
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val rect = RectF(0.0f, 0.0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        val radiusF = radius.toFloat()
        canvas.drawRoundRect(rect, radiusF, radiusF, paint)
        return output
    }

    /** Titik status kecil di kartu slot: berdenyut saat akun sedang bekerja. */
    private class WorkIndicatorView(
        context: Context,
        private val state: Int,
        theme: AppTheme
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val green = theme.green
        private val grey = theme.dot
        private var phase = 0f
        private var pulse: ValueAnimator? = null

        init {
            contentDescription = Lang.tr(
                context,
                when (state) {
                    2 -> "Akun sedang bekerja"
                    1 -> "Akun aktif baru-baru ini"
                    else -> "Akun diam"
                }
            )
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            startPulse()
        }

        override fun onDetachedFromWindow() {
            stopPulse()
            super.onDetachedFromWindow()
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            if (visibility == View.VISIBLE) {
                startPulse()
            } else {
                stopPulse()
            }
        }

        private fun startPulse() {
            if (state != 2 || pulse != null) return
            pulse = ValueAnimator.ofFloat(0.0f, 1.0f).apply {
                duration = 950L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { valueAnimator ->
                    phase = valueAnimator.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        private fun stopPulse() {
            pulse?.cancel()
            pulse = null
            phase = 0f
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            if (width <= 0f || height <= 0f) return
            val cx = width / 2.0f
            val cy = height / 2.0f
            val radius = min(width, height) / 2.0f
            if (state != 2) {
                paint.style = Paint.Style.FILL
                paint.color = if (state == 1) green else grey
                canvas.drawCircle(cx, cy, radius * 0.42f, paint)
                return
            }
            val ringRadius = (phase * 0.18f + 0.78f) * radius
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.6f, 0.2f * radius)
            paint.color = green
            paint.alpha = Math.round(255.0f - phase * 90.0f)
            canvas.drawCircle(cx, cy, ringRadius, paint)
            paint.style = Paint.Style.FILL
            paint.alpha = 255
            canvas.drawCircle(cx, cy, radius * 0.3f, paint)
        }
    }

    /** Ikon garis kecil untuk tombol aksi (play, denyut, plus, gelembung, gembok). */
    private class GlyphView(
        context: Context,
        private val kind: Int,
        private val color: Int
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val width = width.toFloat()
            val height = height.toFloat()
            if (width <= 0f || height <= 0f) return
            paint.color = color
            val path = Path()
            when (kind) {
                LOCK -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(1.8f, 0.09f * width)
                    paint.strokeCap = Paint.Cap.ROUND
                    val left = width * 0.3f
                    val right = width * 0.7f
                    canvas.drawArc(
                        RectF(left, height * 0.1f, right, 0.56f * height),
                        180.0f, 180.0f, false, paint
                    )
                    val top = 0.33f * height
                    val bottom = 0.46f * height
                    canvas.drawLine(left, top, left, bottom, paint)
                    canvas.drawLine(right, top, right, bottom, paint)
                    paint.style = Paint.Style.FILL
                    val body = RectF(0.18f * width, 0.44f * height, 0.82f * width, height * 0.9f)
                    val corner = width * 0.1f
                    canvas.drawRoundRect(body, corner, corner, paint)
                }
                PLUS -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(2.0f, width * 0.14f)
                    paint.strokeCap = Paint.Cap.ROUND
                    val midY = height * 0.5f
                    canvas.drawLine(width * 0.1f, midY, width * 0.9f, midY, paint)
                    val midX = width * 0.5f
                    canvas.drawLine(midX, height * 0.1f, midX, height * 0.9f, paint)
                }
                PLAY -> {
                    paint.style = Paint.Style.FILL
                    val left = 0.24f * width
                    path.moveTo(left, height * 0.14f)
                    path.lineTo(width * 0.86f, height * 0.5f)
                    path.lineTo(left, height * 0.86f)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                BUBBLE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(1.6f, 0.075f * width)
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    val left = 0.12f * width
                    val right = width * 0.88f
                    val top = height * 0.14f
                    val bottom = 0.64f * height
                    val corner = 0.13f * width
                    path.moveTo(left + corner, top)
                    path.lineTo(right - corner, top)
                    val arc = 2.0f * corner
                    path.arcTo(RectF(right - arc, top, right, top + arc), -90.0f, 90.0f)
                    path.lineTo(right, bottom - corner)
                    path.arcTo(RectF(right - arc, bottom - arc, right, bottom), 0.0f, 90.0f)
                    path.lineTo(0.46f * width, bottom)
                    path.lineTo(0.27f * width, 0.88f * height)
                    path.lineTo(0.33f * width, bottom)
                    path.lineTo(left + corner, bottom)
                    path.arcTo(RectF(left, bottom - arc, left + arc, bottom), 90.0f, 90.0f)
                    path.lineTo(left, top + corner)
                    path.arcTo(RectF(left, top, left + arc, top + arc), 180.0f, 90.0f)
                    path.close()
                    canvas.drawPath(path, paint)
                    paint.style = Paint.Style.FILL
                    val dotY = height * 0.39f
                    val dotRadius = 0.045f * width
                    canvas.drawCircle(0.38f * width, dotY, dotRadius, paint)
                    canvas.drawCircle(width * 0.62f, dotY, dotRadius, paint)
                }
                else -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(1.8f, 0.09f * width)
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    val midY = 0.52f * height
                    path.moveTo(0.04f * width, midY)
                    path.lineTo(0.3f * width, midY)
                    path.lineTo(0.42f * width, 0.24f * height)
                    path.lineTo(0.56f * width, height * 0.78f)
                    path.lineTo(0.66f * width, midY)
                    path.lineTo(width * 0.96f, midY)
                    canvas.drawPath(path, paint)
                }
            }
        }

        companion object {
            const val BUBBLE = 3
            const val LOCK = 4
            const val PLAY = 0
            const val PLUS = 2
            const val PULSE = 1
        }
    }

    private fun dp(value: Int): Int = Math.round(value * density)

    private fun dpF(value: Float): Int = Math.round(value * density)

    companion object {
        private const val AVATAR_RING = -593430
        private const val CARD_STROKE = -923168
        private const val CREAM = -329742
        private const val DOT = -2569022
        private const val GAP = 9
        private const val GLOW = -1054977
        private const val HAIRLINE = -2504459
        private const val MAX_CONTENT_DP = 840
        private const val PREFS = "slot_names"
        private const val REQ_PICK_CUSTOM_AVATAR = 1873
        private const val REQ_ACC_NOTIFY = 1859
        private const val REQ_KEEP_ALIVE = 43
        private const val SIDE_PAD = 16
        private const val STATE_AVATAR_SLOT = "avatar_slot"
        private const val STATE_TAB = "tab"
        private const val SUBTITLE = -6255747
        private const val TEXT_DARK = -13950176
        private const val TEXT_MUTED = -6648959
        private const val VIOLET = -9683735
        private const val VIOLET_SOFT = -8626986
        private const val SHADOW_COLOR = 1073741824
        private const val CARD_BG = -1

        private val ACCOUNTS: Array<Class<*>> = arrayOf(
            Acc1Activity::class.java,
            Acc2Activity::class.java,
            Acc3Activity::class.java,
            Acc4Activity::class.java,
            Acc5Activity::class.java,
            Acc6Activity::class.java,
            Acc7Activity::class.java,
            Acc8Activity::class.java,
            Acc9Activity::class.java,
            Acc10Activity::class.java
        )

        private var sRestoreTab = CARD_BG

        private fun clamp(value: Float, min: Float, max: Float): Float {
            return max(min, min(value, max))
        }

        private fun isWorkingLabel(label: String?): Boolean {
            return label != null && label != "Aktif baru-baru ini"
        }
    }
}

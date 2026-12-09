package id.devcoderama.museapk

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * "Muse Talk" — mode suara muse.ai yang sesungguhnya.
 *
 * WebView membuka https://muse.ai; tombol suara di halaman web meminta mikrofon
 * lewat [WebChromeClient.onPermissionRequest] dan diberikan setelah izin runtime
 * RECORD_AUDIO disetujui. Proxy global (bila diaktifkan di Pengaturan > Jaringan)
 * diterapkan sebelum WebView dibuat, karena activity ini jalan di proses utama.
 *
 * Bunyi chime pembuka memakai [ToneGenerator] (dua bip singkat) — tidak ada aset
 * suara yang disalin dari referensi.
 */
class MuseTalkActivity : Activity() {

    companion object {
        private const val TALK_URL = "https://muse.ai"
        private const val REQ_MIC = 2101
    }

    private lateinit var theme: AppTheme
    private var webView: WebView? = null
    private var pendingPermissionRequest: PermissionRequest? = null
    private var toneGenerator: ToneGenerator? = null
    private val handler = Handler(Looper.getMainLooper())

    private fun dp(value: Float): Int =
        Math.round(value * resources.displayMetrics.density)

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        theme = AppTheme.of(this)
        ProxyHelper.applyGlobal(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(theme.bg)

        val back = TextView(this)
        back.text = "‹  " + Lang.tr(this, "Kembali")
        back.setTextColor(theme.textMuted)
        back.textSize = 14f
        back.setPadding(dp(20f), dp(14f), dp(12f), dp(2f))
        back.setOnClickListener { finish() }
        root.addView(back)

        val title = TextView(this)
        title.text = "MUSE TALK"
        title.setTextColor(theme.textPrimary)
        title.textSize = 22f
        title.typeface = Typeface.DEFAULT_BOLD
        title.setPadding(dp(20f), dp(2f), dp(20f), 0)
        root.addView(title)

        val hint = TextView(this)
        hint.text = Lang.t(
            this,
            "Ketuk tombol suara di halaman muse.ai, lalu izinkan mikrofon. " +
                "Login di sini terpisah dari slot akun.",
            "Tap the voice button on the muse.ai page, then allow the microphone. " +
                "Login here is separate from the account slots."
        )
        hint.setTextColor(theme.textMuted)
        hint.textSize = 13f
        hint.setPadding(dp(20f), dp(6f), dp(20f), dp(10f))
        root.addView(hint)

        val web = WebView(this)
        web.setBackgroundColor(theme.bg)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }
        web.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = WebViewClient()
        web.webChromeClient = TalkChromeClient()
        webView = web
        root.addView(web, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
        AppTheme.applyChrome(this)
        web.loadUrl(TALK_URL)
        playChime()
    }

    override fun onBackPressed() {
        val web = webView
        if (web != null && web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        webView?.destroy()
        webView = null
        toneGenerator?.release()
        toneGenerator = null
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_MIC) return
        val pending = pendingPermissionRequest ?: return
        pendingPermissionRequest = null
        val granted = ArrayList<String>()
        for (resource in pending.resources) {
            when (resource) {
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        granted.add(resource)
                    }
                }
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        granted.add(resource)
                    }
                }
                else -> granted.add(resource)
            }
        }
        if (granted.isEmpty()) pending.deny() else pending.grant(granted.toTypedArray())
    }

    private inner class TalkChromeClient : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest) {
            handlePermissionRequest(request)
        }

        override fun onPermissionRequestCanceled(request: PermissionRequest) {
            if (pendingPermissionRequest == request) pendingPermissionRequest = null
        }
    }

    private fun handlePermissionRequest(request: PermissionRequest) {
        val missing = ArrayList<String>()
        for (resource in request.resources) {
            if (resource == PermissionRequest.RESOURCE_AUDIO_CAPTURE &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.RECORD_AUDIO)
            } else if (resource == PermissionRequest.RESOURCE_VIDEO_CAPTURE &&
                checkSelfPermission(Manifest.permission.CAMERA) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.CAMERA)
            }
        }
        if (missing.isEmpty()) {
            request.grant(request.resources)
        } else {
            pendingPermissionRequest = request
            requestPermissions(missing.toTypedArray(), REQ_MIC)
        }
    }

    /** Dua bip singkat (nada naik) saat halaman suara dibuka. */
    private fun playChime() {
        try {
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            toneGenerator = generator
            generator.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
            handler.postDelayed({
                try {
                    generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                } catch (_: Exception) {
                }
            }, 170L)
        } catch (_: Exception) {
            toneGenerator = null
        }
    }
}

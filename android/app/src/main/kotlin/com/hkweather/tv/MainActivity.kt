package com.hkweather.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.InputStream

/**
 * 香港天文台電視天氣 — WebView 外殼（Kotlin 版，與 Java 版行為完全等價）
 *
 * 這個檔案只做四件事，全部業務邏輯都在 assets/index.html：
 *   1. 建立全屏 WebView 並載入 assets（經 shouldInterceptRequest 映射）
 *   2. 把 BACK／MENU 兩鍵轉發給頁面的 window.__tv()
 *   3. 接收頁面回報的面板／視圖狀態（AndroidTV.setPicker / setView）
 *   4. 主文檔載入失敗時回退到 file:///android_asset/index.html
 *
 * 設計取捨：
 * - 用 http://localhost/ 映射而不用 file://：頁面 origin 是正常 http，
 *   跨域 XHR 到 data.weather.gov.hk 走標準 CORS（對方回 ACAO: *），
 *   不必依賴舊 WebView 常常忽略的 AllowUniversalAccessFromFileURLs。
 * - 方向鍵／OK 交給 WebView 自己轉發（標準行為，兼容性最好）；
 *   BACK 與 MENU 兩個鍵 WebView 不會傳給頁面，所以在原生層攔。
 * - 頁面透過 setView() 告訴原生「現在是 5 天／9 天／走勢圖」，
 *   非 5 天時 BACK 先交頁面退回 5 天，不會一按就退出 App。
 *
 * 最低支援 Android 5.0（API 21）。只用 Activity + WebView 這批
 * 從 Android 5 到 14 都沒變過的 API，是整個 Android 裡最不容易壞的一層。
 */
class MainActivity : Activity() {

    private lateinit var web: WebView

    /** 地區面板是否打開：決定 BACK 是關面板還是退出 */
    @Volatile
    private var pickerOpen = false

    /** 頁面目前視圖：5 = 5 天、9 = 9 天、0 = 九日走勢圖 */
    @Volatile
    private var viewDays = 5

    /** 只回退一次，避免錯誤循環 */
    private var usedFileFallback = false

    companion object {
        private const val BASE = "http://localhost/"
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 16) {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }

        web = WebView(this).apply {
            setBackgroundColor(0xFF060B14.toInt())
            isFocusable = true
            isFocusableInTouchMode = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // localStorage：資料快取 + 記住選區
            databaseEnabled = true
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = 100                    // 唔跟系統字級放大，保住版面
            defaultTextEncodingName = "utf-8"
            if (Build.VERSION.SDK_INT >= 16) {
                allowFileAccessFromFileURLs = true
                allowUniversalAccessFromFileURLs = true
            }
            if (Build.VERSION.SDK_INT >= 21) {
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                mediaPlaybackRequiresUserGesture = false
            }
        }

        web.addJavascriptInterface(Bridge(), "AndroidTV")
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {

            /** 把 http://localhost/xxx 直接讀 assets/xxx，唔會真去連網 */
            override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? {
                if (!url.startsWith(BASE)) return null
                var path = url.substring(BASE.length)
                val q = path.indexOf('?')
                if (q >= 0) path = path.substring(0, q)
                val h = path.indexOf('#')
                if (h >= 0) path = path.substring(0, h)
                if (path.isEmpty()) path = "index.html"
                return try {
                    val stream: InputStream = assets.open(path)
                    WebResourceResponse(mimeOf(path), "utf-8", stream)
                } catch (e: Exception) {
                    null
                }
            }

            /**
             * 保險：若某部機的 WebView 唔肯走 shouldInterceptRequest（主文檔返回 null），
             * 會真去連 localhost 然後失敗。收到錯誤就改用 file:// 載入同一份 assets。
             */
            override fun onReceivedError(
                view: WebView,
                errorCode: Int,
                description: String,
                failingUrl: String
            ) {
                if (failingUrl.startsWith(BASE) && !usedFileFallback) {
                    usedFileFallback = true
                    view.loadUrl("file:///android_asset/index.html")
                    return
                }
                super.onReceivedError(view, errorCode, description, failingUrl)
            }
        }

        val root = FrameLayout(this)
        root.addView(
            web,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        web.requestFocus()
        web.loadUrl(BASE + "index.html")
    }

    private fun mimeOf(p: String): String = when {
        p.endsWith(".html") || p.endsWith(".htm") -> "text/html"
        p.endsWith(".js") -> "application/javascript"
        p.endsWith(".css") -> "text/css"
        p.endsWith(".png") -> "image/png"
        p.endsWith(".json") -> "application/json"
        else -> "application/octet-stream"
    }

    /** 把按鍵指令送給頁面的 window.__tv() */
    private fun send(cmd: String) {
        val js = "window.__tv&&window.__tv('$cmd')"
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                web.evaluateJavascript(js, null)
            } else {
                web.loadUrl("javascript:$js")
            }
        } catch (e: Exception) {
            // 頁面未就緒，忽略
        }
    }

    /** 給頁面 JS 呼叫的橋（window.AndroidTV） */
    inner class Bridge {
        @JavascriptInterface
        fun setPicker(v: Int) {
            pickerOpen = (v == 1)
        }

        @JavascriptInterface
        fun setView(days: Int) {
            viewDays = days
        }

        @JavascriptInterface
        fun api(): Int = 1
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                if (pickerOpen) {
                    send("BACK")      // 先關地區面板
                    return true
                }
                if (viewDays != 5) {
                    send("BACK")      // 9 天／走勢圖：先退回 5 天，唔退出 App
                    return true
                }
                return super.onKeyDown(keyCode, event)   // 已在 5 天，交系統退出
            }
            KeyEvent.KEYCODE_MENU -> {
                send("MENU")          // WebView 收唔到 MENU，由此轉發
                return true
            }
            // 上一頁／下一頁：WebView 自己有機會當捲動消費掉，唔一定派到 JS keydown，
            // 所以由殼直接轉發。有呢兩個鍵的遙控（部分鍵盤式／飛鼠遙控）可以一次跳 6 站。
            KeyEvent.KEYCODE_PAGE_UP -> {
                send("PGUP")
                return true
            }
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                send("PGDN")
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        web.onPause()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.requestFocus()
    }

    override fun onDestroy() {
        web.loadUrl("about:blank")
        web.destroy()
        super.onDestroy()
    }
}

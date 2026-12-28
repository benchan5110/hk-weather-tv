package com.hkweather.tv

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.webkit.WebResourceRequest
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
 *   2. 把 BACK／MENU／PageUp／PageDown 這幾個 WebView 唔會派給頁面的鍵轉發給 window.__tv()
 *   3. 接收頁面回報的面板／視圖狀態（AndroidTV.setPicker / setView）
 *   4. 線上更新：代頁面下載新 APK（DownloadManager）並拉起系統安裝器
 *
 * 設計取捨：
 * - 用 http://localhost/ 映射而不用 file://：頁面 origin 是正常 http，
 *   跨域 XHR 到 data.weather.gov.hk 走標準 CORS（對方回 ACAO: *），
 *   不必依賴舊 WebView 常常忽略的 AllowUniversalAccessFromFileURLs。
 * - 方向鍵／OK 交給 WebView 自己轉發（標準行為，兼容性最好）；
 *   BACK 與 MENU 兩個鍵 WebView 不會傳給頁面，所以在原生層攔。
 * - 頁面透過 setView() 告訴原生「現在是 5 天／9 天／走勢圖」，
 *   非 5 天時 BACK 先交頁面退回 5 天，不會一按就退出 App。
 * - 更新下載用 DownloadManager 自己管檔案，完成後用佢提供的 content:// URI
 *   交系統安裝器，所以不需要 FileProvider，也不用 WRITE_EXTERNAL_STORAGE。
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

    /** 線上更新：最近一次下載的 id 同 manager（DownloadManager 由系統持有） */
    private var dlId = -1L
    private var dlManager: DownloadManager? = null
    private var dlReceiver: BroadcastReceiver? = null
    /**
     * 下載已完成、安裝器已拉過。
     * 用途一：避免 onResume 每次都再彈一次安裝器。
     * 用途二：Android 10 起 App 在後台不能 startActivity，下載完成那一刻若 App 已切走，
     *        拉安裝器會靜默失敗；回到前台時靠 onResume 補拉一次。
     */
    private var dlInstalled = false

    private fun prefs() = getSharedPreferences("hkw_upd", Context.MODE_PRIVATE)

    companion object {
        private const val BASE = "http://localhost/"
        private const val KEY_DL = "dl_id"
        private const val KEY_DL_DONE = "dl_done"

        /**
         * 反向代理白名單：只有這幾個前綴會被原生側代取。
         * 逐小時預報（OCF 格點）沒有 CORS 標頭，所以要靠這裡繞；
         * v2.3 逐小時補充（體感／陣風／雲量／雨%）的 Open-Meteo 同樣不發 CORS 標頭。
         * 兩者都只接受 GET，且不接受頁面傳入任意網址。
         */
        private val PROXY_PREFIXES = arrayOf(
            "https://maps.weather.gov.hk/ocf/dat/",
            "https://api.open-meteo.com/v1/"
        )

        /**
         * v2.2：UA 帶上版本號（由 Gradle 的 BuildConfig 提供，免再手動改字串）。
         * 伺服器側／排查時一眼看得出是邊個版本在拉資料。
         */
        private val UA = "HKWeatherTV-TV/Android " + BuildConfig.VERSION_NAME
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 恢復上次更新下載的狀態：App 重開後 onResume 仍能補拉安裝器
        prefs().let {
            dlId = it.getLong(KEY_DL, -1L)
            dlInstalled = it.getBoolean(KEY_DL_DONE, false)
        }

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
                val proxied = proxyIfNeeded(url)
                if (proxied != null) return proxied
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

            /** API 21+ 走這條重載；兩條都要覆蓋，否則新 WebView 只認這個 */
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val plain = request.url.toString()
                val proxied = proxyIfNeeded(plain)
                if (proxied != null) return proxied
                if (!request.isForMainFrame) return null
                return shouldInterceptRequest(view, plain)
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

    /**
     * 白名單反向代理（v2.1）。
     *
     * 天文台的逐小時預報（OCF 格點）放在 maps.weather.gov.hk/ocf/dat/，
     * 該主機回 200 但**冇 Access-Control-Allow-Origin** 標頭，
     * 而頁面 origin 係 http://localhost/，所以 WebView 會直接把 XHR 當跨域攔死。
     *
     * 這裡在原生側代取一次，再把同樣的 JSON 交給頁面；
     * 頁面照舊寫 XHR，一行 ES5 都不用改，也不用加任何權限。
     *
     * 只認死白名單前綴，不接受任意網址，所以不存在被頁面拿來當萬能代理的風險。
     * 失敗（離線／超時／非 200）一律回 null，交還 WebView 自己處理，
     * 頁面那側本來就有降級路徑。
     */
    private fun proxyIfNeeded(url: String): WebResourceResponse? {
        var hit = false
        for (p in PROXY_PREFIXES) {
            if (url.startsWith(p)) { hit = true; break }
        }
        if (!hit) return null

        var conn: java.net.HttpURLConnection? = null
        return try {
            conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", "application/json,*/*")

            val code = conn.responseCode
            if (code != 200) {
                null
            } else {
                // 一定要整段讀完：唔讀完就 disconnect 會令連線池卡住下一個請求
                val bytes = conn.inputStream.readBytes()
                WebResourceResponse(
                    "application/json",
                    "utf-8",
                    java.io.ByteArrayInputStream(bytes)
                )
            }
        } catch (e: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (e: Exception) { /* 已斷 */ }
        }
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
        fun api(): Int = 2

        /**
         * 線上更新：頁面確認要更新後呼叫。
         * 回傳字串給 JS，讓頁面決定顯示什麼：
         *   OK        = 已排入下載，完成後會自動拉起安裝器
         *   NEED_PERM = Android 8+ 未允許安裝未知應用，已跳去設定頁
         *   NOURL     = 沒有可用下載網址
         *   FAIL      = DownloadManager 出錯
         */
        @JavascriptInterface
        fun update(url: String): String {
            if (url.isEmpty() || !url.startsWith("https://")) return "NOURL"

            // Android 8.0 起，每個 App 要另外允許「安裝未知應用」
            if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (e: Exception) {
                    // 個別 ROM 冇呢個設定頁，仍然讓用戶手動去開
                }
                return "NEED_PERM"
            }

            return try {
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dlManager = dm

                // 同一個下載仍在跑：唔重複排（兩個請求爭同一個檔會一齊失敗）
                if (dlId > 0 && !dlInstalled && downloadStatus(dlId) == DownloadManager.STATUS_RUNNING) {
                    registerDlReceiver()
                    return "OK"
                }
                // 舊的下載已結束（成功／失敗）：先清走，免得新檔案寫唔入
                if (dlId > 0) {
                    try { dm.remove(dlId) } catch (e: Exception) { /* 已不存在 */ }
                    dlId = -1L
                }

                val req = DownloadManager.Request(Uri.parse(url)).apply {
                    setTitle("HK Weather TV")
                    setDescription("更新 APK")
                    setMimeType("application/vnd.android.package-archive")
                    setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                    // App 私有外部目錄：API 19 起唔需要儲存權限
                    setDestinationInExternalFilesDir(
                        this@MainActivity,
                        Environment.DIRECTORY_DOWNLOADS,
                        "HKWeatherTV-update.apk"
                    )
                }
                dlId = dm.enqueue(req)
                dlInstalled = false
                prefs().edit().putLong(KEY_DL, dlId).putBoolean(KEY_DL_DONE, false).apply()
                registerDlReceiver()
                "OK"
            } catch (e: Exception) {
                "FAIL"
            }
        }
    }

    /** 查某個下載的狀態；取唔到就回 -1（App 重啟後 dlManager 為空，這裡自己再取一次） */
    private fun downloadStatus(id: Long): Int {
        if (id <= 0) return -1
        val dm = dlManager
            ?: (getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager)
            ?: return -1
        val c = try {
            dm.query(DownloadManager.Query().setFilterById(id))
        } catch (e: Exception) {
            return -1
        } ?: return -1
        return try {
            if (c.moveToFirst()) c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS)) else -1
        } catch (e: Exception) {
            -1
        } finally {
            c.close()
        }
    }

    /** 下載完成就去拉起系統安裝器（只認自己排的那個 id） */
    private fun registerDlReceiver() {
        if (dlReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != dlId) return
                // 斷網、空間不足都會發同一個廣播；唔查狀態就會永遠卡住「下載中」
                if (downloadStatus(id) == DownloadManager.STATUS_SUCCESSFUL) {
                    installDownloaded()
                } else {
                    send("UPD_FAIL")
                }
            }
        }
        try {
            registerReceiver(r, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
            dlReceiver = r
        } catch (e: Exception) {
            // 註冊失敗：用戶仍可從通知欄點已完成的下載
        }
    }

    private fun installDownloaded() {
        if (dlInstalled) return
        val dm = (getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager) ?: return
        dlManager = dm
        val uri: Uri = try {
            dm.getUriForDownloadedFile(dlId) ?: run { send("UPD_FAIL"); return }
        } catch (e: Exception) {
            send("UPD_FAIL")
            return
        }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            dlInstalled = true
            prefs().edit().putBoolean(KEY_DL_DONE, true).apply()
        } catch (e: Exception) {
            // 拉唔起安裝器（後台限制／無 Activity／用戶已拒絕）：交頁面顯示提示
            send("UPD_FAIL")
        }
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
        // Android 10 起 App 在後台不能 startActivity：更新下載完成那一刻若已切走，
        // 安裝器會拉唔起，回到前台補拉一次
        if (dlId > 0 && !dlInstalled && downloadStatus(dlId) == DownloadManager.STATUS_SUCCESSFUL) {
            installDownloaded()
        }
    }

    override fun onDestroy() {
        try {
            dlReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
            // 未註冊／已註銷
        }
        dlReceiver = null
        web.loadUrl("about:blank")
        web.destroy()
        super.onDestroy()
    }
}

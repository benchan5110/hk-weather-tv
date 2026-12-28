# HK Weather TV

[![no-java-guard](https://github.com/benchan5110/hk-weather-tv/actions/workflows/no-java.yml/badge.svg)](https://github.com/benchan5110/hk-weather-tv/actions/workflows/no-java.yml)
[![gradle-build](https://github.com/benchan5110/hk-weather-tv/actions/workflows/gradle-build.yml/badge.svg)](https://github.com/benchan5110/hk-weather-tv/actions/workflows/gradle-build.yml)

香港天文台電視天氣 —— 給 Android TV / 電視盒子的大屏天氣板。

單檔 HTML + 極簡 WebView 外殼，最低跑到 Android 5.0，全部界面只用遙控器方向鍵操作，不需要滑鼠、不需要觸控。

## 下載

**[HKWeatherTV-v2.3-kotlin.apk](https://github.com/benchan5110/hk-weather-tv/releases/latest)** — 682,170 bytes，普通側載安裝，不需要 ADB、不需要 root、不需要開發者選項。

- SHA-256：`957F2A61F17DA6740F763812F8BA8A4691D3CA0A57D885AC7A5BD1FDE2086B69`
- 簽名憑證 SHA-256：`FAD054BEEF0D6F55993F6F29202E2839AB0C47A488A92665619E85425AA5F71F`

v2.3 與 v1.4–v2.2 同一把簽名，可直接覆蓋安裝；裝了 v1.8 之後，以後的版本可以在電視上自己更新（見下節）。

想自己改界面就不用裝這個 APK，直接改 `web/index.html` 再按下節編譯。

## 在電視上更新

裝了 v1.8 之後，不用再逐次拿新 APK：

**MENU → 設定 → （第一行）立即更新 → OK**

- 設定第一行平時寫「檢查更新」；查到有新版本就變成橙色「立即更新」，副標寫清 `v2.3 → v2.4` 與檔案大小
- 按 OK 之後交給系統下載器（通知欄有進度），下載完自動拉起安裝器；選區與設定保留
- Android 8.0 起要另外允許「安裝未知應用」，第一次按會直接跳去該設定頁，允許後返回再按一次
- 啟動時會靜默查一次（6 小時快取，唔會不停問 GitHub）；查到有新版只在右下角出一個橙色膠囊提示，**不會自己彈窗蓋住天氣**
- v2.1 起設定面板共六行：更新、重新整理天氣資料、地區、**自動輪播**、**資料狀態**、關閉

下載失敗或安裝器拉不起來時，footer 膠囊會寫「更新失敗 · 可手動下載」，仍可從 Release 頁手動下載。

## 為什麼做這個

電視上的天氣 App 大多是手機版直接搬過去：字太細、按鈕太細、要用遙控器去點一個 20px 的目標，舊機的 WebView 又常常跑不動現代寫法。

這個項目把整個版面按 1920×1080 重排（`rem` 以 `100vw/120` 等比縮放、overscan 安全區 4.4vw），然後把 JavaScript 全部壓到 ES5 —— 因為舊電視的 WebView 版本可能停在 Chrome 30–50 之間，`Promise.allSettled`、`AbortController`、CSS `grid`、`gap`、`clamp()` 這些全部不能用。

## 功能

- **27 個天文台觀測站**，左右鍵逐個切換，長按連發
- **站按地理順序排**：港島 → 九龍 → 新界東 → 新界西 → 離島。天文台原本的陣列是亂序的，照它跳會「香港公園 → 京士柏 → 流浮山 → 大埔」，按幾下完全冇方向感；現在底部條、地區面板、◀ ▶ 三條路都用同一條路線
- **地區面板每格標分區**：寫實際 18 區名（石崗→元朗、打鼓嶺→北區），副標顯示 `7 / 27` 讓你知行到邊
- **IP 自動定位**：開機即判斷你大概在哪一區，懶得選就唔用揀；也可以手動揀區並記住
- **5 天 / 9 天預報卡**，再按一次變成**九日溫度走勢圖**（最高／最低雙線 + 溫差漸變帶），再按一次是**今日天文**，再按一次是**逐小時預報**
- **今日最高／最低**（v2.1）：大字溫度旁邊直接寫「今日 14°–21°」，取九日預報第一日，零額外請求
- **逐小時預報**（v2.1）：未來 24 小時排成 8 列 × 3 行格，每格寫鐘點、溫度、濕度、風向風速，底色按溫度由藍（凍）漸變到橙（暖），遠睇一眼見到幾點最凍；頂部標明今日天氣圖示、降雨機會與所屬格點範圍
- **資料狀態**（v2.1）：設定第五行，逐支列出 12 路接口最近一次是「正常／失敗／未查」與時刻，電視上出事唔再只見到「--」而唔知邊支死
- **今日天文**（v2.0）：日出／日中／日落連日照時長、月出／月中／月落、四個能見度站（中環、赤鱲角、西灣河、橫瀾島）、過去一小時閃電次數（雲對地／雲間＋分區），以及特別天氣提示
- **自動輪播**（v2.0，Kiosk）：設定第四行開啟後，每 20 秒自動換一個視圖（5 天 → 9 天 → 走勢圖 → 今日天文 → 逐小時），開著設定／地區／更新／資料狀態浮層時會暫停，掛牆或店舖長期顯示用
- **雨量**：跟住選中觀測站所屬分區（天文台 18 區制），顯示 mm
- **溫度升降**：同上一筆讀數比，顯示 `↑2°` / `↓1°` / `→`；換站後不比較，避免誤讀
- **AQHI 空氣質素**：按觀測站對照最近的環保署監測站，數字帶顏色等級
- **天氣警告自動展開全文**：有警告就顯示摘要條，下方直接展開官方全文
- **日夜自動配色**（18:00–06:00 轉夜間色調）、**閒置 3 分鐘壓暗**防烙印
- **設定面板**（MENU）：檢查更新／立即更新、重新整理資料、切地區、自動輪播、資料狀態、關閉
- 10 分鐘自動更新，網絡失敗會指數退避重試

## 操作

| 按鍵 | 作用 |
| --- | --- |
| ◀ ▶ | 上一個 / 下一個觀測站（長按連發） |
| ▲ ▼ | 五檔循環：5 天 → 9 天 → 九日走勢圖 → 今日天文 → 逐小時。右下角一直顯示你現在在哪一檔（`預報 5 天` / `預報 9 天` / `溫度走勢` / `今日天文` / `逐小時`），後三檔時左下提示會寫明「BACK 回 5 天」 |
| OK | 開啟地區選擇面板（面板內：方向鍵移動、OK 選定、BACK 取消） |
| BACK | 面板／設定／資料狀態開著＝關掉它；9 天／走勢圖／天文／逐小時＝一鍵退回 5 天；已在 5 天＝退出 App |
| MENU | 開啟設定面板（檢查更新／重新整理／地區／自動輪播／資料狀態／關閉） |
| PageUp / PageDown | 一次跳 6 站（只限遙控器或飛鼠本身有這兩個鍵；面板內則是翻一頁 6 格） |

## 兼容性

- 最低 **Android 5.0（API 21）**，測試目標 Android 10（API 29/30），理論上到 14 都可用
- JavaScript 全程 ES5：`var` / `function` / XHR + 手寫超時 / 手寫 `settleAll()` 取代 `Promise.allSettled`
- CSS 全程 flex + `-webkit-` 前綴，用相鄰兄弟 `margin` 模擬 `gap`，不用 `grid`
- 最低只用到 `Activity` + `WebView` 這批從 Android 5 到 14 都沒變過的 API

### 逐小時預報為什麼要外殼配合（v2.1）

天文台的 OCF 格點主機 `maps.weather.gov.hk` 回 200，但**不發 `Access-Control-Allow-Origin`**。頁面 origin 是 `http://localhost/`，所以 WebView 內的 XHR 一定被同源策略擋住 —— 這不是可以靠改 HTML 繞過的。

做法是外殼覆寫 `shouldInterceptRequest`（API 11 的舊簽名與 API 21 的新簽名兩個都要覆寫），只對白名單前綴用 `HttpURLConnection` 取回 bytes 再交給 WebView。白名單外的一律返回 `null` 走正常網絡，所以這個代理不是通用通道，也不改任何其他請求。

v2.3 起白名單有兩條，條件完全一樣（HTTPS、GET、固定 UA、逾時 8 秒、非 200 回 `null` 走降級）：

- `https://maps.weather.gov.hk/ocf/dat/` — 天文台 OCF 格點，供逐小時主值
- `https://api.open-meteo.com/v1/` — 逐小時補充（體感、陣風、雲量、雨%）。這台**同樣不發 CORS 標頭**（實測只有 `X-RateLimit-Limit`），所以走同一條代理

兩個直接後果要講清：

- **用 PC 瀏覽器直接打開 `web/index.html`**，逐小時頁會顯示「暫無逐小時預報（格點資料未回應，主畫面不受影響）」。這是預期行為，不是壞了；只有裝 APK 或自己包一層代理才有數字。
- 格點解析度是 0.1°×0.1°（約 11 公里），所以港島九龍 11 個站共用同一個格點，數值會一樣。這是天文台 OCF 本身的粒度，不是抓錯站。

### 資料狀態頁怎麼讀

設定第五行「資料狀態」列出 13 路接口：即時天氣、天氣概況、九天預報、警告摘要、警告全文、AQHI、日出日落、月出月落、能見度、閃電、特別天氣提示、逐小時、逐小時補充（Open-Meteo）。每行寫「正常／失敗／未查」+ 最近一次結果時刻。

逐小時與逐小時補充這兩支要有結果，前提是外殼代理正常（即 APK 內執行）；在 PC 瀏覽器上它們會一直顯示「失敗」，屬預期。逐小時補充失敗時，逐小時格只是收起第三行（體感／雨%），OCF 主值照樣顯示。

## 資料來源

| 資料 | 端點 |
| --- | --- |
| 即時天氣、雨量、警告摘要 | `data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=rhrread` |
| 天氣概況 | 同上 `dataType=flw` |
| 九日預報 | 同上 `dataType=fnd` |
| 警告一覽 | 同上 `dataType=warnsum` |
| 警告全文 | 同上 `dataType=warningInfo` |
| 特別天氣提示 | 同上 `dataType=swt` |
| 日出／日中／日落 | `data.weather.gov.hk/weatherAPI/opendata/opendata.php?dataType=SRS&year=&month=` |
| 月出／月中／月落 | 同上 `dataType=MRS&year=&month=` |
| 能見度（4 站） | 同上 `dataType=LTMV` |
| 閃電次數 | 同上 `dataType=LHL` |
| 逐小時預報（24 小時） | `maps.weather.gov.hk/ocf/dat/G{1–240}.xml`（天文台 OCF 格點；此主機不發 CORS 標頭，由外殼反向代理取回，見下節） |
| 逐小時補充（體感、陣風、雲量、雨%） | `api.open-meteo.com/v1/forecast?latitude=&longitude=（取自 OCF 回包的格點中心）&timezone=Asia/Hong_Kong`（同樣不發 CORS，走同一條代理；30 分鐘快取） |
| 空氣質素 | `dashboard.data.gov.hk/api/aqhi-individual?format=json` |
| 天氣圖示 | `www.hko.gov.hk/images/HKOWxIconOutline/` |
| IP 定位 | `ipwho.is` → `ipapi.co` → `freeipapi.com`（只用 IP 判斷城市） |
| 版本查詢 | `api.github.com`（只讀本項目 Latest Release 的 tag 與 APK 直鏈；未登入 60 次／小時／IP，本程式 6 小時才問一次） |

以上資料來自香港天文台及政府資料一線通（data.gov.hk）的公開數據。本項目與香港天文台無隸屬關係。

## 隱私

- **純唯讀**：0 個 POST、0 個上傳端點
- **不讀 GPS**、不讀電訊商、不讀裝置識別碼
- IP 定位只把 IP 交給上述公開服務換取「大概城市／座標」，用不到時可完全手動揀區
- 反向代理只認白名單前綴（v2.3 起兩條：`https://maps.weather.gov.hk/ocf/dat/` 與 `https://api.open-meteo.com/v1/`），都是對外公開的氣象主機、都是 GET、UA 固定寫 `HKWeatherTV-TV/Android <版本>`（v2.2 起版本號由 Gradle 的 `BuildConfig` 帶入），不帶任何識別資訊，也不接受頁面傳入任意網址；Open-Meteo 收到的只有一個香港格點坐標（由 OCF 回包提供），不是用戶位置
- Android 權限只有 `INTERNET`、`ACCESS_NETWORK_STATE`，以及 v1.8 起為安裝更新而加的 `REQUEST_INSTALL_PACKAGES`（Android 8+ 才用到，低版本系統忽略）
- 外殼 dex 內只有一個外部地址：`http://localhost/`（本地 assets 映射，不出網）；無 IP 直連、無簡訊／通話／定位／通訊錄 API

`android/app/src/main/res/xml/network_security_config.xml` 把所有明文 HTTP 封鎖，只放行 `localhost` / `127.0.0.1`。這個設定從 API 24 起生效；Manifest 的 `usesCleartextTraffic` 只是留給 API 21–23 的兜底，實際上所有資料端點都是 HTTPS，落不到明文那條路。

## 截圖

主介面：左邊即時溫度、濕度、紫外線、AQHI、雨量與官方天氣描述，右邊 5 天預報，底部分區條（已按地理順序）。右下角藍色膠囊就是當前視圖。

![](docs/screenshot-home.png)

地區面板：每格寫站名 + 溫度 + 所屬分區，按地理分組排列，一組一段。

![](docs/screenshot-picker.png)

九日溫度走勢圖：橙線最高溫、藍線最低溫，中間漸變帶顯示每日溫差。此時右下膠囊轉橙色，左下提示寫明「BACK 回 5 天」。

![](docs/screenshot-chart.png)

設定面板（MENU）：第一行「立即更新」在查到新版本時轉橙色，副標寫清版本差與下載大小；下面是重新整理、地區、自動輪播、資料狀態、關閉。

![](docs/screenshot-settings.png)

今日天文（v2.0，再按一次 ▲▼ 越過走勢圖）：左邊仍是即時讀數，右邊 2×2 四卡 —— 日出日落（含日照時長）、月出月落、能見度四站、閃電與特別天氣提示。

![](docs/screenshot-almanac.png)

逐小時（v2.1，再按一次 ▲▼）：未來 24 小時 8 列 × 3 行，每格鐘點、溫度、濕度、風向風速；底色按溫度由藍漸變到橙，愈橙愈暖。頂部一行寫今日天氣圖示、降雨機會、所屬格點範圍。

![](docs/screenshot-hourly.png)

以上全部是 1920×1080 原生截圖（Chrome headless，`--window-size=1920,1080`），不是縮圖再放大。

## 目錄結構

```
web/index.html                                 整個 App（單檔，所有邏輯都在這）
android/app/src/main/kotlin/.../MainActivity.kt  Kotlin 外殼（全屏、載入 assets、轉發按鍵）
android/app/src/main/AndroidManifest.xml
android/app/src/main/res/                      圖示、banner、字串、network_security_config
android/app/build.gradle.kts                   模組配置：版本號、簽名、assets 指向 web/
build.gradle.kts / settings.gradle.kts         插件版本與模組位置（:app → android/app）
gradle.properties
gradlew / gradlew.bat / gradle/wrapper/        固定用 Gradle 7.6.4
local.properties                               SDK 路徑與 keystore 路徑／密碼（不入版本庫）
android/build.ps1                              v2.2 前的舊建置腳本，保留作回退
docs/                                          截圖
```

版本號只在 `android/app/build.gradle.kts` 的 `APP_VERSION_CODE` / `APP_VERSION_NAME` 與 `web/index.html` 的 `var VER` 兩處；前者管 APK，後者管界面顯示與更新比對。

改介面、加功能、改 API 全部只需要改 `web/index.html`；外殼寫好之後不用碰。

## 代碼組織

倉庫自第一個提交起就只有 Kotlin 外殼，沒有一個 `.java` 檔：

| 位置 | 職責 |
| --- | --- |
| `web/index.html` | 界面、刷新排程、快取、IP 定位、按鍵語意 —— 全部業務邏輯 |
| `android/.../MainActivity.kt` | 全屏、載入 asset、把遙控器按鍵轉成 `window.__tv()` 調用、BACK 分層轉發、v2.1 起加白名單反向代理（v2.3 起兩條前綴：OCF + Open-Meteo） |

外殼能碰到的東西就三處：`WebSettings`、`addJavascriptInterface`、`onKeyDown`。所以它不需要用兩套語言寫，也不值得維護兩份要同步的按鍵邏輯。早期 v1.3 的 Java 版（`MainActivity.java`）只留在本地作回退參考，沒有進倉庫，也不會再跟隨功能更新。

後續改動按這個分界放：

- **改版面、加資料欄位、調互動** → 只改 `web/index.html`
- **要碰系統層**（新按鍵、開機自啟、網路狀態回調、多視窗） → 加在 `MainActivity.kt`

兩邊都不新增 Java。

這條規矩不是靠自覺守：`.github/workflows/no-java.yml` 會在每次 push / PR 時檢查，倉庫一旦出現任何 `.java` 檔，或建置腳本出現 `javac`，CI 直接紅燈。上面那個 badge 就是它的狀態。第二個 badge `gradle-build` 每次 push 都用 JDK 17 從零編一次（未簽名），確保 clone 落嚟就編得出。

## 自己編譯

v2.2 起用 Kotlin + Gradle（AGP 7.4.2 / Gradle 7.6.4 / Kotlin 1.9.24），唔再需要手動叫 `aapt2`、`kotlinc`、`d8`。

需要：

- **JDK 17**（Temurin 即可）
- **Android SDK**：`platforms/android-30`、`build-tools/30.0.3`（AGP 7.4 可以直接用 android-30，不必裝 33／34）

在倉庫根目錄建一個 `local.properties`（已在 `.gitignore`，不會入庫）：

```properties
sdk.dir=C\:\\Android\\sdk
hkweather.keystore=C\:\\path\\to\\hko.keystore
hkweather.kspass=你的store密碼
hkweather.alias=你的alias
```

然後：

```powershell
./gradlew assembleRelease
```

產物在 `android/app/build/outputs/apk/release/HKWeatherTV-v2.3-release.apk`。

- `web/index.html` 直接當 `assets/index.html`（`sourceSets` 指向 `../../web`），**不用複製**，改完 HTML 直接重編就得
- `local.properties` 沒寫 keystore 時仍可編（出未簽名 APK），只是裝不上機；GitHub Actions 就是這樣做「能不能編」的檢查
- `android/build.ps1` 保留作回退：舊的 aapt2 + kotlinc + d8 手寫流程，行為與 Gradle 版等價（同一套 SDK、同一把 keystore、同樣 minSdk 21 / targetSdk 30 / JVM target 1.8）

**不要把 `*.keystore` 或 `local.properties` 上傳到倉庫**（`.gitignore` 已排除）。

編譯時若見到幾行 `e: ... kotlin-stdlib ... metadata is 1.9.0, expected version is 1.7.1`，那是 AGP 7.4 內建的 R8 讀不懂 Kotlin 1.9 的 metadata 版本，屬提示而非錯誤，不影響 dex 與 APK。

## 已知限制

- 這是 WebView 方案，不是 Jetpack Compose 原生介面；首次啟動時間取決於電視的 WebView 冷啟動速度
- 部分廠商 ROM（尤其國產盒子）可能改動 WebView 行為；外殼已備 `file:///android_asset/index.html` 回退路徑
- 只在天文台有資料的觀測站範圍內有意義（香港）
- **PageUp / PageDown 是否可用取決於遙控器**：多數電視遙控沒有這兩個鍵，方向鍵逐格走仍然是主要方式（已按地理順序，順路按即可）
- **濕度只有香港天文台一站、紫外線只有京士柏一站** —— 這是天文台本身的發佈方式，不是漏做。切到其他區時這兩個數字不會跟住變，所以界面在她們旁邊標了「天文台站」「京士柏」，避免被當成當前區的讀數
- 雨量是 18 個行政分區的最高值，一個分區可覆蓋幾個觀測站（例如荃灣可觀與荃灣城門谷同屬荃灣）
- 未在全部電視型號上實機驗證
- **更新模塊的下載／安裝一步未經電視實機驗證**：不同 ROM（國產盒子、Google TV、TCL／創維）拉起系統安裝器的行為可能有差異。拉不起來的話，通知欄仍有那條下載可點，或直接從 Release 頁手動下載
- **Android 10 起 App 在後台不能自行開新 Activity**：下載完成那一刻若 App 已被切走，安裝器會靜默失敗；外殼已記住下載 id，回到 App（或重開）會補拉一次
- GitHub 未登入 API 上限 60 次／小時／IP，同一網絡多人同時開才可能撞到；撞到時只是不顯示更新提示，天氣照常

## 版本

- **v2.3** — **逐小時視圖補齊缺的欄位**。OCF 原始回包（`HourlyWeatherForecast` 219 筆）只有溫度／濕度／風向／風速四個值，沒有逐小時降雨機會、體感、陣風、雲量、氣壓 —— 頁頂那句「降雨機會 30%」其實來自同檔的日預報欄位。今次保留 OCF 做**主值**（溫度、濕度、風向風速），另向 **Open-Meteo**（`api.open-meteo.com/v1/forecast`）補**體感溫度、陣風、雲量、逐小時雨%**，兩邊用同一個小時鍵對齊：每格由兩行變三行（`濕 70%　雲 40%` / `東 10　陣 18` / `體感 13°　雨 10%`），頂部來源尾加「補充 Open-Meteo」。坐標直接用 OCF 回包自帶的 `Latitude`／`Longitude`（格點中心），**不另存坐標表、不涉用戶位置**；OM 結果 30 分鐘快取、按格點分開存，換站若格點未變不重拉。Open-Meteo **同樣不發 CORS 標頭**，白名單由一條擴為兩條（外殼代理行為不變）。OM 失敗時第三行自動收起（`display:none`，不留空行），OCF 主值照常，資料狀態頁由 12 路增至 13 路。順手把格內字級由溫度 `2.06rem`／細字 `.98rem` 調到 `1.86rem`／`.88rem` 並補 `line-height`，令三行在 40vh 格高內不裁切、行距不黏。
- **v2.2** — **建置鏈遷移到 Kotlin + Gradle**（AGP 7.4.2 / Gradle 7.6.4 / Kotlin 1.9.24），取代原本手寫的 `build.ps1`（aapt2 + kotlinc + d8）。功能與界面與 v2.1 一致，驗收三條：**裝得到、跑得起、簽名指紋與 v2.1 完全相同**（`FAD054BE…5F71F`），可覆蓋安裝。版本號由 `defaultConfig` 提供（`versionCode 11` / `versionName 2.2`），Manifest 不再寫 `package`／`versionCode`／`versionName`／`uses-sdk`，只用 `namespace`；`web/index.html` 直接當 assets，改 HTML 不用再手動複製。keystore 路徑與密碼改由 `local.properties` 提供（不入版本庫），同時開 v1 + v2 簽名。編譯參數刻意與舊腳本等價（`compileSdk 30` / `minSdk 21` / `targetSdk 30` / `build-tools 30.0.3` / JVM target 1.8），另關掉 `ExpiredTargetSdkVersion` 這條 lint（側載 APK，不上 Play，targetSdk 30 是為保住舊 WebView 行為）。附帶好處：外殼 UA 由寫死的 `HKWeatherTV-TV/Android` 改為帶版本號（`BuildConfig.VERSION_NAME`），排查時一眼看得出邊個版本在拉資料。CI 加一條 `gradle-build`：每次 push 用 JDK 17 + Gradle wrapper 從零編一次，出錯即紅燈。
- **v2.1** — 新增**第五視圖「逐小時」**：取天文台 OCF 格點（`maps.weather.gov.hk/ocf/dat/`）的未來 24 小時，每格鐘點／溫度／濕度／風向風速，底色按溫度由藍漸變到橙；27 個觀測站各自映射到所屬 0.1° 格點（市區 11 站同屬 G153），同格點換站不重複發請求。因為該主機不發 CORS 標頭，外殼加**白名單反向代理**（`shouldInterceptRequest` 新舊兩個重載，只認一個前綴，GET + 固定 UA，逾時 8 秒，非 200 回 `null` 走降級）。主頁大字溫度旁加**今日最低–最高**（取九日預報第一日，零額外請求）。設定加**第六行「資料狀態」**：逐支列出 12 路接口的「正常／失敗／未查」與時刻。▲▼ 由四檔擴為五檔；後三檔的左下提示由「返回預報」改寫成「BACK 回 5 天」（五檔循環後 ▲▼ 唔再係「返回」語意，寫清楚免盲按）。修好一個既有問題：設定面板開著時按 BACK，在 5 天模式下會直接退出 App（模態狀態未回報原生），現已一併納入 `setPicker` 回報。
- **v2.0** — 新增**今日天文**第四個視圖與三組天文台公開數據接口：日出／日中／日落（`SRS`，附日照時長）、月出／月中／月落（`MRS`）、能見度四站（`LTMV`）、過去一小時閃電次數（`LHL`，含分區明細），再加上既有的**特別天氣提示**（`swt`）；▲▼ 由三檔擴為四檔循環，footer 膠囊加 `今日天文`。設定面板加**自動輪播（Kiosk）**：每 20 秒換一個視圖，開著浮層或 App 在背景時暫停，記在 localStorage。請求數由 5/6 支增至 10 支，全部失敗可降級（天文頁顯示「暫無資料」而主頁照常）
- **v1.8** — App 內**線上更新**：MENU → 設定 → 立即更新，交系統下載器下載新 APK 並拉起安裝器（外殼用 `DownloadManager` + `content://` URI，不需要 FileProvider、不需要儲存權限）。新增**設定面板**（檢查更新／立即更新、重新整理資料、地區、關閉），MENU 由「立即刷新」改為設定入口；更新查詢 6 小時快取、失敗靜默、只在 footer 出橙色膠囊而不自動彈窗；外殼補三個實機坑：下載失敗不再永卡「下載中」、Android 10 後台限制靠 `onResume` 補拉安裝器、連按兩次不會搶同一個檔案。地區面板最尾的更新格取消（入口統一收進設定）
- **v1.6** — 按鍵與介面重做：27 站改按**地理順序**（港島→九龍→新界東→新界西→離島，底部條／面板／◀▶ 三處一致）；地區面板每格加**分區小字**與 `N / 27` 位置指示；右下角新增**視圖膠囊**顯示 5 天／9 天／溫度走勢，走勢圖時左下提示變「返回預報」；支援 **PageUp / PageDown 一次跳 6 站**（外殼已轉發，避免 WebView 吞鍵）
- **v1.5** — 新增**雨量**（跟選中區所屬分區）與**溫度升降箭頭**；濕度／紫外線加上來源標注；修好三個 bug：連線全斷時 footer 永久停在「更新中…」、快取恢復後 footer 用錯時間（拿了快取寫入時間冒充資料時間）、footer 版本號殘留在 v1.3；快取 key 升到 `hko_tv_v4`
- **v1.4** — 外殼由 Java 改寫為 Kotlin（行為完全等價，HTML 零改動）
- **v1.3** — 修走勢圖在 flex 欄內被壓成 0 高度、由 9 天轉入走勢圖標題殘留、首末點數值與刻度疊字；新增溫差漸變帶、圖例自適應、視窗變化重繪、BACK 分層退出
- **v1.2** — 九日溫度走勢圖、AQHI 空氣質素、警告全文展開
- **v1.1** — 修 6 個刷新／快取 bug，加日夜自動模式與閒置壓暗
- **v1.0** — 首版

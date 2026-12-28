import java.util.Properties

// v2.2：Gradle 版建置腳本，取代原本手寫的 android/build.ps1
//
// 刻意保持與舊腳本完全等價：
//   compileSdk 30 / minSdk 21 / targetSdk 30 / build-tools 30.0.3 / JVM target 1.8
//   assets 直接指向 web/（不再複製一次）
//   release 用同一把 keystore、同時開 v1 + v2 簽名（舊腳本就是這樣簽）
//
// keystore 路徑與密碼不入 git，全部經 local.properties 提供。

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ---- 從 local.properties 讀簽名資訊（不入版本庫）----
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun prop(key: String, fallback: String = ""): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: fallback)

// 版本號只在這一行改
val APP_VERSION_CODE = 12
val APP_VERSION_NAME = "2.3"

android {
    namespace = "com.hkweather.tv"
    compileSdk = 30
    buildToolsVersion = "30.0.3"

    defaultConfig {
        applicationId = "com.hkweather.tv"
        minSdk = 21
        targetSdk = 30
        // v2.1 = 10 / 2.1，所以 v2.2 接 11 / 2.2
        versionCode = APP_VERSION_CODE
        versionName = APP_VERSION_NAME
    }

    // web/index.html 直接當 assets/index.html，省掉一次複製
    sourceSets["main"].assets.srcDirs("../../web")

    signingConfigs {
        val ks = prop("hkweather.keystore")
        val ksFile = if (ks.isNotEmpty()) file(ks) else null
        if (ksFile != null && ksFile.exists()) {
            create("release") {
                storeFile = ksFile
                storePassword = prop("hkweather.kspass", "hkweather")
                keyAlias = prop("hkweather.alias", "hkweather")
                keyPassword = prop("hkweather.kspass", "hkweather")
                // 與舊腳本一致：v1 + v2 都簽，舊機同新機都認
                enableV1Signing = true
                enableV2Signing = true
            }
        }
        // 冇 local.properties（例如 GitHub Actions）就唔建 signingConfig，
        // release 會出未簽名 APK，只作「能不能編譯」的檢查用
    }

    buildTypes {
        release {
            isMinifyEnabled = false      // 外殼冇混淆價值，混淆只會令 stack trace 難讀
            isZipAlignEnabled = true
            if (signingConfigs.findByName("release") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            // 產物命名
            setProperty("archivesBaseName", "HKWeatherTV-v$APP_VERSION_NAME")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    // 舊腳本用 aapt2 link 時沒有額外 flag，這裡也不加多餘的東西
    buildFeatures {
        buildConfig = true            // v2.2 起外殼可以用 BuildConfig.VERSION_NAME 做 UA
    }

    lint {
        // targetSdk 30 是刻意的：與 v1.4～v2.1 完全一致，保住舊 WebView（Chrome 37–49）行為不變。
        // 本 App 是側載到電視盒／電視的 APK，唔經 Google Play，所以 Play 的 targetSdk 要求不適用。
        disable += "ExpiredTargetSdkVersion"
        // 其餘 lint 問題照樣令 release 建置失敗，不整體放行
        abortOnError = true
    }

    // 注意：apksigner verify 會提示
    //   META-INF/com/android/build/gradle/app-metadata.properties not protected by signature
    // 這是 AGP 打包時必然寫入的元資料檔（56 B，只有 versionCode/versionName），並非簽名被破壞，
    // 所有用 AGP 出的 APK 都有此提示；用 packagingOptions 排除亦不生效（該檔由 packageRelease 直寫），故不理會。
}

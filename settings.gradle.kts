// v2.2：建置鏈由手寫 build.ps1（aapt2 + kotlinc + d8）改為 Gradle + AGP
//
// 為什麼選這組版本：
//   Gradle 7.6.4 + AGP 7.4.2 + Kotlin 1.9.24
//   - AGP 7.4 可以 compileSdk 30，直接重用現有的 platforms/android-30 與 build-tools/30.0.3，
//     不需要額外下載 platform-33/34
//   - AGP 7.x 仍然接受 manifest 的 package 屬性（v2.2 已改為 namespace）
//   - Kotlin 1.9.24 與原本 kotlinc 版本一致，編出來的位元碼行為不變
//   - AGP 8.x 要求 JDK 17 + compileSdk 33/34，留待日後真要升 SDK 才做

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "hk-weather-tv"

// App 模組放在 android/app（沿用原有目錄，不搬檔）
include(":app")
project(":app").projectDir = file("android/app")

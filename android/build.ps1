param(
    [string]$SdkRoot  = $env:ANDROID_SDK_ROOT,
    [string]$JdkHome  = $env:JAVA_HOME,
    [string]$Kotlinc  = "kotlinc",
    [string]$BuildTools = "30.0.3",
    [string]$Platform = "android-30",
    [string]$Keystore = "",
    [string]$KsPass   = "hkweather",
    [string]$KsAlias  = "hkweather",
    [string]$VerName  = "1.4"
)

$ErrorActionPreference = "Continue"
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = Split-Path -Parent $here
$app  = Join-Path $here "app\src\main"
$out  = Join-Path $here "out"

if (-not $SdkRoot) { Write-Host "缺少 ANDROID_SDK_ROOT（Android SDK 根目錄）"; exit 1 }
if (-not $JdkHome) { Write-Host "缺少 JAVA_HOME（JDK 17 根目錄）"; exit 1 }

$bt   = Join-Path $SdkRoot "build-tools\$BuildTools"
$plat = Join-Path $SdkRoot "platforms\$Platform\android.jar"
foreach ($p in @($bt, $plat)) {
    if (-not (Test-Path -LiteralPath $p)) { Write-Host "找不到：$p"; exit 1 }
}

$env:JAVA_HOME = $JdkHome
$env:PATH = "$JdkHome\bin;$env:PATH"

# Kotlin stdlib 位置：bin/kotlinc.bat 的同層 ../lib
$ktLib = $null
$ktPath = (Get-Command $Kotlinc -ErrorAction SilentlyContinue)
if ($ktPath) {
    $ktBin = Split-Path -Parent $ktPath.Source
    $cand = Join-Path (Split-Path -Parent $ktBin) "lib\kotlin-stdlib.jar"
    if (Test-Path -LiteralPath $cand) { $ktLib = $cand }
}
if (-not $ktLib) { Write-Host "找不到 kotlin-stdlib.jar，請用 -Kotlinc 指定 kotlinc.bat 路徑"; exit 1 }

Remove-Item -LiteralPath $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $out, "$out\classes", "$out\dex", "$out\assets" | Out-Null

Write-Host "=== 1) 準備 assets ==="
Copy-Item -LiteralPath "$repo\web\index.html" -Destination "$out\assets\index.html" -Force
Write-Host ("index.html = " + (Get-Item "$out\assets\index.html").Length + " bytes")

Write-Host "`n=== 2) aapt2 compile ==="
& "$bt\aapt2.exe" compile --dir "$app\res" -o "$out\res.zip"
if ($LASTEXITCODE -ne 0) { Write-Host "aapt2 compile 失敗"; exit 1 }

Write-Host "`n=== 3) aapt2 link ==="
& "$bt\aapt2.exe" link -o "$out\base.apk" -I $plat --manifest "$app\AndroidManifest.xml" -A "$out\assets" --min-sdk-version 21 --target-sdk-version 30 --auto-add-overlay "$out\res.zip"
if (-not (Test-Path "$out\base.apk")) { Write-Host "aapt2 link 失敗"; exit 1 }

Write-Host "`n=== 4) kotlinc ==="
$ktFiles = (Get-ChildItem -LiteralPath "$app\kotlin" -Recurse -Filter *.kt | ForEach-Object { $_.FullName })
& $Kotlinc -classpath $plat -jvm-target 1.8 -nowarn -d "$out\classes" $ktFiles
if (-not (Get-ChildItem -LiteralPath "$out\classes" -Recurse -Filter *.class)) { Write-Host "kotlinc 無輸出"; exit 1 }

Write-Host "`n=== 5) d8 ==="
$inputs = @()
$inputs += (Get-ChildItem -LiteralPath "$out\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName })
$inputs += $ktLib
& "$JdkHome\bin\java.exe" -Xmx1536M -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --lib $plat --release --min-api 21 --output "$out\dex" $inputs
if (-not (Test-Path "$out\dex\classes.dex")) { Write-Host "d8 無輸出 classes.dex"; exit 1 }

Write-Host "`n=== 6) 合併 classes.dex ==="
Copy-Item -LiteralPath "$out\base.apk" -Destination "$out\unsigned.apk" -Force
Push-Location "$out\dex"
& "$bt\aapt.exe" add "$out\unsigned.apk" classes.dex
Pop-Location

Write-Host "`n=== 7) zipalign ==="
& "$bt\zipalign.exe" -p -f 4 "$out\unsigned.apk" "$out\aligned.apk"
if ($LASTEXITCODE -ne 0) { Write-Host "zipalign 失敗"; exit 1 }

Write-Host "`n=== 8) 簽名 ==="
if (-not $Keystore) { $Keystore = Join-Path $here "hko.keystore" }
if (-not (Test-Path -LiteralPath $Keystore)) {
    Write-Host "生成測試用 keystore（僅供本機測試）"
    & "$JdkHome\bin\keytool.exe" -genkeypair -noprompt -keystore $Keystore -alias $KsAlias -storepass $KsPass -keypass $KsPass -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=HK Weather TV, O=Local, C=HK"
}
$apk = "$out\HKWeatherTV-v$VerName.apk"
& "$bt\apksigner.bat" sign --ks $Keystore --ks-pass "pass:$KsPass" --key-pass "pass:$KsPass" --v1-signing-enabled true --v2-signing-enabled true --out $apk "$out\aligned.apk"
if ($LASTEXITCODE -ne 0) { Write-Host "簽名失敗"; exit 1 }

Write-Host "`n=== 9) 驗證 ==="
& "$bt\apksigner.bat" verify --verbose $apk
& "$bt\zipalign.exe" -c -v 4 $apk | Select-Object -Last 1

Write-Host ""
Write-Host ("APK = " + $apk + "  (" + (Get-Item $apk).Length + " bytes)")

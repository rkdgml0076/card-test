$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$javaHome = "C:\Program Files\Android\Android Studio\jbr"
$env:JAVA_HOME = $javaHome
$env:PATH = "$javaHome\bin;" + $env:PATH

$bt = "C:\Users\82105\AppData\Local\Android\Sdk\build-tools\36.0.0"
$androidJar = "C:\Users\82105\AppData\Local\Android\Sdk\platforms\android-36.1\android.jar"
$aapt2 = Join-Path $bt "aapt2.exe"
$d8 = Join-Path $bt "d8.bat"
$zipalign = Join-Path $bt "zipalign.exe"
$apksigner = Join-Path $bt "apksigner.bat"

Remove-Item -Recurse -Force build, gen, classes -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force build, gen, classes | Out-Null

New-Item -ItemType Directory -Force build\flats | Out-Null
& $aapt2 compile -o build\flats res\values\strings.xml res\layout\activity_main.xml res\xml\apduservice.xml
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

& $aapt2 link -o build\unsigned.apk -I $androidJar --manifest AndroidManifest.xml --java gen --min-sdk-version 21 --target-sdk-version 34 build\flats\values_strings.arsc.flat build\flats\layout_activity_main.xml.flat build\flats\xml_apduservice.xml.flat
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

$sources = Get-ChildItem -Recurse src, gen -Filter *.java | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -source 17 -target 17 -classpath $androidJar -d classes $sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

& jar --create --file build\classes.jar -C classes .
& $d8 --min-api 21 --lib $androidJar --output build build\classes.jar
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Push-Location build
& jar uf unsigned.apk classes.dex
Pop-Location

& $zipalign -f -p 4 build\unsigned.apk build\aligned.apk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

$ks = Join-Path $root "debug.keystore"
if (-not (Test-Path $ks)) {
    & keytool -genkeypair -keystore $ks -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Card Test,O=NTmore,C=KR"
}

& $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android --out build\CardTest.apk build\aligned.apk
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Copy-Item build\CardTest.apk (Join-Path $root "CardTest.apk") -Force
$destDir = Join-Path (Split-Path $root -Parent) "카드번호읽어오기"
if (Test-Path $destDir) {
    Copy-Item build\CardTest.apk (Join-Path $destDir "CardTest.apk") -Force
}
Write-Output "APK=$(Join-Path $root 'CardTest.apk')"

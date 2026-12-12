$ErrorActionPreference = "Stop"

$projectDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$androidStudioJdk = "D:\Program Files\android studio\jbr"
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$apk = Join-Path $projectDir "app\build\outputs\apk\debug\app-debug.apk"
$deviceFolder = "/sdcard/Download/Startech/Client-App"
$deviceApk = "$deviceFolder/Client-App.apk"

if (-not (Test-Path $androidStudioJdk)) {
    throw "Android Studio JDK was not found at $androidStudioJdk"
}
if (-not (Test-Path $adb)) {
    throw "ADB was not found at $adb"
}

$env:JAVA_HOME = $androidStudioJdk
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

Push-Location $projectDir
try {
    & .\gradlew.bat :app:assembleDebug --offline
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed" }
} finally {
    Pop-Location
}

$devices = @(& $adb devices | Select-String "\sdevice$")
if ($devices.Count -eq 0) {
    throw "No authorized Android device found. Connect the phone, enable USB debugging, and accept the authorization prompt."
}
if ($devices.Count -gt 1) {
    throw "More than one Android device is connected. Leave only the target phone connected and run again."
}

& $adb shell "mkdir -p $deviceFolder"
if ($LASTEXITCODE -ne 0) { throw "Could not create the destination folder on the phone" }

& $adb push $apk $deviceApk
if ($LASTEXITCODE -ne 0) { throw "Could not copy the APK to the phone" }

Write-Host "Copied the new APK to Download/Startech/Client-App/Client-App.apk"

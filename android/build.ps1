<#
Builds the native Android APK (arm64) of Prince of Persia: The Two Thrones from the recompiled POP3.EXE.
Needs (see android\README.md): the Android SDK with NDK r27 (ANDROID_HOME, default %LOCALAPPDATA%\Android\Sdk), a JDK 17-21 for Gradle (not 25)
(POP3_JAVA_HOME, default ~\.jdks\jdk-17.0.20.1+1), Python with pefile and capstone (POP3_PYTHON, default "python"),
and in the repository third_party\SDL2 (SDL 2.32 source), third_party\wgpu (wgpu-native for aarch64-linux-android:
include\, lib\) and third_party\ffmpeg-android-arm64 (made by android\build_ffmpeg.sh).

Inputs (prepared once, see android\README.md):
  ..\work\POP3.EXE        the game's unpacked POP3.EXE (the Steam one is; a GOG exe needs `upx -d` first)
  ..\work\functions.json  Ghidra export (ghidra\export.sh)
  ..\out_all\                translator output (x86toc.py + tools\patch_generated.py); made here if missing
  ..\work\POP3_packed.exe  optional, GOG's exe as installed (UPX-packed): its unpacker stub is translated into ..\out_upx\
                             (tools\upx_stub.py), so the app can start a packed exe; without it packed exes are refused

Options:
  -Install        install the APK on the phone connected over USB
  -PushGame       also copy the game folder to the phone (Android/data/<package>/files/game)
  -Retranslate    redo the translation even if out_all\ exists
  -Opt "-O3"      optimisation for the game code (default -O2)
  -Debug          debuggable build with -O1 (faster to compile)
#>
param(
    [switch]$Install,
    [switch]$PushGame,
    [switch]$Retranslate,
    [string]$GameDir = "",
    [string]$Opt = "-O2",
    [switch]$Debug
)

$ErrorActionPreference = "Stop"
$Android = $PSScriptRoot
$Repo = Split-Path $Android -Parent                     # repository root
$Work = Join-Path $Repo "work"
$TP = Join-Path $Repo "third_party"
$Py = if ($env:POP3_PYTHON) { $env:POP3_PYTHON } else { "python" }
$Package = "com.cleverdee.pop3"
$NdkVersion = "27.2.12479018"

function Step($msg) { Write-Host ""; Write-Host "== $msg" -ForegroundColor Cyan }
function Fail($msg) { Write-Host ""; Write-Host "ERROR: $msg" -ForegroundColor Red; exit 1 }
function Run($exe, [string[]]$argv) {
    # tools write progress to stderr; with output redirected, "Stop" would turn that into a terminating error
    $old = $ErrorActionPreference; $ErrorActionPreference = "Continue"
    & $exe @argv 2>&1 | ForEach-Object { "$_" }
    $ErrorActionPreference = $old
    if ($LASTEXITCODE -ne 0) { Fail "$(Split-Path $exe -Leaf) failed (exit code $LASTEXITCODE)" }
}

Step "Toolchain"
$Sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path (Join-Path $Sdk "ndk\$NdkVersion"))) { Fail "no NDK $NdkVersion in $Sdk (install it with the SDK manager)" }
$Jdk = if ($env:POP3_JAVA_HOME) { $env:POP3_JAVA_HOME } else { Join-Path $env:USERPROFILE ".jdks\jdk-17.0.20.1+1" }
# Java's NIO pipe is an AF_UNIX socket in %TEMP%; a long TEMP path breaks it ("Unable to establish loopback connection")
$ShortTmp = Join-Path $Work "tmp"
New-Item -ItemType Directory -Force $ShortTmp | Out-Null
$env:TEMP = $ShortTmp; $env:TMP = $ShortTmp
$env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=$ShortTmp -Djdk.net.unixdomain.tmpdir=$ShortTmp"
$env:JAVA_HOME = $Jdk
$env:PATH = "$Jdk\bin;$env:PATH"
$env:ANDROID_HOME = $Sdk
$Adb = Join-Path $Sdk "platform-tools\adb.exe"
$env:SDL2_SRC = Join-Path $TP "SDL2"
$env:RC_WGPU = Join-Path $TP "wgpu"
foreach ($p in @($env:SDL2_SRC, (Join-Path $env:RC_WGPU "lib\libwgpu_native.a"), (Join-Path $TP "ffmpeg-android-arm64\lib\libavcodec.a"))) { if (-not (Test-Path $p)) { Fail "missing $p" } }

Step "Recompiled code"
$Exe = Join-Path $Work "POP3.EXE"
$Funcs = Join-Path $Work "functions.json"
$OutAll = Join-Path $Repo "out_all"
foreach ($p in @($Exe, $Funcs)) { if (-not (Test-Path $p)) { Fail "missing $p (see android\README.md)" } }
$Hash = (Get-FileHash $Exe -Algorithm SHA256).Hash.Substring(0, 16).ToLower()
$env:RC_EXE_HASH = ""   # the GOG exe is preprocessed: the app can't compare the player's pop3.exe against it
$Stamp = Join-Path $OutAll ".exe-hash"
if ($Retranslate -or -not (Test-Path $Stamp) -or (Get-Content $Stamp) -ne $Hash) {
    if (Test-Path $OutAll) { Remove-Item -Recurse -Force $OutAll }
    Run $Py @("-I", (Join-Path $Repo "translator\x86toc.py"), $Exe, $Funcs, $OutAll, "--all", "--per-file", "300")
    Run $Py @("-I", (Join-Path $Repo "tools\patch_generated.py"), $OutAll)
    Set-Content -Path $Stamp -Value $Hash -Encoding ascii
}
Write-Host "  $((Get-ChildItem $OutAll -Filter *.c).Count) generated C files in out_all\"

# GOG's packed exe: its own UPX unpacker stub, translated, so the app starts a packed exe as installed
$Packed = Join-Path $Work "POP3_packed.exe"
$UpxOut = Join-Path $Repo "out_upx"
New-Item -ItemType Directory -Force $UpxOut | Out-Null
$UpxC = Join-Path $UpxOut "upx_stub.c"
$UpxNew = "$UpxC.new"
if (Test-Path $Packed) {
    Run $Py @("-I", (Join-Path $Repo "tools\upx_stub.py"), $Packed, $Exe, $UpxNew)
} else {
    Write-Host "  no $Packed (GOG's packed exe): the app will refuse packed exes" -ForegroundColor Yellow
    Run $Py @("-I", (Join-Path $Repo "tools\upx_stub.py"), "--none", $UpxNew)
}
# replaced only when it changes, so it isn't recompiled every build
if ((Test-Path $UpxC) -and ((Get-FileHash $UpxC).Hash -eq (Get-FileHash $UpxNew).Hash)) { Remove-Item $UpxNew }
else { Move-Item -Force $UpxNew $UpxC }

Step "Building the APK (first build compiles ~2M translated instructions: 20-60 minutes)"
Set-Content -Path (Join-Path $Android "local.properties") -Value ("sdk.dir=" + ($Sdk -replace "\\", "/")) -Encoding ascii
$env:RC_NDK_VERSION = $NdkVersion
$env:RC_OPT = if ($Debug) { "-O1" } else { $Opt }
$env:RC_LTO = "OFF"
Remove-Item Env:RC_BUNDLE_DIR -ErrorAction SilentlyContinue
$task = if ($Debug) { "assembleDebug" } else { "assembleRelease" }
Push-Location $Android
try { Run (Join-Path $Android "gradlew.bat") @("--no-daemon", $task) } finally { Pop-Location }

$variant = if ($Debug) { "debug" } else { "release" }
$built = Join-Path $Android "app\build\outputs\apk\$variant\app-$variant.apk"
$OutDir = Join-Path $Android "output"
New-Item -ItemType Directory -Force $OutDir | Out-Null
$Apk = Join-Path $OutDir "PrinceOfPersiaT2T.apk"
Copy-Item -Force $built $Apk
Write-Host "  built $Apk ($([math]::Round((Get-Item $Apk).Length / 1MB)) MB)" -ForegroundColor Green

$PhoneGame = "/sdcard/Android/data/$Package/files/game"
if ($Install -or $PushGame) {
    Step "Phone"
    $devices = & $Adb devices | Select-String "\tdevice$"
    if (-not $devices) { Fail "no phone found over adb. Plug it in with USB debugging on and accept the prompt on the phone." }
    Run $Adb @("install", "-r", $Apk)
    Write-Host "  installed"
    if ($PushGame) {
        Write-Host "  copying the game to $PhoneGame (1.5 GB: several minutes)"
        Run $Adb @("shell", "mkdir", "-p", $PhoneGame)
        Run $Adb @("push", "--sync", "$GameDir\.", $PhoneGame)
        # the recompiled code is the unpacked exe; the game folder keeps it under the name the host loads
        Run $Adb @("push", $Exe, "$PhoneGame/POP3.EXE")
    }
}
Write-Host ""
Write-Host "Done. Game files on the phone: Android/data/$Package/files/game/" -ForegroundColor Green

<#
Signs the APK that build.ps1 made (android\output\PrinceOfPersiaT2T.apk) with your own keystore: zipalign (4-byte, 16 KB page
alignment for the native libraries), then apksigner, then apksigner verify. Never commit the keystore or its password.
  android\sign.ps1 -Keystore C:\keys\pop.jks -PassFile C:\keys\pop.pass [-Alias pop-t2t] [-Out android\output\signed.apk]
  Create a keystore with: keytool -genkeypair -keystore pop.jks -alias pop-t2t -keyalg RSA -keysize 4096 -validity 10000
Needs ANDROID_HOME (default %LOCALAPPDATA%\Android\Sdk) with build-tools, and POP3_JAVA_HOME (JDK 17-21) or java on PATH.
#>
param(
    [Parameter(Mandatory)][string]$Keystore,
    [Parameter(Mandatory)][string]$PassFile,
    [string]$Alias = "pop-t2t",
    [string]$Apk = (Join-Path $PSScriptRoot "output\PrinceOfPersiaT2T.apk"),
    [string]$Out = (Join-Path $PSScriptRoot "output\PoP-TwoThrones-android.apk")
)
$ErrorActionPreference = "Stop"
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$bt = Get-ChildItem (Join-Path $sdk "build-tools") | Sort-Object { [version]($_.Name -replace '[^0-9.].*$', '') } | Select-Object -Last 1
if ($env:POP3_JAVA_HOME) { $env:JAVA_HOME = $env:POP3_JAVA_HOME; $env:PATH = "$env:POP3_JAVA_HOME\bin;$env:PATH" }
$env:POP_KS_PASS = (Get-Content -Raw $PassFile).Trim()   # passed by environment variable: never on a command line
$tmp = "$Out.aligned"
& (Join-Path $bt.FullName "zipalign.exe") -P 16 -f 4 $Apk $tmp
if ($LASTEXITCODE) { throw "zipalign failed" }
& (Join-Path $bt.FullName "apksigner.bat") sign --ks $Keystore --ks-key-alias $Alias --ks-pass env:POP_KS_PASS --key-pass env:POP_KS_PASS --out $Out $tmp
if ($LASTEXITCODE) { throw "apksigner sign failed" }
Remove-Item $tmp, "$Out.idsig" -ErrorAction SilentlyContinue
& (Join-Path $bt.FullName "apksigner.bat") verify --print-certs $Out
if ($LASTEXITCODE) { throw "apksigner verify failed" }
Remove-Item Env:POP_KS_PASS
Write-Host "signed: $Out"

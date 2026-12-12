$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\local-env.ps1"
Set-Location -LiteralPath $PSScriptRoot
$deviceList = & adb devices
if (-not ($deviceList -match '\sdevice$')) {
  Start-Process -FilePath "$env:ANDROID_HOME\emulator\emulator.exe" -ArgumentList '-avd','TraccarLocal','-no-snapshot','-gpu','software' -WindowStyle Normal
  $bootDeadline = (Get-Date).AddMinutes(4)
  do {
    Start-Sleep -Seconds 2
    $bootComplete = (& adb shell getprop sys.boot_completed 2>$null | Out-String).Trim()
    if ((Get-Date) -gt $bootDeadline) { throw 'Emulator did not boot within four minutes. Check emulator acceleration or connect an Android phone.' }
  } until ($bootComplete -eq '1')
}
& adb reverse tcp:8082 tcp:8082
& flutter run --dart-define=TRACCAR_SERVER_URL=http://localhost:8082

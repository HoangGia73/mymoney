param([int]$version)
if($version -notin 3,4){ throw "Specify origin schema 3 or 4" }
$ev="benchmarks/phase43-final"
$sdk="$env:LOCALAPPDATA\Android\Sdk"
$adb="$sdk\platform-tools\adb.exe"
if((& $adb devices) -match 'emulator-5564'){throw "Port already in use"}
$proc=Start-Process -WindowStyle Hidden -FilePath "$sdk\emulator\emulator.exe" -ArgumentList "-avd MyMoney384QA -port 5564 -read-only -no-snapshot -no-audio -no-window -gpu swiftshader_indirect -memory 2304" -PassThru
$deadline=(Get-Date).AddMinutes(3)
do {
  Start-Sleep -Seconds 3
  if ($proc.HasExited -or (Get-Date) -gt $deadline) {throw "Emulator boot failed"}
} until ((& $adb -s emulator-5564 shell getprop sys.boot_completed 2>$null) -eq '1')
if ((& $adb -s emulator-5564 emu avd name)[0] -ne 'MyMoney384QA') {throw "Unexpected AVD"}
python "$ev/upgrade.py" $version > "$ev/upgrade-$version.txt" 2>&1
if ($LASTEXITCODE) {throw "Upgrade check failed"}
& $adb -s emulator-5564 emu kill

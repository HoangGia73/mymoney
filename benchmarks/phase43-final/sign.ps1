$ErrorActionPreference = "Stop"
$ev="benchmarks/phase43-final"
$bt="$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0"
$raw="app/build/outputs/apk/release/app-release-unsigned.apk"
$debug="app/build/outputs/apk/debug/app-debug.apk"
$apk="dist/phase43/MyMoney-0.3.0-alpha.11-15-release.apk"
if (!(Test-Path $raw) -or !(Test-Path $debug)) {throw "Expected output missing"}
& "$bt\apksigner.bat" sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out $apk $raw
if ($LASTEXITCODE) {throw "Signing failed"}
foreach ($file in @($apk,"dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk","dist/branding/MyMoney-0.3.0-alpha.9-13-icon-release.apk","dist/phase43/MyMoney-0.3.0-alpha.10-14-release.apk")) {
  $name=if ($file -eq $apk) {"signature"} else {Split-Path $file -Leaf}
  & "$bt\apksigner.bat" verify --verbose --print-certs $file | Out-File "$ev/$name.txt" -Encoding utf8
  if ($LASTEXITCODE) {throw "Invalid signature"}
}
& "$bt\zipalign.exe" -c -P 16 -v 4 $apk | Out-File "$ev/alignment.txt" -Encoding utf8
if ($LASTEXITCODE) {throw "Alignment error"}
& "$bt\aapt2.exe" dump xmltree $apk --file AndroidManifest.xml | Out-File "$ev/manifest.txt" -Encoding utf8
if ($LASTEXITCODE) {throw "Manifest error"}
foreach ($file in @($apk,$debug)) {
  $label=if($file -eq $apk){"release"} else {"debug"}
  $hash=(Get-FileHash -Algorithm SHA256 $file).Hash
  "$file $hash $((Get-Item $file).Length) bytes" | Out-File "$ev/$label-info.txt" -Encoding utf8
  & "$bt\aapt2.exe" dump badging $file | Out-File "$ev/$label-info.txt" -Append -Encoding utf8
  if ($LASTEXITCODE) {throw "Metadata error"}
}
python $ev/audit.py | Tee-Object "$ev/audit.txt"
if ($LASTEXITCODE) {throw "Audit failed"}

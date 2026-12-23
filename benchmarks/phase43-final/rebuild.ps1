$ev="benchmarks/phase43-final"
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest > "$ev/clean-final.txt" 2> "$ev/clean-final.err"
if ($LASTEXITCODE) {throw "Clean verification failed"}
Copy-Item -LiteralPath app/build/reports/lint-results-debug.txt -Destination "$ev/lint-final.txt"
.\gradlew.bat assembleDebugAndroidTest assembleRelease > "$ev/rebuild.txt" 2> "$ev/rebuild.err"
if ($LASTEXITCODE) {throw "Rebuild failed"}
$before=Import-Csv "$ev/build-hashes.csv"
foreach ($file in $before) {
  Write-Output "$($file.Path) identical SHA-256 = $((Get-FileHash -Algorithm SHA256 -LiteralPath $file.Path).Hash -eq $file.Hash)"
}
python "$ev/audit.py"
if ($LASTEXITCODE) {throw "Payload audit failed"}

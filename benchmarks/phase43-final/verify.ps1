$ev="benchmarks/phase43-final"
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest > "$ev/debug.txt" 2> "$ev/debug.err"
if ($LASTEXITCODE) {throw "Debug build failed"}
Copy-Item -LiteralPath app/build/reports/lint-results-debug.txt -Destination "$ev/lint.txt"
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true" "-Pandroid.testInstrumentationRunnerArguments.class=com.mymoney.app.notification.BankImportTest,com.mymoney.app.notification.BankMappingIntegrationTest,com.mymoney.app.notification.CaptureAndAlertsTest,com.mymoney.app.notification.NotificationInboxTest#encryptedDedupReopenAndNoPosting,com.mymoney.app.notification.NotificationInboxTest#androidExtrasAndUntrustedPackage,com.mymoney.app.notification.NotificationInboxTest#settingsAndPermissionState,com.mymoney.app.data.local.AccountMigrationTest,com.mymoney.app.data.local.MyMoneyDatabaseTest,com.mymoney.app.data.local.FinancialEngineTest,com.mymoney.app.data.local.AccountManagementTest,com.mymoney.app.data.local.FinancialOverviewIntegrationTest,com.mymoney.app.data.local.Phase383NavigationTest#bankLinkIsMaskedAfterRecreationAndCanBeRemoved,com.mymoney.app.data.local.Phase383NavigationTest#inboxConfirmationLinksOnlySelectedWalletWithoutPosting" > "$ev/android.txt" 2> "$ev/android.err"
if ($LASTEXITCODE) {throw "Android checks failed"}
Get-ChildItem app/build/outputs/androidTest-results -Recurse -Filter *.xml | Copy-Item -Destination "$ev/instrumentation.xml"
python $ev/postcheck.py > "$ev/postcheck.txt" 2>&1
if ($LASTEXITCODE) {throw "Host protocol failed"}
.\gradlew.bat assembleRelease > "$ev/release.txt" 2> "$ev/release.err"
if ($LASTEXITCODE) {throw "Release build failed"}
& "$ev/sign.ps1"

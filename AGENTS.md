# AGENTS.md

## Project scope

My Money is a native Android app written in Kotlin with Jetpack Compose and Material 3. Phase 3.6 connects Home and Statistics to the existing Room database and Financial Engine, alongside Wallet, account management, transactions, and internal transfers. Production financial screens use real local data and a shared overview snapshot. Balance visibility is global and persisted. Transfer fees remain deferred pending a linked fee transaction and migration. Phase 3.7 adds independent randomized integrity, concurrency and performance tests. See docs/TESTING_STRATEGY.md and docs/FINANCIAL_TEST_REPORT.md for measured results and acceptance gaps. Final completion evidence is in docs/PHASE37_FINAL_ACCEPTANCE.md; the host process-kill protocol is mandatory alongside the normal instrumentation suite. Wait for user review before Phase 3.8. Notification parsing, cloud sync, biometrics, and data backup/restore remain outside scope.

## Build conventions

- Use Gradle Kotlin DSL and the checked-in Gradle Wrapper.
- Keep the package and application ID as `com.mymoney.app`.
- Compile SDK 37.2, target SDK 37, and minimum SDK 26.
- Use Java 17 for source and target compatibility.
- Manage Compose libraries through the version catalog and Compose BOM.
- Default to Dark Mode and preserve Light Mode and System Mode. Keep financial mocks in test sources only and format VND with `vi-VN`.
- Store timestamps as UTC epoch milliseconds. Resolve the financial cycle in `Asia/Ho_Chi_Minh` with a half-open interval from midnight on day 10 to midnight on day 10 of the following month.
- Keep Room and KSP versions in the catalog and export changed schemas to `app/schemas`. Register migrations explicitly. Preserve the application-context singleton, the main-thread query restriction, and the Android backup exclusions for the database.
- Seed metadata only with stable IDs and insert-if-missing semantics. Do not overwrite edited or inactive rows, seed mock transactions, or send financial values to logs.

## Financial rules

- Techcombank, Techcombank tích lũy, Vietcombank, and Tiền mặt are cash-balance accounts. Opening and resulting balances must be non-negative. Zero is valid.
- Transaction amounts must be positive. Expenses must be at most the available balance. Income increases the balance.
- Internal transfers debit the source and credit a different destination with the same amount. The amount must be at most the source balance. Transfers are excluded from income and expense totals.
- Represent VND amounts as `Long`. Derive total assets from wallet balances. Do not use absolute values or clamp negative balances to zero.
- Route production posting through `FinancialEngine`. Keep operation lookup, available and historical balance checks, and the header and entries in one Room transaction. Keep DAO writes out of UI.
- Use a stable operation UUID as the transaction primary key. Return the recorded receipt on a matching retry and report conflict for changed input. Keep source-specific external references for future ingestion.
- Replay ledger history in `occurred_at`, `created_at`, `id` order using checked `Long` arithmetic. Validate the full proposed history before create/edit/delete. Preserve deleted operation IDs with tombstones. Keep opening amounts and adjustments outside reported income and fail a missing migration without wiping data.
- Keep account setup completion in Room and update it atomically with all four opening balances. Lock account type, opening balance, and opening date after the first ledger entry. Archive only a zero-balance account and never delete its history.
- See [FIN-001–FIN-018](docs/FINANCIAL_RULES.md) for enforcement by layer and [Database schema](docs/DATABASE_SCHEMA.md) for constraints and migration notes.

## Verification

Run the following from the repository root before claiming a successful Android change:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
```

Confirm that `app/build/outputs/apk/debug/app-debug.apk` exists and can be inspected with Android SDK tooling. Do not claim success when the APK build fails.

When an Android Emulator is running, execute `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"` from PowerShell. Keep instrumentation in memory or in its own test database file. Never seed test fixtures into the production database.

## Change discipline

- Keep changes within the requested phase.
- Do not change Windows environment variables.
- Do not commit generated build directories, `local.properties`, APKs, signing keys, or IDE metadata.
- Create commits only after relevant verification succeeds.

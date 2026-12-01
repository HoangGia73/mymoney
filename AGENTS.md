# AGENTS.md

## Project scope

My Money is a native Android app written in Kotlin with Jetpack Compose and Material 3. Phase 3.1 establishes the offline Room database. The five approved Vietnamese screens and navigation still consume the in-memory mock dataset. Wait for user review before Phase 3.2. Financial Engine, real UI writes, opening-balance entry, notification parsing, cloud sync, biometrics, and backup/restore are outside Phase 3.1.

## Build conventions

- Use Gradle Kotlin DSL and the checked-in Gradle Wrapper.
- Keep the package and application ID as `com.mymoney.app`.
- Compile SDK 37.2, target SDK 37, and minimum SDK 26.
- Use Java 17 for source and target compatibility.
- Manage Compose libraries through the version catalog and Compose BOM.
- Default to Dark Mode and preserve Light Mode and System Mode. Keep mock financial data centralized in `data/mock` and format VND with `vi-VN`.
- Store timestamps as UTC epoch milliseconds. Resolve the financial cycle in `Asia/Ho_Chi_Minh` with a half-open interval from midnight on day 10 to midnight on day 10 of the following month.
- Keep Room and KSP versions in the catalog and export changed schemas to `app/schemas`. Register migrations explicitly. Preserve the application-context singleton, the main-thread query restriction, and the Android backup exclusions for the database.
- Seed metadata only with stable IDs and insert-if-missing semantics. Do not overwrite edited or inactive rows, seed mock transactions, or send financial values to logs.

## Financial rules

- Techcombank, Techcombank tích lũy, Vietcombank, and Tiền mặt are cash-balance accounts. Opening and resulting balances must be non-negative. Zero is valid.
- Transaction amounts must be positive. Expenses must be at most the available balance. Income increases the balance.
- Internal transfers debit the source and credit a different destination with the same amount. The amount must be at most the source balance. Transfers are excluded from income and expense totals.
- Represent VND amounts as `Long`. Derive total assets from wallet balances. Do not use absolute values or clamp negative balances to zero.
- Use the internal atomic ledger write for headers and entries. Before exposing financial writes, Phase 3.2 must validate available and historical balances, edits, deletions and backdated transactions inside the same database transaction. Keep DAO writes out of UI.
- Keep opening balances outside reported income. Use stable IDs and source-specific external references for idempotency. Fail a missing migration without wiping data.
- See [FIN-001–FIN-016](docs/FINANCIAL_RULES.md) for enforcement by layer and [Database schema](docs/DATABASE_SCHEMA.md) for constraints and migration notes.

## Verification

Run the following from the repository root before claiming a successful Android change:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
```

Confirm that `app/build/outputs/apk/debug/app-debug.apk` exists and can be inspected with Android SDK tooling. Do not claim success when the APK build fails.

When an Android Emulator is running, execute `.\gradlew.bat connectedDebugAndroidTest` from PowerShell. Keep instrumentation in memory or in its own test database file. Never seed test fixtures into the production database.

## Change discipline

- Keep changes within the requested phase.
- Do not change Windows environment variables.
- Do not commit generated build directories, `local.properties`, APKs, signing keys, or IDE metadata.
- Create commits only after relevant verification succeeds.

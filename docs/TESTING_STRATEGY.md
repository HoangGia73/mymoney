# Phase 3.7 testing strategy

The original strategy and limitations below describe the 2026-12-03 baseline. See [2026-12-08 final acceptance](PHASE37_FINAL_ACCEPTANCE.md) for newly executed mandatory groups, exact scope and the latest decision.

## Architecture

Fast tests run on the JVM. Room integration, concurrency, invariants and performance execute on an API 37 emulator through DatabaseTestRunner, which avoids initializing production data. FinancialIntegrityTest uses an in-memory database per seed/scenario. FinancialPerformanceTest uses explicitly named phase37-performance database files and removes only those files after closing them.

The independent oracle uses BigInteger and sorts its own operation history. It never calls BalanceCalculator or FinancialEngine for expected values. Seeds 3700 through 3709 each generate 1,000 create/edit/delete income, expense and transfer attempts, including negative/zero amounts, same-account transfers and backdated creates. After every attempt it compares success/rejection, all current balances, total assets, cycle income/expense, header/ledger counts and a randomly chosen historical cutoff for all four accounts. Its own replay checks every historical prefix. Rejected operations must preserve complete header/timeline snapshots. A mismatch fails immediately with seed, operation index and candidate details.

This generator does not yet generate archive/restore, adjustment, retries, category changes or timestamp edits; focused existing tests cover parts of these paths. Historical cutoffs queried through Engine are sampled rather than exhaustive. Do not interpret 10,000 operations as exhaustive coverage.

## Invariants and targeted tests

FinancialEngineTest covers positive amounts, account/category validity, overflow, historical deficits, stable equal timestamps, two-legged transfers, stale updates, deleted operation tombstones, rollback at the second transfer leg and during ledger replacement, durable operation IDs, adjustments and cycle boundaries. AccountManagementTest and AccountMigrationTest cover metadata/setup/archive and migration. FinancialOverviewIntegrationTest reconciles the eight-step scenario with Wallet, Account Detail and form read models.

FinancialIntegrityTest additionally repeats 100 concurrent expenses, transfers and identical operation retries three times each. It checks exact success counts and business rejection codes rather than accepting database errors as rejections. PRAGMA integrity_check and foreign_key_check run after each randomized seed.

ProjectedBalanceTest protects edit previews by reversing the old posting before applying the new one, including both transfer legs and account swaps.

## Commands

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
# Focused long-running groups
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mymoney.app.data.local.FinancialIntegrityTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.mymoney.app.data.local.FinancialPerformanceTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```

## Performance

Datasets contain 1,000/10,000/50,000 valid income postings spread over 60 days. Seven samples measure overview, assets, cycle, range query and create/delete plus transfer/delete pairs. Paired mutation times include both operations and cannot be compared directly to a single mutation target. First sample is not an OS cold start. P95 uses the maximum of seven observations; sample count is too small for a reliable tail estimate. File length excludes WAL and heap measurement is process-wide. This is a diagnostic baseline, not a realistic mixed-workload benchmark.

No coverage plugin was added. No line/branch percentage is claimed. Full UI lifecycle, offline and failure-state matrices require further evidence before acceptance.

Final completion uses real process-kill orchestration and a debug-only QA activity; see [Final acceptance](PHASE37_FINAL_ACCEPTANCE.md) for commands, isolation and scope.


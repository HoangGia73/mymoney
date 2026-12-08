# Phase 3.7 financial test report

Historical report dated 2026-12-03. See [2026-12-08 final completion evidence](PHASE37_FINAL_ACCEPTANCE.md) for the latest mandatory-test matrix and decision.

Date: 2026-12-03. Acceptance: NO-GO; completed and unverified evidence below. No commit, branch or push. No user financial values are included here.

## Baseline

Version 0.3.0-alpha.6, code 10, Room schema 3. Clean build/lint/unit command succeeded; 23 unit tests and 50 instrumentation tests passed. Income, expense, transfer CRUD, adjustments, account management and shared overview are implemented. Transfer fees, notification ingestion, sync, backup and biometrics remain deferred.

## Defects

### FIN-37-001 — incorrect projected balance during edit (Medium)

Root cause: TransactionScreen applied the proposed amount to the already posted current balance without reversing the original transaction. Example: opening 1,000, expense 50, current 950; edit to 80 should preview 920 but displayed 870. Equal-value edits on depleted accounts could also be disabled incorrectly. Both transfer previews had the same issue.

Fix: domain.transaction.projectedBalance reverses original source/destination effects before applying replacement effects with checked arithmetic and nonnegative result validation. Engine still validates full history at save. No ledger or schema changes.

Regression: ProjectedBalanceTest tests expense, income, both transfer legs, account swap, zero balance, overflow and negative projection. Status: fixed, JVM regression passed.

## Integrity evidence

Existing tests cover historical deficit rejection, stable equal timestamps, idempotency across reopen/deletion, second-leg and replacement rollback, overflow, migration and the eight-step overview scenario. New randomized and concurrency results are recorded below after completion.

Read-only audit: copied current emulator database plus WAL/SHM into a temporary directory while instrumentation used in-memory storage. PRAGMA integrity_check returned ok, foreign_key_check returned zero violations; negative openings, orphan headers and nonpositive ledger amounts were zero. The audit made no SQL writes to the device database. This is not a complete independent audit of all current historical balances.

## Limitations and acceptance gates

No measured coverage percentage. Random generator does not exercise adjustment, archive/restore or duplicate IDs; focused tests cover some but not all of these branches. Engine historical comparisons sample one cutoff for all accounts after each operation; the reference replay checks every prefix.

Not fully verified: UI snapshot consistency during each mutation, configuration change/process kill during writes, every error/retry screen, complete offline workflow, emulator reboot, cancellation at each write boundary, all concurrent archive/opening-edit races. Existing Account Detail combines separate flows and still needs a transactionally consistent read model or targeted evidence. Do not treat a passing JVM/Room suite as complete UI acceptance.

Performance diagnostic uses income-only datasets and paired mutation timings; see TESTING_STRATEGY.md. Large schema/index/cache optimizations remain for Phase 3.8. Production schema stays 3 and no migration is introduced.

## Randomized and concurrency execution

First expanded run: 52 instrumentation tests passed, zero failures/ignored. Seeds 3700..3709 attempted exactly 10,000 operations: 7,419 accepted and 2,581 correctly rejected. Zero success/rejection mismatches, balance/cycle/header/ledger mismatches or invariant assertion failures. Test execution lasted approximately 7.5 minutes on Pixel 9 AVD API 37, debug build. Full rerun on alpha.7 is recorded below.

Concurrency: 3 repetitions of each scenario, 100 requests per repetition (900 requests total). Expense and transfer scenarios each committed exactly 50 unique postings and rejected 50 for INSUFFICIENT_BALANCE. Same-ID retry scenario returned 100 successful receipts while committing one header. No database/cancellation errors were accepted as business rejections.

## Build

Final clean assembleDebug/lintDebug/testDebugUnitTest succeeded. JVM: 28 passed, zero failed/skipped. APK inspected with Android SDK aapt: com.mymoney.app, 0.3.0-alpha.7, versionCode 11, minSdk 26. Room schema remains 3. No production database migration or user-data mutation was needed for these tests.

Reports: app/build/reports/lint-results-debug.html; app/build/reports/tests/testDebugUnitTest/index.html; app/build/reports/androidTests/connected/debug/index.html. APK: app/build/outputs/apk/debug/app-debug.apk.

## Coverage matrix (overlapping groups, do not sum)

| Group | Evidence | Limitations |
|---|---|---|
| JVM domain/input/cycle | 28 tests in final build | No instrumented line/branch coverage |
| Baseline Room regression | 50 tests | Carries Phase 3.1–3.6 coverage |
| Reference/invariants/history | 1 randomized test, 10,000 operations | Sampled Engine historical cutoff; limited operation types |
| Concurrency/idempotency | 1 test, 9 scenarios / 900 requests | Archive/edit/delete races not exhaustive |
| Atomicity | Existing transfer second-leg and edit replacement failure tests | Cancellation and every write boundary not exhaustive |
| Performance | Separate dataset test | Results below |
| UI/lifecycle/offline | Prior Phase 3.6 evidence only at report creation | Full Phase 3.7 matrix NOT VERIFIED |

## Acceptance

NO-GO for complete Phase 3.7 acceptance while required UI/lifecycle/offline and fault-injection coverage remains NOT VERIFIED. No Critical/High financial integrity defect was demonstrated in the completed suites; that does not prove those untested paths correct. One Medium preview defect was fixed. Large database optimizations and Phase 3.8 were not implemented. Existing QA database files from earlier phases remain on the emulator; randomized databases are in memory and performance files are removed after close.

## Measured performance (milliseconds, 7 samples per cell)

| Dataset | Operation | Median | P95 / Max |
|---:|---|---:|---:|
| 1000 | overview | 26.9932 | 33.7826 |
| 1000 | balances | 11.4307 | 14.2072 |
| 1000 | cycle | 4.3895 | 10.3285 |
| 1000 | search | 0.6106 | 1.6847 |
| 1000 | createDelete | 41.2293 | 54.1009 |
| 1000 | transferDelete | 37.7554 | 48.7787 |
| 10000 | overview | 237.2956 | 271.2869 |
| 10000 | balances | 121.126 | 222.6278 |
| 10000 | cycle | 40.2242 | 127.0059 |
| 10000 | search | 3.504 | 4.7679 |
| 10000 | createDelete | 376.2705 | 659.2078 |
| 10000 | transferDelete | 348.6058 | 658.0403 |
| 50000 | overview | 1534.1071 | 2692.883 |
| 50000 | balances | 784.6926 | 876.7498 |
| 50000 | cycle | 155.199 | 208.8689 |
| 50000 | search | 15.7798 | 19.6773 |
| 50000 | createDelete | 2324.1208 | 2479.7769 |
| 50000 | transferDelete | 2174.1526 | 2597.4921 |

## Final execution and emulator observations

The complete alpha.7 Room suite ran 53 tests, 53 passed, 0 failed/skipped (9m 1s). The second randomized run again completed 10,000 attempts with 7,419 accepted and 2,581 correctly rejected. After the final preview arithmetic boundary refinement, clean build/lint and 28 JVM tests passed, followed by the 50 baseline Room regression tests passing again. The two integrity and one performance test were not repeated a third time: their Engine/Room code was unchanged by the final UI-only helper refinement. Unique test inventory: 28 JVM plus 53 instrumentation; do not add reruns or overlapping groups to inflate that count.

Preserved long-run HTML: app/build/reports/phase37/long-report/index.html. Raw long-run logcat (synthetic data only): app/build/reports/phase37/long-logcat.txt. Final baseline regression HTML remains app/build/reports/androidTests/connected/debug/index.html.

Performance file sizes excluding WAL: 1k (see raw logcat for exact file size); 10k 6,860,800 bytes; 50k 33,976,320 bytes. Heap observations are process-wide and not peak allocations; they do not establish a memory limit. At 50k, summary and mutation pair latency is visibly large. Full-history replay/materialization and overview scans are likely contributors from source inspection, not profiler-confirmed attribution. No test process crash was observed; no dedicated ANR trace analysis was performed. Search benchmark is an unindexed-range-read measurement, not user text search/filter performance. Cold open, individual edit, per-account reads, UI render latency and realistic mixed datasets remain NOT VERIFIED. P95 at seven samples is diagnostic only.

Emulator: Pixel_9 AVD, API 37, debug. Light/System/Dark selections checked and screenshots saved under app/build/reports/phase37. Airplane mode was enabled, app force-stopped/reopened, and Home/Wallet/Statistics loaded without mock labels; airplane mode restored to its initial disabled state. Statistics amounts and chart were hidden after force-stop/restart in privacy mode; visible preference was restored afterward. No financial mutation was made against the current device database in Phase 3.7. No phase37-performance files remained on device after tests.

These checks narrow the UI/offline gap but do not cover offline financial mutations, configuration/process death during writes, every error/retry state or the full per-mutation UI matrix. Final acceptance remains NO-GO. Further testing and any required fixes belong to unfinished Phase 3.7 acceptance; Phase 3.8 has not started.

# PHASE 3.8.1 — PERFORMANCE BASELINE

## A. Executive summary

Đề xuất **GO cho hoàn thành Phase 3.8.1**: baseline đủ bằng chứng chọn hướng tối ưu, không phát hiện financial mismatch, clean build/lint/28 unit/55 existing instrumentation và 2 host process-death protocols đều PASS. Đã có 3.000 backend latency samples, 750 diagnostic samples, 30 startup samples, 5 UI journeys/audits và sampled CPU trace. Tất cả 10 backend target cells tại 50k còn vượt preliminary targets; phase này hoàn tất audit, chưa cải thiện production performance. Phase 3.8.2 chờ review/phê duyệt.

## B. Baseline verification

Repository bắt đầu sạch trên main, đồng bộ origin/main, commit `3e5d08e`. Đã đọc PHASE37_FINAL_ACCEPTANCE.md, AGENTS.md, README/schema/rules và kiểm tra source/test infrastructure. Version giữ 0.3.0-alpha.7/code 11; Room v3. Không đổi src/main, schemas, build toolchain/dependencies hoặc production UI. Baseline 28 unit/55 connected + host process-death được xác minh lại bằng regression cuối, không coi report lịch sử là kết quả mới.

## C. Môi trường và methodology

Raw environment: `benchmarks/results/phase38-20261208/environment.json`. Pixel_9 AVD, API 37, x86_64, 4 vCPU; config AVD ghi RAM 2048 MB nhưng `/proc/meminfo` quan sát MemTotal 4.006.188 kB. Báo cáo cả hai, không giả định config bằng RAM runtime. Debug build trên Windows host; host CPU/RAM, ABI và APK SHA-256 lưu trong JSON. Không coi emulator debug là đại diện thiết bị thật/release.

### Latency backend

- Gọi Engine/DAO/use case production qua file-backed Room QA, WAL và guards/migrations production. Không thêm dependency/module.
- 3 warm-up + **30 measured samples** cho mỗi operation và dataset. Thời gian dùng System.nanoTime, bao gồm coroutine dispatch, query/materialization/validation và **commit** của mutation; cleanup ngoài timed block.
- Raw arrays gồm latency, query count, process CPU milliseconds, GC count và heap tại endpoint từng sample. Query callback synchronous instrumentation-only đếm SQL và histogram; có overhead. Không so trực tiếp với Phase 3.7 income-only/7 samples/no callback.
- Thứ tự dataset cố định 0→1k→10k→50k→100k, cùng tiến trình test; JIT và OS cache đã warm dần. Không có cold-disk-cache experiment. Reopen metric đo first overview qua Room instance mới (gồm lazy SQLite open), OS cache warm; builder creation và close nằm ngoài timed block. Đây không phải app cold start.
- JSON harness p50_ms dùng upper-middle phần tử sorted[n/2]. CSV/report tính **median thực từ hai phần tử giữa** bằng statistics.median trên raw samples; P95 nearest-rank ceil(0,95N), min/max từ cùng 30 samples. Không sửa raw samples để đạt target.
- Process CPU có độ phân giải thô và bao gồm các worker trong cùng app; GC có thể chịu ảnh hưởng garbage từ lần trước. Heap endpoint maximum là **observed endpoint high-water**, không phải true peak/live retained heap. Sampled CPU trace bổ sung chạy riêng ở 50k; không có allocation call-stack/retained-heap profile hoặc exclusive wall-clock phase attribution.

### Reset mutations và tính tương đương

Create income/expense/transfer bắt đầu ở dataset N logical headers; ghi thực qua Engine, đo riêng từng operation. Sau sample, utility QA xóa header fixture/cascade ngoài timed block. Edit/delete chuẩn bị thêm một income probe bằng Engine ngoài timed block, nên trạng thái bắt đầu là N+1 headers; đo edit hoặc delete riêng. Cleanup xóa probe và tombstone của đúng UUID QA để trở lại N. Không dùng outer rollback để né chi phí commit trong latency.

Mutation amount là 1 VND; edit thay 1→2 VND. UUID đo được tái sử dụng sau cleanup để không đi vào matching-retry fast path. Đây không phải benchmark tốc độ retry hoặc tăng trưởng tombstone lâu dài. Referential integrity/idempotency/tombstone rules vẫn phải được regression riêng.

Opening/archive dùng account zero riêng không có ledger; restore metadata ngoài timed block. Opening update thay amount từ 0→1 và chuẩn hóa opening date sang midnight HCM theo UseCase; reset trả lại entity gốc. Không tuyên bố đây là benchmark chỉ một cột SQLite.

Logical financial state, account metadata và header/ledger counts được đưa về baseline; physical page layout, WAL/cache/JIT không reset byte-for-byte. Không dùng database người dùng cho các mutations/reset.

### Startup và UI

Debug-only Phase38BenchmarkActivity dùng MyMoneyApp/ViewModels/Engine thật với QA DB đã tạo, shared Room instance theo process/dataset. Không benchmark MainActivity trên dữ liệu người dùng. Startup thực hiện 3 process-cold và 3 process-warm Activity recreate mỗi dataset; output am start -W/PID/raw readiness lưu riêng. Process-cold là force-stop, **không phải cold OS page cache**.

UI dùng Clock.systemUTC/LocalDate hiện tại như production, khác backend fixed clock. Raw readiness lưu clock_instant và financial_window. Lượt này cùng cycle 10/11→10/12/2026 HCM; nếu before/after chạy qua cycle/date khác phải thiết lập lại baseline UI tương đương, không ghép số đo khác window vào một series.

TTID dùng thời gian framework am start -W khi có. Data-ready proxy đo từ Activity.onCreate đến hai financial states thành công và frame-clock boundary/reportFullyDrawn; không đồng nhất với launch-to-fully-interactive/GPU completion. Chỉ ba samples mỗi mode nên không tuyên bố P95 startup ổn định.

FrameMetrics.TOTAL_DURATION ghi journey gồm navigation, history scroll, detail khi có, cycle switch, save probe và Home refresh. Script reset gfxinfo nhưng không lưu framestats của gfxinfo; không báo tỷ lệ missed deadline từ nguồn đó. Host action wall time gồm adb/uiautomator, không dùng như operation latency production. Save probe có touch-region timestamp → shared overview có note probe + frame boundary; đây là data-frame proxy, không khẳng định Home đã fully rendered khi người dùng còn ở history.

Startup probe cũng đếm SQL thực tế của các eager subscriber. Backend benchmark và UI probe là hai build-stage khác nhau nhưng Engine/DAO production cùng commit; hashes được lưu. Không so trực tiếp absolute backend ms với UI ms.

Stage backend ban đầu chưa có opt-in guard `phase38=true`; guard được thêm ngoài fixture/timed blocks để tránh benchmark dài tự chạy trong regression mặc định. Timed body không đổi; APK hashes từng stage và final build được giữ. Các lệnh reproduction dùng guard hiện tại.

Frame window của journey chạy từ Activity.onCreate đến onStop, gồm cả startup của Activity journey và các thao tác sau đó; reset gfxinfo không reset listener FrameMetrics. Không diễn giải P95 chung thành P95 riêng cho scroll, detail hoặc save. One journey/dataset chỉ là exploratory UI profiling; không có 30 mẫu latency end-to-end cho từng UI action.

## D. Dataset generation và validation

Seed/namespace **381**, không dùng random không kiểm soát. Mỗi size có UUID deterministic riêng. Files `phase38-baseline-{0,1000,10000,50000,100000}.db`, không phải mymoney.db.

- Empty = không có header/ledger, vẫn có seed metadata và opening balances; không phải DB schema chưa khởi tạo/onboarding.
- 5 accounts: 4 mặc định + account zero cho metadata mutations. Ba accounts opening 1.000.000.000 VND; cash/zero = 0. Cash có income/expense khớp rồi archive khi size > 0; empty cash archive ở zero.
- Hai header đầu là cash income/expense 10. Phần còn lại lặp income 100, expense 100, transfer BANK→SAVINGS 10, transfer ngược 10, income 1 vào account thứ ba. Six used categories (3 income/3 expense), 15 categories seeded.
- Timestamp tăng deterministic từ 10/01/2022 midnight HCM tới 07/12/2026 UTC, có điểm financial boundary; dữ liệu đi qua nhiều tháng/năm. Clock backend cố định 08/12/2026 UTC. Monthly = cycle 10/11–09/12 HCM; yearly = calendar 2026 HCM qua generic Engine window API, không tạo yearly screen mới.
- Logical headers và physical ledger rows được ghi trong before/after JSON. Transfer là một header và hai legs; không nhầm ledger rows với transaction count.

Trước/sau benchmark: BigInteger oracle replay mọi prefix, so với Engine từng account/total/monthly/yearly, archived zero, ledger shape, PRAGMA integrity_check và foreign_key_check. UI probe thêm một income 1 rồi được audit/Engine delete, xóa đúng tombstone QA để trả về size gốc. Không seed stress data vào user DB.

Trong backend harness, `after` được lấy sau toàn bộ mutation samples/cleanup và trước read-only reopen samples; audit UI sau đó kiểm tra lại mỗi file. Reopen không ghi giao dịch tài chính.

## E. Performance results matrix

Nguồn đầy đủ: `latency-summary.csv` (N, min, median, P95, max, target/status, query/CPU/GC/heap), `resources-summary.csv`, `startup-summary.csv`, `frame-summary.csv` trong thư mục raw results. Các bảng tự tổng hợp bên dưới chỉ được tạo từ samples đã có, dataset completed=false phải coi chưa hoàn tất.

Mapping operation:

- dashboard_snapshot: FinancialEngine.getOverview, **không phải Compose render time**.
- all_account_balances/net_worth/account_balance: Engine snapshots/reads.
- history_latest_250: fetch cap hiện có, không phải paging API (paging NOT APPLICABLE).
- history_search/account/category/dates: observeHistory DAO production với từng filter; first emission.
- monthly/yearly: Engine getCycleTotals với window định nghĩa ở trên.
- transaction_detail: DAO record lookup; empty trả null, không có giao dịch để mở UI detail (NOT APPLICABLE).
- mutations tách create_income/create_expense/edit/delete/transfer/update_opening/archive.

History inputs cố định: substring `seed381 42`, account salary (Techcombank), category food, date filter current financial cycle, cap 250; từng filter được đo riêng. Transaction detail lookup UUID của header đầu tiên, empty trả null. Không suy ra chi phí mọi selectivity/combined filter hoặc mọi kích thước note từ một bộ tham số này.

Targets tại 50k là preliminary P95, không phải gate buộc phải đạt của phase này. Không gán target cho metric không có trong đề bài.

### Backend P95 (ms), 30 measured samples/ô

| Operation | 0 | 1.000 | 10.000 | 50.000 | 100.000 |
|---|---:|---:|---:|---:|---:|
| dashboard_snapshot | 12,3 | 47,4 | 366,7 | 2.636,0 | 3.769,1 |
| all_account_balances | 8,0 | 20,7 | 148,1 | 1.958,0 | 2.905,6 |
| net_worth | 14,6 | 18,4 | 231,4 | 2.062,1 | 2.391,3 |
| account_balance | 13,8 | 11,5 | 97,8 | 1.394,3 | 1.402,2 |
| monthly_statistics | 7,6 | 6,9 | 50,9 | 349,6 | 523,7 |
| yearly_statistics | 6,2 | 13,5 | 118,2 | 583,0 | 555,8 |
| history_latest_250 | 4,4 | 19,5 | 91,6 | 362,4 | 647,3 |
| history_search | 5,2 | 8,1 | 105,4 | 493,0 | 686,0 |
| history_account | 4,7 | 14,4 | 171,7 | 653,4 | 913,9 |
| history_category | 3,7 | 8,3 | 54,2 | 114,0 | 266,0 |
| history_dates | 5,2 | 6,0 | 58,7 | 156,9 | 193,9 |
| transaction_detail | 3,8 | 4,3 | 2,8 | 4,0 | 2,9 |
| create_income | 16,4 | 35,2 | 157,7 | 1.244,5 | 3.545,4 |
| create_expense | 12,8 | 27,5 | 176,1 | 1.990,0 | 3.540,0 |
| transfer | 11,4 | 19,7 | 203,8 | 1.199,8 | 4.618,5 |
| edit_transaction | 11,0 | 46,9 | 416,7 | 2.822,0 | 7.666,9 |
| delete_transaction | 9,3 | 45,5 | 321,8 | 1.781,1 | 4.047,5 |
| update_opening | 7,1 | 16,9 | 137,3 | 1.535,5 | 2.695,7 |
| archive_account | 6,8 | 8,8 | 28,4 | 137,6 | 376,0 |
| reopen_first_overview_os_cache_warm | 15,0 | 55,2 | 351,6 | 1.599,7 | 5.430,7 |

100 operation/dataset cells hoàn tất: **3.000 samples + 300 warm-up**. Tất cả 10 cells có target backend tại 50k đều ABOVE_TARGET; đây là gap hiệu năng đã đo, không phải 10 financial test failures. CSV có đầy đủ min/median/P95/max và query/CPU/GC/heap, không suy ra monotonic scaling cho mọi metric từ một fixture/emulator.

Diagnostic riêng thêm **750 measured samples + 75 warm-up**: Account Detail read model (5 cells) và 4 component operations × 5 sizes. Query callback tắt; không trộn hai phương pháp vào cùng before/after series.

### Dataset và storage endpoints

| Logical headers | Physical ledger rows | DB bytes | WAL bytes | Endpoint PSS kB |
|---:|---:|---:|---:|---:|
| 0 | 0 | 102.400 | 449.112 | 126.315 |
| 1.000 | 1.399 | 905.216 | 524.288 | 99.288 |
| 10.000 | 13.999 | 8.216.576 | 524.288 | 104.196 |
| 50.000 | 69.999 | 40.935.424 | 524.288 | 153.627 |
| 100.000 | 139.999 | 82.272.256 | 524.288 | 177.533 |

Storage được lấy trước close, WAL không nhất thiết đã checkpoint hết. PSS bao gồm test harness/oracle/runtime tại endpoint, không phải retained memory của dataset hay memory leak evidence.

### Startup exploratory — median ms, 3 samples/mode

| Headers | Cold framework TotalTime | Cold onCreate→data-frame | Warm framework TotalTime | Warm onCreate→data-frame |
|---:|---:|---:|---:|---:|
| 0 | 2.811 | 2.271 | 289 | 912 |
| 1.000 | 2.790 | 3.155 | 404 | 1.377 |
| 10.000 | 2.674 | 3.647 | 403 | 1.950 |
| 50.000 | 1.324 | 10.051 | 281 | 5.144 |
| 100.000 | 1.280 | 22.441 | 325 | 27.842 |

Đủ **30 startup samples**, framework xác nhận COLD/WARM; mỗi dataset có ba cold PID khác nhau và warm giữ đúng PID của cold cuối. Không có ThisTime trong API output lượt này; TotalTime là framework initial-display signal, không phải financial readiness. Hai cột có điểm bắt đầu khác nhau. Không gán P95 hoặc tuyên bố đạt toàn bộ startup target từ N=3; 50k TTID median thấp hơn tham khảo 2.000/500 ms nhưng data-ready còn nhiều giây. Session/JIT/host khác nhau khiến không được suy ra 100k cold display nhanh hơn 0 chỉ vì dữ liệu lớn.

### FrameMetrics — Activity journey window

| Headers | Frames | Median ms | P95 ms | Max ms |
|---:|---:|---:|---:|---:|
| 0 | 585 | 27,17 | 69,20 | 983,64 |
| 1.000 | 677 | 31,77 | 84,47 | 568,21 |
| 10.000 | 763 | 30,84 | 69,59 | 568,09 |
| 50.000 | 657 | 21,31 | 41,63 | 601,22 |
| 100.000 | 1.788 | 26,30 | 52,38 | 369,40 |

4.470 frame observations, callback reported dropped metrics = 0. Frames trong cùng journey có tương quan; đây không phải 4.470 independent action samples hoặc một A/B UI experiment. Detail được mở ở cả bốn dataset không rỗng; detail và scroll nội dung ở dataset rỗng là NOT APPLICABLE. Năm UI save probes/refresh đều được audit và cleanup thành công; save data-frame proxy chỉ một observation/dataset, không báo P95 save UI.

## F. SQLite/Room query plans

Xem PHASE38_DATABASE_AUDIT.md và JSON query_plans/sqlite_schema. Plan thực chạy Android SQLite, không thay bằng plan trên SQLite host. Không tạo/xóa index hoặc chạy tối ưu production.

## G. CPU, memory và UI profiling

| Metric | Phương pháp / giới hạn |
|---|---|
| Process CPU | Delta Process.getElapsedCpuTime mỗi sample; coarse ms, không attribution per function |
| GC | art.gc.gc-count delta; process-wide, không đồng nghĩa allocation bytes |
| Heap | endpoint samples; max observed endpoint, **true peak NOT MEASURED** |
| PSS | Debug.getPss ở endpoint backend và dumpsys meminfo UI; gồm harness/oracle/app |
| DB/WAL | File sizes trước close, không giả định DB file một mình là tổng storage |
| Frames | FrameMetrics journey; không dùng 16,67ms như deadline chuẩn cho mọi refresh rate |
| Recomposition count | NOT MEASURED: không có compiler/Compose tracing counters trong cấu hình hiện tại |
| Sampled CPU | simpleperf cpu-clock, 99 Hz, DWARF 16.384-byte stacks, ~20s trên workload overview 50k tách riêng; 2.406 samples, lost 0 |
| Allocation / exclusive phases | Allocation call stacks, retained heap và exact exclusive wall-clock spans NOT MEASURED |
| OS cold disk cache | NOT MEASURED: không drop global page cache/root thiết bị |
| Fully usable dashboard | Data-frame proxy có định nghĩa; true end-to-end interaction/GPU-ready NOT MEASURED |
| Memory leak | NOT MEASURED: vài endpoint/warm starts không đủ chứng minh retention leak |
| Main-thread blocking cause | Frame stalls không tự quy nguyên nhân về DB; Room không allow main-thread query. Account Detail render risk vẫn cần targeted trace |

CPU raw: `phase38-cpu-overview-shell-app.data`, `simpleperf-report-overview-shell-app.txt`, `simpleperf-children-overview.txt`, `simpleperf-callgraph-overview.txt`. Sampling thành công bằng shell `simpleperf record --app`; run-as ban đầu lỗi property và một lần shell sai output directory được giữ riêng. Report `--stdio` không được Android simpleperf hỗ trợ, đã xuất lại không có flag đó và ghi `report_retry_exit=0`. Không đổi kernel/security properties; warning restricted kernel symbols vẫn giữ nguyên.

Self samples: sqlite3VdbeExec **10,31%**, pread **9,64%**, BtreeIndexMoveto **4,86%**. Inclusive children samples: LedgerEntryDao.listTimeline lambda **36,20%**, TransactionDao.listAllChronological lambda **26,68%**, hasInvalidLedger lambda **9,68%**, GC CollectGarbageInternal **18,95%**. Các children shares có thể chồng lấn; coroutine stack không luôn giữ toàn bộ logical parent. Không cộng chúng thành phân rã 100%, không đổi CPU sample share thành wall time, không áp dụng trace overview này cho edit/transfer/UI. Bằng chứng hỗ trợ giảm materialization/đọc lặp, không chứng minh một index đơn lẻ sẽ giải quyết toàn bộ latency.

`meminfo-0.txt` bị IOException timeout: **BLOCKED một supplemental cached-process snapshot**, không báo PSS=0. Bốn meminfo UI còn lại có dữ liệu; năm backend endpoint PSS đều đo được. Recomposition, true peak, allocation attribution và leak detection vẫn NOT MEASURED, không phải PASS.

## H. Confirmed bottlenecks

P38-01 (High): full timeline/header materialization và repeated replay/validation; P38-02 (High): history scan/GROUP/ORDER trước LIMIT; P38-03 (Medium/High): repeated eager overview reads; P38-04 (High backend): Account Detail materialize tới 79.999 rows. P38-05 (Medium): global ledger validation trên read paths. Source, EXPLAIN, runtime counters, latency/component data và sampled CPU bổ sung cho nhau. Không có bằng chứng unbounded client N+1 trên từng transaction ở overview; category K/recent 5 fan-out được ghi riêng.

P38-06 (composite index benefit) còn SUSPECTED về mức cải thiện. P38-07 immediate read transaction là CONFIRMED cấu trúc, lock-wait bottleneck vẫn hypothesis. Account Detail render blocking cũng chưa được targeted trace xác nhận.

## I. Proposed optimization plan

Ưu tiên giảm materialization/đọc lặp, rewrite bounded history query và chia sẻ immutable snapshot theo window/revision. Profile Account Detail riêng trước khi thay presentation; chỉ A/B index khi query shape cho thấy nhu cầu. Không tối ưu arithmetic/replay trước chỉ vì thấy loop trong source. Các ID, affected source/query, evidence, hypothesis, expected impact, risk và regression nằm trong PHASE38_OPTIMIZATION_PLAN.md; không có phần trăm cải thiện dự đoán nào được coi là kết quả đã đo. Mọi triển khai chờ scope 3.8.2 được phê duyệt.

## J. Financial integrity

Đã PASS **10 before/after snapshots**, **5 UI audit/cleanup protocols** và **5 final QA copy audits**. Những số lượng này là các checkpoint, không phải 20 JUnit methods độc lập. Không có financial mismatch trong các oracle checks. Kiểm tra balances từng historical prefix, transfer legs/atomic structure, total assets, income/expense windows, archived zero, opening dates/amounts, integer VND, header/ledger shape, integrity_check và foreign_key_check.

Final host audit còn so opening metadata với fixture gốc, net worth với công thức đóng `3.000.000.000 + max(0,(N-2)//5)`, đúng N deterministic operation IDs, không còn probe hoặc tombstone QA. Script chỉ đọc năm file `phase38-baseline-*.db` đã stop app và kiểm tra bản sao tạm; không mở mymoney.db. Host SQLite **3.50.4** của kiểm tra bổ sung khác Android **3.50.6**; mọi EXPLAIN trong audit vẫn là Android thực tế. Không lưu các bản sao database vào repository.

Mutation failures không bị bỏ qua để tiếp tục benchmark. Integer money dùng Long production/BigInteger hoặc Python integer oracle; Double chỉ cho latency/statistics/frame duration. Financial cycle dùng HCM half-open day 10→day 10; boundary/overflow/idempotency/migration còn được regression riêng. Không cache số dư hoặc làm yếu transaction validation.

## K. Regression

| Nhóm / đơn vị đếm | PASS | FAIL | SKIPPED | BLOCKED |
|---|---:|---:|---:|---:|
| Clean assembleDebug | 1 | 0 | 0 | 0 |
| lintDebug | 1 | 0 | 0 | 0 |
| Unit JUnit methods | 28 | 0 | 0 | 0 |
| Existing connected JUnit methods | 55 | 0 | 0 | 0 |
| Host process-kill protocols, before/after commit | 2 | 0 | 0 | 0 |
| Backend operation/dataset cells, 30 samples/cell | 100 | 0 | 0 | 0 |
| Diagnostic latency cells, 30 samples/cell | 25 | 0 | 0 | 0 |
| Android EXPLAIN extractions, 11 queries × 5 sizes | 55 | 0 | 0 | 0 |
| UI journey + one-probe audit/cleanup protocols | 5 | 0 | 0 | 0 |
| Final stopped-QA copy integrity audits | 5 | 0 | 0 | 0 |
| Read-only production snapshot audit | 1 | 0 | 0 | 0 |
| Supplemental cached-process meminfo snapshots | 4 | 0 | 0 | 1 |

Đây là các đơn vị đếm khác nhau, **không cộng thành tổng test count**. Startup 30 observations và 4.470 frame observations là profiling samples, không phải JUnit methods. Core benchmark là một JUnit method qua năm sizes; diagnostic là ba methods; UI audit là một method gọi năm lần. Sáu Phase38 test classes đều đã thực thi trong protocol riêng. CPU workload method PASS cả ba lần gọi; chỉ một sampling attempt có trace thành công. Những invocation/harness failures trước khi sửa được giữ riêng, không tính PASS và không biến thành financial failures.

Existing suite bao gồm randomized **10.000 attempts**, seed 3700..3709: **7.419 accepted / 2.581 business-rule rejections / 0 mismatches**; concurrency **900 requests**; additional races **70 rounds** (7 scenarios × 10). Các nhóm này nằm trong 55 methods, không phải cộng thêm 10.000 hoặc 970 tests. Migration, cancellation/rollback, FIN-37-001, historical balance/overflow, idempotency/tombstones và overview integration đều chạy lại.

Clean build/lint/unit wrapper PASS trong 2m16s; instrumentation wrapper PASS trong 4m37s (bao gồm setup/build/install, không dùng XML time=0 làm runtime). Lint: **0 errors, 5 warnings, 1 hint**; chưa nâng dependency hoặc sửa production để dọn warning. APK tồn tại và aapt dump badging xác nhận package com.mymoney.app, alpha.7/code 11, min26/target37. Final APK hashes và JUnit totals nằm trong `final-regression-summary.json`.

Lệnh final đã chạy:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.notClass=com.mymoney.app.data.local.ProcessRecoveryTest,com.mymoney.app.data.local.Phase38BaselineTest,com.mymoney.app.data.local.Phase38UiAuditTest,com.mymoney.app.data.local.Phase38QueryAuditTest,com.mymoney.app.data.local.Phase38AccountDetailBenchmarkTest,com.mymoney.app.data.local.Phase38ComponentProfileTest,com.mymoney.app.data.local.Phase38CpuWorkloadTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true" --no-daemon --max-workers=1
python scripts/phase37_recovery.py
python scripts/phase37_readonly_audit.py
python scripts/phase38_integrity_audit.py
```

Existing tests không bị xóa/tắt. notClass chỉ tách host-kill protocol và các Phase38 long/argument-driven protocols mới đã chạy riêng khỏi normal suite; không phải bỏ qua test chưa chạy. ProcessRecovery prepare bị kill có chủ đích, chỉ verifier/retry/integrity thành công mới tính host protocol PASS. Raw logs, unit XML, connected XML, counter excerpts và verifier outputs nằm trong thư mục results; reproduction benchmark chi tiết trong README tại đó.

## L. Files changed

18 source/script/document paths: sáu Phase38 test classes + Phase38Queries.kt trong androidTest; Phase38BenchmarkActivity mới và debug manifest thêm activity; sáu `scripts/phase38_*.py`; ba `docs/PHASE38_*.md`. Raw CSV/JSON/CPU trace/JUnit/log evidence và README ở `benchmarks/results/phase38-20261208/` là nhóm artifact riêng.

Không sửa src/main, schemas, build.gradle.kts, version catalog hoặc Gradle configuration. Không commit/branch/push, không đổi version/schema/production dependencies. Không lưu APK, database, signing key, local.properties hoặc build directories vào nhóm thay đổi.

## M. Risks/limitations

Emulator debug, query-counter overhead, sequential warm JIT/cache, chỉ một mixed distribution, 30 samples không đủ mọi tail event. Startup ít samples và có proxy endpoint; so sánh before/after phải giữ cùng harness/conditions. Không lấy số liệu Phase 3.7 khác dataset/method làm before/after.

Session đã bị ngắt ở journey 50k. Các lượt resume headless gặp System UI ANR, dùng SwiftShader khác renderer gốc và sau đó emulator bị thay thế/reboot giữa lượt. Những lượt này được giữ trong `harness-attempts/`, **không tính vào startup/frame summary hay PASS**. Lượt hợp lệ ở 50k/100k đã dùng lại NVIDIA GTX 1650 renderer như baseline và boot ID ổn định tới final verification; metadata resume nằm trong `resume-environment.json` và `final-regression-summary.json`. Hai bộ lớn chạy ở process/emulator session khác ba bộ nhỏ: không dùng chênh lệch startup giữa các size như một thí nghiệm scaling được kiểm soát hoàn toàn. Không quy ANR của System UI thành defect My Money.

## N. GO/NO-GO cho Phase 3.8.1

**Đề xuất GO cho baseline/audit Phase 3.8.1.** Source + actual Android plans + counters + 30-sample latency cells + component timings + sampled CPU cung cấp bằng chứng nhất quán để chọn hướng tối ưu. Financial audits và existing regression/host kill đều PASS, không còn blocker đối với mục tiêu baseline. Một supplemental meminfo timeout và các metric NOT MEASURED được công khai; chúng không che một financial/regression failure. Các hướng tối ưu chính không phụ thuộc vào số đo startup ít mẫu hoặc một ảnh memory lỗi.

Latency còn vượt preliminary targets; đây không phải gate cứng của phase này. Chưa có số liệu physical-device/release để đổi SLA hợp lý: giữ targets làm tham khảo, so before/after cùng harness/conditions, rồi xác nhận lại trên thiết bị/build mục tiêu trước khi đặt release gate. Không gọi acceptance baseline này là chứng nhận mọi UI đạt hiệu năng yêu cầu.

## O. Recommended scope cho Phase 3.8.2

Review P38-01/02/03 trước: bounded read projections/history query shape và giảm duplicated immutable snapshots; lập từng thay đổi nhỏ, đo read/write/storage/UI lại cùng fixture và giữ toàn bộ financial regression. Account Detail backend là High nhưng cần targeted render profile trước scope UI. Index/replay/isolation/cache changes cần thiết kế và review riêng; không bỏ historical/overflow/idempotency guards để đạt target.

**Dừng tại đây, chờ review/phê duyệt trước Phase 3.8.2.** Không triển khai tối ưu production, commit, tạo branch hoặc push trong lượt này.

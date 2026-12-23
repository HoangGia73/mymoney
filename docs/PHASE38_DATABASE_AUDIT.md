# PHASE 3.8.1 — SQLITE / ROOM DATABASE AUDIT

## Phạm vi và baseline

Audit trên source tại commit `3e5d08e`, Room schema v3; chỉ thêm mã benchmark/QA. Không sửa Engine, business rules, production DAO, index, migration hoặc UI. Bằng chứng thô: `benchmarks/results/phase38-20261208/phase38-results-*.json` (`sqlite_schema`, `query_plans`, `pragmas`) và `phase38-extra-query-plans.json` sau khi chạy audit bổ sung.

Phân loại: **CONFIRMED** là hành vi/cấu trúc được quan sát bằng source + query plan/counter/timing khi có; **SUSPECTED** là giả thuyết chưa được đo/attribution đầy đủ; **NOT FOUND** là không tìm thấy trong phạm vi đã audit, không phải chứng minh không thể xảy ra.

## Data flow và độ phức tạp

| Lớp | Đường đi hiện tại | Tăng theo dữ liệu | Phân loại |
|---|---|---|---|
| Entities | Header transactions, ledger_entries, accounts, categories, app_state, operation_tombstones | Header N, ledger ~1,4N trong fixture | CONFIRMED schema/source |
| Balance read | Engine → validateStorage → ledger timeline join → groupBy account → BalanceCalculator.sortedWith → checked Long replay | O(N) đọc, O(sum m log m) sort theo account | CONFIRMED đường đi/source và full scan plan; tỷ lệ CPU từng bước chưa đo |
| Overview | Snapshot balances + đọc accounts lần nữa + toàn bộ headers + category lookup + sort recent + 5 entry lookups | Full headers/ledger; lookup thêm theo số category và 5 recent | CONFIRMED query histogram và source |
| Cycle totals | Global storage validation rồi truy vấn range và fold income/expense | Validation theo toàn bộ N, fold theo số header trong range | CONFIRMED source/plan; không mặc định range index là đủ |
| Create/transfer | Một Room transaction cho lookup UUID/tombstone, validate, all timelines, replay trước/sau và ghi header/entries | Replay toàn bộ; affected accounts replay thêm | CONFIRMED source; chưa phân tách exclusive CPU |
| Edit/delete | Loại posting cũ khỏi toàn bộ timeline/header và replay/bucket mọi financial cycle | O(N) và sort/bucket nhiều lần | CONFIRMED source và scaling measured; không được bỏ historical validation |
| Global history | DAO joins/group, correlated subqueries, optional OR filters, ORDER, LIMIT 250 | SQLite vẫn có thể scan/group trước LIMIT | CONFIRMED actual Android EXPLAIN |
| Account Detail | AccountRepository history không LIMIT; combine account/history/balances; UI forEach mọi item | Toàn bộ lịch sử account được materialize; UI tree không lazy | CONFIRMED cấu trúc; mức block/render của màn này SUSPECTED khi chưa profile riêng |
| ViewModels | Wallet/editor/overview current/selected tạo các StateFlow Eagerly riêng | Nhiều overview/snapshot độc lập mỗi invalidation | CONFIRMED source; số query startup được probe đếm, không suy ra mọi emission đều thừa |
| Compose | collectAsStateWithLifecycle; history LazyColumn giới hạn 250; Account Detail non-lazy | Global history bounded UI; Account Detail unbounded UI | CONFIRMED source; recomposition count NOT MEASURED |
| Migrations | 1→2 thêm metadata/setup; 2→3 tombstones + reinstall guards | Không rebuild bảng tài chính | CONFIRMED source + existing migration regression |

## Query plans quan trọng

### History

Trong plan thực tế của `observeHistory`:

- `SCAN e` trên ledger entries.
- Tìm header/account/category bằng các index khóa chính.
- Correlated scalar subqueries cho account/destination/search; các lookup ledger dùng unique index `(transaction_id, account_id)` hoặc `(transaction_id, direction)`.
- `USE TEMP B-TREE FOR GROUP BY` và `USE TEMP B-TREE FOR ORDER BY`.

Đây là **CONFIRMED scan/sort trước kết quả 250 dòng**, không phải xác nhận từng correlated subquery thực thi cho mọi header trong mọi filter. Latency được đo bằng DAO production, plan dùng bản SQL sao chép nguyên văn và bind cùng kiểu tham số trên Android SQLite. Không dùng query plan của SQLite host để đại diện thiết bị.

Các filter `(:param IS NULL OR ...)` có cùng dạng query; bind account/category/date không đảm bảo planner chuyển thành indexed seek ở bảng dẫn. Xem từng plan, không suy luận từ tên index.

### Timeline và chronological headers

Timeline là join toàn bộ ledger/header. SQL không ORDER BY; Kotlin sort trong BalanceCalculator. Chronological header query cần thứ tự `(occurred_at,created_at,id)` nhưng index hiện tại là `(occurred_at,id)`, vì vậy có thể cần phần sort bổ sung. Chi tiết plan từng dataset trong JSON.

### Plain date range

`listInRange` có predicate start-inclusive/end-exclusive, ORDER `(occurred_at DESC,id DESC)` phù hợp index `(occurred_at,id)`. Plan dùng range index. Tuy vậy `getCycleTotals` gọi global ledger validation trước range, nên toàn bộ method không chỉ có chi phí range seek.

### Storage validation và account history

Audit bổ sung EXPLAIN nguyên văn `hasInvalidLedger` và account history trên các dataset QA. Validator có correlated COUNT/EXISTS theo transaction; transaction-prefix indexes giúp lookup nhưng vẫn kiểm tra toàn bộ header nếu không có vi phạm. Account history join theo account index nhưng không LIMIT, sort theo header timestamps và lookup counterparty transfer.

## Index, FK và constraints

- transactions: PK UUID; category_id index; `(occurred_at,id)`; unique `(source,external_reference)`.
- ledger_entries: PK UUID; unique `(transaction_id,account_id)`; unique `(transaction_id,direction)`; account_id index.
- accounts/categories: active/type/sort metadata indexes.
- FK: ledger→transaction CASCADE; ledger→account RESTRICT; transaction→category RESTRICT.
- Trigger kiểm tra amount INTEGER dương, type/direction/category/ledger consistency. Tombstone giữ operation ID đã xóa.

**NOT FOUND:** index rõ ràng có thể xóa an toàn như một duplicate hoàn toàn. Hai unique index ledger cùng prefix transaction_id bảo vệ hai constraint khác nhau; không gọi chúng là redundant chỉ vì cùng prefix. Cost ghi/index size có thật nhưng chưa được tách bằng A/B experiment.

**SUSPECTED candidate:** composite `(occurred_at,created_at,id)` có thể giảm chronological sort; không hứa giải quyết GROUP BY/sort của history hiện tại. Index category/time chỉ đánh giá lại sau khi prototype query shape mới và đo selectivity. Không tạo/xóa index trong phase này.

## Transaction boundaries và WAL

Posting/edit/delete/adjustment đi qua Engine và Room.withTransaction. Account setup/opening/archive cũng atomic. Không có DAO writes từ production Composable. UUID lookup, validation và ghi cùng transaction được giữ nguyên.

PRAGMA QA quan sát: schema user_version=3, journal_mode=wal, synchronous=1, wal_autocheckpoint=100, page_size=4096. Giá trị thực tế từng dataset lưu trong JSON; không mặc định giống mọi thiết bị. File DB và WAL được đo riêng trước close; close/checkpoint có thể thay đổi kích thước, không cộng trùng hoặc so file base đơn lẻ như tổng storage.

Không thay WAL/isolation/durability. Process death regression không phải kiểm thử mất điện/storage hardware failure. Không dùng checkpoint thủ công trong latency timed block.

## Hành vi chưa xác nhận / không tìm thấy

| Hạng mục | Kết luận |
|---|---|
| Per-transaction N+1 query trong overview | NOT FOUND: lookup category là distinct K, recent entry lookup tối đa 5; vẫn có bounded fan-out |
| Full history object materialization/sorting | CONFIRMED source, rows/query plans và scaling; exact allocation call stacks NOT MEASURED |
| Repeated startup snapshot reads | Đối chiếu startup SQL counters; source xác nhận nhiều subscriber Eagerly. Không đồng nhất với excessive recomposition |
| Excessive Flow emissions mỗi mutation | SUSPECTED; không có emission count end-to-end riêng cho mọi collector |
| Main-thread DB query được allow | NOT FOUND: không allowMainThreadQueries; Room coroutine queries dùng executor |
| Main-thread rendering/combining rất nặng | SUSPECTED cho Account Detail; frame metrics không tự xác định nguyên nhân CPU |
| Memory leak | NOT MEASURED: endpoint heap/PSS hoặc vài warm starts không đủ chứng minh leak |
| Pagination | NOT FOUND: LIMIT 250 là cap, không có keyset/offset page API |

## Tác động và an toàn khi đề xuất thay đổi

Query rewrite/index mới có thể tăng tốc đọc nhưng thêm chi phí ghi, WAL và dung lượng; phải đo trước/sau cùng dataset. Chia sẻ read model có thể giảm đọc lặp nhưng phải giữ snapshot transaction, invalidation và financial cycle. Aggregate SQL phải giữ checked Long semantics và lỗi overflow; không thay bằng Float/Double hoặc bỏ validation. Xem kế hoạch trong PHASE38_OPTIMIZATION_PLAN.md; chưa thực hiện tối ưu.

## Read transaction mode quan sát được

Query callback của getOverview ghi `BEGIN IMMEDIATE TRANSACTION` (kèm các transaction nội bộ invalidation). Source dùng chung FinancialRepository.transaction/Room.withTransaction cho cả reads và writes. **CONFIRMED:** snapshot read cũng có thể giữ reservation của writer connection; đây không phải bằng chứng mọi latency spike đều là lock wait. Query count mỗi sample có dao động do Room invalidation/background bookkeeping, vì vậy không diễn giải tổng count là exact exclusive query span. Số lần full-header/timeline SQL lặp trong startup là bằng chứng riêng đáng tin hơn cho duplicated reads.

Không đề xuất bỏ transaction hoặc hạ isolation để đạt target. Giảm số snapshot/subscriber trùng trước; bất kỳ reader-connection/deferred transaction design nào phải được review về snapshot consistency, concurrent writes, cancellation và memory amplification, không tự áp dụng ở 3.8.1.

## Diagnostic runtime bổ sung

Android SQLite thực tế là **3.50.6** trong lượt này. Account Detail trả 39.999 history rows tại 50k (median read model khoảng 1.610 ms) và 79.999 rows tại 100k (median khoảng 6.213 ms), 30 samples sau 3 warm-up, query counter tắt. Unbounded materialization và độ trễ backend của đường này là CONFIRMED; render-specific impact vẫn chưa có targeted Account Detail trace.

Component benchmark độc lập tại 100k: median validation transaction ~289 ms, timeline materialization ~2.089 ms, headers materialization ~1.202 ms, checked replay trên preload ~23 ms. Không cộng/trừ các median này để gán phần trăm trong getOverview: chúng có cache/GC/lifetime khác nhau và query callback tắt. Chúng hỗ trợ ưu tiên giảm đọc/materialization; không chứng minh comparator/replay luôn rẻ cho lịch sử backdated/disordered. Fixture hiện insert theo chronological order.

Startup probe runtime đã đếm 5 timeline queries và 4 full-header queries tới data-ready frame trong lần mở đầu dataset 0. Đây là bằng chứng repeated eager reads; không suy ra mọi Flow emission hoặc mọi recomposition đều dư thừa.

Trace CPU overview 50k bổ sung (`simpleperf-children-overview.txt`, 2.406 samples/lost 0) có listTimeline lambda 36,20%, listAllChronological lambda 26,68%, validator lambda 9,68%, GC CollectGarbageInternal 18,95% inclusive samples. Coroutines/GC/nested frames có thể overlap, không cộng percentages hoặc quy ra exclusive wall-clock latency. Chưa có allocation profiler hay targeted Account Detail/UI trace.

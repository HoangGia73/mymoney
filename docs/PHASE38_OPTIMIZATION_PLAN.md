# PHASE 3.8.1 — KẾ HOẠCH TỐI ƯU ĐỀ XUẤT

Đây là kế hoạch để review, không phải các thay đổi đã thực hiện. Engine/DAO/schema/index/UI production giữ nguyên trong 3.8.1. Mức độ causal attribution được ghi riêng: query plans chứng minh cấu trúc thực thi, không tự chứng minh phần trăm thời gian CPU từng hàm.

## Danh sách bottleneck và giả thuyết

| ID / severity | Affected operation / source | Evidence và trạng thái | Root cause hoặc hypothesis | Proposed fix / expected impact | Risk / regression bắt buộc |
|---|---|---|---|---|---|
| P38-01 High | Overview, balances, create/edit/delete/transfer; FinancialEngine.snapshot/post/validateReplacement/validateRemoval, BalanceCalculator | CONFIRMED đọc timeline/header toàn bộ và replay/sort; timing tăng theo N, GC và CPU overview trace hỗ trợ materialization cost. Exclusive wall-clock phase cost chưa đo | Số dòng/object, sort/group và repeated historical validation, không phải chỉ số query | Dựa trên trace overview, prototype read-path tránh materialize header ngoài window/recent; tái sử dụng immutable snapshot trong cùng transaction. Profile mutation riêng trước khi tối ưu replay. Giảm allocation/đọc lặp; chưa cam kết số ms | Không bỏ lịch sử/overflow checks. Full independent oracle, historical negatives, overflow/lifetime turnover, concurrency, atomicity, idempotency, process death |
| P38-02 High | TransactionDao.observeHistory, global search/filter/history | CONFIRMED Android EXPLAIN: SCAN ledger + TEMP B-TREE GROUP/ORDER; bounded LIMIT vẫn phải xử lý nhiều dòng | Query join/group rộng, optional OR predicates, substring search | Prototype chọn header IDs theo filter/order trước rồi join projection cho tập nhỏ; branch predicates với bound parameters. Đánh giá composite order index chỉ sau query rewrite. Giảm scan/sort và work trước LIMIT | Giữ một transfer/một dòng, tìm/lọc cả source và destination, stable timestamp ties, archived history, combined filters, no duplicates/missing rows |
| P38-03 Medium/High | MainActivity, WalletViewModel, TransactionEditorViewModel, OverviewViewModel | CONFIRMED nhiều Eagerly collectors; startup SQL counters là bằng chứng runtime về repeated reads. Tác động riêng chưa tách A/B | Wallet/editor/current/selected cùng xin overview/balance, selected=current vẫn có pipeline riêng | Share một immutable Room/Engine overview cho cùng window/revision; lifecycle-aware subscription. Kỳ khác dùng cache key riêng có invalidation, không mutable current_balance | Snapshot consistency, cycle switch/boundary, mutation refresh, loading/error/retry, config/process death, metadata/archive/reorder |
| P38-04 High backend; render cần profile thêm | AccountManagementUseCase.observeDetail + AccountScreens history forEach | CONFIRMED unbounded account history read/UI tree; median backend 6.213 ms/79.999 rows tại 100k. Render-specific blocking vẫn SUSPECTED | Nhiều history objects và Composables theo toàn bộ account lifetime | Đo Account Detail frame/memory riêng trước khi sửa; cân nhắc bounded/lazy presentation và independent cycle aggregation, giữ history truy cập được | Không giới hạn history rồi dùng phần bị cắt để tính cycle totals. Archive/restore, full history, stable sorting, historical totals |
| P38-05 Medium | FinancialRepository.validateStorage / TransactionDao.hasInvalidLedger trước reads | CONFIRMED full header validation plan; monthly range seek vẫn kèm global validation | Correlated checks trên toàn bộ DB mỗi lần đọc | Profile validator riêng và nghiên cứu cách giảm đọc lặp trong một immutable transaction snapshot; không tự bỏ guard. Validation revision/checkpoint hoặc schema design cần review riêng nếu đề xuất | Các test corrupt/incomplete ledger, negative stored history, wrong type/overflow phải vẫn phát hiện đúng; không chấp nhận stale validated state |
| P38-06 Low/Medium, SUSPECTED | Chronological ORDER / latestPostingAt | Order index thiếu created_at; plan có sort phụ. Latency contribution chưa được attribution | Index chưa khớp stable triple order; max-created lookup trong một occurrence bucket | A/B composite `(occurred_at,created_at,id)` trên QA sau approval; đo read/write/size/WAL. Không thêm index note cho LIKE '%...%' mà không chứng minh có ích | Migration v3→next nếu index production đổi, migration toàn tuyến v1, equal timestamps, write throughput và storage |

## Thứ tự đề xuất Phase 3.8.2

1. Review baseline, xác nhận thiết bị/build/targets và trace CPU overview 50k đã có. Bổ sung mutation/UI/allocation trace khi cần attribution riêng; không lấy GC count làm allocation call stack hoặc CPU sample share làm wall time.
2. Ưu tiên read-only query/read-model work có semantics không đổi: bounded history query shape (P38-02), bounded overview header reads và chia sẻ snapshot (P38-03). Làm từng thay đổi riêng, đo lại bằng cùng harness/dataset.
3. Chỉ thử index sau khi EXPLAIN query mới cho thấy nhu cầu. Mỗi index phải có migration và benchmark write/storage; không bỏ unique constraints ledger.
4. Profile Account Detail riêng trước khi thay UI; nếu lazy/bounded presentation làm thay đổi cách truy cập lịch sử cần review phạm vi.
5. Full Engine validation/replay optimization là phần rủi ro cao hơn, chỉ mở sau khi read work được đánh giá và có bằng chứng bottleneck còn lại. Không dùng mutable financial cache hoặc loại historical checks để đạt target.

## Điều kiện review trước khi sửa

- Người dùng phê duyệt scope 3.8.2; phase 3.8.1 dừng ở audit/measurement/docs.
- So before/after trên cùng emulator, build type, dataset, sample/warmup/query callback, clock và OS-cache condition. Không so trực tiếp benchmark income-only Phase 3.7 với mixed 3.8.1.
- Tách latency regression do index write cost, memory, query fan-out, startup và UI frames. Targets là preliminary, không ép financial correctness để đạt ms.
- Không thêm schema/cache revision mới mà chưa có thiết kế consistency, migration và rollback review.

## Acceptance gate cho mỗi tối ưu được phê duyệt

Giữ nguyên expected financial results và error codes; clean build/lint/28+ unit tests, toàn bộ existing Room regression, randomized ≥10.000 attempts, concurrency/races, process kill protocol, migration và UI/financial consistency. Invariants sau benchmark phải PASS. Không báo phần trăm cải thiện nếu khác điều kiện hoặc số mẫu chưa đủ; raw samples/seed phải được lưu trước và sau.

## Những việc chưa đề xuất triển khai ngay

Không FTS/cloud/paging feature mới, không đổi financial rules, không đổi amount sang floating point, không xóa database hoặc dùng dữ liệu người dùng để đo mutations. Pagination hiện chưa có; việc thêm API/UI paging cần phạm vi riêng thay vì gọi LIMIT 250 là pagination.

### P38-07 — Read snapshots dùng immediate transaction (Medium, CONFIRMED cấu trúc)

Affected: FinancialRepository.transaction/getOverview/getTotalAssets và read snapshots khi startup. Evidence: callback SQL `BEGIN IMMEDIATE TRANSACTION` + source Room.withTransaction dùng chung. Hypothesis: writer reservation/transaction queue khuếch đại latency khi nhiều eager snapshots và mutations cùng chạy; chưa có exclusive lock-wait attribution. Proposed action: ưu tiên coalescing/sharing/bounded reads; chỉ đánh giá reader transaction design sau khi có trace và review consistency. Expected impact: giảm work/lock duration, chưa cam kết số ms. Risk: đổi transaction model có thể làm mất snapshot consistency hoặc tăng đồng thời allocation. Required regression: immutable related indicators, concurrent reads/writes, historical checks, cancellation/process death và stale reads. Không đổi isolation trong phase này.

## Điều chỉnh ưu tiên từ diagnostic measurements

Tại 100k, standalone timeline/header materialization lớn hơn nhiều checked replay trên preload của fixture ordered. Vì vậy ưu tiên giảm số lần full materialization và bounded projections trước khi tối ưu vòng cộng Long/comparator. Không gán exclusive time percentages từ các component medians. Account Detail read model đã đo median ~6,2 giây/79.999 rows, nâng mức ưu tiên backend P38-04 lên **High**; phần render vẫn SUSPECTED và cần targeted trace.

CPU sampling overview 50k đã thành công qua shell `simpleperf --app`: 2.406 samples, lost 0, có raw DWARF trace và self/children/callgraph reports. Inclusive listTimeline 36,20%, listAllChronological 26,68%, validator 9,68%, GC 18,95% trong trace này củng cố ưu tiên materialization/đọc lặp. Children có overlap và coroutine attribution bị giới hạn; không cộng thành exclusive cost hoặc ngoại suy sang mutation/UI. Run-as/property, output-path và report-flag failures trước đó được giữ riêng; không đổi kernel/security properties.

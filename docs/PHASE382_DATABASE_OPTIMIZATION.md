# Phase 3.8.2 — Tối ưu truy cập Room và SQLite

## Phạm vi và nguồn đối chiếu

Mốc đối chiếu là 3e5d08e cùng các tệp 3.8.1 chưa commit. Phiên bản 0.3.0-alpha.7 (11), schema v3. Bảo toàn 106 SHA-256 được kê trong bộ chứng cứ ngày 08/12. Mọi số đo mới nằm trong [thư mục 15/12](../benchmarks/results/phase382-20261215/). [Bảng hiệu năng](PHASE382_PERFORMANCE_COMPARISON.md) ghép mỗi thay đổi với kết quả đầu cuối. Các thay đổi được đo cùng nhau nên không quy toàn bộ chênh lệch cho riêng một câu SQL.

## P38-02 và P38-06 — Lịch sử chung

TransactionDao trước đây nối tất cả các chân sổ, nhóm theo ID rồi tìm tài khoản nhiều lần bằng truy vấn con. Phép chiếu RECORDS dùng transactions làm vòng ngoài. Khóa duy nhất (transaction_id, direction) của v3 và kiểm tra số chân của Engine đảm bảo giao dịch chuyển tiền có đúng một dòng OUT. LEFT JOIN lấy dòng IN và tên đối tác. Các loại khác lấy chân duy nhất, kể cả điều chỉnh giảm. Cùng phép chiếu được dùng cho chi tiết đơn. Bộ lọc tài khoản và tìm kiếm xét cả hai bên, giữ LIKE và các biên ngày cũ.

Câu truy vấn có LIMIT, sắp giảm theo (occurred_at, created_at, id). Với khóa cuối (x,y,z), lấy thời điểm nhỏ hơn x hoặc cùng x và cặp (created_at,id) nhỏ hơn (y,z). Điều kiện ngoài <= x cho phép tìm điểm bắt đầu bằng chỉ mục. So sánh nghiêm ngặt loại dòng cuối trang cũ. Khóa UUID phân biệt cả hai timestamp trùng nhau. Lịch sử chung vẫn hiển thị tối đa 250 theo giao diện hiện tại. DAO hỗ trợ đọc tiếp. Mỗi lần đổi dữ liệu phải bắt đầu lại nếu cần duyệt một phiên bản mới của tập dữ liệu. Cursor không cố định một phiên bản xuyên nhiều lần ghi.

Không thêm chỉ mục. Chỉ mục hiện có (occurred_at,id) không bao phủ created_at. Trường hợp rất nhiều giao dịch cùng timestamp vẫn cần sắp trong nhóm. Bộ lọc ít kết quả hoặc tìm chuỗi con có thể thăm nhiều dòng. Phải đo thêm dung lượng, WAL, tốc độ ghi và lập kế hoạch migration trước khi đề nghị thay đổi schema.

## P38-04 — Chi tiết tài khoản

AccountRepository, AccountManagementUseCase, AccountModels, AccountViewModels, AccountScreens và MyMoneyApp thay ba nguồn phát rời rạc bằng một lần đọc trong Room transaction khi có invalidation. Engine.getBalances dùng cùng transaction Room lồng nhau. Metadata, số dư đã kiểm tra, tổng kỳ và trang lịch sử thuộc cùng trạng thái. Chỉ lấy loại và số tiền của thu, chi trong kỳ của tài khoản. Cộng bằng Math.addExact. Chuyển khoản và điều chỉnh không vào báo cáo. Quyền sửa dựa vào sự tồn tại bút toán trên toàn tài khoản, kể cả khi trang trống.

Đọc tối đa 251 dòng, dùng dòng dư nhận biết còn trang. Màn hình chỉ dựng tối đa 250 mục. Hai nút trước/sau giữ đường truy cập lịch sử cũ. ViewModel chỉ lưu khóa trang, hủy lần đọc cũ khi đổi trang và về đầu sau invalidation. Mỗi lần chuyển trang vẫn kiểm tra lịch sử tài chính. Chi phí thao tác này không tương đương việc chỉ đọc một trang DAO.

## P38-01, P38-05 và P38-07 — Dashboard và ghi sổ

FinancialRepository, FinancialEngine và TransactionDao giữ nguyên withTransaction, kiểm tra opening, hasInvalidLedger, đối chiếu tài khoản lưu trữ, từng số dư lịch sử và tổng tài sản. Dashboard dùng một danh sách tài khoản. DISTINCT category_id vẫn kiểm tra mọi danh mục từng được tham chiếu, kể cả ngoài kỳ. Thay tải toàn bộ header bằng các trường báo cáo trong khoảng và 5 header mới nhất trên toàn sổ. Khoảng SQL bao gồm hai đầu theo mili giây, sau đó so Instant chính xác với khoảng nửa mở để giữ cả biên dưới mili giây. Không dùng SUM kiểu thực. Mỗi nhóm danh mục, tổng thu và tổng chi đều cộng có kiểm tra.

Khi tạo, số dư trước ghi đã qua kiểm tra toàn bộ tiền tố theo thứ tự chuẩn. Nếu không có dòng muộn hơn, nextCreatedAt đặt dòng mới sau mọi dòng cùng thời điểm. Chỉ còn đúng một tiền tố mới cần kiểm tra trên từng tài khoản. Kiểm tra đủ tiền trước phép trừ và dùng phép toán Long có kiểm tra cho cả hai chiều. Với ghi lùi ngày có dòng muộn hơn, vẫn phát lại toàn bộ lịch sử đề xuất. Tổng tài sản và tổng báo cáo được kiểm tra trước khi ghi trong cùng giao dịch.

Sửa và xóa vẫn phát lại mọi bút toán đề xuất. Truy vấn proposed loại ID cũ, chỉ đọc thu và chi theo thời gian. Khi đổi kỳ mới tính lại mốc ngày 10 tại Asia/Ho_Chi_Minh. Trong từng kỳ, cộng ứng viên vào đúng loại trước các số tiền còn lại. Mọi số tiền dương nên đổi thứ tự không đổi khả năng tràn. Kỳ chỉ có ứng viên luôn vừa Long vì ứng viên đã là Long dương. Giữ nguyên lỗi AMOUNT_OVERFLOW, rollback, tombstone và kiểm tra phiên bản sửa. Không lưu checkpoint, không bỏ guard P38-05 hoặc đổi isolation P38-07.

## P38-03 — Nguồn đọc dùng chung

MainActivity và Phase38BenchmarkActivity tạo OverviewViewModel trước hai use case. AccountManagementUseCase và TransactionManagementUseCase cùng nhận luồng immutable kỳ hiện tại. Khi Thống kê chọn kỳ hiện tại, selected dùng current. Chọn kỳ khác truy vấn riêng theo cửa sổ. TransactionViewModels và danh sách lưu trữ chỉ theo dõi khi có người dùng dữ liệu, xóa replay khi ngừng. Room invalidation vẫn kích hoạt lần đọc mới. Không có bảng hay cache số dư mới.

## Kiểm tra đối chiếu

Phase382RegressionTest dùng danh sách header sắp đầy đủ làm đối chứng, số tiền kỳ tính từ fixture, kiểm tra cặp timestamp trùng, chuyển tiền, sửa ngày, xóa, biên nano giây, truy cập đồng thời, làm mới ViewModel và rollback khi tràn hoặc âm lịch sử. Phase38AccountDetailBenchmarkTest kiểm tra riêng tất cả ID theo thứ tự ngoài đồng hồ đo. Phase38QueryAuditTest thu SQL thực và tham số từ Room rồi chạy EXPLAIN QUERY PLAN trên Android. Trong phase38-results-*.json, query_plans lịch sử là SQL đối chứng 3.8.1 do harness gốc lưu. Kế hoạch mới nằm trong phase382_room_sql của phase38-extra-query-plans.json. Kết quả thực thi và giới hạn được ghi trong [biên bản nghiệm thu](PHASE382_ACCEPTANCE_REPORT.md).

## Kế hoạch thực thi Android trước và sau

Đối chiếu query_plans, phase38-extra-query-plans.json của hai đợt và SQL lấy từ callback. Nhãn SCAN dưới đây là lựa chọn của SQLite, không phải phép đếm dòng động.

| ID | Trước | Sau | Chỉ số đối chiếu |
|---|---|---|---|
| P38-02 | SCAN e, tìm header bằng PK, truy vấn con lặp, B-tree GROUP BY và ORDER BY | SEARCH t theo index_transactions_occurred_at_id, tìm chân sổ theo transaction_id/direction, không GROUP BY, B-tree cho 2 khóa cuối. Chi tiết dùng PK | history_latest_250, history_search, history_account, history_category, history_dates, transaction_detail |
| P38-04 | SEARCH e theo account_id, tra ngược từng header, truy vấn con lấy đối tác và sort toàn bộ | SEARCH t theo occurred_at, tìm chân bằng (transaction_id,account_id), LEFT JOIN lấy đối tác. Tổng kỳ dùng range seek và covering index chân sổ | account_detail_read_model |
| P38-01 và P38-06 | Đọc header toàn sổ theo chỉ mục thời gian, sort thêm cho created_at,id, sau đó sort trong Kotlin | Báo cáo dùng range seek, DISTINCT dùng covering category index. Truy vấn LIMIT 5 vẫn SCAN transactions và USE TEMP B-TREE FOR ORDER BY. Chỉ 5 header sang Kotlin. proposed quét index thời gian một lượt, không sort thêm | dashboard_snapshot, monthly_statistics, yearly_statistics, reopen_first_overview_os_cache_warm, edit_transaction, delete_transaction |
| P38-01 và P38-05 | SCAN t với hai kiểm tra tương quan theo chỉ mục, SCAN ledger và tìm header bằng PK | Giữ hai kế hoạch cho các bất biến toàn cục. Khi nối cuối chỉ giảm phép phát lại ở Kotlin, không giảm lượng ledger đọc | create_income, create_expense, transfer, all_account_balances, net_worth |
| P38-03 và P38-07 | Nhiều collector khởi tạo giao dịch đọc độc lập | Cùng SQL Dashboard mới, chia sẻ luồng kỳ hiện tại. Không đổi BEGIN IMMEDIATE | startup, số callback tới khung dữ liệu |

P38-06 vẫn là giả thuyết về đóng góp thời gian riêng. Không cưỡng ép kế hoạch bằng INDEXED BY hoặc đổi schema từ một lần đo. P38-05 và P38-07 chưa được giải quyết triệt để. Chi phí đọc ở tài khoản hiếm và nhóm timestamp lớn cần khảo sát riêng.

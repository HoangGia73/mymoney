# Quy tắc tài chính My Money

Các tài khoản quản lý tiền thực có. Số dư bằng 0 VND hợp lệ. Phase 3.4 áp dụng các quy tắc của `FinancialEngine` cho toàn bộ vòng đời thu nhập, chi tiêu và đối soát số dư.

| Mã | Quy tắc | Thực thi trong Phase 3.2 |
| --- | --- | --- |
| FIN-001 | Tài khoản tiền thực không được có số dư âm. | Engine kiểm tra số dư hiện tại và từng mốc lịch sử của các tài khoản bị ảnh hưởng khi ghi giao dịch mới. |
| FIN-002 | Số tiền giao dịch phải lớn hơn 0. | Engine kiểm tra yêu cầu và SQLite trigger kiểm tra cả header và ledger entry. |
| FIN-003 | Số dư mở sổ không được âm. | SQLite trigger kiểm tra `opening_balance >= 0`. |
| FIN-004 | Chi tiêu không vượt số dư khả dụng. | Engine kiểm tra trong cùng transaction với thao tác ghi. Chi tiêu hết số dư hợp lệ. |
| FIN-005 | Chuyển tiền không vượt số dư tài khoản nguồn. | Engine kiểm tra số dư nguồn và đích trong cùng transaction với thao tác ghi. |
| FIN-006 | Tài khoản nguồn và đích phải khác nhau. | Engine kiểm tra hai tài khoản. Unique index `(transaction_id, account_id)` bảo vệ ở tầng lưu trữ. |
| FIN-007 | Chuyển tiền nội bộ không làm thay đổi tổng tài sản. | Engine kiểm tra tổng tài sản và tạo đúng hai vế trái chiều, cùng số tiền. Trigger kiểm tra từng vế khớp với header. |
| FIN-008 | Chuyển tiền nội bộ không tính vào thu nhập hoặc chi tiêu. | Engine báo cáo thu chi từ header `INCOME` và `EXPENSE`. `TRANSFER` có `category_id` trống. |
| FIN-009 | Không dùng `Float` hoặc `Double` để lưu tiền. | Tiền dùng `Long` có kiểm tra tràn số và SQLite `INTEGER`. Trigger từ chối tiền lưu dưới dạng SQLite `REAL`. |
| FIN-010 | Các thay đổi tài chính liên quan phải cùng database transaction. | Engine gộp đọc, xác thực và ghi toàn bộ giao dịch. Lỗi một vế rollback cả header và các vế đã ghi. |
| FIN-011 | Chống ghi trùng và cho phép các giao dịch thủ công cùng số tiền. | Engine dùng operation UUID làm khóa chính. Retry cùng UUID và nội dung trả lại kết quả cũ. Nội dung đổi trả conflict. Tích hợp tham chiếu từ ngân hàng thuộc phase sau. |
| FIN-012 | Sửa hoặc xóa không được làm số dư hiện tại hay lịch sử âm. | Engine loại tác động cũ, áp dụng lịch sử dự kiến mới và replay từng tài khoản trước khi thay header/ledger hoặc xóa. |
| FIN-013 | Không tự động xóa database khi migration thất bại. | Room chỉ dùng migration đăng ký tại `DatabaseMigrations`. Thiếu migration gây lỗi mở database. |
| FIN-014 | Không dùng `abs`, `coerceAtLeast` hoặc thủ thuật tương tự để che số dư âm. | Engine tính biến động có dấu và báo lỗi cho lịch sử không nhất quán. |
| FIN-015 | Số dư đầu kỳ không tính vào thu nhập. | Báo cáo chu kỳ chỉ tính từ header giao dịch. Số dư đầu nằm trong `accounts`. |
| FIN-016 | Giao dịch nhập lùi ngày không được gây số dư lịch sử âm hoặc ghi trước mốc mở sổ. | Engine kiểm tra `opening_at` của mọi tài khoản liên quan và tính lại số dư sau từng vế ledger. |
| FIN-017 | Điều chỉnh số dư không giả dạng thu nhập/chi tiêu. | `ADJUSTMENT` có category trống, một vế ledger, lý do bắt buộc và bị loại khỏi cycle totals; UI không cho sửa/xóa adjustment. |
| FIN-018 | Xóa không làm mất tính idempotent của operation ID. | Engine ghi payload vào `operation_tombstones` cùng transaction xóa. Retry khớp trả receipt mà không insert; payload khác trả conflict. |

## Đọc dữ liệu tài chính Phase 3.6

- `FinancialEngine.observeOverview` đọc tài khoản, số dư hiện tại, header giao dịch và danh mục trong cùng một Room transaction; Home và Statistics dùng cùng định nghĩa tổng tài sản, thu, chi và dòng tiền ròng.
- Tổng tài sản là tổng số dư tài khoản, kể cả tài khoản đã lưu trữ (chỉ được lưu trữ ở số dư 0). Thu/chi chỉ cộng header `INCOME`/`EXPENSE` trong khoảng `[start, end)` của chu kỳ theo `Asia/Ho_Chi_Minh`; opening balance, transfer và adjustment không nằm trong thu/chi.
- Danh sách gần đây sắp theo `occurred_at`, `created_at`, `id` giảm dần và mỗi header transfer xuất hiện một lần. Tỷ trọng chỉ tính ở lớp hiển thị khi mẫu số dương; tiền vẫn được tính bằng `Long` có kiểm tra tràn số.
- Wallet và dữ liệu số dư của form giao dịch lấy từ snapshot Engine. Trạng thái riêng tư ẩn số tiền và biểu đồ trên các màn hình tài chính, nhưng không cản trở nhập số tiền trong form.

## Quản lý giao dịch Phase 3.4

- Create, edit, delete và adjustment đều đọc, xác thực và ghi trong một `Room.withTransaction`; UI không gọi DAO và không sửa ledger trực tiếp.
- Edit chỉ hỗ trợ `MANUAL` income/expense, giữ type, ID, source, external reference và `created_at`; `expectedUpdatedAt` ngăn stale update. Tài khoản đích phải active.
- Delete chỉ hỗ trợ manual income/expense. Engine kiểm tra mọi số dư hiện tại/lịch sử, trạng thái tài khoản và tổng có overflow trước khi ghi tombstone rồi cascade ledger.
- Adjustment nhận số dư thực tế không âm và lý do bắt buộc. Chênh lệch 0 không tạo header; tăng/giảm dùng một vế `IN`/`OUT` tại thời điểm hiện tại.
- Lịch sử truy vấn ở Room với bộ lọc kết hợp, khoảng `[start, end)`, thứ tự `occurred_at`, `created_at`, `id` giảm dần và giới hạn 250 kết quả.

## Chuyển tiền nội bộ Phase 3.5

- Transfer không phí là một header `TRANSFER` với đúng hai ledger entries: `OUT` nguồn và `IN` đích, cùng amount. Không tính vào thu hoặc chi, không thay đổi tổng tài sản.
- Tạo, sửa và xóa transfer đọc dữ liệu, kiểm tra số dư hiện tại và replay toàn bộ lịch sử tài khoản trong một Room transaction. Sửa giữ ID và `created_at`, kiểm tra `updated_at` để từ chối stale edit. Xóa ghi tombstone cùng transaction.
- Lịch sử toàn cục trả một dòng cho mỗi transfer; lọc tài khoản và tìm kiếm xét cả nguồn lẫn đích. Lịch sử từng tài khoản hiển thị hướng tiền tương ứng.
- Phí chuyển tiền **DEFERRED**; không có trường phí trên form. Phí cần transaction `EXPENSE` liên kết và migration riêng để bảo toàn atomicity và idempotency.

## Quy tắc quản lý tài khoản Phase 3.3

- Opening balance dùng `Long`, không âm, được lưu trực tiếp trên `accounts` và không tạo transaction `INCOME` hay ledger entry.
- Account setup cập nhật đủ bốn tài khoản mặc định và `app_state.account_setup_complete` trong một Room transaction. Tổng bằng 0 vẫn là trạng thái đã hoàn tất hợp lệ.
- Tên, mô tả, màu và icon có thể đổi mà không tác động số dư. Loại, opening balance và opening date chỉ đổi khi tài khoản chưa có ledger entry; kiểm tra và cập nhật nằm trong cùng transaction.
- Thêm hoặc đổi opening balance kiểm tra tổng tài sản bằng phép toán `Long` có kiểm tra tràn. Không dùng giá trị tuyệt đối hoặc clamp để che dữ liệu lỗi.
- Lưu trữ là soft-delete qua `is_active`. Financial Engine tính và kiểm tra số dư trong cùng transaction với cập nhật trạng thái; chỉ số dư đúng 0 ₫ được lưu trữ. Ledger và lịch sử không bị xóa, và tài khoản có thể khôi phục.
- `sort_order` được ghi vào Room. Wallet chỉ tổng hợp tài khoản active từ snapshot số dư của Financial Engine và xử lý tổng bằng 0 mà không chia cho 0.

## Giao diện lập trình và lỗi

- `recordIncome`, `recordExpense` và `transfer` nhận `UUID` từ bên gọi. Tạo một UUID cho mỗi thao tác mới và giữ nguyên khi retry. Nội dung so sánh gồm loại, tài khoản và chiều các vế, số tiền, danh mục, thời điểm và ghi chú. Engine tra UUID trước khi xét các điều kiện có thể đã thay đổi, ví dụ tài khoản đã ngừng hoạt động sau lần ghi đầu tiên.
- Engine chấp nhận thời điểm giao dịch tới mili giây UTC trong phạm vi `Long`, từ mốc mở sổ đến thời điểm do `Clock` cung cấp. `getBalanceAt` bao gồm mọi vế có `occurred_at` bằng mốc truy vấn. Số dư tại thời điểm trước mở sổ là 0 VND.
- `getBalance`, `getBalanceAt`, `getTotalAssets` và `observeBalances` lấy số dư từ ledger. Tài khoản đã ngừng hoạt động vẫn được tính vào tổng tài sản. `FinancialCycleCalculator` cung cấp chu kỳ hiện tại, trước và sau. `getCycleTotals` trả về thu, chi và chênh lệch cho khoảng `[start, end)`.
- Engine kiểm tra số dư sau từng vế, tổng tài sản hiện tại và luồng thu hoặc chi của chu kỳ chịu ảnh hưởng bằng phép toán `Long` có kiểm tra. Giá trị đề xuất vượt miền trả `AMOUNT_OVERFLOW`. Số dư âm trong lịch sử đã lưu, ledger thiếu vế và phép tính tràn từ dữ liệu đã lưu trả `DATA_INTEGRITY_ERROR`.
- `FinancialResult` trả thành công hoặc `FinancialError` kèm thông báo tiếng Việt. Engine kiểm tra và ghi ở cùng Room transaction để các thao tác đồng thời nhìn thấy trạng thái đã commit. Khi Room không ghi được, lỗi trả về có mã `DATABASE_ERROR`, còn lỗi hủy coroutine được truyền tiếp.

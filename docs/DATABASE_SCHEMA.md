# Cơ sở dữ liệu My Money

My Money lưu dữ liệu cục bộ trong `mymoney.db`, schema Room v1. Ứng dụng dùng một instance Room với application context. Khi khởi chạy, ứng dụng khởi tạo dữ liệu mặc định trên luồng I/O. Năm màn hình Phase 3.1 vẫn sử dụng dữ liệu mẫu trong bộ nhớ.

## Bảng và trường

| Bảng / Entity | Trường |
| --- | --- |
| `accounts` / `AccountEntity` | `id`, `name`, `type` (`BANK`, `SAVINGS`, `CASH`), `opening_balance`, `opening_at`, `icon`, `color`, `is_active`, `sort_order`, `created_at`, `updated_at` |
| `categories` / `CategoryEntity` | `id`, `name`, `type` (`INCOME`, `EXPENSE`), `icon`, `color`, `is_active`, `sort_order`, `created_at`, `updated_at` |
| `transactions` / `TransactionEntity` | `id`, `type` (`INCOME`, `EXPENSE`, `TRANSFER`), `amount`, `category_id` (nullable), `occurred_at`, `note` (nullable), `source` (`MANUAL`, `BANK_NOTIFICATION`), `external_reference` (nullable), `created_at`, `updated_at` |
| `ledger_entries` / `LedgerEntryEntity` | `id`, `transaction_id`, `account_id`, `direction` (`IN`, `OUT`), `amount`, `created_at` |

Mỗi `id` là khóa chính UUID lưu dưới dạng `TEXT`. UUID ngẫu nhiên cho bản ghi mới giúp giữ ID ổn định qua sao lưu và khôi phục trong tương lai. Bản ghi mặc định dùng UUID tạo từ namespace của ứng dụng và khóa nội bộ cố định. Đổi tên hoặc ẩn bản ghi không thay đổi ID. Hai danh mục «Khác» có khóa riêng theo loại.

Số tiền VND dùng `Long` và SQLite `INTEGER`, số tiền mở sổ có thể bằng 0. Thu nhập có một vế `IN`, chi tiêu có một vế `OUT`, chuyển tiền có một vế mỗi chiều ở hai tài khoản khác nhau. Hai vế chuyển tiền dùng cùng số tiền của header. Thu và chi phải tham chiếu danh mục đúng loại. Chuyển tiền có `category_id = NULL`.

Số dư lấy từ `opening_balance + SUM(IN) − SUM(OUT)`, không có cột `current_balance`. Tổng ledger `IN` và `OUT` phản ánh mọi biến động của một tài khoản, gồm cả các vế chuyển tiền. Báo cáo thu chi thực tế sẽ phân loại theo `transactions.type`.

`Instant` lưu dưới dạng Unix milliseconds UTC. Chu kỳ theo `Asia/Ho_Chi_Minh` từ 00:00 ngày 10 đến 00:00 ngày 10 tháng kế tiếp. DAO lọc `occurred_at >= start` và `occurred_at < end`. Ứng dụng dùng múi giờ này để xác định ngày tài chính mà không đổi cài đặt thiết bị.

## Khóa ngoại và indexes

| Quan hệ | Chính sách khi xóa |
| --- | --- |
| `ledger_entries.account_id` → `accounts.id` | `RESTRICT` giữ lịch sử tài khoản. Dùng `is_active` để ẩn tài khoản. |
| `transactions.category_id` → `categories.id` | `RESTRICT` giữ liên kết danh mục cũ. Dùng `is_active` để ẩn danh mục. |
| `ledger_entries.transaction_id` → `transactions.id` | `CASCADE` giữ header và các vế đồng bộ khi xóa. Financial Engine sẽ kiểm tra số dư hiện tại và lịch sử trước khi cho phép xóa. |

Các khóa ngoại dùng `NO ACTION` khi cập nhật ID.

| Bảng | Index ngoài khóa chính | Mục đích |
| --- | --- | --- |
| `accounts` | `(is_active, sort_order)` | Liệt kê theo trạng thái và thứ tự |
| `categories` | `(type, is_active, sort_order)` | Liệt kê theo loại, trạng thái và thứ tự |
| `transactions` | `(category_id)`, `(occurred_at, id)`, unique `(source, external_reference)` | Khóa ngoại, truy vấn theo khoảng, chống trùng khi có mã tham chiếu |
| `ledger_entries` | `(account_id)`, unique `(transaction_id, account_id)`, unique `(transaction_id, direction)` | Lịch sử tài khoản, khóa ngoại theo giao dịch và giới hạn tối đa một vế cho mỗi tài khoản và chiều |

SQLite cho phép nhiều `NULL` trong unique index. Hai giao dịch thủ công cùng số tiền và cùng thời điểm vẫn được ghi riêng nếu có UUID khác nhau. Phase 3.2 sẽ định nghĩa cách lấy hoặc tái sử dụng khóa chống trùng khi xử lý retry.

## Khởi tạo và truy cập

- Tài khoản mặc định gồm Techcombank (`BANK`), Techcombank tích lũy (`SAVINGS`), Vietcombank (`BANK`) và Tiền mặt (`CASH`). Cả bốn có số dư đầu 0 VND.
- Danh mục chi tiêu gồm Ăn uống, Cà phê, Di chuyển, Mua sắm, Hóa đơn, Giải trí, Sức khỏe, Giáo dục, Gia đình và Khác.
- Danh mục thu nhập gồm Lương, Thưởng, Thu nhập phụ, Lãi tiết kiệm và Khác.
- Seed chỉ thêm các UUID mặc định còn thiếu trong một Room transaction. Dữ liệu hiện có, kể cả bản ghi đã đổi tên hoặc vô hiệu hóa, được giữ nguyên. Database mới có bảng giao dịch và bảng ledger rỗng.
- `AccountDao` đọc tài khoản, số dư và ghi metadata. `CategoryDao` đọc danh mục theo loại và ghi metadata. `TransactionDao` đọc giao dịch theo ID, mã tham chiếu, tài khoản và khoảng thời gian. `LedgerEntryDao` đọc theo ID, giao dịch và tính tổng `IN`/`OUT` theo tài khoản. Danh sách, số dư và lịch sử dùng `Flow`.
- `LocalFinanceRepository` cung cấp đường đọc cho các phase sau. `insertTransactionWithEntries` kiểm tra cấu trúc vế và lưu header cùng các vế trong một `withTransaction`. Đây là hàm nội bộ để Financial Engine sử dụng sau khi bổ sung validation số dư. DAO thấp hơn chỉ dành cho tầng lưu trữ.

## Migration và dữ liệu thiết bị

Room xuất [schema v1](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/1.json). Khai báo migration mới tại `DatabaseMigrations` và commit JSON của từng phiên bản. `V1DatabaseGuards` cài các SQLite trigger khi tạo database. JSON của Room chứa cấu trúc bảng, khóa và index, còn trigger được định nghĩa bằng mã. Migration thay đổi các bảng liên quan phải cập nhật các trigger và kiểm thử chúng trên database đã migrate.

Database yêu cầu migration rõ ràng khi đổi version và Room cấm truy cập đồng bộ trên main thread. Android backup được tắt và quy tắc trích xuất loại trừ toàn bộ domain `database` khỏi cloud backup và device transfer. Log khởi tạo chỉ ghi thông báo lỗi chung. Instrumentation dùng Room in-memory hoặc file test riêng và thay Application để bỏ qua khởi tạo database sản xuất.

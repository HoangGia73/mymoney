# Cơ sở dữ liệu My Money

My Money lưu dữ liệu cục bộ trong `mymoney.db`, schema Room v5. Ứng dụng dùng một instance Room với application context. Khi khởi chạy, ứng dụng khởi tạo metadata mặc định trên luồng I/O. Các màn account setup, ví, tài khoản và quản lý giao dịch dùng dữ liệu Room thật.

## Bảng và trường

| Bảng / Entity | Trường |
| --- | --- |
| `bank_import_settings` / `ImportSettings` | Một hàng id 1, start là UTC ms của đầu ngày địa phương được chọn. |
| `bank_imports` / `BankImport` | id UUID, fingerprint duy nhất, route và scope là dấu HMAC, received, evidence mã hóa, legacy, state, processed, transactionId, partner, wallet, destination, decision. |
| `accounts` / `AccountEntity` | `id`, `name`, `description` (nullable), `type` (`BANK`, `SAVINGS`, `CASH`), `opening_balance`, `opening_at`, `icon`, `color`, `is_active`, `sort_order`, `created_at`, `updated_at` |
| `bank_account_mappings` / `BankAccountMapping` | `wallet_id` (khóa chính), `bank` (`TECH`, `VCB`), `account_token`, `encrypted_number`, `enabled`, `revision` (UUID mới sau mỗi thay đổi), `confirmed_at` |
| `app_state` / `AppStateEntity` | `id` (singleton `1`), `account_setup_complete`, `updated_at` |
| `categories` / `CategoryEntity` | `id`, `name`, `type` (`INCOME`, `EXPENSE`), `icon`, `color`, `is_active`, `sort_order`, `created_at`, `updated_at` |
| `transactions` / `TransactionEntity` | `id`, `type` (`INCOME`, `EXPENSE`, `TRANSFER`, `ADJUSTMENT`), `amount`, `category_id` (nullable), `occurred_at`, `note` (nullable), `source` (`MANUAL`, `BANK_NOTIFICATION`), `external_reference` (nullable), `created_at`, `updated_at` |
| `ledger_entries` / `LedgerEntryEntity` | `id`, `transaction_id`, `account_id`, `direction` (`IN`, `OUT`), `amount`, `created_at` |
| `operation_tombstones` / `OperationTombstoneEntity` | `operation_id`, payload create gốc (`type`, `amount`, `category_id`, `occurred_at`, `note`, `account_directions`), `deleted_at` |

Mỗi `id` là khóa chính UUID lưu dưới dạng `TEXT`. Giao dịch qua Financial Engine dùng UUID thao tác làm ID. UUID giữ định danh ổn định qua sao lưu và khôi phục trong tương lai. Bản ghi mặc định dùng UUID tạo từ namespace của ứng dụng và khóa nội bộ cố định. Đổi tên hoặc ẩn bản ghi giữ nguyên ID. Hai danh mục «Khác» có khóa riêng theo loại.

Số tiền VND dùng `Long` và SQLite `INTEGER`, số tiền mở sổ có thể bằng 0. Thu nhập có một vế `IN`, chi tiêu có một vế `OUT`, chuyển tiền có một vế mỗi chiều ở hai tài khoản khác nhau. Hai vế chuyển tiền dùng cùng số tiền của header. Thu và chi phải tham chiếu danh mục đúng loại. Chuyển tiền có `category_id = NULL`.

Số dư lấy từ số dư mở sổ cộng các vế `IN` và trừ các vế `OUT` theo thứ tự thời gian, không có cột `current_balance`. Tổng ledger gồm cả transfer và adjustment. Báo cáo chu kỳ chỉ cộng `INCOME` hoặc `EXPENSE`; opening, `TRANSFER` và `ADJUSTMENT` không thuộc thu/chi. Adjustment dùng một vế, category trống và lý do trong note. Các phép cộng trừ tiền dùng `Long` có kiểm tra giới hạn trong Kotlin.

`Instant` lưu dưới dạng Unix milliseconds UTC. Chu kỳ theo `Asia/Ho_Chi_Minh` từ 00:00 ngày 10 đến 00:00 ngày 10 tháng kế tiếp. DAO lọc `occurred_at >= start` và `occurred_at < end`. Ứng dụng dùng múi giờ này để xác định ngày tài chính mà không đổi cài đặt thiết bị.

Thứ tự ledger là `(occurred_at, created_at, id)`. Trong cùng một mili giây `occurred_at`, Engine đặt `created_at` của giao dịch mới ít nhất sau dấu thời gian ghi sổ gần nhất 1 ms. Cách này giữ thứ tự tiếp nhận khi đồng hồ có cùng giá trị và dùng UUID làm tiêu chí cuối cho các bản ghi cũ trùng cả hai mốc. Các truy vấn dữ liệu cũ giữ nguyên timestamp đã lưu.

## Khóa ngoại và indexes

| Quan hệ | Chính sách khi xóa |
| --- | --- |
| `ledger_entries.account_id` → `accounts.id` | `RESTRICT` giữ lịch sử tài khoản. Dùng `is_active` để ẩn tài khoản. |
| `bank_account_mappings.wallet_id` → `accounts.id` | `RESTRICT` giữ liên kết khi lưu trữ ví. Hủy liên kết chỉ xóa hàng cấu hình. |
| `transactions.category_id` → `categories.id` | `RESTRICT` giữ liên kết danh mục cũ. Dùng `is_active` để ẩn danh mục. |
| `ledger_entries.transaction_id` → `transactions.id` | `CASCADE` giữ header và các vế đồng bộ khi xóa. Financial Engine sẽ kiểm tra số dư hiện tại và lịch sử trước khi cho phép xóa. |

Các khóa ngoại dùng `NO ACTION` khi cập nhật ID.

| Bảng | Index ngoài khóa chính | Mục đích |
| --- | --- | --- |
| `accounts` | `(is_active, sort_order)` | Liệt kê theo trạng thái và thứ tự |
| `bank_account_mappings` | unique `(bank, account_token)` | Một tài khoản ngân hàng chỉ thuộc một ví, kể cả khi đã tắt thu nhận. |
| `categories` | `(type, is_active, sort_order)` | Liệt kê theo loại, trạng thái và thứ tự |
| `transactions` | `(category_id)`, `(occurred_at, id)`, unique `(source, external_reference)` | Khóa ngoại, truy vấn theo khoảng, chống trùng khi có mã tham chiếu |
| `ledger_entries` | `(account_id)`, unique `(transaction_id, account_id)`, unique `(transaction_id, direction)` | Lịch sử tài khoản, khóa ngoại theo giao dịch và giới hạn tối đa một vế cho mỗi tài khoản và chiều |

SQLite cho phép nhiều `NULL` trong unique index. Hai giao dịch thủ công cùng số tiền và cùng thời điểm vẫn được ghi riêng nếu có UUID khác nhau. Với cùng UUID, Engine đọc header và các vế để trả về kết quả trước đó nếu cùng nội dung hoặc báo conflict nếu nội dung khác. Unique index theo nguồn tiếp tục dành cho mã tham chiếu ngoài.

## Khởi tạo và truy cập

- Tài khoản mặc định gồm Techcombank (`BANK`), Techcombank tích lũy (`SAVINGS`), Vietcombank (`BANK`) và Tiền mặt (`CASH`). Cả bốn có số dư đầu 0 VND.
- Danh mục chi tiêu gồm Ăn uống, Cà phê, Di chuyển, Mua sắm, Hóa đơn, Giải trí, Sức khỏe, Giáo dục, Gia đình và Khác.
- Danh mục thu nhập gồm Lương, Thưởng, Thu nhập phụ, Lãi tiết kiệm và Khác.
- Seed chỉ thêm các UUID mặc định còn thiếu trong một Room transaction. Dữ liệu hiện có, kể cả bản ghi đã đổi tên hoặc vô hiệu hóa, được giữ nguyên. Database mới có bảng giao dịch và bảng ledger rỗng.
- `AccountDao` đọc tài khoản và ghi metadata. `CategoryDao` đọc danh mục theo loại và ghi metadata. `TransactionDao` đọc giao dịch theo ID, mã tham chiếu, tài khoản và khoảng thời gian. `LedgerEntryDao` đọc theo ID, giao dịch, dòng thời gian và tính tổng `IN`/`OUT` theo tài khoản.
- `FinancialRepository` truy cập Room cho `FinancialEngine`. `insertTransactionWithEntries` kiểm tra cấu trúc vế và ghi cả header và các vế. Engine bao bọc kiểm tra operation ID, số dư và việc ghi bằng cùng Room transaction. Engine phát `Flow` số dư khi Room phát hiện thay đổi ở tài khoản, giao dịch hoặc ledger.
- `AccountRepository` quản lý metadata, trạng thái thiết lập và liên kết qua `BankMappingStore`. `AccountManagementUseCase` lưu ví và thay đổi liên kết trong cùng transaction. Thao tác liên kết độc lập không sửa số dư hoặc lịch sử. UI không truy cập DAO.
- `TransactionRepository` chỉ phục vụ các Flow đọc đã join và lọc ở database, giới hạn 250 dòng mới nhất. `TransactionManagementUseCase` phối hợp các Flow với `FinancialEngine`; mọi create/edit/delete/adjustment đều đi qua Engine.
- Edit giữ `id`, `created_at`, source và external reference; thay header/ledger trong một Room transaction và dùng `updated_at` để từ chối stale update. Delete xác thực lịch sử, ghi tombstone payload rồi xóa header; foreign-key cascade xóa ledger. Retry create cùng payload trả receipt cũ nhưng không phục hồi giao dịch, payload khác trả conflict.
- `sort_order` giữ thứ tự qua lần mở app. `is_active = 0` là soft-delete; lịch sử và ID không đổi. Tài khoản lưu trữ có thể được khôi phục.

## Migration và dữ liệu thiết bị

Room xuất [schema v1](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/1.json), [schema v2](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/2.json) và [schema v3](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/3.json). Migration 1→2 thêm `accounts.description` và `app_state`. Migration 2→3 chỉ thêm `operation_tombstones` và cài lại trigger để nhận `ADJUSTMENT`; không dựng lại hay xóa bảng tài chính. Đường 1→2→3 được đăng ký rõ ràng và không destructive.

Migration 3→4 thêm bảng liên kết trống và chỉ mục duy nhất theo [schema v4](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/4.json). Không thay đổi các bảng cũ hay tạo liên kết từ tên ví. Mỗi ví có tối đa một hàng, chỉ cho liên kết ví BANK hoặc SAVINGS đang hoạt động. Dấu đối chiếu là HMAC-SHA256 của miền phiên bản, ngân hàng và chuỗi số đầy đủ đã chuẩn hóa. `encrypted_number` gồm tiền tố phiên bản và Base64 của IV cùng bản mã AES-GCM có thẻ xác thực. Ngữ cảnh xác thực gồm ID ví, ngân hàng, phiên bản liên kết và cờ thu nhận. Hai khóa riêng trong Android Keystore. Không lưu số rõ hoặc bốn số cuối riêng trong Room.

Database yêu cầu migration rõ ràng khi đổi version và Room cấm truy cập đồng bộ trên main thread. Android backup được tắt và quy tắc trích xuất loại trừ toàn bộ domain `database` khỏi cloud backup và device transfer. Log khởi tạo chỉ ghi thông báo lỗi chung. Instrumentation dùng Room in-memory hoặc file test riêng và thay Application để bỏ qua khởi tạo database sản xuất.
# Phase 3.5

Chuyển tiền nội bộ không phí tái sử dụng schema v3: một header `TRANSFER` và hai `ledger_entries` trái chiều. Không có migration hay thay đổi schema. `operation_tombstones` giữ ID sau khi xóa. Phí chuyển tiền được hoãn đến khi có mô hình liên kết transaction phí và migration an toàn.

# Phase 3.6

Tích hợp Home và Statistics chỉ thay đổi lớp đọc và UI; Room schema vẫn là v3, không cần migration. `FinancialEngine.observeOverview` tạo snapshot trong một Room transaction từ accounts, transactions, ledger entries và categories. Invalidation theo dõi cả bốn bảng để các màn hình tự cập nhật sau mutation. Không thêm cột số dư lưu sẵn, không seed giao dịch mẫu và không thay đổi database hiện có.

## Migration 4 → 5

[Schema v5](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/5.json) thêm hai bảng và năm chỉ mục, giữ bảy bảng cũ. Mỗi thông báo tài chính phân biệt có một hàng. Hàng đã xử lý giữ nguyên cả khi xóa giao dịch. Vì vậy transactionId là ID lịch sử có thể trỏ đến tombstone, không dùng FK xóa dây chuyền hoặc SET NULL. partner là UUID tin đối ứng do cùng transaction ghi hai chiều. Không có FK sang tệp chẩn đoán giới hạn 200 tin hoặc 7 ngày. Xem [cơ chế duyệt](PHASE43_IMPLEMENTATION_REPORT.md).

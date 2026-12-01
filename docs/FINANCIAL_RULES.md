# Quy tắc tài chính My Money

Các tài khoản quản lý tiền thực có. Số dư bằng 0 VND hợp lệ. Phase 3.1 thiết lập các ràng buộc lưu trữ bên dưới. Phase 3.2 sẽ áp dụng các quy tắc số dư và lịch sử trước khi ghi dữ liệu thật.

| Mã | Quy tắc | Thực thi trong Phase 3.1 và phần cần bổ sung |
| --- | --- | --- |
| FIN-001 | Tài khoản tiền thực không được có số dư âm. | Financial Engine kiểm tra số dư sau mọi thay đổi. Số dư đọc từ ledger hiện phản ánh đúng giá trị có dấu. |
| FIN-002 | Số tiền giao dịch phải lớn hơn 0. | SQLite trigger kiểm tra cả header và ledger entry khi insert hoặc update. |
| FIN-003 | Số dư mở sổ không được âm. | SQLite trigger kiểm tra `opening_balance >= 0`. |
| FIN-004 | Chi tiêu không vượt số dư khả dụng. | Financial Engine kiểm tra số dư khả dụng trong cùng database transaction. |
| FIN-005 | Chuyển tiền không vượt số dư tài khoản nguồn. | Financial Engine kiểm tra số dư nguồn trong cùng database transaction. |
| FIN-006 | Tài khoản nguồn và đích phải khác nhau. | Unique index `(transaction_id, account_id)` và kiểm tra hai vế ở đường ghi nội bộ. |
| FIN-007 | Chuyển tiền nội bộ không làm thay đổi tổng tài sản. | Đường ghi nội bộ yêu cầu đúng hai vế trái chiều và cùng số tiền. Trigger kiểm tra số tiền của từng vế khớp với header. |
| FIN-008 | Chuyển tiền nội bộ không tính vào thu nhập hoặc chi tiêu. | Trigger yêu cầu `category_id` trống cho `TRANSFER`. Financial Engine và báo cáo dữ liệu thật phải lọc theo loại giao dịch. |
| FIN-009 | Không dùng `Float` hoặc `Double` để lưu tiền. | `Long` trong Kotlin và `INTEGER` trong SQLite. Trigger từ chối số tiền lưu dưới dạng SQLite `REAL`. |
| FIN-010 | Các thay đổi tài chính liên quan phải cùng database transaction. | Ghi header và vế ledger, cũng như seed, đã có transaction riêng. Financial Engine phải gộp validation và mọi bước liên quan của mỗi thay đổi vào cùng transaction. |
| FIN-011 | Chống ghi trùng, đồng thời cho phép các giao dịch thủ công cùng số tiền. | Khóa chính UUID và unique `(source, external_reference)` bảo vệ các khóa đã cung cấp. Financial Engine sẽ quản lý khóa ổn định cho retry và đối soát từ nguồn. |
| FIN-012 | Sửa hoặc xóa không được làm số dư hiện tại hay lịch sử âm. | Financial Engine kiểm tra mô phỏng lịch sử trước khi sửa hoặc xóa. Phase 3.1 không có API sửa/xóa giao dịch cho UI. |
| FIN-013 | Không tự động xóa database khi migration thất bại. | Room chỉ dùng migration đăng ký tại `DatabaseMigrations`. Thiếu migration gây lỗi mở database. |
| FIN-014 | Không dùng `abs`, `coerceAtLeast` hoặc thủ thuật tương tự để che số dư âm. | Số dư DAO dùng các biến động có dấu. Xử lý dữ liệu không hợp lệ ở tầng ghi khi triển khai Financial Engine. |
| FIN-015 | Số dư đầu kỳ không tính vào thu nhập. | Số dư đầu nằm trong `accounts`, bên ngoài lịch sử giao dịch. Khi triển khai báo cáo, tính thu nhập từ giao dịch `INCOME`. |
| FIN-016 | Giao dịch nhập lùi ngày không được gây số dư lịch sử âm hoặc ghi trước mốc mở sổ. | Financial Engine kiểm tra `opening_at` và chạy lại số dư tại tất cả các mốc chịu ảnh hưởng. |

Ràng buộc SQLite áp dụng trên từng hàng và quan hệ khóa ngoại. Số lượng vế bắt buộc và cấu trúc giao dịch hoàn chỉnh được kiểm tra bởi đường ghi header cùng ledger. Các thao tác ghi dữ liệu tài chính sau này phải đi qua Financial Engine để kiểm tra số dư, lịch sử và tràn `Long` trước khi commit. SQLite `SUM` trên tiền kiểu `INTEGER` báo lỗi nếu phép cộng vượt miền `Long`.

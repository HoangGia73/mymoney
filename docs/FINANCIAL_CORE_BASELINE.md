# Financial Core · Baseline 3.8.5

**22/12/2026 · CONDITIONAL GO cho sử dụng cá nhân.** Đây là mốc đối chiếu trước Phase 4. [Nghiệm thu](PHASE385_ACCEPTANCE_REPORT.md) · [Known issues](KNOWN_ISSUES.md) · [Danh mục mã nguồn và schema](../benchmarks/results/phase385-20261222/source.json).

| Thuộc tính | Baseline |
|---|---|
| Ứng dụng | My Money · `com.mymoney.app` · `0.3.0-alpha.7` · versionCode `11` |
| Nền tảng | Kotlin, Compose Material 3, Room, KSP, Coroutines/Flow. Min SDK 26, target 37, compile 37.2, Java 17. Hoạt động ngoại tuyến. |
| Lưu trữ | `mymoney.db`, Room v3, 6 bảng, 9 trigger ứng dụng. Schema xuất tại [3.json](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/3.json). |
| Định danh | HEAD khi đo `3e5d08e` có thay đổi cục bộ từ trước. Dùng [hash tệp](../benchmarks/results/phase385-20261222/source.json) và [hash APK](../benchmarks/results/phase385-20261222/apk/verify.txt) để định danh bản thực tế. Không coi HEAD là toàn bộ mã đã đo. |

## 1. Thẩm quyền tài chính và luồng dữ liệu

**FinancialEngine là nguồn có thẩm quyền cho số dư, tài sản, thu chi, tính hợp lệ và ghi sổ.** Room lưu dữ liệu bền vững. UI, bộ nhận thông báo, parser, tác vụ nền và hàng chờ xác nhận không được ghi trực tiếp vào `transactions`, `ledger_entries` hay `operation_tombstones` để bỏ qua Engine. Số dư do ngân hàng thông báo không được ghi đè số dư nội bộ.

- Lệnh thủ công đi từ Compose qua ViewModel, [TransactionManagementUseCase](../app/src/main/kotlin/com/mymoney/app/domain/transaction/TransactionManagementUseCase.kt), [FinancialEngine](../app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt) và [FinancialRepository](../app/src/main/kotlin/com/mymoney/app/data/repository/FinancialRepository.kt) tới Room. Engine tra UUID, kiểm tra trạng thái bền vững và lịch sử dự kiến, sau đó ghi header và các bút toán trong cùng giao dịch.
- [AccountManagementUseCase](../app/src/main/kotlin/com/mymoney/app/domain/account/AccountManagementUseCase.kt) quản lý thông tin và mở sổ qua AccountRepository. Khi cần tính tổng, kiểm tra điều kiện lưu trữ hoặc đọc số dư, lớp này gọi Engine. Tác vụ quản lý tài khoản không phải đường ghi giao dịch ngân hàng.
- Thay đổi tài khoản, giao dịch, bút toán hoặc danh mục làm mới các luồng đọc. [OverviewViewModel](../app/src/main/kotlin/com/mymoney/app/ui/overview/OverviewViewModel.kt) chia sẻ kỳ hiện tại cho Trang chủ và Thống kê, chuyển kỳ bằng `flatMapLatest`. Khi tải lại, `overviewState` phát null trước snapshot mới. Ví dùng luồng thông tin tài khoản và số dư. Mỗi snapshot phải nhất quán, các màn hình có thể hoàn tất tải ở thời điểm khác nhau.
- Phạm vi dữ liệu hiển thị không được dùng làm giới hạn tính toán. Lịch sử chung trả tối đa 250 kết quả mới nhất theo bộ lọc. Chi tiết tài khoản đọc từng trang 250 dòng và lấy thu chi toàn kỳ riêng.

## 2. Quy tắc và hành vi đã rà soát

| Thành phần | Hợp đồng đang áp dụng |
|---|---|
| Tài khoản | Techcombank, Techcombank tích lũy, Vietcombank và Tiền mặt có ID ổn định. Seed chỉ thêm metadata thiếu. Thiết lập một lần khi chưa có giao dịch, ghi cả bốn số dư và cờ hoàn tất cùng transaction. Không phát sinh thu nhập. |
| Quản lý | Tạo, sửa thông tin, sắp xếp, lưu trữ và khôi phục. Số dư đầu không âm, ngày mở không ở tương lai. Khi thay loại, số dư hoặc ngày mở, mã kiểm tra `ledgerCount(accountId) == 0`. Chỉ lưu trữ tài khoản có số dư 0, giữ lịch sử, từ chối ghi vào tài khoản không hoạt động. |
| Tiền và thời gian | VND là `Long`/SQLite INTEGER, định dạng vi-VN. Dùng phép toán kiểm tra tràn, không dùng trị tuyệt đối hay ép số âm về 0. Lưu UTC epoch ms, từ chối thời điểm ghi có độ chính xác nhỏ hơn ms, trước ngày mở hoặc trong tương lai. |
| Phát lại | [BalanceCalculator](../app/src/main/kotlin/com/mymoney/app/domain/finance/BalanceCalculator.kt) xếp theo `occurred_at, created_at, transaction id` tăng dần. Cộng IN, trừ OUT, kiểm tra từng số dư trung gian. Trước ngày mở, tài khoản đóng góp 0. Tra cứu tại thời điểm bao gồm mọi bút toán đúng mốc đó. Tổng tài sản là tổng số dư. |
| Thu, chi | Số tiền dương, danh mục hợp lệ đúng loại. Thu tăng số dư. Chi có thể dùng hết tiền, không được vượt số dư. Kiểm tra hiện tại và lịch sử dự kiến khi tạo, ghi lùi ngày, sửa hoặc xóa. |
| Điều chỉnh | Yêu cầu số dư thực tế không âm và lý do. Chênh lệch khác 0 tạo một bút toán ADJUSTMENT theo chiều thích hợp. Bằng 0 không tạo giao dịch. Không tính vào thu chi. |
| Chuyển nội bộ | Một TRANSFER, hai tài khoản khác nhau, một OUT và một IN bằng nhau, không phí. Lỗi bất kỳ vế nào phải rollback toàn bộ. Bảo toàn tổng tài sản và loại khỏi thu chi. |
| Kỳ báo cáo | [FinancialWindow](../app/src/main/kotlin/com/mymoney/app/domain/model/FinancialWindow.kt) dùng Asia/Ho_Chi_Minh. Khoảng từ 00 giờ ngày 10 đến trước 00 giờ ngày 10 tháng sau. Ví dụ kỳ 10/12/2026 đến hết 09/01/2027 loại giao dịch lúc 00 giờ 10/01/2027. Chỉ INCOME và EXPENSE vào thu chi. |
| Danh tính và sửa/xóa | UUID ổn định cho cùng thao tác. Với thu, chi và chuyển thủ công, thử lại cùng UUID và nội dung khớp trả biên nhận, khác nội dung báo xung đột. Không gộp hai giao dịch chỉ do bằng tiền. Sửa/xóa yêu cầu đúng `expectedUpdatedAt`. Xóa lưu tombstone trong cùng transaction. Thử lại khớp bản đã xóa không tạo lại hàng. |

Đối chiếu [FIN-001–FIN-018](FINANCIAL_RULES.md) và [schema chi tiết](DATABASE_SCHEMA.md). Các khoản điều chỉnh có luồng riêng. Không coi hành vi thử lại lệnh thủ công là hợp đồng nhập giao dịch ngân hàng.

## 3. API nội bộ tại baseline

Tên dưới đây là các điểm gọi hiện có. Không bổ sung API trong 3.8.5. Các lệnh trả `FinancialResult` có thể chứa lỗi nghiệp vụ hoặc lỗi lưu trữ. Cần xử lý kết quả trước khi xác nhận thành công.

| FinancialEngine | Đầu vào và kết quả chính |
|---|---|
| `recordIncome`, `recordExpense` | UUID, tài khoản, danh mục, số tiền, Instant, ghi chú tùy chọn → PostingReceipt. |
| `transfer` | UUID, tài khoản nguồn và đích, số tiền, Instant, ghi chú → PostingReceipt. |
| `adjustBalance` | UUID, tài khoản, số dư thực tế, lý do → AdjustmentReceipt. |
| `editTransaction`, `editTransfer` | ID, phiên bản cập nhật dự kiến, tài khoản và danh mục hoặc hai tài khoản, số tiền, thời điểm, ghi chú → EditReceipt. |
| `deleteTransaction`, `deleteTransfer` | ID và phiên bản cập nhật dự kiến → DeleteReceipt. Giới hạn theo loại và nguồn thủ công. |
| `getBalance`, `getBalanceAt`, `getBalances`, `getTotalAssets` | Số dư hiện tại, số dư tại mốc, BalanceSnapshot và tổng tài sản. |
| `getOverview`, `getCycleTotals`, `cycles` | Đọc FinancialOverview hoặc CycleTotals theo FinancialWindow, mặc định kỳ hiện tại. Bộ tính kỳ có current, containing, previous, next. |
| `observeBalances`, `observeOverview`, `overviewState` | Flow số dư hoặc tổng quan. overviewState hỗ trợ trạng thái đang tải và hủy đọc cũ. |

| Adapter | API hiện có và trách nhiệm |
|---|---|
| FinancialRepository · theo dõi | `observeAccounts`, `observeCategories`, `observeAccountHistory`, `observeTransactions`, `balanceChanges`. |
| FinancialRepository · đọc | `accounts`, `account`, `category`, `categoryIds`, `transaction(id)`, `tombstone`, `entries`, `timeline` toàn sổ hoặc từng tài khoản, `latestPostingAt`, `transactions` toàn sổ hoặc theo kỳ, `recent`, `proposed`, `reporting`. |
| FinancialRepository · ranh giới ghi | `transaction(block)` dùng Room withTransaction. `validateStorage` kiểm tra số dư đầu và ledger. `insertPosting`, `replacePosting`, `deletePosting` chỉ phục vụ Engine. `withFinancialResult` ánh xạ lỗi, truyền tiếp CancellationException. |
| [AccountRepository](../app/src/main/kotlin/com/mymoney/app/data/repository/AccountRepository.kt) | `observeActive`, `observeArchived`, `observeAccount`, `changes`, `page`, `amounts`, `observeAppState`, `account`, `activeAccounts`, `appState`, `transactionCount`, `ledgerCount`, `nextSortOrder`, `insert`, `update`, `updateAppState`, `transaction`. |
| [TransactionRepository](../app/src/main/kotlin/com/mymoney/app/data/repository/TransactionRepository.kt) | `observeAccounts`, `observeIncomeCategories`, `observeExpenseCategories`, `observeHistory`, `observeDetail`, `detail`. Đường đọc cho lịch sử, bộ lọc, chi tiết và trình soạn. |

## 4. Room, migration và khả năng tích hợp

[MyMoneyDatabase](../app/src/main/kotlin/com/mymoney/app/data/local/database/MyMoneyDatabase.kt) dùng singleton application context, không cho phép truy vấn đồng bộ trên main, không có destructive fallback. Loại trừ database khỏi Android backup và chuyển thiết bị.

- v1 có accounts, categories, transactions và ledger_entries. Migration 1 → 2 thêm mô tả tài khoản và app_state, khởi tạo trạng thái thiết lập dựa vào lịch sử có sẵn. Migration 2 → 3 thêm operation_tombstones và cài lại trigger để hỗ trợ điều chỉnh. Cả hai đăng ký rõ ràng. Đã chạy test từng bước và đối chiếu schema mở với bản xuất. Không có migration mới.
- Khóa ngoại từ header tới danh mục và từ bút toán tới tài khoản dùng RESTRICT. Xóa header cascade tới các bút toán. Unique theo cặp giao dịch với tài khoản và với chiều bút toán. [Chín trigger](../app/src/main/kotlin/com/mymoney/app/data/local/database/V1DatabaseGuards.kt) kiểm tra insert/update và ngăn sửa trực tiếp số tiền hoặc loại khi còn chân sổ. Đủ hai vế chuyển tiền còn phụ thuộc kiểm tra của Engine và transaction nguyên tử.
- [TransactionEntity](../app/src/main/kotlin/com/mymoney/app/data/local/entity/TransactionEntity.kt) đã có `source`, `external_reference` và unique theo cặp này. Nguồn hợp lệ là MANUAL và BANK_NOTIFICATION. Tham chiếu nullable, nên chỉ mục chưa bảo đảm chống trùng khi thiếu mã. Không có bảng hàng chờ hoặc liên kết hai thông báo với một chuyển khoản.
- Engine hiện tạo header với mặc định MANUAL, `externalReference = null`. Nhánh replay kiểm tra đúng hai thuộc tính này. Tombstone lưu UUID và nội dung nghiệp vụ tại thời điểm xóa, không giữ định danh nguồn ngân hàng. **Phải thiết kế hợp đồng nhập sự kiện có nguồn và chống phát lại sau xóa trước khi cho phép ghi tự động.** Không dùng DAO hoặc giả dạng lệnh thủ công.

## 5. Bằng chứng và giới hạn

[Ma trận kết quả](../benchmarks/results/phase385-20261222/regression.csv) ghi 28 unit, 64 instrumentation chạy mới và 4 phương thức nặng kế thừa. [Đối soát](../benchmarks/results/phase385-20261222/coverage.txt) xác nhận 1.000 giao dịch, 1.399 bút toán, 399 chuyển khoản, không phát hiện mất, trùng, sai số dư, thiếu vế hoặc số dư âm. Sáu ca process death kế thừa. [APK QA](PHASE385_ACCEPTANCE_REPORT.md) trùng bản trước.

Giữ giới hạn sử dụng cá nhân đã đo, chi phí phát lại lịch sử, giới hạn 250 dòng, thiếu xác minh riêng toàn bộ phiếu máy thật và [384-01 đang theo dõi](KNOWN_ISSUES.md). Chưa có listener, parser hay quyền truy cập thông báo. [Phase 4](PHASE4_IMPLEMENTATION_PLAN.md) chỉ là kế hoạch.

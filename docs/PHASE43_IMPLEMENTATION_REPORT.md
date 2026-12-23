# Phase 4.3 · Duyệt giao dịch ngân hàng

**23/12/2026 · My Money 0.3.0-alpha.11 (15) · Room 5**

[Audit trước thay đổi](PHASE43_ACCOUNT_MAPPING_AUDIT.md) · [Nghiệm thu và APK](PHASE43_ACCEPTANCE_REPORT.md) · [S25 Ultra](PHASE43_REAL_DEVICE_CHECKLIST.md) · [Bằng chứng](../benchmarks/phase43-final/README.md)

## Người dùng thấy gì

Vào **Cài đặt → Tự động ghi nhận giao dịch → Giao dịch chờ xác nhận**. Số trên nút tính một cặp chuyển duy nhất là một đề xuất. Danh sách có cả tin chưa gán ví. Kiểm tra nội dung, nguồn, ví, thời điểm, số dư ngân hàng và số dư My Money dự kiến. Chọn danh mục cho khoản thu hoặc chi. Có thể đổi loại, chọn ví chưa liên kết khi chưa khớp, chọn hai đầu chuyển, ghi chú và sửa thời điểm. Để đổi ví đã liên kết cần kiểm tra lại liên kết trong Ví. Nút từ chối đóng riêng tin được chọn. Không có duyệt hàng loạt.

Ngày bắt đầu mặc định là ngày tiếp nhận lần đầu vào hệ thống mới theo giờ Việt Nam, có thể chọn lại. Hộp thư cũ còn hạn được đưa sang diện xem xét khi có quyền đọc, có nhãn riêng. Không nhập hàng loạt vào sổ. Khoản trước mốc chỉ được đối chiếu hoặc từ chối trừ khi người dùng chủ động đổi mốc. Vẫn áp dụng ngày mở sổ từng ví. Không tự đọc lại giao dịch từ thay đổi số dư. Khoản đã có trong số dư đầu cần được người dùng loại trừ.

## Kết quả rà soát và phần giữ lại

- Đã có Release QA bản 14 và bằng chứng nâng cấp trên AVD. Đối chiếu bản 14 với tài liệu 3.8.5, 4.1, 4.2, 4.2.1 và các báo cáo Account Mapping. Quyết định mới nhất của chủ sở hữu cho phép tích hợp sau xác nhận, thay đề xuất cũ hết hạn hàng chờ.
- Giữ nhận diện trên số đầy đủ có ngân hàng, khóa Keystore, che số, công tắc, chống trùng liên kết và giao dịch quản lý tài khoản. Giữ nguồn xác minh ứng dụng, bộ lọc OTP/quảng cáo, hai parser, chẩn đoán, cơ chế thông báo, nhập tay và số dư điều chỉnh.
- Sửa tin vào cần cùng mã ở hai đầu, bổ sung điều kiện thời gian, trạng thái đang tải và phân biệt trạng thái liên kết với kết quả ghi sổ. Tiền vào xanh, tiền ra đỏ, chuyển nội bộ trung tính ở đề xuất và lịch sử ví. Inbox vẫn thể hiện chiều báo nợ/có của từng tin.

## Dữ liệu, lưu trữ và phục hồi

1. Listener bỏ thông báo của chính ứng dụng, kiểm nguồn và bộ lọc trước đọc/lưu nội dung đủ điều kiện. Luồng chẩn đoán tự chọn giữ tệp riêng. Parser tạo dữ liệu có cấu trúc. Dấu callback dùng handle, thời điểm đăng và digest nội dung.
2. Worker tuần tự lưu bản sao bằng chứng vào Room **trước** khi lưu danh sách Inbox có giới hạn. Tin mới hoặc lựa chọn một lần đi qua cùng điểm này. Dữ liệu phục vụ duyệt gồm dấu hai đầu, nguồn, chiều, tiền, số dư, thời điểm, mã đã băm có khóa và thông tin hiển thị. Loại trường chứa toàn bộ số đã mã hóa khỏi bản sao. Che chuỗi chữ số trong mô tả, giới hạn 200 ký tự, không tự chép mô tả vào ghi chú sổ. Mã hóa bằng chứng AES-GCM, gắn UUID và dấu sự kiện vào AAD. Không thêm quyền mạng, log tài chính hay sao lưu.
3. [Migration 4 → 5](DATABASE_SCHEMA.md) chỉ thêm bank_imports và bank_import_settings, giữ nguyên bảy bảng trước đó. Cùng hàng chứa đề xuất và kết quả. Tệp chẩn đoán và Inbox tối đa 200 mục trong 7 ngày mỗi tệp. Xóa tệp hoặc thu hồi quyền không xóa hàng chờ, lịch sử xử lý hay liên kết. Không phục hồi được tin đã hết hạn trước nâng cấp.
4. Trạng thái bền PENDING không có tác động tài chính. Chưa gán, cần kiểm tra, nghi trùng và đề xuất chuyển được tính lại theo dữ liệu hiện hành. Đang xử lý là trạng thái tạm của giao diện. Khi lỗi hiển thị lý do, hàng vẫn PENDING. Không tồn tại trạng thái đã xác nhận riêng trước commit.
5. Kết quả POSTED, LINKED, PAIRED, LATE hoặc REJECTED có thời gian quyết định, UUID tin và khi thích hợp có ID giao dịch, ví và UUID đối ứng. Mở lịch sử để xem nguồn, quyết định và giao dịch hiện tại. Sửa hoặc xóa khoản thu, chi, chuyển đã nhập dùng các kiểm tra lịch sử và phiên bản của Engine. Giữ dấu gốc, không mở lại quyết định. Khi xóa, lịch sử hiển thị đã xóa và tombstone giữ UUID.

## Kiểm tra trùng và chuyển khoản

| Trường hợp | Cách xử lý |
|---|---|
| Nhận lại đúng sự kiện | HMAC phiên bản bank-v1 trên ngân hàng, dấu tài khoản đầy đủ, chiều, tiền, số dư sau, thời điểm giao dịch nếu có, mã tham chiếu nếu có và dấu hai đầu. Nếu thiếu cả giờ ngân hàng và mã, dùng giờ đăng. Độc lập ID Android và thay đổi mô tả. Unique trong bank_imports và cặp source/external_reference trên header. |
| Dữ kiện tương tự | So cùng ngân hàng, tài khoản, chiều, tiền và khoảng 24 giờ, nội dung trùng, cùng handle gần giờ hoặc dấu tham chiếu. So cả nguồn và đích đã xử lý. Hiển thị kết quả và yêu cầu phân biệt khi tạo khoản khác. Không coi riêng mã ngân hàng là bằng chứng duy nhất. |
| Đã nhập tay | Tìm theo số tiền trong ±24 giờ quanh giờ đề xuất và giờ đã sửa, lọc theo ví, chiều và hai đầu khi có. Xem loại, nguồn, danh mục hoặc ghi chú, ID, giờ, số tiền. Liên kết chỉ ghi kết quả vào hàng chờ, không sửa giao dịch đích hoặc phát cảnh báo. |
| Hai tin đối ứng | Cần trái chiều, cùng tiền, dấu đầy đủ hai đầu trùng, ngân hàng nhận đúng, hai ví hợp lệ khác nhau. Giờ đăng hoặc giờ giao dịch/giờ thay thế cách nhau tối đa 5 phút. Tự đề xuất cặp khi duy nhất theo cả hai chiều và không xung đột mã. Nhiều cặp hoặc khác mã cần chọn, có thể bỏ ghép. |
| Một tin hoặc tin muộn | Gợi ý hai ví nếu có đủ bằng chứng. Không suy ngân hàng gửi từ tên ngân hàng nhận. Một chuyển đã duyệt và chưa ghép chỉ nhận thêm bằng chứng khi khớp duy nhất, không xung đột và đúng hai ví. Trường hợp yếu cần đối chiếu, kể cả một đầu đã ghi thành thu/chi. Không tự sửa khoản cũ. |
| Không có tin | Nhập thủ công, bao gồm chuyển giữa hai Techcombank. Không suy giao dịch, phí hoặc bút toán điều chỉnh từ chênh lệch. |

Các cửa sổ 5 phút và 24 giờ là lựa chọn triển khai để tìm ứng viên. Các tin thực sự khác nhau nhưng giống toàn bộ đầu vào của dấu mạnh không thể phân biệt bằng dữ liệu quan sát. Có thể dùng nhập tay sau đối chiếu. Trường hợp Android đổi giờ đăng khi bản tin thiếu cả giờ ngân hàng và mã có thể xuất hiện dưới dạng nghi trùng. Không coi việc không có ứng viên là xác nhận sao kê.

## Ghi tài chính

BankImports dùng cùng Room instance với FinancialRepository. Tại lúc xác nhận, đọc lại hàng chờ, ánh xạ, phiên bản, mốc bắt đầu, hai đầu, ứng viên trùng và phiên bản giao dịch đích. Kiểm tra lại dấu của bản xem trước. Nếu dữ kiện thay đổi, yêu cầu duyệt lại. Mỗi lệnh có UUID từ tin gốc và dấu quyết định riêng. Lặp đúng quyết định trả lại ID đã lưu. Xung đột cùng ID bị từ chối.

FinancialEngine dùng chung bước prepare để dự kiến số dư và kiểm tra khi ghi. postBank bắt buộc đang trong transaction. Engine ghi source BANK_NOTIFICATION, external_reference là dấu sự kiện, một header và một hoặc hai vế. Cập nhật cả hai hàng bằng chứng trong cùng commit. Không thay đổi thuật toán tính số dư, kiểm tra tràn Long, thứ tự phát lại, ngày mở ví hay [FIN-001–018](FINANCIAL_RULES.md). Trước commit bị ngắt thì Room rollback. Sau commit đọc kết quả bền. Không tự chạy lại lệnh đang soạn, nội dung sửa chưa xác nhận không được lưu thành giao dịch.

Thời điểm ưu tiên giờ VCB, sau đó giờ đăng, cho sửa theo Asia/Ho_Chi_Minh. Giữ riêng giờ nhận và giờ xử lý. Chu kỳ nửa mở từ 00:00 ngày 10 đến trước 00:00 ngày 10 tháng kế tiếp. Trang chủ, Ví, Thống kê và lịch sử tiếp tục quan sát các bảng tài chính đã commit. Cảnh báo qua PostingAlerts chỉ do bên tạo mới thành công gọi sau commit, theo quyền, loại, ẩn tiền và chế độ màn hình khóa. Lỗi gửi không đảo ngược ghi sổ. Không phát lại khi mở ứng dụng.

## Giới hạn và tệp

[Known issues](KNOWN_ISSUES.md) giữ ANR 384-01 **Inconclusive – Open – Monitoring Required**. Không điều tra lại. Chưa đo hiệu năng hàng chờ lớn. Không tự ghi sổ, đối soát tự động, chia lương, công nợ, ngân hàng mới, sao lưu hoặc Phase 4.4.

Danh sách bên dưới tính thay đổi của lượt này trên mã alpha.10 đang có, không tính toàn bộ cây làm việc chưa commit từ các lượt trước. APK và hồ sơ kiểm thử đi kèm ở dist/phase43 và benchmarks/phase43-final.

- [app/build.gradle.kts](../app/build.gradle.kts)
- [app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/5.json](../app/schemas/com.mymoney.app.data.local.database.MyMoneyDatabase/5.json)
- [app/src/androidTest/kotlin/com/mymoney/app/data/local/AccountMigrationTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/data/local/AccountMigrationTest.kt)
- [app/src/androidTest/kotlin/com/mymoney/app/data/local/MyMoneyDatabaseTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/data/local/MyMoneyDatabaseTest.kt)
- [app/src/androidTest/kotlin/com/mymoney/app/data/local/Phase383NavigationTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/data/local/Phase383NavigationTest.kt)
- [app/src/androidTest/kotlin/com/mymoney/app/data/local/ReleaseMappingUpgradeTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/data/local/ReleaseMappingUpgradeTest.kt)
- [app/src/androidTest/kotlin/com/mymoney/app/notification/BankImportTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/notification/BankImportTest.kt)
- [app/src/androidTest/kotlin/com/mymoney/app/notification/BankProcessTest.kt](../app/src/androidTest/kotlin/com/mymoney/app/notification/BankProcessTest.kt)
- [app/src/main/kotlin/com/mymoney/app/data/local/dao/BankImportDao.kt](../app/src/main/kotlin/com/mymoney/app/data/local/dao/BankImportDao.kt)
- [app/src/main/kotlin/com/mymoney/app/data/local/dao/TransactionDao.kt](../app/src/main/kotlin/com/mymoney/app/data/local/dao/TransactionDao.kt)
- [app/src/main/kotlin/com/mymoney/app/data/local/database/MyMoneyDatabase.kt](../app/src/main/kotlin/com/mymoney/app/data/local/database/MyMoneyDatabase.kt)
- [app/src/main/kotlin/com/mymoney/app/data/local/entity/BankImport.kt](../app/src/main/kotlin/com/mymoney/app/data/local/entity/BankImport.kt)
- [app/src/main/kotlin/com/mymoney/app/data/repository/FinancialRepository.kt](../app/src/main/kotlin/com/mymoney/app/data/repository/FinancialRepository.kt)
- [app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt](../app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt)
- [app/src/main/kotlin/com/mymoney/app/domain/transaction/TransactionModels.kt](../app/src/main/kotlin/com/mymoney/app/domain/transaction/TransactionModels.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/AccountVault.kt](../app/src/main/kotlin/com/mymoney/app/notification/AccountVault.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/BankImports.kt](../app/src/main/kotlin/com/mymoney/app/notification/BankImports.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/BankReview.kt](../app/src/main/kotlin/com/mymoney/app/notification/BankReview.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/CaptureController.kt](../app/src/main/kotlin/com/mymoney/app/notification/CaptureController.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/InboxMatching.kt](../app/src/main/kotlin/com/mymoney/app/notification/InboxMatching.kt)
- [app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt)
- [app/src/main/kotlin/com/mymoney/app/ui/screens/account/AccountScreens.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/account/AccountScreens.kt)
- [app/src/main/kotlin/com/mymoney/app/ui/screens/settings/InboxWalletActions.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/InboxWalletActions.kt)
- [app/src/main/kotlin/com/mymoney/app/ui/screens/settings/NotificationSettings.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/NotificationSettings.kt)
- [app/src/main/kotlin/com/mymoney/app/ui/screens/settings/PendingScreen.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/PendingScreen.kt)
- [app/src/main/kotlin/com/mymoney/app/ui/screens/transaction/TransactionScreen.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/transaction/TransactionScreen.kt)
- [app/src/test/kotlin/com/mymoney/app/notification/BankReviewTest.kt](../app/src/test/kotlin/com/mymoney/app/notification/BankReviewTest.kt)
- [docs/DATABASE_SCHEMA.md](../docs/DATABASE_SCHEMA.md)
- [docs/KNOWN_ISSUES.md](../docs/KNOWN_ISSUES.md)
- [docs/PHASE43_ACCEPTANCE_REPORT.md](../docs/PHASE43_ACCEPTANCE_REPORT.md)
- [docs/PHASE43_ACCOUNT_MAPPING_AUDIT.md](../docs/PHASE43_ACCOUNT_MAPPING_AUDIT.md)
- [docs/PHASE43_IMPLEMENTATION_REPORT.md](../docs/PHASE43_IMPLEMENTATION_REPORT.md)
- [docs/PHASE43_REAL_DEVICE_CHECKLIST.md](../docs/PHASE43_REAL_DEVICE_CHECKLIST.md)
- [docs/PHASE4_IMPLEMENTATION_PLAN.md](../docs/PHASE4_IMPLEMENTATION_PLAN.md)
- [docs/ROADMAP.md](../docs/ROADMAP.md)
- [README.md](../README.md)

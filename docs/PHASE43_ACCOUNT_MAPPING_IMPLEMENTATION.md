# Phase 4.3 · Báo cáo triển khai Account Mapping

**Release QA 0.3.0-alpha.10 (14) · 23/12/2026 · Room v4**

[Biên bản nghiệm thu](PHASE43_ACCOUNT_MAPPING_ACCEPTANCE.md) · [Checklist S25 Ultra](PHASE43_ACCOUNT_MAPPING_S25_ULTRA.md) · [Kế hoạch đầy đủ](PHASE4_IMPLEMENTATION_PLAN.md#phase43)

Bản này cho phép liên kết ví ngân hàng và tích lũy với Techcombank hoặc Vietcombank, sau đó đối chiếu thông báo trong Inbox. Phạm vi kết thúc ở gợi ý ví. **Chọn ví, xác nhận liên kết và nhận thông báo đều không ghi sổ.** Luồng duyệt giao dịch ngân hàng qua Engine còn nằm trong phần chưa triển khai của Phase 4.3.

## Hành vi trên thiết bị

| Nơi sử dụng | Cách hoạt động | Trường hợp cần chú ý |
|---|---|---|
| [Tạo và sửa ví](../app/src/main/kotlin/com/mymoney/app/ui/screens/account/BankLinkFields.kt) | Liên kết tùy chọn. Chọn ngân hàng, nhập đủ số, đặt công tắc riêng, xác nhận và lưu ví. Không cần cấp quyền đọc để lưu liên kết. | Ví tiền mặt không có nhóm liên kết. Khi còn được phép đổi loại sang tiền mặt, cần xác nhận gỡ liên kết. Số dư đầu, ngày mở và loại ví vẫn khóa sau khi có lịch sử. |
| Chi tiết ví | Hiện ngân hàng, bốn số cuối, trạng thái, công tắc, thao tác đổi hoặc gỡ. Xem đầy đủ theo yêu cầu qua hộp thoại bảo mật, che lại khi rời ứng dụng. | Tắt thu nhận vẫn giữ quyền sở hữu liên kết. Ví lưu trữ ngừng nhận và vẫn giữ liên kết. Cần khôi phục ví để sửa hoặc gỡ. |
| [Inbox](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/InboxWalletActions.kt) | Chọn ví cho riêng tin đó hoặc xác nhận liên kết lâu dài. Tin mới chỉ lưu số đầy đủ đã mã hóa của tài khoản biến động. Tin cũ từ alpha.9 cần nhập đủ số để kiểm tra với dấu cũ trước khi tạo liên kết. | Nếu có liên kết ở ví đích, giao diện hiển thị thông tin cũ trước khi thay. Không chọn mặc định ví đầu tiên. Không dùng riêng đuôi số hoặc suy mục đích lương, tiết kiệm. |
| Quyền thu nhận | Quyền Android và công tắc thu nhận chung cho phép lưu kết quả vào Inbox. Công tắc ví quyết định điều kiện gán ví. Chẩn đoán gốc vẫn có công tắc riêng. | Tắt một ví không xóa tin hoặc dừng thu nhận của ví khác. Thu hồi quyền đọc xóa hai lịch sử thông báo khi ứng dụng phát hiện. Liên kết đã lưu trong Room vẫn còn. |

## Định danh, đối chiếu và lịch sử

1. [BankParser](../app/src/main/kotlin/com/mymoney/app/notification/BankParser.kt) kiểm tra nguồn đã qua xác minh và cấu trúc mẫu. Số là chuỗi 6–20 chữ số ASCII, không toàn 0, giữ số 0 đầu. Nhập tay hỗ trợ khoảng trắng thường và khoảng trắng không ngắt dòng. Giới hạn độ dài phản ánh mẫu hiện được hỗ trợ.
2. [AccountVault](../app/src/main/kotlin/com/mymoney/app/notification/AccountVault.kt) dùng hai khóa Android Keystore riêng. AES-GCM bảo vệ số đầy đủ, có IV mới và ngữ cảnh gắn bản ghi. HMAC-SHA256 tạo dấu ổn định từ phiên bản, ngân hàng và toàn bộ chuỗi số. Tên ví, thứ tự và việc hai số trùng đuôi không quyết định kết quả.
3. [BankMappingStore](../app/src/main/kotlin/com/mymoney/app/data/repository/BankMappingStore.kt) kiểm tra phiên bản liên kết, loại và trạng thái ví, dữ liệu mã hóa và trùng số trong transaction của tài khoản. Mỗi thay đổi có UUID phiên bản mới. Nếu không xác minh được bản mã, chặn gán ví đó và tạo liên kết mới cho tới khi xử lý lỗi. Vẫn cho phép nhập tay.
4. [InboxMatching](../app/src/main/kotlin/com/mymoney/app/notification/InboxMatching.kt) dùng danh sách hiện hành từ Room để tính gợi ý khi xem Inbox. Chỉ gán sẵn khi khớp duy nhất và ví đủ điều kiện. Chọn một lần được lưu theo tin trong [Inbox mã hóa](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt), tối đa 200 mục trong 7 ngày. Thay đổi liên kết không sửa tài khoản trên giao dịch đã ghi.
5. VCB báo trừ có thể xác định ví đích khi ngân hàng đích trong mẫu và đủ số hai đầu đều khớp. Với tin báo cộng, để đề xuất ví nguồn cần đúng một tin báo trừ có hướng đối ứng, cùng tiền, cùng dấu tham chiếu, dấu hai đầu và đúng ngân hàng nhận. Thiếu căn cứ thì yêu cầu xác nhận đối ứng. Hai tin vẫn được giữ riêng. Không mở rộng hỗ trợ các mẫu Techcombank báo trừ chưa xác minh.

## Lưu trữ và giới hạn thay đổi

[Migration 3 → 4](../app/src/main/kotlin/com/mymoney/app/data/local/database/MyMoneyDatabase.kt) thêm `bank_account_mappings` trống. Khóa chính `wallet_id` đồng thời tham chiếu `accounts.id`. Chỉ mục duy nhất `(bank, account_token)` bảo vệ cả khi hai lần lưu xảy ra đồng thời. Không tự liên kết từ dữ liệu seed. Giữ đường nâng cấp từ v1 và v2, loại trừ sao lưu và các ràng buộc cũ. Xem [schema](DATABASE_SCHEMA.md) và [kết quả so sánh dữ liệu](../benchmarks/results/phase43-20261223/upgrade-icon.txt).

Lượt bàn giao giữ nguyên mã sản phẩm và phiên bản 14. Bổ sung [phép so sánh hai bản Release](../app/src/androidTest/kotlin/com/mymoney/app/data/local/ReleaseMappingUpgradeTest.kt) trong nguồn androidTest và kịch bản host. [Đối chiếu SHA-256](../benchmarks/results/phase43-20261223/audit.txt) với hồ sơ alpha.9 xác nhận `FinancialEngine.kt`, toàn bộ năm tệp trong `domain/finance` và `FinancialRepository.kt` không thay đổi. Không thêm quyền Internet, không tạo dữ liệu thử trong DB sử dụng thật.

## Phân loại 7 cảnh báo Lint

Dùng [báo cáo đã chạy trên mã nguồn này](../benchmarks/results/phase43-20261223/lint.txt). Có 0 lỗi, 7 cảnh báo và 1 gợi ý. [Build Release](../benchmarks/results/phase43-20261223/build-release.txt) đã đi qua `lintVitalRelease`. Không sửa hoặc ẩn cảnh báo.

| STT | Vị trí và cảnh báo | Ảnh hưởng đến đợt QA | Xử lý |
|---|---|---|---|
| 1 | `libs.versions.toml:10` · GradleDependency · Coroutines 1.10.2 → 1.11.0 | Thấp. Lint thông báo có phiên bản mới, không chỉ ra lỗi đối chiếu hay migration. | Giữ phiên bản đang dùng. Đánh giá nâng cấp cùng kiểm thử coroutine ở đợt bảo trì. |
| 2 | `libs.versions.toml:13` · GradleDependency · Lifecycle Compose 2.10.0 → 2.11.1 | Thấp. Cập nhật thư viện có thể cần kiểm tra lại vòng đời màn hình và việc che số khi chuyển nền. | Không đổi phụ thuộc trong bản bàn giao. |
| 3 | `ic_launcher` · IconXmlAndPng | Thấp, hiển thị. Có cả adaptive icon XML và WebP theo mật độ. | Giữ tài nguyên hiện có, quan sát biểu tượng trên One UI. |
| 4 | `ic_launcher_round` · IconXmlAndPng | Thấp, hiển thị biểu tượng tròn trên launcher. Không liên quan dữ liệu ví. | Giữ cả hai dạng. |
| 5 | `my_money_avatar.webp` và `ic_launcher.webp` · IconDuplicates | Thấp, có thể tăng kích thước gói. Hai tài nguyên có vai trò hiển thị khác nhau. | Chưa gộp để tránh ảnh hưởng nhận diện ứng dụng. |
| 6 | `PostingAlerts.kt:120` · UseKtx | Rất thấp. Gợi ý dùng `String.toUri()` thay cho `Uri.parse()` khi mở chi tiết giao dịch từ thông báo của My Money. | Giữ hành vi đã kiểm tra. |
| 7 | `PostingAlerts.kt:120` · UseKtx lặp lại | Rất thấp. Cùng dòng, cùng biểu thức và cùng gợi ý với mục 6. | Tính đủ hai lần xuất hiện theo báo cáo. Không có vị trí thứ hai cần sửa. |

Gợi ý riêng ở `AccountScreens.kt:187` đề xuất `mutableIntStateOf` cho màu ví để giảm boxing. Gợi ý này không nằm trong bảy cảnh báo và không tác động tới giá trị tài chính. Không có cảnh báo nào trong danh sách chặn đợt kiểm thử thiết bị thật.

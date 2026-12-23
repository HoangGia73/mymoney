# Audit Account Mapping trước khi tích hợp · 23/12/2026

Mốc kiểm tra là cây làm việc alpha.10 (14), Room 4. Đối chiếu [bằng chứng bản 14](../benchmarks/results/phase43-20261223/), mã ứng dụng, schema xuất, test và [biên bản](PHASE43_ACCOUNT_MAPPING_ACCEPTANCE.md). Chưa kiểm tra trên S25 Ultra. Không thấy đường ghi sổ từ Inbox ở mốc này.

| Hạng mục | Trạng thái ban đầu | Bằng chứng | Thiếu sót | Ảnh hưởng | Xử lý |
|---|---|---|---|---|---|
| Tạo, sửa, chi tiết, đổi, gỡ | Đạt qua mã và test nghiệp vụ | AccountScreens, BankLinkFields, BankMappingIntegrationTest | One UI NOT TESTED | Thấp | Giữ nguyên, kiểm tra máy thật |
| Liên kết từ Inbox, chọn một lần | Xác nhận rõ, kiểm dấu cũ khi cần | InboxWalletActions, NotificationInbox.select | Lựa chọn theo tin hết cùng tệp | Vừa | Sao chép lựa chọn vào đề xuất còn mở |
| Hai Techcombank, VCB, số trùng đuôi và khác ngân hàng | Giữ 0 đầu, HMAC theo ngân hàng và số đầy đủ | normalizedAccount, AccountVault, test twoTechWalletsSameSuffixDuplicateRollbackAndCiphertext | Không có lỗi xác định | Cao nếu sai | Giữ |
| Một ví một số và chiều ngược lại | PK, FK RESTRICT, unique bank + account_token, kiểm revision trong transaction | 4.json, BankMappingStore, concurrentDuplicatesAndAtomicWalletEdit | Không | Cao | Giữ, kiểm lại khi duyệt |
| Tắt nhận, lưu trữ, mất khóa | Giữ liên kết, chặn tự gán, không đổi số dư | BankWallet.eligible, BankMappingIntegrationTest | Inbox chẩn đoán vẫn nhận theo công tắc chung | Vừa | Chặn sử dụng ví không hợp lệ khi duyệt |
| Đối ứng | Tin ra đủ hai dấu và ngân hàng đích gợi ý đúng | InboxMatching.kt | Tin vào đòi cùng mã, chưa kiểm khoảng thời gian, chưa xử lý nhiều cặp | Cao khi tích hợp | So cả hai đầu, giờ và chiều, cho chọn khi mơ hồ |
| Trạng thái và màu | Có tải quyền, rỗng và lỗi, nhưng dòng tiền ra dùng cùng primary như tiền vào | NotificationSettings, AccountHistoryRow | Thiếu tải liên kết, phân màu và trạng thái sau duyệt | Vừa | Dùng moneyColors và màu trung tính, hiện kết quả |
| Nâng cấp, khởi động lại | Migration 3 → 4 chỉ thêm bảng và index, không xóa | upgrade-icon.txt, upgrade-original.txt, DatabaseMigrations | Bản 14 giữ 31 hàng của 6 bảng, chưa có liên kết trước migration này | Cao | Thử lại với liên kết v4, kiểm tra khóa sau kill |
| Bảo mật | AES-GCM + AAD, Android Keystore, noBackup, kiểm package, UID, chữ ký, profile, lọc OTP và quảng cáo | AccountVault, BankNotificationListener, BankParser, manifest, RawHistory | Không đưa nguyên văn mẫu vào ledger hoặc log | Cao | Giữ bộ lọc, mã hóa bản sao, che số trong mô tả |
| Lint 1–2 | Hai GradleDependency | lint.txt, dòng 10 và 13 của catalog | Coroutines và Lifecycle có bản mới | Thấp | Không nâng ngoài phạm vi |
| Lint 3–5 | Hai IconXmlAndPng và một IconDuplicates | launcher, launcher_round, avatar | Tài nguyên trùng và theo mật độ | Thấp | Giữ biểu tượng đã duyệt |
| Lint 6–7 | Hai UseKtx cùng dòng | PostingAlerts.kt, Uri.parse | Gợi ý cú pháp lặp | Rất thấp | Giữ API cũ |

Gợi ý boxing trong AccountScreens không thuộc bảy cảnh báo. Kết quả chạy mới xem [biên bản cuối](PHASE43_ACCEPTANCE_REPORT.md).

## Đối chiếu sau sửa

Bản 15 dùng trạng thái xử lý riêng trong Inbox. Gợi ý cặp chỉ mặc định ghép khi duy nhất ở cả hai phía. Người dùng phải chọn nếu khác mã hoặc có nhiều ứng viên. Kiểm tra chọn một lần, liên kết từ Inbox, che số sau tạo lại Activity và gỡ liên kết xem [XML instrumentation](../benchmarks/phase43-final/instrumentation.xml). Kiểm tra mở lại sau dừng tiến trình xem [host](../benchmarks/phase43-final/kill.txt).

[Lint bản 15](../benchmarks/phase43-final/lint.txt) có 0 lỗi, 12 cảnh báo và 1 gợi ý. Ngoài các chủ đề cũ có thêm thông báo cập nhật Gradle Wrapper, Core KTX, Activity Compose, Compose BOM và plugin Kotlin Compose. Coroutines hiện ở nhóm NewerVersionAvailable. Ảnh hưởng thấp, giữ nguyên phiên bản trong lượt tích hợp này. Không ẩn cảnh báo.

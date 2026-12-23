# Phase 4.2 · Triển khai thu nhận và phân tích thông báo

**0.3.0-alpha.8 (12) · Room v3 · PENDING REAL DEVICE VALIDATION · 23/12/2026**

[Nghiệm thu](PHASE42_ACCEPTANCE_REPORT.md) · [Parser](PHASE42_NOTIFICATION_PARSER.md) · [Kiểm tra S25 Ultra](PHASE42_REAL_DEVICE_CHECKLIST.md) · [Bằng chứng](../benchmarks/results/phase42-20261222/README.md)

## 1. Phạm vi triển khai

Mở **Cài đặt → Tự động ghi nhận giao dịch**. Người dùng tự cấp Notification Access trong Android, trở lại My Money và bật công tắc. Hai thao tác độc lập. Dịch vụ có thể kết nối trong khi công tắc đang tắt. Mặc định không thu nhận. Màn hình hiển thị quyền, kết nối, từng nguồn, thời điểm nhận gần nhất trong hộp thư, số mục đang giữ, cảnh báo, danh sách và lệnh xóa. [Ảnh màn hình QA](../benchmarks/results/phase42-20261222/settings-qa.png).

Mỗi mục cho biết tiền vào hoặc ra, số tiền, tài khoản đã che, số dư sau giao dịch, đối ứng khi có, giờ giao dịch nếu biết và giờ Android đăng. Ẩn tiền theo tùy chọn chung. Các nhãn “vào/ra” không quyết định danh mục thu chi. Hai thông báo cho cùng một chuyển có thể xuất hiện riêng. Không có nút ghi sổ.

**Quyết định khác thiết kế ban đầu.** [Thiết kế 4.1](PHASE41_AUTOMATION_ARCHITECTURE.md) dự kiến chỉ giữ gợi ý 4.2 và số dư trong RAM. Yêu cầu 4.2 sau đó chỉ định hộp thư bền để xem kết quả sau process death. Bản 12 giữ dữ liệu cấu trúc tối thiểu, gồm cả số dư sau giao dịch, trong tệp riêng được mã hóa. Cách này không thay đổi cơ sở dữ liệu tài chính. Trước 4.3 phải giải quyết ranh giới nguyên tử giữa nhận sự kiện và ghi sổ. Không dùng một lần ghi tệp và một lần ghi DB riêng để tuyên bố đã commit cùng nhau.

## 2. Nguồn được phép

| Nguồn | Package đối chiếu | Chứng thư tham chiếu | Bản cài trên S25 Ultra |
|---|---|---|---|
| [Techcombank Mobile](https://play.google.com/store/apps/details?id=vn.com.techcombank.bb.app) | `vn.com.techcombank.bb.app` | [Công bố của Techcombank](https://techcombank.com/.well-known/assetlinks.json) · [SHA-256 đã đối chiếu](../benchmarks/results/phase42-20261222/techcombank.com.txt) | PENDING REAL DEVICE VALIDATION |
| [VCB Digibank](https://play.google.com/store/apps/details?id=com.VCB) | `com.VCB` | [Công bố trên miền Digibank](https://digibank.vietcombank.com.vn/.well-known/assetlinks.json) · [SHA-256 đã đối chiếu](../benchmarks/results/phase42-20261222/digibank.vietcombank.com.vn.txt) | PENDING REAL DEVICE VALIDATION |

Đã đối chiếu cặp gói và SHA-256 trong nội dung HTTPS công khai khi phát triển. Phản hồi VCB quan sát được thiếu dấu đóng mảng ngoài. Trích riêng cặp gói và dấu vân tay từ mục hiển thị đầy đủ. Chưa xác nhận liên kết miền bằng hệ thống Android. Không lấy tên hiển thị, bộ cài đầu tiên hoặc ảnh làm nguồn tin cậy. Không tải cấu hình hay gọi mạng lúc chạy. Nếu chứng thư không khớp, không đọc nội dung. Không tự hạ điều kiện khi ngân hàng thay khóa.

- [BankNotificationListener](../app/src/main/kotlin/com/mymoney/app/notification/BankNotificationListener.kt) dùng dịch vụ được hệ thống bind với `BIND_NOTIFICATION_LISTENER_SERVICE`, không export. Lọc đúng tên gói, hồ sơ hiện hành, nhóm tổng hợp và `opPkg` từ API 29 trước khi xếp hàng. API 29+ kiểm tra UID ứng dụng so với UID thông báo. Dùng [PackageManager](https://developer.android.com/reference/android/content/pm/PackageManager#hasSigningCertificate(java.lang.String,byte%5B%5D,int)) từ API 28 để so chứng thư kể cả lịch sử ký hợp lệ. API 26–27 so SHA-256 của signer duy nhất. API cũ chưa được thử trên máy.
- [CaptureController](../app/src/main/kotlin/com/mymoney/app/notification/CaptureController.kt) giữ application context. Tối đa 32 việc nhận đang chờ hoặc đang xử lý. Chỉ chuyển đối tượng Android trong RAM cho luồng IO tuần tự. Chỉ trích ba trường văn bản khi có quyền, bật thu nhận, kết nối và xác minh nguồn. Không dùng Activity trong dịch vụ. Khi quá tải có thể bỏ tin và cảnh báo.
- Kiểm tra quyền khi mở lại app, kết nối/ngắt, trước khi nhận và lưu. Định kỳ kiểm tra khi còn hoạt động hoặc có dữ liệu trong tiến trình. Ngắt, tắt hoặc xóa làm mất hiệu lực công việc đã xếp hàng. Có yêu cầu bind lại tối đa một lần mỗi phút khi bật và còn quyền. Không quét lịch sử thông báo sau kết nối lại. Không tự xin miễn tối ưu pin. Xem [vòng đời dịch vụ Android](https://developer.android.com/reference/android/service/notification/NotificationListenerService).
- Tắt công tắc giữ lại hộp thư. Khi phát hiện bị thu hồi quyền, xóa hộp thư và tắt thu nhận. Khi tiến trình không chạy, ứng dụng chỉ có thể xử lý sau khi được chạy lại. Nếu thu hồi rồi cấp lại hoàn toàn trong lúc tiến trình ngừng, ứng dụng có thể không quan sát được lần thu hồi. Dùng nút xóa nếu cần xóa ngay.

## 3. Quyền riêng tư và lưu trữ

[NotificationInbox](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt) dùng AtomicFile trong `noBackupFilesDir`, AES-GCM với IV mới khi ghi và khóa Android Keystore. Mã HMAC-SHA256 riêng cho dấu so khớp. Không lưu nguyên văn, tên, toàn bộ số tài khoản, mã tham chiếu gốc, ID/tag/key thô hoặc mật khẩu. Không tạo log nội dung trong tính năng. Chỉ mẫu được nhận diện mới được lưu. Lỗi, thông báo chưa hiểu và thông báo bị loại không tạo mục. Không thêm Internet, thư viện theo dõi, SMS hay Accessibility.

Lưu tối đa 200 mục mới nhất. Mốc hết hạn tính từ lúc nhận, 7 ngày. Dọn khi đọc hoặc làm mới, không cam kết xóa vật lý đúng giờ nếu app bị dừng. Xóa thủ công không ảnh hưởng ledger. Android backup tắt, tệp ở vùng không backup, cấu hình thu nhận bị loại khỏi cả sao lưu và chuyển thiết bị. [Kiểm tra manifest APK](../benchmarks/results/phase42-20261222/manifest.txt).

**Room v3 → v3.** Không đổi bảng, trigger, migration, schema xuất hoặc Financial Engine. Không thêm đường ghi sổ. [Đối chiếu nguồn](../benchmarks/results/phase42-20261222/audit.txt) dùng danh mục 3.8.5 vì bản ban đầu có thay đổi chưa commit. Không đồng bộ đám mây, ánh xạ ví, ghép chuyển, xử lý công nợ, tự chia lương hay đối soát số dư tự động.

## 4. Tệp thay đổi

| Nhóm | Tệp so với baseline |
|---|---|
| Phiên bản, khai báo dịch vụ và backup | `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml` |
| Vòng đời và Cài đặt | `MainActivity.kt`, `ui/screens/settings/SettingsScreen.kt`, `ui/screens/settings/NotificationSettings.kt` |
| Nghiệp vụ hộp thư | `notification/BankNotificationListener.kt`, `BankParser.kt`, `CaptureController.kt`, `NotificationInbox.kt` trong cùng thư mục |
| Kiểm thử | `app/src/test/kotlin/com/mymoney/app/notification/BankParserTest.kt`, `app/src/androidTest/kotlin/com/mymoney/app/notification/NotificationInboxTest.kt` |
| Hồ sơ | Bốn tệp `docs/PHASE42_*.md`, `PHASE4_IMPLEMENTATION_PLAN.md`, `ROADMAP.md`, `KNOWN_ISSUES.md` và `benchmarks/results/phase42-20261222/` |

APK QA nằm trong `dist/phase42/` ngoài Git. Không commit, push hoặc merge.

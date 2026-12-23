# My Money

Ứng dụng Android quản lý tài chính cá nhân bằng VND, hoạt động ngoại tuyến. Bạn có thể nhập giao dịch thủ công hoặc duyệt đề xuất từ thông báo Techcombank và Vietcombank. **Ứng dụng chỉ ghi sổ giao dịch ngân hàng sau khi bạn xác nhận.**

| Phiên bản | Giai đoạn | Cơ sở dữ liệu | Yêu cầu tối thiểu |
|---|---|---|---|
| `0.3.0-alpha.11` (15) | Phase 4.3 | Room v5 | Android 8.0 (API 26) |

Chủ sở hữu đã kiểm thử bản này trên Samsung Galaxy S25 Ultra và phản hồi ứng dụng chạy ổn định. [Biên bản kỹ thuật](docs/PHASE43_ACCEPTANCE_REPORT.md) ghi nhận kết quả tại thời điểm bàn giao, trước phản hồi trên thiết bị thật.

## Bắt đầu sử dụng

**Cài mới.** Nhập số dư đầu và ngày bắt đầu quản lý cho bốn ví mặc định gồm Techcombank, Techcombank tích lũy, Vietcombank và Tiền mặt. Có thể nhập 0 ₫. Bạn có thể dùng đầy đủ chức năng nhập tay mà không cấp quyền đọc thông báo.

**Cập nhật từ alpha.9 hoặc alpha.10.** Mở APK Release QA cùng chữ ký và chọn **Cập nhật**. Nếu Android yêu cầu gỡ bản cũ, hãy dừng lại. Dữ liệu chỉ lưu trên thiết bị và ứng dụng chưa hỗ trợ sao lưu, khôi phục hoặc hạ cấp cơ sở dữ liệu.

Tệp cài đặt `MyMoney-0.3.0-alpha.11-15-release.apk` được bàn giao riêng. Kho Git lưu [mã SHA-256 để kiểm tra tệp](dist/phase43/SHA256SUMS.txt).

## Ghi nhận giao dịch từ thông báo

1. **Liên kết ví.** Vào **Ví tiền → chọn ví → Chỉnh sửa → Liên kết tài khoản ngân hàng**. Chọn ngân hàng, nhập đủ số tài khoản, bật tiếp nhận cho ví, xác nhận và lưu. Mỗi ví chỉ liên kết với một tài khoản ngân hàng và ngược lại. Hai ví Techcombank có thể dùng hai số khác nhau, kể cả khi trùng bốn số cuối.
2. **Bật thu nhận.** Vào **Cài đặt → Tự động ghi nhận giao dịch**, cấp quyền đọc thông báo trong Android rồi bật **Thu nhận thông báo**. Nếu tin chưa khớp, chọn **Liên kết với ví** hoặc **Chọn ví cho giao dịch này** ngay trong hộp thư.
3. **Chọn mốc bắt đầu.** Mở **Giao dịch chờ xác nhận → Bắt đầu ghi nhận từ**. Đối chiếu tin cũ với số dư đầu và những khoản đã nhập tay để tránh ghi hai lần.
4. **Duyệt từng giao dịch.** Kiểm tra loại, ví, danh mục, ghi chú, ngày giờ và số dư dự kiến. Số dư ngân hàng chỉ dùng để đối chiếu. Trong lúc chờ, số dư ví, tổng tài sản và thống kê không thay đổi.

| Tình huống | Cách xử lý |
|---|---|
| Khoản mới | Chọn **Xác nhận ghi sổ**. Nếu kiểm tra tài chính thất bại, giao dịch vẫn ở danh sách chờ và ứng dụng hiển thị lý do. |
| Đã nhập tay | Đối chiếu giao dịch được gợi ý rồi chọn **Cùng giao dịch · liên kết, không ghi thêm**. Nếu là hai khoản khác nhau, xác nhận đã đối chiếu trước khi ghi khoản mới. |
| Chuyển giữa hai ví | Kiểm tra ví nguồn và ví đích. Hai tin báo nợ và báo có có thể được ghép thành một lần chuyển. Khi có nhiều ứng viên, bạn chọn tin đối ứng. |
| Khoản đã nằm trong số dư đầu | Chọn **Từ chối tin này**. Quyết định được lưu trong **Lịch sử xử lý**. |
| Ngân hàng không gửi thông báo | Nhập thủ công, kể cả khi chuyển giữa hai tài khoản Techcombank trong cấu hình đã quan sát. |

Trong **Cài đặt → Thông báo giao dịch**, bạn có thể bật thông báo của My Money sau khi ghi sổ thành công. Quyền gửi thông báo độc lập với quyền đọc thông báo ngân hàng.

### Quyền riêng tư

- Ứng dụng không yêu cầu quyền Internet. Bộ thu kiểm tra nguồn ứng dụng ngân hàng và lọc OTP, nội dung xác thực, quảng cáo trước khi lưu.
- Số tài khoản được mã hóa bằng AES-GCM với khóa trong Android Keystore. Ứng dụng đối chiếu theo ngân hàng và toàn bộ số tài khoản, giữ cả số 0 ở đầu. Bốn số cuối chỉ dùng để hiển thị.
- Hộp thư và lịch sử chẩn đoán **Hứng thông báo ngân hàng** có công tắc riêng. Mỗi nơi giữ tối đa 200 mục trong 7 ngày. Xóa hộp thư hoặc thu hồi quyền đọc vẫn giữ liên kết ví, giao dịch chờ và lịch sử xử lý trong Room.

## Quản lý tài chính

- **Trang chủ và Thống kê** dùng chung dữ liệu tổng quan. Chu kỳ bắt đầu lúc 00:00 ngày 10 và kết thúc ngay trước 00:00 ngày 10 tháng kế tiếp theo giờ Việt Nam (`Asia/Ho_Chi_Minh`).
- **Ví tiền** hiển thị tổng tài sản, số dư và tỷ trọng từng ví. Sau khi có bút toán, loại ví, số dư đầu và ngày mở bị khóa. Chỉ ví có số dư 0 ₫ mới được lưu trữ.
- **Giao dịch** hỗ trợ thu, chi, chuyển nội bộ và điều chỉnh số dư. Có thể tìm kiếm, lọc lịch sử và chỉnh sửa hoặc xóa giao dịch đủ điều kiện. Chuyển nội bộ bảo toàn tổng tài sản. Số dư đầu, chuyển nội bộ và điều chỉnh không tính vào thu chi.
- **Giao diện** mặc định dùng chế độ tối, hỗ trợ chế độ sáng và theo hệ thống. Lựa chọn ẩn số tiền áp dụng chung và được ghi nhớ khi mở lại ứng dụng.

Bản này chưa hỗ trợ tự ghi sổ không cần xác nhận, tự điều chỉnh theo số dư ngân hàng, phí chuyển khoản liên kết, đồng bộ đám mây hoặc xác thực sinh trắc học. [ANR 384-01](docs/KNOWN_ISSUES.md) vẫn ở trạng thái **Inconclusive – Open – Monitoring Required**.

## Kiến trúc và công nghệ

Ứng dụng có ID `com.mymoney.app`, dùng Kotlin, Jetpack Compose và Material 3. [Danh mục phiên bản](gradle/libs.versions.toml) quản lý thư viện, Compose BOM, Room và KSP. [Cấu hình Android](app/build.gradle.kts) dùng Java 17, compile SDK 37.2, target SDK 37 và min SDK 26.

| Thành phần | Vai trò |
|---|---|
| [notification](app/src/main/kotlin/com/mymoney/app/notification) | Xác minh nguồn, phân tích thông báo, đối chiếu ví, phát hiện trùng, ghép chuyển khoản và quản lý hàng chờ. |
| [domain](app/src/main/kotlin/com/mymoney/app/domain) | Quản lý tài khoản, giao dịch, chu kỳ và kiểm tra quy tắc tài chính qua `FinancialEngine`. |
| [data](app/src/main/kotlin/com/mymoney/app/data) | Room, DAO, repository và migration cho `mymoney.db`. |
| [ui](app/src/main/kotlin/com/mymoney/app/ui) | Màn hình Compose, điều hướng, trạng thái tổng quan, giao diện và tùy chọn ẩn số tiền. |

Số tiền dùng `Long` theo đơn vị đồng, hiển thị theo `vi-VN`. Thời điểm được lưu bằng mili giây UTC. Khi duyệt khoản mới, ứng dụng ghi giao dịch, các bút toán và kết quả xử lý trong cùng một transaction Room. UUID và dấu nhận diện được giữ lại để tránh ghi trùng khi thử lại, kể cả sau khi xóa giao dịch.

Xem [quy tắc FIN-001–FIN-018](docs/FINANCIAL_RULES.md), [schema và migration](docs/DATABASE_SCHEMA.md) và [thiết kế tích hợp Phase 4.3](docs/PHASE43_IMPLEMENTATION_REPORT.md).

## Build và kiểm thử

Cài JDK 17 và Android SDK Platform 37.2. Chạy Gradle Wrapper từ thư mục gốc bằng PowerShell.

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
.\gradlew.bat assembleRelease
```

- Debug tạo `app/build/outputs/apk/debug/app-debug.apk`.
- Release tạo `app/build/outputs/apk/release/app-release-unsigned.apk`. Cần ký bằng khóa QA hiện có để cài đè lên bản đã bàn giao.

Khi máy ảo Android đang chạy, dùng lệnh sau để chạy bộ kiểm thử trên thiết bị.

```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```

Các bài kiểm thử tài chính dùng Room trong bộ nhớ hoặc tệp QA riêng. Kiểm thử phục hồi sau khi dừng tiến trình cần chạy riêng từ máy phát triển. Xem [hồ sơ kiểm thử Phase 4.3](benchmarks/phase43-final/README.md) để tái lập đúng phạm vi đã chạy.

### Kết quả bản 0.3.0-alpha.11

| Hạng mục | Kết quả tại thời điểm bàn giao |
|---|---|
| Build Debug và Release | Thành công |
| [Unit test JVM](benchmarks/phase43-final/unit.csv) | 52/52 đạt |
| [Kiểm thử Android trong phạm vi Phase 4.3](benchmarks/phase43-final/instrumentation.xml) | 78/78 đạt trên máy ảo Android 17 |
| [Phục hồi giao dịch ngân hàng](benchmarks/phase43-final/kill.txt) và [Financial Engine](benchmarks/phase43-final/phase37.txt) | 4/4 và 2/2 điểm dừng tiến trình đạt |
| [Cài đè từ alpha.9](benchmarks/phase43-final/upgrade-3.txt) và [alpha.10](benchmarks/phase43-final/upgrade-4.txt) | Giữ dữ liệu tài chính trong cả hai lần thử trên máy ảo và giữ liên kết đã mã hóa từ alpha.10 |
| [Lint](benchmarks/phase43-final/lint-final.txt) | 0 lỗi, 12 cảnh báo, 1 gợi ý |

## Tài liệu

- [Báo cáo nghiệm thu Phase 4.3](docs/PHASE43_ACCEPTANCE_REPORT.md) · [Rà soát liên kết ví](docs/PHASE43_ACCOUNT_MAPPING_AUDIT.md) · [Checklist Galaxy S25 Ultra](docs/PHASE43_REAL_DEVICE_CHECKLIST.md)
- [Lộ trình](docs/ROADMAP.md) · [Kế hoạch Phase 4](docs/PHASE4_IMPLEMENTATION_PLAN.md) · [Vấn đề còn mở](docs/KNOWN_ISSUES.md)
- [Financial Core](docs/FINANCIAL_CORE_BASELINE.md) · [Chiến lược kiểm thử](docs/TESTING_STRATEGY.md) · [Nghiệm thu Phase 3.7](docs/PHASE37_FINAL_ACCEPTANCE.md)

Ứng dụng đóng gói phông chữ [Be Vietnam Pro](https://github.com/google/fonts/tree/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro) để sử dụng ngoại tuyến theo [giấy phép SIL Open Font License 1.1](app/src/main/assets/licenses/BeVietnamPro-OFL.txt).

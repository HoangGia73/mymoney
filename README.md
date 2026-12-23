# My Money

My Money `0.3.0-alpha.11` (`versionCode 15`) là ứng dụng Android Native quản lý tài chính cá nhân, hoạt động offline. Trang chủ, Ví tiền và Thống kê lấy dữ liệu từ Room và Financial Engine.

**[Phase 4.3](docs/PHASE4_IMPLEMENTATION_PLAN.md#phase43)** cho phép duyệt từng giao dịch tại **Cài đặt → Tự động ghi nhận giao dịch → Giao dịch chờ xác nhận**. Xem [biên bản](docs/PHASE43_ACCEPTANCE_REPORT.md) và [checklist](docs/PHASE43_REAL_DEVICE_CHECKLIST.md). Financial Core 3.8.5 vẫn ở mức CONDITIONAL GO cho sử dụng cá nhân. ANR 384-01 vẫn mở và được theo dõi.

Trong **Ví tiền**, chọn ví ngân hàng hoặc tích lũy, vào **Chỉnh sửa** và chọn **Liên kết tài khoản ngân hàng**. Chọn Techcombank hoặc Vietcombank, nhập số đầy đủ, đặt công tắc tiếp nhận, xác nhận rồi lưu ví. Có thể bỏ qua nhóm này để dùng thủ công. Màn hình chi tiết cho phép xem số, tắt thu nhận hoặc hủy liên kết.

Trong **Cài đặt → Tự động ghi nhận giao dịch**, bật quyền đọc và thu nhận chung nếu muốn nhận thông báo. Ở mỗi tin chưa khớp, chọn **Liên kết với ví** để lưu cấu hình hoặc **Chọn ví cho giao dịch này** khi có ví phù hợp. Bốn số cuối chỉ giúp nhận biết khi hiển thị. Tin cũ chưa lưu số mã hóa cần nhập lại đủ số để xác minh khi liên kết.

[Roadmap](docs/ROADMAP.md) · [Nghiệm thu 3.8.5](docs/PHASE385_ACCEPTANCE_REPORT.md) · [Financial Core](docs/FINANCIAL_CORE_BASELINE.md) · [Vấn đề còn mở](docs/KNOWN_ISSUES.md) · [Kế hoạch Phase 4](docs/PHASE4_IMPLEMENTATION_PLAN.md)

## Công nghệ

- Kotlin 2.4.21 với built-in Kotlin của AGP
- Android Gradle Plugin 9.5.3
- Gradle Wrapper 9.6.1
- Jetpack Compose BOM 2026.11.01
- Material Design 3
- compileSdk 37.2, targetSdk 37, minSdk 26
- Java 17
- Room 2.8.5 và KSP 2.3.14
- Kotlin Coroutines 1.10.2 và Flow

## Cấu trúc chính

```text
app/src/main/
├── AndroidManifest.xml
├── kotlin/com/mymoney/app/
│   ├── MainActivity.kt
│   ├── MyMoneyApplication.kt
│   ├── model/
│   ├── domain/
│   │   ├── account/      # Thiết lập và nghiệp vụ quản lý tài khoản
│   │   ├── transaction/  # Thêm, sửa, xóa, lọc và đối soát giao dịch
│   │   ├── finance/      # Financial Engine, số dư, chu kỳ và lỗi nghiệp vụ
│   │   └── model/
│   ├── data/
│   │   ├── local/         # Room, DAO, entities, converters và seed
│   │   └── repository/    # Truy cập Room cho Financial Engine
│   └── ui/
│       ├── components/
│       ├── navigation/
│       ├── overview/       # Trạng thái tổng quan và chu kỳ tài chính
│       ├── privacy/        # Trạng thái ẩn số dư dùng chung
│       ├── screens/
│       │   ├── home/
│       │   ├── account/
│       │   ├── wallet/
│       │   ├── transaction/
│       │   ├── analytics/
│       │   └── settings/
│       └── theme/
└── res/
```

## Build

Yêu cầu JDK 17 và Android SDK Platform 37.2. Trên Windows PowerShell:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest
```

APK debug được tạo tại `app/build/outputs/apk/debug/app-debug.apk`.

Khi Android Emulator đang chạy:

```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```

Instrumentation dùng database riêng và bỏ qua bước khởi tạo database sản xuất. Tùy chọn Gradle giữ APK đã cài sau khi chạy test để bảo toàn dữ liệu ứng dụng trên emulator.

## Giao diện

- Lần mở đầu cho phép nhập số dư thực tế của bốn tài khoản mặc định và ngày bắt đầu. Trạng thái hoàn tất nằm trong Room, không phụ thuộc tổng số dư.
- Ví tiền lấy tài khoản và số dư thật từ Room/Financial Engine, có tổng tài sản, tỷ trọng, ẩn/hiện số dư, loading, empty và error state.
- Có màn thêm, sửa, chi tiết, sắp xếp, tài khoản đã lưu trữ và khôi phục. Opening balance chỉ sửa được trước ledger entry đầu tiên; chỉ tài khoản số dư 0 ₫ được lưu trữ.
- Thêm giao dịch, lịch sử, chi tiết, chỉnh sửa, xóa và đối soát số dư dùng dữ liệu Room thật. Form hỗ trợ chi tiêu, thu nhập và chuyển tiền giữa hai tài khoản đang hoạt động.
- Lịch sử nhóm theo ngày, có tìm kiếm và bộ lọc kết hợp theo loại, tài khoản, danh mục, chu kỳ hoặc khoảng ngày. Trang chủ hiển thị tài khoản và giao dịch gần đây từ Room, mở đúng chi tiết giao dịch hoặc tài khoản.
- Trang chủ và Thống kê dùng cùng snapshot `FinancialOverview` từ một Room transaction: tổng tài sản, thu, chi, dòng tiền ròng và phân bổ danh mục. Chu kỳ dùng `Asia/Ho_Chi_Minh`, ngày 10 đến hết ngày 9. Transfer và adjustment không cộng vào thu/chi.
- Ẩn/hiện số tiền là cài đặt chung, được ghi nhớ qua lần mở app tiếp theo. Các màn hình tài chính và biểu đồ tuân theo trạng thái này; form nhập tiền vẫn dùng được.
- Cài đặt ghi nhớ chế độ Tối, Sáng hoặc Theo hệ thống. Tối là mặc định.
- Các mục tự động ghi nhận, bảo mật, sao lưu dữ liệu và khôi phục dữ liệu vẫn chưa triển khai.

Màu sắc, kiểu chữ, khoảng cách và bán kính được định nghĩa trong `ui/theme`. Be Vietnam Pro được đóng gói offline với bốn độ đậm từ [Google Fonts](https://github.com/google/fonts/tree/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro). Bản sao giấy phép SIL Open Font License 1.1 nằm trong `app/src/main/assets/licenses/BeVietnamPro-OFL.txt`.

## Nền tảng dữ liệu

`mymoney.db` schema v5 khởi tạo bốn tài khoản số dư đầu 0 VND, trạng thái account setup và 15 danh mục tiếng Việt. Migration 2→3 thêm tombstone để tránh tạo lại giao dịch đã xóa khi thử lại. Migration 3→4 thêm bảng liên kết ngân hàng riêng, mặc định mọi ví cũ chưa liên kết. Migration 4→5 thêm hàng chờ và lịch sử xử lý độc lập với hộp thư. Số dư được tính từ số dư mở sổ và các vế ledger. Ứng dụng lưu tiền bằng `Long`, timestamp bằng UTC, và xác định chu kỳ ngày 10 đến ngày 9 tháng sau theo `Asia/Ho_Chi_Minh`.

`FinancialEngine` xử lý thu nhập, chi tiêu, chuyển tiền, sửa/xóa thu chi và điều chỉnh số dư. Mỗi lần ghi kiểm tra UUID thao tác, tài khoản, danh mục, thời điểm, overflow và toàn bộ số dư lịch sử trong cùng Room transaction với header và ledger. Sửa dùng `updated_at` để chặn stale update; xóa lưu tombstone trước khi cascade ledger; adjustment có loại riêng và không tính vào thu/chi.

- [Schema, DAO, indexes, khóa ngoại và migration](docs/DATABASE_SCHEMA.md)
- [Quy tắc FIN-001–FIN-018 và các lớp thực thi](docs/FINANCIAL_RULES.md)

Phí chuyển tiền còn hoãn vì cần liên kết giao dịch phí, migration và xử lý nguyên tử khi sửa hoặc xóa. Chưa triển khai đồng bộ đám mây, sao lưu, khôi phục hoặc sinh trắc học.

## Phase 3.7 verification

See [Testing strategy](docs/TESTING_STRATEGY.md) and [Financial test report](docs/FINANCIAL_TEST_REPORT.md). The historical baseline was NO-GO; the latest decision and completion evidence are in [Final acceptance](docs/PHASE37_FINAL_ACCEPTANCE.md).

## Phase 3.7 final acceptance

Historical evidence for Phase 3.7 is in the [final acceptance report](docs/PHASE37_FINAL_ACCEPTANCE.md). It covers process kill/reopen, cancellation, races and UI/offline tests on isolated QA databases.

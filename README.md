# My Money

My Money `0.3.0-alpha.7` (`versionCode 11`) là ứng dụng Android Native quản lý tài chính cá nhân, hoạt động offline. Phase 3.6 kết nối Trang chủ, Ví tiền và Thống kê với Room và Financial Engine; mọi số liệu tài chính ở production lấy từ dữ liệu thật.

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

`mymoney.db` schema v3 khởi tạo bốn tài khoản số dư đầu 0 VND, trạng thái account setup và 15 danh mục tiếng Việt. Migration 2→3 thêm tombstone operation để retry một create đã xóa không thể tạo lại giao dịch; đường 1→2→3 giữ nguyên dữ liệu. Số dư được tính từ số dư mở sổ và các vế ledger. Ứng dụng lưu tiền bằng `Long`, timestamp bằng UTC, và xác định chu kỳ ngày 10 đến ngày 9 tháng sau theo `Asia/Ho_Chi_Minh`.

`FinancialEngine` xử lý thu nhập, chi tiêu, chuyển tiền, sửa/xóa thu chi và điều chỉnh số dư. Mỗi lần ghi kiểm tra UUID thao tác, tài khoản, danh mục, thời điểm, overflow và toàn bộ số dư lịch sử trong cùng Room transaction với header và ledger. Sửa dùng `updated_at` để chặn stale update; xóa lưu tombstone trước khi cascade ledger; adjustment có loại riêng và không tính vào thu/chi.

- [Schema, DAO, indexes, khóa ngoại và migration](docs/DATABASE_SCHEMA.md)
- [Quy tắc FIN-001–FIN-018 và các lớp thực thi](docs/FINANCIAL_RULES.md)

Phase 3.6 giữ Room schema v3, không cần migration. Phí chuyển tiền: **DEFERRED** vì cần liên kết transaction phí, migration và xử lý atomic khi sửa/xóa; form không hiển thị trường phí. Notification parsing, cloud sync, backup/restore, biometrics và Phase 3.8 vẫn ngoài phạm vi. Dừng sau Phase 3.7 để chờ nghiệm thu.

## Phase 3.7 verification

See [Testing strategy](docs/TESTING_STRATEGY.md) and [Financial test report](docs/FINANCIAL_TEST_REPORT.md). The historical baseline was NO-GO; the latest decision and completion evidence are in [Final acceptance](docs/PHASE37_FINAL_ACCEPTANCE.md).

## Phase 3.7 final acceptance

Latest completion evidence: [Final acceptance report](docs/PHASE37_FINAL_ACCEPTANCE.md). Includes actual process kill/reopen, cancellation, races and UI/offline tests on isolated QA databases. Version remains alpha.7/code 11; Phase 3.8 requires user approval.

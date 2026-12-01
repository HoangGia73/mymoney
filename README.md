# My Money

My Money `0.3.0-alpha.1` (`versionCode 5`) là ứng dụng Android Native quản lý tài chính cá nhân, hoạt động offline. Phase 3.1 thêm cơ sở dữ liệu Room cục bộ. Năm màn hình tiếp tục sử dụng dữ liệu mẫu trong bộ nhớ.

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
│   ├── domain/model/
│   ├── data/
│   │   ├── local/         # Room, DAO, entities, converters và seed
│   │   ├── mock/          # Dữ liệu mẫu của năm màn hình
│   │   └── repository/    # Giao diện đọc dữ liệu cục bộ
│   └── ui/
│       ├── components/
│       ├── navigation/
│       ├── screens/
│       │   ├── home/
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
.\gradlew.bat connectedDebugAndroidTest
```

Instrumentation dùng SQLite trên thiết bị với database riêng dành cho test.

## Giao diện

- Trang chủ có tổng tài sản, tổng thu chi và giao dịch mẫu trong kỳ. Mục lịch sử «Xem tất cả» đang vô hiệu hóa.
- Ví tiền hiển thị bốn tài khoản mẫu, thanh phân bổ tổng tài sản và tỷ trọng từng tài khoản.
- Biểu mẫu hiển thị số dư khả dụng và số dư dự kiến. Nút Lưu chỉ mở với dữ liệu hợp lệ và hiển thị thông báo dự kiến lưu giao dịch trong Phase 3.
- Thống kê cho phép đổi kỳ và xem tỷ trọng từng nhóm chi tiêu. Hai kỳ cũ trong bộ dữ liệu mẫu minh họa trạng thái trống.
- Cài đặt ghi nhớ chế độ Tối, Sáng hoặc Theo hệ thống. Tối là mặc định.
- Dữ liệu mẫu của giao diện nằm trong bộ nhớ. Các mục tự động ghi nhận, bảo mật, sao lưu và khôi phục hiển thị trạng thái chưa triển khai.

Màu sắc, kiểu chữ, khoảng cách và bán kính được định nghĩa trong `ui/theme`. Be Vietnam Pro được đóng gói offline với bốn độ đậm từ [Google Fonts](https://github.com/google/fonts/tree/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro). Bản sao giấy phép SIL Open Font License 1.1 nằm trong `app/src/main/assets/licenses/BeVietnamPro-OFL.txt`.

## Nền tảng dữ liệu

`mymoney.db` schema v1 khởi tạo bốn tài khoản số dư đầu 0 VND và 15 danh mục tiếng Việt. Dữ liệu giao dịch bắt đầu rỗng. Số dư được tính từ số dư mở sổ và các vế ledger. Ứng dụng lưu tiền bằng `Long`, timestamp bằng UTC, và xác định chu kỳ ngày 10 đến ngày 9 tháng sau theo `Asia/Ho_Chi_Minh`.

- [Schema, DAO, indexes, khóa ngoại và migration](docs/DATABASE_SCHEMA.md)
- [Quy tắc FIN-001–FIN-016 và các lớp thực thi](docs/FINANCIAL_RULES.md)

Financial Engine, nhập số dư thật và kết nối lưu giao dịch từ UI thuộc các phase tiếp theo.

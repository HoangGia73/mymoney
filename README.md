# My Money

My Money 0.2.1 là ứng dụng Android Native quản lý tài chính cá nhân. Phase 2.1 tinh chỉnh giao diện tiếng Việt, sử dụng dữ liệu mẫu và chu kỳ tài chính từ ngày 10 đến ngày 9 tháng tiếp theo.

## Công nghệ

- Kotlin 2.4.21 với built-in Kotlin của AGP
- Android Gradle Plugin 9.5.3
- Gradle Wrapper 9.6.1
- Jetpack Compose BOM 2026.11.01
- Material Design 3
- compileSdk 37.2, targetSdk 37, minSdk 26
- Java 17

## Cấu trúc chính

```text
app/src/main/
├── AndroidManifest.xml
├── kotlin/com/mymoney/app/
│   ├── MainActivity.kt
│   ├── model/
│   ├── data/mock/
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

## Phạm vi Phase 2.1

- Trang chủ có tổng tài sản, tổng thu chi và giao dịch mẫu trong kỳ. Ví tiền hiển thị bốn tài khoản mẫu.
- Thêm giao dịch có biểu mẫu chi tiêu, thu nhập và chuyển tiền. Nút lưu giải thích rằng tính năng lưu sẽ có trong Phase 3.
- Thống kê cho phép đổi kỳ và xem tỷ trọng từng nhóm chi tiêu. Hai kỳ cũ trong bộ dữ liệu mẫu minh họa trạng thái trống.
- Cài đặt ghi nhớ chế độ Tối, Sáng hoặc Theo hệ thống. Tối là mặc định.
- Dữ liệu tài chính chỉ nằm trong bộ nhớ. Các mục tự động ghi nhận, bảo mật, sao lưu và khôi phục hiển thị trạng thái chưa triển khai.

Màu sắc, kiểu chữ, khoảng cách và bán kính được định nghĩa trong `ui/theme`. Be Vietnam Pro được đóng gói offline với bốn độ đậm từ [Google Fonts](https://github.com/google/fonts/tree/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro). Bản sao giấy phép SIL Open Font License 1.1 nằm trong `app/src/main/assets/licenses/BeVietnamPro-OFL.txt`.

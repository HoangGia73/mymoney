# My Money

My Money 0.2.2 là ứng dụng Android Native quản lý tài chính cá nhân. Phase 2.2 hoàn thiện trải nghiệm nhập giao dịch và kiểm tra quy tắc tài chính trên dữ liệu mẫu.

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

## Phạm vi Phase 2.2

- Trang chủ có tổng tài sản, tổng thu chi và giao dịch mẫu trong kỳ. Mục lịch sử «Xem tất cả» đang vô hiệu hóa.
- Ví tiền hiển thị bốn tài khoản mẫu, thanh phân bổ tổng tài sản và tỷ trọng từng tài khoản.
- Biểu mẫu hiển thị số dư khả dụng và số dư dự kiến. Nút Lưu chỉ mở với dữ liệu hợp lệ và hiển thị thông báo dự kiến lưu giao dịch trong Phase 3.
- Thống kê cho phép đổi kỳ và xem tỷ trọng từng nhóm chi tiêu. Hai kỳ cũ trong bộ dữ liệu mẫu minh họa trạng thái trống.
- Cài đặt ghi nhớ chế độ Tối, Sáng hoặc Theo hệ thống. Tối là mặc định.
- Dữ liệu tài chính chỉ nằm trong bộ nhớ. Các mục tự động ghi nhận, bảo mật, sao lưu và khôi phục hiển thị trạng thái chưa triển khai.

Màu sắc, kiểu chữ, khoảng cách và bán kính được định nghĩa trong `ui/theme`. Be Vietnam Pro được đóng gói offline với bốn độ đậm từ [Google Fonts](https://github.com/google/fonts/tree/c13390277dfb1fcc7415d84ef7ef9cfc1e52f8c1/ofl/bevietnampro). Bản sao giấy phép SIL Open Font License 1.1 nằm trong `app/src/main/assets/licenses/BeVietnamPro-OFL.txt`.

## Quy tắc nghiệp vụ

- Techcombank, Techcombank tích lũy, Vietcombank và Tiền mặt quản lý tiền thực có. Số dư đầu kỳ và số dư sau mỗi giao dịch phải từ 0 ₫ trở lên. Số dư bằng 0 ₫ hợp lệ.
- Số tiền giao dịch phải lớn hơn 0 ₫. Chi tiêu được phép tối đa bằng số dư khả dụng. Thu nhập làm tăng số dư.
- Chuyển tiền nội bộ trừ tiền ở tài khoản nguồn và cộng cùng số tiền vào tài khoản đích. Hai tài khoản phải khác nhau. Số tiền chuyển được phép tối đa bằng số dư nguồn. Chuyển nội bộ không tính vào tổng thu nhập hay tổng chi tiêu.
- Lưu và tính số tiền VND bằng `Long`. Tỷ trọng hiển thị là số không có đơn vị. Tổng tài sản bằng tổng số dư các tài khoản, được tính từ số dư mở đầu và lịch sử giao dịch.
- Dữ liệu âm là lỗi cần xử lý tại nguồn. Không lấy giá trị tuyệt đối hoặc ép số dư âm về 0.

Phase 2.2 kiểm tra dữ liệu mẫu khi áp dụng lịch sử và kiểm tra bản nháp trong UI. Số dư dự kiến chỉ là kết quả xem trước. Phase 3 sẽ bổ sung kiểm tra bắt buộc tại tầng nghiệp vụ và cơ sở dữ liệu.

# Phase 4.3 · Biên bản bàn giao Account Mapping

**23/12/2026 · Đủ điều kiện kiểm thử trên Samsung Galaxy S25 Ultra · Chưa nghiệm thu thiết bị thật**

Đã xác minh cài đè từ cả hai APK Release QA alpha.9 trên máy ảo. Dữ liệu của sáu bảng tài chính cũ trong DB kiểm thử khớp sau migration. **Chỉ bàn giao phần liên kết ví và đối chiếu Inbox. Phase 4.3 chưa hoàn thành.**

[Checklist điện thoại](PHASE43_ACCOUNT_MAPPING_S25_ULTRA.md) · [Báo cáo triển khai và Lint](PHASE43_ACCOUNT_MAPPING_IMPLEMENTATION.md) · [Hồ sơ kiểm tra](../benchmarks/results/phase43-20261223/README.md)

## APK dành cho chủ sở hữu

| Thuộc tính | Kết quả xác minh |
|---|---|
| [APK Release QA](../dist/phase43/MyMoney-0.3.0-alpha.10-14-release.apk) | `D:\Code\MyMoney\dist\phase43\MyMoney-0.3.0-alpha.10-14-release.apk` |
| Phiên bản | `0.3.0-alpha.10` · versionCode 14 · `com.mymoney.app` |
| [Kích thước và SDK](../benchmarks/results/phase43-20261223/release-info.txt) | 10.255.768 byte · minSdk 26 · targetSdk 37 · Release không bật debug |
| [SHA-256 của APK](../dist/phase43/SHA256SUMS.txt) | `E996DF4CA1212E32B12447263A931B86A7E2DBC2386681B8F97F555AE707EAC8` |
| [SHA-256 của chứng thư ký](../benchmarks/results/phase43-20261223/signature.txt) | `A28B1015292CE31201CC937FBA6D411B3D22F3BF1FA7EB8786C1827793EF8C48` |
| Ký và tương thích | Một chứng thư QA hiện hữu, tên Android Debug, RSA 2048. apksigner xác minh v2 và v3. Cùng chứng thư với cả hai bản 13. Dùng nội bộ. |
| [ARM64](../benchmarks/results/phase43-20261223/audit.txt) | Có `arm64-v8a`, ELF64 AArch64, các đoạn nạp căn chỉnh tối thiểu 16 KiB. zipalign 16 KiB đạt. Đã kiểm tra tĩnh, chưa chạy trên CPU ARM64 của S25 Ultra. |
| [Manifest](../benchmarks/results/phase43-20261223/manifest.txt) | Không có quyền Internet. Giữ listener, quyền gửi thông báo và loại trừ sao lưu. |

Cài bằng **Cập nhật** trên alpha.9. Nếu hệ thống yêu cầu gỡ, báo xung đột chữ ký hoặc yêu cầu thiết lập lại ví, hãy dừng và giữ nguyên dữ liệu. Không cài lùi alpha.9 sau khi ứng dụng đã mở DB v4.

## Cài đè và so sánh giao diện

Dùng hai phiên độc lập của AVD MyMoney384QA, Android 17 API 37 x86_64. [Kịch bản host](../benchmarks/results/phase43-20261223/upgrade.py) đối chiếu SHA-256 của `base.apk` đang cài với tệp bàn giao ở cả hai đầu. Mỗi phiên cập nhật bằng `adb install -r`, không gỡ ứng dụng, không xóa dữ liệu.

| Bản nguồn | Mốc cài lần đầu trước và sau | Kết quả |
|---|---|---|
| [alpha.9 gốc](../benchmarks/results/phase43-20261223/upgrade-original.txt) · SHA-256 bắt đầu `C12B5547` | 17/12/2026 15:09:32 | Đạt. Mã 13 → 14, thời điểm cập nhật thay đổi, giữ dữ liệu hiển thị. |
| [alpha.9 đổi biểu tượng](../benchmarks/results/phase43-20261223/upgrade-icon.txt) · SHA-256 bắt đầu `D044A6F3` | 17/12/2026 15:09:32 | Đạt. Mã 13 → 14, thời điểm cập nhật thay đổi, giữ dữ liệu hiển thị. |

Cả hai lượt đều khớp 9 trường tiền hiển thị trên Trang chủ, 5 trường tiền trong Ví, danh sách ví và nội dung màn hình lịch sử có giao dịch. Đã đối chiếu từng ví Techcombank, Techcombank tích lũy, Vietcombank và Tiền mặt về tên, loại, số dư khả dụng, số dư đầu, ngày bắt đầu, thu chi trong kỳ và lịch sử hiển thị. Ba ví ngân hàng và tích lũy đều **Chưa liên kết**. Tiền mặt không hiện trường liên kết. Giới hạn của đối chiếu giao diện là chỉ các trường đang hiển thị. Đối chiếu toàn bộ hàng dữ liệu được thực hiện độc lập dưới đây.

## Bảo toàn dữ liệu Room 3 → 4

[Phép kiểm tra mới](../app/src/androidTest/kotlin/com/mymoney/app/data/local/ReleaseMappingUpgradeTest.kt) chạy trên đúng APK Release đã ký trước và sau cài đè từ bản 13 đổi biểu tượng. Dùng DB QA theo UUID riêng. Bản 13 tạo DB bằng Room v3, nạp **Synthetic Test Data** qua đường quản lý tài khoản và Engine. Bản 14 mở đúng tệp đó bằng Room v4 và chạy lại khởi tạo metadata theo nguyên tắc chỉ thêm mục còn thiếu. Không tạo giao dịch thử trong DB sử dụng thật và không dùng Inbox để tạo giao dịch.

| Bảng | Hàng trước → sau | Nội dung so sánh |
|---|---|---|
| `accounts` | 5 → 5 | Toàn bộ cột, gồm ví chỉnh tên, mô tả, ví lưu trữ, số dư đầu và ngày mở |
| `app_state` | 1 → 1 | Trạng thái thiết lập và mốc cập nhật |
| `categories` | 15 → 15 | ID, loại và metadata danh mục |
| `transactions` | 4 → 4 | Thu, chi, chuyển nội bộ và điều chỉnh |
| `ledger_entries` | 5 → 5 | Đúng ID, ví, chiều, số tiền và mốc thời gian, gồm cả hai vế chuyển |
| `operation_tombstones` | 1 → 1 | ID và dữ liệu chống tạo lại giao dịch đã xóa |
| `bank_account_mappings` | Chưa có → 0 | Không tự gán liên kết |

**Kết quả** — [Dấu SHA-256 theo bảng](../benchmarks/results/phase43-20261223/upgrade-icon.txt) khớp cho toàn bộ 31 hàng cũ, cả kiểu và giá trị từng cột. Dấu lịch sử sắp thứ tự và định nghĩa bảng, chỉ mục, trigger cũng khớp. Cả hai phiên bản đều cho đúng số dư theo ví, tổng tài sản, thu và chi kỳ theo kết quả kỳ vọng độc lập. `integrity_check` trả về `ok`, khóa ngoại được bật và `foreign_key_check` trả về 0 vi phạm. Kết quả áp dụng cho bộ dữ liệu đã kiểm tra. Dữ liệu cá nhân trên S25 Ultra chưa được đọc hoặc xác minh.

## Phạm vi xác nhận

- [Build Release](../benchmarks/results/phase43-20261223/build-release.txt) thành công. Đã kiểm tra nội dung sau ký, chứng thư, ABI và mã nguồn tài chính so với mốc alpha.9. Không thay đổi mã sản phẩm, Financial Engine hoặc phiên bản trong lượt bàn giao.
- Tái sử dụng kết quả [49/49 JVM](../benchmarks/results/phase43-20261223/prior-unit.csv) và [29/29 Android có chọn lọc](../benchmarks/results/phase43-20261223/prior-instrumentation.xml) từ lượt triển khai, gồm kiểm tra liên kết và không ghi sổ. Không chạy lại các bộ đã đạt hoặc stress test. Không vượt giới hạn 1.000 giao dịch.
- [Lint](../benchmarks/results/phase43-20261223/lint.txt) có 0 lỗi, 7 cảnh báo mức thấp hoặc rất thấp và 1 gợi ý. Giữ nguyên các vị trí không liên quan.
- Chưa xác minh thông báo thật, chính sách chạy nền One UI và hành vi trên S25 Ultra. Chưa triển khai duyệt ghi giao dịch từ Inbox. Dừng tại bước chủ sở hữu kiểm thử theo checklist.

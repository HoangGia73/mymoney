# Hồ sơ bàn giao Release QA · Account Mapping 4.3

**23/12/2026 · 0.3.0-alpha.10 (14)**

[Biên bản và giới hạn](../../../docs/PHASE43_ACCOUNT_MAPPING_ACCEPTANCE.md) · [Triển khai và Lint](../../../docs/PHASE43_ACCOUNT_MAPPING_IMPLEMENTATION.md) · [Checklist S25 Ultra](../../../docs/PHASE43_ACCOUNT_MAPPING_S25_ULTRA.md)

| Bằng chứng | Nội dung |
|---|---|
| [Build Release](build-release.txt) · [Build APK kiểm tra riêng](build-qa-test.txt) | Gradle Wrapper, Java 17, Android SDK 37.2. Chỉ build hai artifact cần thiết. |
| [Thông tin APK](release-info.txt) · [Chữ ký](signature.txt) · [Manifest](manifest.txt) · [SHA-256](SHA256SUMS.txt) | APK Release ký sau khi build bằng khóa QA hiện hữu. Không có khóa trong hồ sơ. |
| [Chứng thư alpha.9 gốc](MyMoney-0.3.0-alpha.9-13-release.apk.txt) · [alpha.9 đổi biểu tượng](MyMoney-0.3.0-alpha.9-13-icon-release.apk.txt) | Cả hai có versionCode 13. |
| [Kịch bản đối chiếu](audit.py) · [Kết quả](audit.txt) · [Dấu tệp nguồn](release-source.json) | So với [mốc alpha.9](../phase421-20261223/source.json). Kiểm tra nội dung APK đã ký, ELF ARM64, manifest, schema, Engine và tổng hợp XML cũ. |
| [Host](upgrade.py) · [Kiểm tra xuyên hai bản](../../../app/src/androidTest/kotlin/com/mymoney/app/data/local/ReleaseMappingUpgradeTest.kt) | Ghi và đọc fixture qua đúng bản Room nằm trong từng APK Release. Chạy trên bản đổi biểu tượng. |
| [Cài đè từ bản đổi biểu tượng](upgrade-icon.txt) · [Cài đè từ bản gốc](upgrade-original.txt) | So SHA-256 của APK thực cài, mã phiên bản, thời điểm cài đặt và các trường tài chính trên giao diện. Không lưu dump UI. |
| [Lint](lint.txt) · [Build Debug](prior-debug-build.txt) · [JVM](prior-unit.csv) · [Gradle connected](prior-connected.txt) · [XML Android](prior-instrumentation.xml) | Kết quả từ lượt triển khai được giữ lại. Không chạy lại trong lượt bàn giao. |

## Môi trường và phương pháp

Dùng AVD MyMoney384QA API 37 x86_64 ở cổng 5564, hai phiên `-read-only -no-snapshot` độc lập. Mỗi phiên dùng mật độ 280 dpi để cùng kiểm tra các trường trên màn hình. Phiên thứ nhất bắt đầu với alpha.9 đổi biểu tượng có sẵn. Phiên thứ hai bắt đầu từ cùng ảnh gốc của AVD và cài lại đúng alpha.9 nguyên bản bằng `adb install -r` trước khi lấy mốc so sánh. Không dùng tùy chọn hạ phiên bản, gỡ hay xóa dữ liệu. Thay đổi của phiên được loại bỏ khi tắt máy ảo.

Trong mỗi phiên, kịch bản host dùng `upgrade.py icon` hoặc `upgrade.py original` từ thư mục gốc qua đường dẫn đầy đủ của kịch bản. Kịch bản yêu cầu đúng AVD và đúng SHA-256 bản cũ. Bước thử DB riêng dùng APK androidTest đã ký cùng chứng thư, chỉ cài vào máy ảo. `DatabaseTestRunner` thay Application mặc định, dùng tệp `qa-mapping-<UUID>.db`. Kịch bản so sánh hai dấu của cùng một bộ dữ liệu trước và sau nâng cấp. Toàn bộ dữ liệu mẫu là **Synthetic Test Data**. Không cài APK kiểm tra trên điện thoại chủ sở hữu.

Dấu từng bảng dùng SHA-256 trên tên cột, kiểu SQLite, độ dài và nội dung UTF-8 theo thứ tự khóa chính. Lịch sử ghép header với bút toán và sắp theo thời điểm nghiệp vụ, thời điểm tạo, ID và chiều. Dấu cấu trúc bao gồm định nghĩa bảng, chỉ mục và trigger của sáu bảng cũ. Các giá trị tiền trong giao diện chỉ dùng để so khớp trong bộ nhớ. Tệp bằng chứng chứa trạng thái, số lượng và dấu đối chiếu của dữ liệu tổng hợp.

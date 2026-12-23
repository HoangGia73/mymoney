# Bằng chứng Phase 4.3 · alpha.11

Chạy từ thư mục gốc trên Windows, đúng AVD MyMoney384QA Android 17 API 37 x86_64, cổng 5564, mỗi phiên mở với -read-only -no-snapshot. Chỉ dùng dữ liệu tổng hợp trong RAM hoặc DB QA riêng. Không có dữ liệu ngân hàng cá nhân. [Báo cáo nghiệm thu](../../docs/PHASE43_ACCEPTANCE_REPORT.md) và [triển khai](../../docs/PHASE43_IMPLEMENTATION_REPORT.md).

## Xác minh kỹ thuật

- [Lệnh PowerShell](verify.ps1) dùng Gradle Wrapper, [Debug](debug.txt), [Lint](lint.txt), [kết quả JVM theo lớp](unit.csv), [Gradle Android](android.txt), [từng ca Android](instrumentation.xml). Chỉ chạy các lớp và phương thức liên quan. Không chạy bộ stress hoặc hiệu năng. Cảnh báo sun.misc.Unsafe trong Gradle đến từ thư viện công cụ.
- [Kiểm tra bổ sung](postcheck.py) chạy trên một AVD, không kết nối máy thật. [Kết quả](postcheck.txt), [cấp quyền](permission-True.txt), [từ chối](permission-False.txt). Khôi phục quyền của phiên sau kiểm tra.
- [Giao thức ngắt tiến trình](kill.py) chờ marker đồng bộ xuống đĩa, kiểm tra PID, force-stop, xác minh PID biến mất, chạy lại instrumentation với chính tệp DB riêng. [Bốn điểm ngắt 4.3](kill.txt) là trước xác nhận, sau ledger trước ghi quyết định, sau ghi quyết định trước commit ngoài, sau commit trước gửi cảnh báo. [Giao thức 3.7](../../scripts/phase37_recovery.py) chạy riêng, xem [tóm tắt](phase37.txt) và hai lượt [trước](process-false.txt), [sau](process-true.txt).
- [Build Release](release.txt), [ký QA](sign.ps1), [dữ liệu APK Release](release-info.txt) và [Debug](debug-info.txt), [chữ ký](signature.txt), [kiểm tra payload và ARM64](audit.py), [kết quả](audit.txt), [manifest](manifest.txt), [zipalign](alignment.txt), [dấu mã nguồn](release-source.json). SHA-256 nguồn so với hồ sơ bản 14, không so với Git HEAD vốn ở phase trước.
- [Khởi động phiên nâng cấp](upgrade-run.ps1) dùng tham số 3 hoặc 4 trong hai phiên độc lập. [Host so sánh](upgrade.py) kế thừa hàm adb và app_info từ hồ sơ 3.8.5. Đối chiếu SHA-256 của APK thực cài, mã phiên bản và thời điểm cài lần đầu. UI Automator so màn hình trong bộ nhớ. [Bản 13 đổi biểu tượng](upgrade-3.txt) và [bản 14](upgrade-4.txt). DB QA có tên ngẫu nhiên theo UUID. Dấu sáu bảng gồm kiểu, độ dài và dữ liệu sắp theo khóa, cộng dấu thứ tự lịch sử và cấu trúc. Riêng bản 14 có thêm dấu bảng liên kết và thử giải mã trước/sau nâng cấp.

Các bằng chứng 4.3 đo trong phòng thử nghiệm. Không dùng kết quả máy ảo thay kiểm tra S25 Ultra. Các lượt biên dịch và kiểm thử trung gian không cộng vào số ca cuối.

## Ghi chú tái lập

Lần đầu nâng cấp từ bản 14 bị ngắt trước khi cài bản mới vì System UI của AVD không phản hồi. Xem [lượt dừng](upgrade-4-interrupted.txt) và [số sự kiện theo package](upgrade-events.txt). Sau khi chọn Wait, chạy lại python benchmarks/phase43-final/upgrade.py 4 --prepared-device trên cùng phiên, xác minh lại SHA-256 của APK bản 14 và APK test đã cài bằng [dấu tệp](build-hashes.csv). Dùng UUID QA mới. Chỉ lượt đủ các bước mới tính vào biên bản. Không đọc Logcat tài chính.

Tệp [rebuild.ps1](rebuild.ps1) kiểm tra lại clean, Lint, JVM và build sau khi bổ sung ca thu nhập trước báo nợ. [Kết quả clean](clean-final.txt), [build lại](rebuild.txt), [đối chiếu](recheck.txt). Bản bàn giao là đúng APK đã ký dùng trong thử nâng cấp. Không cài APK androidTest lên máy chủ sở hữu.

[Kiểm tra clean cuối](clean-final.txt) và [build lại](rebuild.txt) đều đạt. [Đối chiếu SHA-256](recheck.txt) cho thấy APK Release chưa ký và APK androidTest giống hệt lần trước. APK Debug có SHA-256 khác sau clean. Đã [kiểm tra lại Debug bằng SDK](debug-final.txt) và [chạy lại 12/12 ca tích hợp ngân hàng](final-bank.xml) trên bản này, không tính hai lần vào 78 ca. Chưa xác định nguyên nhân khác biệt nhị phân của Debug.

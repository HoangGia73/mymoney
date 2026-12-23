# Phase 4.2.1 · Biên bản nghiệm thu

**PENDING REAL DEVICE VALIDATION · 23/12/2026**

Chưa xác minh liệu thông báo từ ứng dụng ngân hàng trên S25 Ultra có tới Listener bản 13 hay không. Chưa kết luận nguyên nhân hộp thư trống của bản 12. Dùng [checklist thiết bị thật](PHASE421_REAL_DEVICE_CHECKLIST.md) để đối chiếu từng bước. Chưa chuyển sang 4.3.

[Triển khai và mã chẩn đoán](PHASE421_IMPLEMENTATION_REPORT.md) · [Bằng chứng kiểm thử](../benchmarks/results/phase421-20261223/README.md)

## APK bàn giao

| Thuộc tính | Giá trị |
|---|---|
| [Release QA](../dist/phase421/MyMoney-0.3.0-alpha.9-13-release.apk) | `D:\Code\MyMoney\dist\phase421\MyMoney-0.3.0-alpha.9-13-release.apk` |
| Phiên bản | `0.3.0-alpha.9` · versionCode 13 · `com.mymoney.app` |
| Kích thước | 10.046.815 byte (9,58 MiB) |
| SHA-256 | `C12B5547A17294C294CAFC3F5ADA07AA63B091D5A607F3C7B0C972C78CBDD2FB` |
| Chứng thư SHA-256 | `a28b1015292ce31201cc937fba6d411b3d22f3bf1fa7eb8786c1827793ef8c48` |
| [Android](../benchmarks/results/phase421-20261223/release-info.txt) | minSdk 26, target 37, có arm64-v8a, zipalign 16 KiB PASS. Chữ ký v2/v3 cùng khóa QA cục bộ Android Debug với alpha.8. Dùng nội bộ. |
| Cơ sở dữ liệu | Room v3 → v3, không migration. Không sửa logic tài chính. |

**Cài đè alpha.8 → alpha.9 trên máy ảo · PASS.** [Đã đối chiếu](../benchmarks/results/phase421-20261223/upgrade.txt) hash APK thực sự cài trước/sau, versionCode 12 → 13, thời điểm cập nhật thay đổi, thời điểm cài lần đầu giữ nguyên và cả 7 giá trị tiền thấy trên Trang chủ khớp. Không gỡ, không xóa dữ liệu. Đã [trở lại đúng bản Release](../benchmarks/results/phase421-20261223/restored.txt) sau kiểm thử Debug. Chưa kiểm tra từng dòng dữ liệu trên điện thoại. Khi cài, chọn **Cập nhật**. Nếu Android yêu cầu gỡ hoặc báo sai chữ ký, hãy dừng vì ứng dụng không sao lưu DB qua Android.

## Tiêu chí và bằng chứng

| Kiểm tra | Kết quả | Quan sát |
|---|---|---|
| [Debug và Release](../benchmarks/results/phase421-20261223/build.txt) | PASS | Build sạch. [Lint](../benchmarks/results/phase421-20261223/lint.txt) có 0 lỗi, 4 cảnh báo phiên bản thư viện và cách gọi URI, 1 gợi ý. |
| [Unit test](../benchmarks/results/phase421-20261223/units.csv) | **47/47 PASS** | Toàn bộ 40 ca cũ gồm 12 ca Parser. Thêm 7 ca về bảo mật, ẩn danh, nguồn, định dạng tiêu đề, thử lại, tranh chấp cùng ID và lỗi phát. |
| [Android 17 API 37 x86_64](../benchmarks/results/phase421-20261223/instrumentation.xml) | **13/13 PASS** | 4 ca 4.2.1, 3 ca hộp thư 4.2 và 6 ca hồi quy. Không có ca bị bỏ qua trong danh sách. |
| Lịch sử gốc độc lập | PASS trên dữ liệu tổng hợp | Mở lại thấy CAPTURED ngay bên trong bước Parser. Cố ý làm Parser ném ngoại lệ vẫn còn bản gốc. Kiểm tra mẫu không nhận diện, trùng, xóa, hết hạn, chế độ chỉ hứng, nội dung tệp mã hóa và hai chiều lỗi lưu trữ. |
| Xác minh nguồn, OTP, quảng cáo, vòng lặp | PASS trong các ca đã thử | Từ chối nguồn trước trích xuất. Dữ liệu bị lọc chỉ có bộ đếm theo ngày và mã. Gói My Money không thuộc danh sách cho phép. Kiểm tra gói của thông báo My Money thực do Android tạo trên AVD. |
| Thu, chi, chuyển khi được phép | [PASS](../benchmarks/results/phase421-20261223/permission.txt) | Trên DB RAM, 3 giao dịch, 4 bút toán hợp lệ và đúng 3 thông báo Android. Kiểm tra loại, dấu tiền, ví, ghi chú, số dư tùy chọn, nội dung che, PendingIntent và kênh. Chuyển chỉ phát 1 tin. |
| Lỗi, thử lại, sửa, xóa, tắt theo loại | PASS | Thiếu số dư không phát. Sau khi hủy các thông báo đã phát, gửi lại cùng ID, sửa, xóa, thử lại ID đã xóa và tắt loại thu không tạo tin mới. |
| Từ chối quyền gửi | [PASS](../benchmarks/results/phase421-20261223/permission.txt) | Cùng kịch bản vẫn ghi 3 giao dịch và 4 bút toán, không có thông báo Android tương ứng. |
| Ảnh hưởng của hứng tin tới tài chính | **0** | So số dư và tổng tài sản trước/sau trong DB RAM cô lập, 0 giao dịch và 0 bút toán phát sinh từ hứng tin. Test hộp thư kiểm tra thêm với số dư mở sổ khác 0, integrity_check và foreign_key_check. |
| Phục hồi khi dừng tiến trình | PASS | [Engine trước và sau commit](../benchmarks/results/phase421-20261223/core-recovery.txt) và [hộp thư cũ sau ghi bền](../benchmarks/results/phase421-20261223/inbox-recovery.txt). Chưa ép dừng tiến trình ngay giữa hai lần ghi lịch sử gốc. |
| [Mã nguồn và tệp APK](../benchmarks/results/phase421-20261223/audit.txt) | PASS | So SHA-256 với bản 12, kiểm tra manifest, nội dung sau ký và các dấu hiệu dữ liệu QA đã chọn. |
| [Giao diện Release](../benchmarks/results/phase421-20261223/settings.txt) | PASS trên AVD | Bật hứng khi hộp thư tắt, xác nhận kết nối, lọc ngân hàng và trạng thái, thu hồi quyền, mở tùy chọn gửi. Thử đường mở chi tiết bằng intent với UUID giả không có trong DB khi đang chạy và khi khởi động mới, hiển thị đúng trạng thái không tồn tại. |
| [Crash và ANR](../benchmarks/results/phase421-20261223/app-events.txt) | Không quan sát thấy | Bộ đệm sự kiện trên AVD khi kết thúc không có am_crash hoặc am_anr khớp gói. Đã thu hồi các quyền tạm của My Money và đóng máy ảo. |
| Thiết bị thật, tin ngân hàng, One UI | **NOT TESTED** | Chưa có xác nhận từ chủ sở hữu với APK 13. |

## Phạm vi kết luận

Các ca nhận tin sử dụng mẫu đã ẩn danh hoặc dữ liệu tổng hợp. Không giả mạo chứng thư ngân hàng và không tắt xác minh trong bản giao. Thông báo gửi đi đã được quan sát qua NotificationManager trên máy ảo. Cần kiểm tra nhấn thông báo thực để mở đúng giao dịch, quyền nền, giao diện màn hình khóa, nguồn thật, extras và cách hiển thị trên One UI.

Không thay đổi Financial Engine, quản lý tài khoản, đường nhập tay, quy tắc chuyển, điều chỉnh hoặc schema. Ở luồng tạo thủ công, kiểm tra ID trước khi gọi use case và chỉ phát sau khi thành công. Bổ sung đường mở chi tiết từ thông báo. Không chạy stress, không chạy lại tập 1.000 giao dịch, không điều tra lại [384-01](KNOWN_ISSUES.md). Không commit, push, merge hay triển khai 4.3.

**Chưa GO.** Nếu phát hiện dữ liệu xác thực được lưu, sai lệch sổ do hứng tin hoặc mất dữ liệu cũ, ngừng sử dụng tính năng và đánh giá NO-GO. Chờ phản hồi đã ẩn danh của chủ sở hữu.

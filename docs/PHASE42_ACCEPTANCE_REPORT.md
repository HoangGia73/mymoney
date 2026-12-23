# Phase 4.2 · Biên bản nghiệm thu thu nhận thông báo

**PENDING REAL DEVICE VALIDATION · 23/12/2026**  
Đã hoàn thành phần kỹ thuật và kiểm tra trong phạm vi trên máy phát triển và AVD. Chưa xác minh luồng nhận từ ứng dụng ngân hàng thật trên Samsung Galaxy S25 Ultra. **Chưa đủ điều kiện GO.** Giữ nguyên nhập thủ công và dừng trước Phase 4.3.

[Kiểm tra S25 Ultra](PHASE42_REAL_DEVICE_CHECKLIST.md) · [Kiến trúc, nguồn và tệp thay đổi](PHASE42_IMPLEMENTATION_REPORT.md) · [Định dạng và giới hạn](PHASE42_NOTIFICATION_PARSER.md) · [Hồ sơ kiểm thử](../benchmarks/results/phase42-20261222/README.md)

## Bản bàn giao

| Thuộc tính | Kết quả |
|---|---|
| [APK Release QA](../dist/phase42/MyMoney-0.3.0-alpha.8-12-release.apk) | `D:\Code\MyMoney\dist\phase42\MyMoney-0.3.0-alpha.8-12-release.apk` |
| Gói và phiên bản | `com.mymoney.app` · `0.3.0-alpha.8` · versionCode 12 |
| Cơ sở dữ liệu | Room v3 → v3. Không cần migration. |
| Dung lượng | 9.997.607 byte (9,53 MiB) |
| SHA-256 APK | `B2226C20F2FEF48E5901F458788597ACD579A2C316179E205D0F6B4D5751A835` |
| SHA-256 chứng thư ký QA | `a28b1015292ce31201cc937fba6d411b3d22f3bf1fa7eb8786c1827793ef8c48` |
| [Tương thích APK](../benchmarks/results/phase42-20261222/release-info.txt) | minSdk 26, target 37, có arm64-v8a. zipalign PASS. apksigner v2/v3 xác minh cùng chứng thư Android Debug dùng cho QA ở [bản 11](../benchmarks/results/phase42-20261222/MyMoney-0.3.0-alpha.7-11-release.apk.txt) và [bản 12](../benchmarks/results/phase42-20261222/MyMoney-0.3.0-alpha.8-12-release.apk.txt). Chỉ dùng nội bộ. |

**Cài đè trên AVD · PASS.** Đã chuẩn bị lại Release 3.8.5 trên máy ảo bằng cài đè khi trạng thái gói ban đầu không đầy đủ. [Lần đo 11 → 12](../benchmarks/results/phase42-20261222/upgrade.txt) kiểm tra hash của cả hai APK cài trên máy. Cập nhật bằng `install -r` thành công, giữ thời điểm cài lần đầu, đổi thời điểm cập nhật và khớp cả 7 giá trị tiền đang hiển thị trên Trang chủ. [Đã khôi phục Release sau kiểm thử Debug](../benchmarks/results/phase42-20261222/restored.txt) và [kiểm lại hash sau khởi động](../benchmarks/results/phase42-20261222/after-reboot.txt). Phép đo này chỉ so sánh phần hiển thị, chưa đối chiếu từng bản ghi trên điện thoại.

Trên điện thoại, chọn **Cập nhật**. Nếu Android yêu cầu gỡ ứng dụng hoặc báo khác chữ ký, dừng lại. Không gỡ hay xóa dữ liệu. Ứng dụng tắt sao lưu Android.

## Kết quả đã đo

| Hạng mục | Kết quả | Phạm vi kiểm tra |
|---|---|---|
| [Debug](../benchmarks/results/phase42-20261222/debug-final.txt) và [Release](../benchmarks/results/phase42-20261222/release-final.txt) | PASS | Đã kiểm tra APK bằng Android SDK. [Lint](../benchmarks/results/phase42-20261222/lint.txt) có 0 lỗi, 7 cảnh báo phiên bản, 1 gợi ý. |
| [Toàn bộ unit test](../benchmarks/results/phase42-20261222/units.csv) | PASS 40/40 | 28 ca hiện hành và 12 ca mới. |
| [Parser và bộ lọc](../benchmarks/results/phase42-20261222/parser-tests.xml) | PASS 12/12 (100%) | Gồm mẫu ẩn danh và dữ liệu tổng hợp. Kiểm tra tiền Long, tràn, ngày giờ, thiếu/cắt, nguồn, nhóm, OTP, quảng cáo và callback lặp. |
| [Android trong phạm vi](../benchmarks/results/phase42-20261222/instrumentation.xml) | PASS 9/9 | 3 ca mới và 6 hồi quy. Không bỏ qua ca nào trong danh sách đã chọn. AVD Android 17 x86_64. |
| Hộp thư và chống lặp | PASS | Cùng sự kiện giữ một mục, bản cập nhật và các lần đăng khác được bảo toàn. Đọc lại tệp mã hóa, hết hạn, kiểm tra quyền và công tắc. [Dừng tiến trình sau khi ghi](../benchmarks/results/phase42-20261222/inbox-recovery.txt) rồi mở lại và gửi lại cùng sự kiện vẫn chỉ có một mục. |
| Tính toàn vẹn dữ liệu | PASS | [Test Android](../app/src/androidTest/kotlin/com/mymoney/app/notification/NotificationInboxTest.kt) dùng DB RAM riêng có số dư đầu kỳ khác 0. integrity_check trả ok, foreign_key_check có 0 dòng, không có ledger sai. Khớp schema đã xuất và mở lại DB tệp QA. |
| Sai lệch tài chính do hộp thư | **0** | Trong test trên, toàn bộ số dư và tổng tài sản trước/sau bằng nhau. Thêm 0 giao dịch, 0 bút toán, thay đổi số dư 0 VND. Kiểm tra tác động của hộp thư trên DB cô lập. |
| Phục hồi Financial Engine | PASS | [Host dừng tiến trình trước và sau commit](../benchmarks/results/phase42-20261222/core-recovery.txt), mở lại, thử cùng ID và kiểm tra dữ liệu. |
| Migration mới | N/A | [Hash so với 3.8.5](../benchmarks/results/phase42-20261222/audit.txt) xác nhận giữ nguyên schema, đường ghi, Engine và các quy tắc FIN-001–018. |
| Crash/ANR mới của ứng dụng | Không quan sát thấy | [Các lần lấy mẫu bộ đệm events](../benchmarks/results/phase42-20261222/app-events.txt) không có am_crash hoặc am_anr khớp gói. [384-01](KNOWN_ISSUES.md) vẫn Inconclusive – Open – Monitoring Required, chủ sở hữu đã chấp nhận rủi ro. |
| Thông báo ngân hàng trên máy thật | **NOT TESTED** | Cả 12 bước S25 Ultra còn chờ. Không có kết quả xác nhận từ điện thoại cho APK 12. |

Lần biên dịch test Android đầu gặp lỗi constructor của StatusBarNotification trong mã kiểm thử. Đã sửa và chạy lại. Kịch bản kiểm tra trang cấp quyền cũng được sửa để bấm nút thực và đợi trạng thái Android. Nhật ký các lần trước và lần cuối nằm trong [thư mục bằng chứng](../benchmarks/results/phase42-20261222/README.md).

### Vòng đời trên máy ảo

- [Release](../benchmarks/results/phase42-20261222/listener-final.txt) báo đã kết nối. Dịch vụ hiện diện ở tiền cảnh, khi về Home, khi màn hình tắt và sau khi Back đưa UI ra khỏi tiền cảnh. Chưa kiểm tra vuốt bỏ tác vụ trên One UI.
- Sau lệnh force-stop, lúc lấy mẫu vẫn thấy tiến trình và dịch vụ. Khi mở lại vẫn thấy dịch vụ. Không chứng minh hoạt động liên tục trong lúc buộc dừng. Sau thu hồi quyền không còn dịch vụ.
- [Cấp lại và khởi động lại AVD](../benchmarks/results/phase42-20261222/restart.txt) cho thấy còn quyền và có dịch vụ sau khi máy khởi động. Đã thu hồi quyền QA sau kiểm tra. Lệnh `am kill` không làm đổi PID. **Chưa kết luận** về tự kết nối khi Android thu hồi tiến trình do thiếu bộ nhớ. Phép thử dừng cưỡng bức sau ghi chỉ chứng minh khả năng phục hồi tệp.
- Hiện diện dịch vụ không xác nhận đã chuyển được payload. Còn phải kiểm tra quyền, giới hạn nền, dữ liệu bị che, gói, chứng thư, Title/Text/BigText, nhóm và cách cập nhật thực trên S25 Ultra.

### Phạm vi kế thừa

[Danh sách từng ca](../benchmarks/results/phase42-20261222/regression-scope.csv) đối chiếu [kết quả 3.8.5](../benchmarks/results/phase385-20261222/regression.csv) và [nghiệm thu nền](PHASE385_ACCEPTANCE_REPORT.md). Sáu ca chạy lại bao gồm schema, mở lại DB, tổng quan, chuyển khoản, kiểm tra âm tại thời điểm quá khứ và điều hướng sau tạo lại Activity. Giao thức dừng tiến trình chạy riêng.

Giữ bằng chứng 58 ca đã qua ở 3.8.5 về quản lý tài khoản, migration cũ, ràng buộc Room, nghiệp vụ tạo/sửa/xóa, giao dịch đồng thời và nhập thủ công vì các đường xử lý tương ứng không đổi. Bốn ca tải lớn đã được kế thừa từ trước chỉ làm tham khảo lịch sử. Sáu phép đo chuyên biệt nằm ngoài phạm vi. Không cộng các ca kế thừa vào số đã chạy. Không chạy stress, không dùng tập tích hợp vượt 1.000 giao dịch và không điều tra lại 384-01.

## Điều kiện quyết định tiếp theo

- Đã đối chiếu nguồn công khai cho Techcombank Mobile (`vn.com.techcombank.bb.app`) và VCB Digibank (`com.VCB`). Phải xác nhận bản cài thực tế. Chỉ xét Techcombank nhận từ ngoài và VCB cộng/trừ theo mẫu đã thấy. Techcombank trừ và chuyển giữa hai tài khoản Techcombank là **NOT AVAILABLE IN OBSERVED CONFIGURATION**. Duy trì nhập tay.
- Để phục hồi sau khi dừng tiến trình, thay phương án RAM của 4.1 bằng hộp thư tệp mã hóa ngoài Room, tối đa 200 mục, dọn mục từ 7 ngày khi đọc/làm mới. Chỉ lưu dữ liệu đã trích và che tài khoản, gồm cả số dư sau giao dịch. Không lưu thông báo nguyên văn. Chưa ánh xạ ví, ghép chuyển, loại trùng tài chính, đối soát hay ghi sổ.
- Chỉ xem xét GO sau khi chủ sở hữu kiểm tra [checklist S25 Ultra](PHASE42_REAL_DEVICE_CHECKLIST.md) với giao dịch phát sinh tự nhiên và xác nhận các tiêu chí còn lại. Nếu sai mẫu đã xác minh, mất dữ liệu hoặc phát sinh thay đổi tài chính do thông báo, tắt thu nhận và chuyển NO-GO để xử lý. Không tự chuyển sang 4.3.

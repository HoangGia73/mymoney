# Phase 3.8.4.1 · Samsung Galaxy S25 Ultra

**Samsung Galaxy S25 Ultra · Hoạt động bình thường trong phạm vi sử dụng thực tế**

Ngày 22/12/2026, người dùng xác nhận đã sử dụng My Money trên Samsung Galaxy S25 Ultra và không gặp lại ANR. Chưa xác minh riêng phiên bản APK trên máy hoặc kết quả từng mục 01–08. Trạng thái NOT TESTED ở từng dòng cho biết chưa có kết quả kiểm tra riêng được ghi nhận.

Chủ sở hữu đã phê duyệt **CONDITIONAL GO – Owner Approved** cho Phase 3.8.4.1 và không yêu cầu kiểm thử bổ sung. Các mục dưới đây được giữ để tham chiếu khi cần.

Phiếu dành cho kiểm thử nội bộ.

## Xác nhận đúng APK

| Thuộc tính | Giá trị |
|---|---|
| Đường dẫn trên Windows | `D:\Code\MyMoney\dist\phase3841\MyMoney-0.3.0-alpha.7-11-release.apk` |
| Ứng dụng | `com.mymoney.app` · 0.3.0-alpha.7 · versionCode 11 |
| Kích thước | 9.948.455 byte (khoảng 9,49 MiB) |
| SHA-256 | `6D82C3B621BB49C40DC9BEBAE15618E9B9D7A04109BB44E8E1B8D27B51A30ACD` |
| Bản dựng | Release, min SDK 26, target 37, có arm64-v8a, đã xác minh chữ ký v2 và v3 |

[Kiểm tra APK](../benchmarks/results/phase3841-20261222/apk/verification.txt) và [đối chiếu nội dung](../benchmarks/results/phase3841-20261222/apk/payload.txt). APK được ký cục bộ bằng khóa debug hiện có của máy để giữ nguyên danh tính QA. Tệp trùng từng byte với Release QA của 3.8.4. Không dùng khóa này để phân phối sản phẩm. Phiên bản vẫn là 11 nên đây là cài lại cùng bản khi đã có bản QA đó. Không bảo đảm cập nhật từ APK ký bằng khóa khác hay từ phiên bản cao hơn. [Quy tắc ký ứng dụng Android](https://developer.android.com/studio/publish/app-signing).

## Cài đặt trực tiếp

Không cần Tùy chọn nhà phát triển, USB Debugging, ADB hoặc root.

1. Dùng máy hoặc hồ sơ thử nghiệm không chứa sổ cá nhân. Nếu đã có My Money, kiểm tra nguồn và phiên bản trước khi cài. Khi không rõ khóa ký hoặc có dữ liệu quan trọng, dừng cài đè. **Không gỡ ứng dụng, không xóa dữ liệu để xử lý lỗi chữ ký.**
2. Trên máy tính chạy `Get-FileHash -Algorithm SHA256 -LiteralPath 'D:\Code\MyMoney\dist\phase3841\MyMoney-0.3.0-alpha.7-11-release.apk'` trong PowerShell. So đủ 64 ký tự. Chỉ chuyển tệp APK đã khớp qua kênh tin cậy, chẳng hạn Quick Share tới điện thoại thử nghiệm. Không chuyển kho khóa, thư mục build hoặc cơ sở dữ liệu.
3. Mở **File của bạn (My Files)**, tìm tệp vừa nhận trong mục gần đây hoặc Tải xuống, kiểm tra đúng tên và kích thước rồi chạm vào tệp. Nếu được hỏi và được phép, vào **Cài đặt**, tìm **Cài đặt ứng dụng không xác định**, cho phép riêng File của bạn. Quay lại tệp, chọn **Cài đặt** hoặc **Cập nhật** nếu đúng bản QA. [Hướng dẫn của Samsung](https://www.samsung.com/us/support/troubleshoot/TSG10001914/).
4. Nếu **Tự động chặn**, Play Protect hoặc chính sách quản trị chặn cài đặt, ghi lại thông báo và trạng thái BLOCKED. Giữ Play Protect hoạt động. Không bỏ qua cảnh báo an toàn hoặc vượt chính sách thiết bị. Xem [Tự động chặn trên Galaxy](https://www.samsung.com/vn/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/).
5. Thu hồi quyền cài từ File của bạn nếu vừa cấp. Mở ứng dụng bằng biểu tượng. Ghi mã máy, Android, One UI, ngày giờ, múi giờ, chế độ pin, cài mới hay cài đè và kết quả. Tên mục có thể khác theo One UI.

## Phiếu thử thủ công

Ghi PASS, FAIL, BLOCKED hoặc NOT TESTED cho từng mục. Chỉ đánh dấu khi đã quan sát kết quả. Dùng số giả dưới đây **chỉ trong hồ sơ QA trống**. Nếu có sổ QA từ phiên bản trước, ghi nhận trạng thái ban đầu, xác nhận bảo toàn lịch sử và đối chiếu theo chênh lệch. Không nhập vào sổ thật.

| Mục | Thao tác và kết quả mong đợi | Kết quả |
|---|---|---|
| 01 | Cài mới, mở lạnh. Không có giao dịch mẫu. Hoặc cài lại trên bản QA tương thích, kiểm tra dữ liệu cũ còn nguyên. Ghi rõ nhánh đã thử. | NOT TESTED |
| 02 | Trên sổ trống đặt Techcombank 1.000.000 đ, các tài khoản còn lại 0 đ. Trang chủ và Ví cùng tổng 1.000.000 đ. Số dư đầu kỳ không đi vào thu chi. | NOT TESTED |
| 03 | Trong kỳ hiện tại thêm thu 200.000 đ và chi 50.000 đ từ Techcombank. Chạm Lưu liên tiếp. Lịch sử chỉ có một bản mỗi giao dịch. Tổng 1.150.000 đ, chênh lệch 150.000 đ. | NOT TESTED |
| 04 | Chuyển nội bộ 100.000 đ từ Techcombank sang Tiền mặt. Hai số dư 1.050.000 đ và 100.000 đ. Tổng và thu chi không đổi. Thử chi vượt số dư, phải bị từ chối. | NOT TESTED |
| 05 | Sửa khoản chi thành 60.000 đ, tổng 1.140.000 đ. Xóa khoản chi, tổng 1.200.000 đ. Kiểm tra lại Trang chủ, Ví, chi tiết tài khoản, Lịch sử và Thống kê. | NOT TESTED |
| 06 | Mở Thống kê từ Ví. Chọn lần lượt ba kỳ trước rồi về kỳ hiện tại, lặp nhanh, đổi tiếp ngay khi đang tải nếu có thể. Ghi số lượt. Hộp chọn phải đóng được, không đơ, không lẫn tổng cũ. Kỳ bắt đầu ngày 10 tại Việt Nam và kết thúc trước ngày 10 kế tiếp. | NOT TESTED |
| 07 | Thử khi có biểu đồ chi và khi không có chi. Qua lại Thống kê, Ví, Trang chủ. Nhấn Home, vào lại từ đa nhiệm, khóa và mở màn hình, xoay nếu được hỗ trợ. Kiểm tra phản hồi và số liệu đúng kỳ được hiển thị. | NOT TESTED |
| 08 | Sau khi Lưu đã xác nhận, đóng từ đa nhiệm rồi mở lại. Thử Buộc dừng trong thông tin ứng dụng và mở lại. Kiểm tra bản đã lưu xuất hiện đúng một lần, hai vế chuyển tiền còn đủ và số dư khớp. | NOT TESTED |

Nếu có mất, trùng, sai số dư hoặc thiếu vế chuyển tiền, **dừng thử ngay**, giữ trạng thái, không thử ghi thêm. Nếu treo, ghi thời điểm và thời lượng trước khi đóng. Nếu hệ thống hiện hộp “Ứng dụng không phản hồi”, ghi lựa chọn và kết quả sau khi chờ hoặc đóng. Không cần xuất log hệ thống.

## Mẫu ghi nhận lỗi

- Mã lỗi, ngày giờ kèm múi giờ, model, Android, One UI, phiên bản và SHA-256 của tệp đã dùng.
- Mục thử, cài mới hay cài đè, điều kiện trước lỗi, số giao dịch gần đúng, màn hình và kỳ đang chọn.
- Từng thao tác, tốc độ bấm, có đang tải hoặc vừa trở lại từ nền không. Kỳ vọng, thực tế, số lần gặp trên số lần thử, thời gian treo, thông báo nguyên văn.
- Tình trạng sau khi mở lại nếu an toàn. Phân biệt đứng tạm thời, ANR có thông báo, ứng dụng tự đóng và lỗi dữ liệu.
- Ảnh hoặc video đã che tài khoản, số tiền cá nhân, ghi chú, thông báo và thông tin định danh. Không chia sẻ DB, khóa ký hoặc dữ liệu thật. Giữ bản gốc tại nơi riêng tư.

Nguồn phản hồi · Người dùng / chủ sở hữu My Money · Ghi nhận ngày 22/12/2026 · Samsung Galaxy S25 Ultra

**Kết quả toàn phiếu chưa được xác minh.** [Quyết định nghiệm thu](PHASE3841_ACCEPTANCE_REPORT.md) không thay đổi kết quả từng ca. Nếu gặp sự cố, áp dụng [điều kiện mở lại điều tra 384-01](PHASE3841_ANR_INVESTIGATION.md#theo-doi-384-01).

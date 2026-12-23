# Phase 4.2.1 · Kiểm tra trên Samsung Galaxy S25 Ultra

**PENDING REAL DEVICE VALIDATION** · [APK và biên bản](PHASE421_ACCEPTANCE_REPORT.md) · 0.3.0-alpha.9 (13)

## 1. Cập nhật và kiểm tra hứng thông báo

| Bước | Kiểm tra | Kết quả |
|---|---|---|
| 1 | Ghi nhớ số dư, lịch sử và tổng tài sản. Chọn **Cập nhật** trên alpha.8. Nếu máy yêu cầu gỡ hoặc báo sai chữ ký, dừng. Không xóa dữ liệu. So lại các giá trị và cài đặt cũ. | NOT TESTED |
| 2 | Vào **Cài đặt → Hứng thông báo ngân hàng**. Cấp quyền đọc thông báo cho My Money nếu chưa có. Trở lại, bật **Hứng thông báo gốc**. Xem Listener, Techcombank Mobile và VCB Digibank. | NOT TESTED |
| 3 | Nếu muốn kết quả đi vào hộp thư, bật thêm **Cài đặt → Tự động ghi nhận giao dịch → Thu nhận thông báo**. Hai công tắc có thể bật riêng. | NOT TESTED |
| 4 | Khi có thông báo Techcombank nhận từ bên ngoài hoặc VCB cộng/trừ tự nhiên, mở lại chẩn đoán. Kiểm tra số callback, bản gốc, kết quả phân tích và hộp thư. Ghi riêng ngân hàng và chiều đã gặp. Kiểm tra thêm lúc chạy nền nếu có dịp. | NOT TESTED |
| 5 | Mở **Lịch sử thông báo gốc**, thử lọc và xem chi tiết. Mẫu lạ an toàn vẫn phải có mặt. Khi hiển thị số dư toàn ứng dụng đang bật, có thể bật xem bản gốc tại chỗ. Đối chiếu Title, Text, BigText với thông báo trên máy. | NOT TESTED |
| 6 | Chọn **Sao chép báo cáo ẩn danh** và nếu cần, **Sao chép bản ẩn danh** của một mục. Xem lại trước khi gửi. Quảng cáo và mã xác thực bị lọc chỉ đóng góp bộ đếm, không có nội dung. Không yêu cầu OTP thử. | NOT TESTED |
| 7 | Xác nhận hứng và phân tích không làm thay đổi số dư, tổng tài sản, lịch sử tài chính hay tạo thông báo thu chi My Money. Kiểm tra xóa từng mục, tắt hứng và xóa lịch sử khi đã kiểm tra xong. Xóa lịch sử gốc phải giữ hộp thư phân tích. | NOT TESTED |

## 2. Kiểm tra thông báo do My Money gửi

| Bước | Kiểm tra | Kết quả |
|---|---|---|
| 8 | **Cài đặt → Thông báo giao dịch**. Bật tính năng và cấp quyền gửi. Kiểm tra từng loại. Mặc định tùy chọn số dư và hiển thị tài chính trên màn hình khóa tắt. | NOT TESTED |
| 9 | Khi có nhu cầu nhập tay thực tế, kiểm tra một thông báo cho mỗi lần lưu thành công. Thu mang dấu +, chi mang dấu −, chuyển chỉ có một tin với hai ví. Nhấn tin để mở đúng chi tiết khi đang mở hoặc đã đóng ứng dụng. | NOT TESTED |
| 10 | Kiểm tra tùy chọn số dư, ẩn tiền toàn ứng dụng và màn hình khóa. Hủy, nhập lỗi, sửa, xóa, mở lại ứng dụng không phát thông báo tạo mới. Tin My Money không tăng bộ đếm ngân hàng. | NOT TESTED |
| 11 | Khi tắt quyền gửi, giao dịch nhập tay vẫn lưu và quyền đọc vẫn độc lập. Chỉ thử thu hồi quyền đọc sau khi đã lấy báo cáo cần thiết vì ứng dụng sẽ xóa **cả hai** lịch sử thông báo khi phát hiện mất quyền. | NOT TESTED |

## Nếu hộp thư vẫn trống

- **Không tăng callback** · Kiểm tra quyền đọc, kết nối, công tắc hứng, đúng hồ sơ Android và kênh ngân hàng. Số theo phiên có thể về 0 khi tiến trình khởi động lại. So với số callback còn lưu.
- **SOURCE_…** · Gửi mã lỗi và trạng thái nguồn. Không bỏ qua bước xác minh.
- **FILTER_…** · Chỉ gửi mã và số lượt. Không gửi OTP hoặc nội dung bị chặn.
- **EMPTY, FORMAT, INVALID, PARSER_ERROR** · Gửi bản đã ẩn danh nếu có. **OFF** nghĩa là chưa bật lưu kết quả phân tích. **DUPLICATE** nghĩa là hộp thư đã có sự kiện. **RAW_STORAGE, INBOX_STORAGE** chỉ rõ kho bị lỗi.
- **SAVED nhưng không thấy mục** · Xem đúng hộp thư, thời gian lưu, lần xóa hoặc thu hồi quyền trước đó. Báo trạng thái đã thấy.

Chỉ phản hồi số bước, PASS/FAIL/NOT TESTED, phiên bản Android/One UI, phiên bản app ngân hàng và báo cáo đã ẩn danh. Không gửi ảnh gốc hoặc dữ liệu tài chính cá nhân. Không cần chuyển tiền thử, root, USB Debugging, Developer Options hay Accessibility. Nếu dữ liệu nhạy cảm bị lộ hoặc sổ tài chính thay đổi do thu nhận, tắt hứng và dừng nghiệm thu.

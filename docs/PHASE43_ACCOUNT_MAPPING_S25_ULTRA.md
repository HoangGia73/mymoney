# Account Mapping · Checklist Samsung Galaxy S25 Ultra

**Phase 4.3 · 0.3.0-alpha.10 (14) · Chờ chủ sở hữu kiểm thử**

[APK Release QA](../dist/phase43/MyMoney-0.3.0-alpha.10-14-release.apk) · [Kết quả trên máy ảo](PHASE43_ACCOUNT_MAPPING_ACCEPTANCE.md)

**Điều kiện dừng** — Nếu máy yêu cầu gỡ bản cũ, báo sai chữ ký, mở lại thiết lập ban đầu trên ví đã có dữ liệu, mất lịch sử, đổi số dư hoặc tự ghi giao dịch, hãy dừng. Không gỡ ứng dụng, xóa dữ liệu, nhập lại số dư hay cài lùi alpha.9. Dữ liệu đã nâng cấp lên Room v4 không có đường hạ về v3 trong bản này. Tính năng sao lưu và khôi phục chưa có.

Ghi **Đạt / Lỗi / Chưa thử** cho từng dòng. Chỉ kiểm tra với tài khoản của mình và thông báo phát sinh tự nhiên. Không cần chuyển tiền thử, cấp quyền hỗ trợ tiếp cận, bật USB Debugging hay nhập mật khẩu, PIN hoặc OTP. Nếu thiếu điều kiện, đánh dấu **Chưa thử**.

## Trước và ngay sau cài đè

| Mã | Thao tác | Kết quả cần thấy | Kết quả |
|---|---|---|---|
| A1 | Trên alpha.9, xem Trang chủ, Ví tiền, chi tiết từng ví và Xem tất cả. Ghi lại riêng trên máy các mốc cần so. | Có tổng tài sản, thu chi kỳ, tên, loại, số dư đầu, ngày bắt đầu, số dư từng ví. Chọn vài giao dịch cũ và gần nhất, gồm chuyển nội bộ nếu có. Nhớ cả ví đã lưu trữ và trạng thái ẩn tiền. | ☐ |
| A2 | Mở đúng tệp `MyMoney-0.3.0-alpha.10-14-release.apk` và chọn **Cập nhật**. Xem cuối màn hình Cài đặt. | Phiên bản **0.3.0-alpha.10**, không yêu cầu tạo lại ví. Nếu Android chặn cài đặt, dừng và ghi nhận thông báo hệ thống. | ☐ |
| A3 | So lại toàn bộ A1 trước khi thao tác liên kết. | Tất cả thông tin và thứ tự lịch sử giữ nguyên. Không có khoản mới do cập nhật. | ☐ |
| A4 | Vào chi tiết, chỉnh sửa ví ngân hàng và ví tích lũy. Mở thử biểu mẫu thêm ví và đổi loại rồi quay lại, không cần lưu. | Ví cũ mặc định **Chưa liên kết**. Ví ngân hàng và tích lũy có nhóm liên kết. Tiền mặt không có. Nhập tay vẫn khả dụng. | ☐ |

## Liên kết và quyền riêng tư

| Mã | Thao tác | Kết quả cần thấy | Kết quả |
|---|---|---|---|
| B1 | **Ví tiền → chọn ví → Chỉnh sửa → Liên kết tài khoản ngân hàng**. Chọn đúng ngân hàng và nhập số đầy đủ. Thử chuỗi quá ngắn, toàn 0 hoặc ký tự lạ, không lưu dữ liệu thử. | Chỉ có Techcombank và Vietcombank. Số không hợp lệ không xác nhận được. Nếu số thật có 0 đầu, kiểm tra vẫn giữ đủ số. | ☐ |
| B2 | Dùng số thật, chọn **Tiếp nhận giao dịch từ thông báo → Xác nhận**. Kiểm tra trạng thái rồi bấm **Lưu tài khoản**. | Trước lưu hiện **Cần xác nhận**. Sau lưu hiện **Đã liên kết** nếu bật, **Đã tắt thu nhận** nếu tắt. Không đổi thông tin mở sổ. | ☐ |
| B3 | Xem chi tiết, chọn **Xem đầy đủ**, chọn **Ẩn**, rồi thử chuyển ứng dụng và quay lại. Mở lại My Money. | Mặc định chỉ lộ bốn chữ số cuối. Xem đầy đủ đúng số đã nhập. Khi quay lại số được che. Liên kết và công tắc vẫn còn. | ☐ |
| B4 | Nếu có hai ví Techcombank, thử lưu trùng ngân hàng và số ở ví thứ hai. Sau đó liên kết với số đúng của ví thứ hai nếu có. | Trùng bị từ chối, ví đầu không bị mất liên kết. Hai số khác nhau cùng ngân hàng được phép. Không tự gán theo tên lương hay tích lũy. | ☐ |
| B5 | Tắt thu nhận ở một ví, kiểm tra các ví khác rồi bật lại. Mở **Đổi liên kết** và thử quay lại. Thử **Hủy liên kết → Giữ lại**. | Từng ví độc lập. Hủy thao tác không sửa cấu hình. Nếu chủ động xác nhận gỡ, ví trở về **Chưa liên kết**, lịch sử và số dư giữ nguyên. | ☐ |

## Đối chiếu từ Inbox

Vào **Cài đặt → Tự động ghi nhận giao dịch**. Tên mục này được giữ từ bản trước. Bản 14 không ghi sổ từ Inbox. Nếu muốn kiểm tra thu nhận, xem quyền đọc thông báo Android, bật **Thu nhận thông báo** và kiểm tra dịch vụ đã kết nối, nguồn đã xác minh. **Hứng thông báo ngân hàng** là chẩn đoán riêng, không bắt buộc để liên kết ví. Thu hồi quyền đọc sẽ xóa hai lịch sử thông báo khi ứng dụng phát hiện.

| Mã | Thao tác | Kết quả cần thấy | Kết quả |
|---|---|---|---|
| C1 | Với tin chưa khớp, kiểm tra trước khi chọn ví. Nếu có ví phù hợp, dùng **Chọn ví cho giao dịch này**. | Tin chưa khớp hiện **Cần xác nhận**, không gán ví đầu tiên. Chọn một lần không tạo liên kết lâu dài. | ☐ |
| C2 | Chọn **Liên kết với ví** trên một tin chưa khớp. Xem ngân hàng và số, chọn ví và công tắc, kiểm tra liên kết sắp thay thế nếu có, rồi **Xác nhận liên kết**. | Chỉ liên kết tài khoản biến động, không lấy tài khoản đối tác. Tin cũ từ alpha.9 có thể yêu cầu nhập lại số đầy đủ để kiểm tra. Tin mới có nút **Xem số tài khoản**. | ☐ |
| C3 | Đối chiếu riêng tin Techcombank nhận từ ngoài, VCB cộng và VCB trừ khi gặp. | Đúng ví đang hoạt động và cho phép nhận. Tin chỉ là gợi ý chờ duyệt. Khi tắt ví, tin có thể vẫn hiện trong Inbox nhưng không được gán cho ví đó. Không chuyển sang ví khác. | ☐ |
| C4 | Nếu có chuyển nội bộ, xem ngân hàng và ví nguồn, đích. Kiểm tra cả trường hợp thiếu một đầu nếu có. | Khi đủ căn cứ, đúng chiều A → B giữa hai ví khác nhau. Khi thiếu căn cứ, yêu cầu xác nhận đối ứng. Hai thông báo vẫn có thể là hai dòng riêng. Không có bút toán mới. | ☐ |
| C5 | Kiểm tra một tin còn hạn sau khi đổi hoặc gỡ liên kết nếu có nhu cầu thực tế. Kiểm tra ví lưu trữ nếu sẵn có. | Gợi ý được tính lại. Ví lưu trữ không được chọn. Các khoản đã ghi vẫn ở ví cũ. Không cần lưu trữ thêm ví để thử. | ☐ |
| C6 | So lại A1 và mở lại ứng dụng. | Không đổi tổng tài sản, số dư, lịch sử, thu chi hay phát thông báo giao dịch do Inbox. Phân biệt với giao dịch tự nhập trong thời gian thử. | ☐ |

## Phản hồi

Ghi phiên bản Android, One UI, ứng dụng ngân hàng và mã bước kèm kết quả. Với lỗi Inbox, ghi ngân hàng, chiều cộng/trừ, trạng thái quyền, kết nối và mã lỗi nếu có. Khi cần có thể dùng [hướng dẫn chẩn đoán 4.2.1](PHASE421_REAL_DEVICE_CHECKLIST.md). Không gửi số tài khoản, số tiền, mô tả giao dịch, OTP, ảnh gốc hay nội dung thông báo chưa ẩn danh.

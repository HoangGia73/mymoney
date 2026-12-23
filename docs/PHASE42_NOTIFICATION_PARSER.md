# Phase 4.2 · Parser và nhận dạng sự kiện

[Phạm vi 4.1](PHASE41_NOTIFICATION_ANALYSIS.md) · [Mã parser](../app/src/main/kotlin/com/mymoney/app/notification/BankParser.kt) · [Unit test](../app/src/test/kotlin/com/mymoney/app/notification/BankParserTest.kt)

## Hợp đồng phiên bản 1

Bốn loại kết quả thay cho tên dự kiến trong 4.1. `Recognized` chỉ có nghĩa các trường khớp mẫu, chưa chứng minh giao dịch hợp lệ để ghi sổ. `Invalid` cho mẫu thiếu hoặc sai trường, `Unrecognized` cho cấu trúc chưa hỗ trợ, `Ignored` cho tin nhạy cảm, quảng cáo hoặc vượt giới hạn. Chỉ Recognized được chuyển vào hộp thư. Lỗi cấu trúc có cảnh báo chung trong RAM, tin bị loại không lưu nội dung hay dấu. Không có nhánh ghi sổ.

| Mẫu hiển thị đã kiểm tra | Quy tắc thực hiện | Giới hạn |
|---|---|---|
| T-IN · Techcombank | Tiêu đề có dấu cộng, khoảng trắng, VND và số tiền. Nội dung tách nhãn tài khoản và số dư VND. Giữ hướng IN và tài khoản nhận. | Không gán giờ giao dịch. Thời điểm Android đăng và thời điểm My Money nhận là hai mốc riêng. |
| V-IN và V-OUT · VCB | Tiêu đề “Thông báo VCB”. Nội dung bắt đầu bằng “Số dư TK VCB”, tài khoản, dấu liền số, VND, “lúc”, ngày giờ, số dư riêng và phần Ref tùy chọn. | Dùng `dd-MM-uuuu HH:mm:ss` với kiểm tra lịch nghiêm ngặt. Đây là giờ địa phương hiển thị, không có bằng chứng về offset để suy ra Instant. |
| V-AD | Lọc nội dung khuyến mại. Không tạo hàng chờ từ tên ngân hàng hoặc con số trong quảng cáo. | Không cam kết nhận ra mọi quảng cáo. Mẫu lạ không được chuyển thành tiền vào/ra. |

- Android kiểm tra hồ sơ, gói, ứng dụng đăng thay khi API cho phép, UID và chứng thư trước khi trích Title/Text/BigText. Bỏ summary, xét child độc lập. Chỉ đọc ba trường văn bản. Không đọc ảnh, hành động, PendingIntent, lịch sử hoặc toàn bộ extras. Giới hạn 4.096 ký tự mỗi trường, chuẩn hóa NFC và khoảng trắng. Bản mở rộng chỉ được dùng nếu bản ngắn phù hợp. Loại tin có dấu hiệu OTP, đăng nhập hoặc mã xác thực ở bất kỳ trường nào trong ba trường.
- Chỉ đọc độ lớn VND nguyên dương theo nhóm nghìn dấu phẩy đã quan sát hoặc số ngắn không cần dấu nhóm. Tách chiều khỏi số. Số dư cho phép 0. Dùng Long và kiểm tra tràn. Chuỗi tài khoản 6–20 chữ số giữ số 0 đầu, không toàn 0. Đây là giới hạn kỹ thuật thận trọng, chưa xác minh toàn bộ độ dài từ ngân hàng.
- Diễn giải chỉ sống trong bộ nhớ khi phân tích. Tách mã ba phần phân cách bởi dấu chấm hoặc cụm phân cách bằng `#` theo dạng quan sát. Tách nguồn và đích khi dấu `CT tu`, `toi`, `tai` khớp, đối chiếu với tài khoản biến động. Không suy ra chủ sở hữu. Không dùng ngày giờ nhúng trong Ref làm giờ giao dịch. Không lưu tên hoặc lời nhắn. Hộp thư chỉ giữ dấu đối chiếu có khóa và bốn chữ số cuối.
- Bản chép trong 4.1 giữ cách xuống dòng nhìn thấy. Unit test dùng chuỗi đã ẩn danh, nối dòng bọc bên trong mã ở bước chuẩn bị mẫu. Khi extras thực sự ngắt mã, parser không tự ghép các mảnh để đoán mã. Có thể thiếu tham chiếu. Phải kiểm tra trường thực trên S25 Ultra.
- Chưa hỗ trợ Techcombank OUT hoặc thông báo chuyển giữa hai Techcombank. Cả hai là **NOT AVAILABLE IN OBSERVED CONFIGURATION**. Không cần tạo giao dịch thử. Không mở rộng sang SMS, ngoại tệ, định dạng dấu khác, thanh toán thẻ hoặc mẫu chưa được xác minh.

## Chống lặp ở cấp thông báo

[NotificationInbox](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt) dùng HMAC-SHA256 với khóa riêng trên máy. Các trường được phân cách theo độ dài. Dấu bản thông báo gồm ngân hàng, key, ID và tag. Dấu nội dung gồm các trường nghiệp vụ đã chuẩn hóa, cả diễn giải, tài khoản đối ứng và mã nếu có. Dấu lần đăng kết hợp hai dấu trên và postTime. receivedAt không tham gia để callback lặp hoặc kết nối lại không tạo bản sao.

| Quan hệ với hộp thư còn hiệu lực | Kết quả |
|---|---|
| Khớp dấu lần đăng | Giữ duy nhất hàng cũ, kể cả sau khởi động lại tiến trình. |
| Cùng nội dung, khác key hoặc postTime | Giữ sự kiện riêng, báo nội dung giống trước. Có thể là đăng lại hoặc hai giao dịch thật. |
| Cùng key/ID/tag, nội dung nghiệp vụ thay đổi | Giữ bản thay đổi với nhãn cập nhật. Không ghi đè bản trước. |
| Cùng số tiền nhưng dữ kiện khác | Không loại theo số tiền. |
| Sau xóa, hết hạn hoặc quá giới hạn hộp thư | Không còn đảm bảo chống lặp với bản đã loại. |

Không ghép hai ngân hàng, loại trùng tài chính, đánh dấu đã nhập, so với giao dịch thủ công hoặc suy giao dịch từ chênh lệch số dư. Đây là phần dành cho 4.3 sau khi duyệt. Các biến thể kiểm thử ngoài bản chép được đánh dấu **Synthetic Test Data**.

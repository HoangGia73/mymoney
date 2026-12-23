# Phase 4.3 · Samsung Galaxy S25 Ultra

[Release QA alpha.11 (15)](../dist/phase43/MyMoney-0.3.0-alpha.11-15-release.apk) · [Biên bản](PHASE43_ACCEPTANCE_REPORT.md)

Chỉ dùng giao dịch phát sinh tự nhiên. Không cần bật chế độ nhà phát triển hay USB debugging. Ghi PASS, FAIL hoặc NOT TESTED. Không gửi ảnh, số tài khoản, OTP, số tiền hay nội dung ngân hàng thật.

**Dừng ngay** nếu Android yêu cầu gỡ, báo sai chữ ký, ứng dụng đòi thiết lập lại ví cũ hoặc tự đổi số dư. Giữ nguyên dữ liệu. Không xóa dữ liệu, gỡ ứng dụng hoặc cài lùi sau nâng cấp.

| Bước | Cách kiểm tra và kết quả cần thấy | Kết quả |
|---|---|---|
| 1 | Trước cập nhật, so riêng tên, số dư, tổng, thu chi, giao dịch gần nhất và liên kết. Chọn **Cập nhật** trên bản 13/14. Mở lại, kiểm tra phiên bản và các mốc vừa ghi. | NOT TESTED |
| 2 | Kiểm tra hai ví Techcombank và một VCB. Bản 13 chưa có liên kết thì liên kết đúng số. Kiểm tra che số, tắt/bật riêng, không đổi số dư. | NOT TESTED |
| 3 | Trong **Cài đặt → Tự động ghi nhận giao dịch**, kiểm tra quyền, nguồn và công tắc. Chọn ngày bắt đầu trong **Giao dịch chờ xác nhận**. Đối chiếu tin cũ với số dư đầu và nhập tay. | NOT TESTED |
| 4 | Khi Techcombank nhận tiền, kiểm tra đúng ví, giờ đăng, nội dung, số tiền xanh. Với VCB kiểm tra báo có hoặc báo nợ, giờ ngân hàng và màu tương ứng. | NOT TESTED |
| 5 | Kiểm tra số chờ, hai màn hình Ví và Trang chủ. Trước duyệt không đổi số dư, không phát thông báo ghi sổ. | NOT TESTED |
| 6 | Với khoản mới, kiểm tra ngày giờ, danh mục, dự kiến và số dư ngân hàng. Xác nhận một lần. Kiểm tra ví, thu chi kỳ 10–9, lịch sử và Thống kê. | NOT TESTED |
| 7 | Nếu trùng khoản nhập tay, chọn **Cùng giao dịch**. Lịch sử xử lý liên kết đúng, không có khoản mới. | NOT TESTED |
| 8 | Khi có chuyển nội bộ, xác minh nguồn và đích. Sau duyệt có một chuyển, hai ví đổi đối ứng, tổng và thu chi giữ nguyên. Nếu chỉ có một tin, kiểm tra tin muộn hoặc chờ thêm. | NOT TESTED |
| 9 | Khi được phép, My Money báo một lần đúng loại, mở đúng giao dịch, tuân thủ ẩn tiền. Không sinh tin ngân hàng từ chính My Money. | NOT TESTED |
| 10 | Đóng, mở lại. So liên kết, hàng chờ, kết quả và lịch sử. Kiểm tra tin mới khi chạy nền One UI nếu có dịp. | NOT TESTED |

Ghi phiên bản One UI, Android, ứng dụng ngân hàng, mã bước và trạng thái quyền khi báo lỗi. Chờ phê duyệt của chủ sở hữu trước 4.4.

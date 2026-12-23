# My Money · Vấn đề và giới hạn còn lại

Cập nhật 23/12/2026 · [Baseline 3.8.5](FINANCIAL_CORE_BASELINE.md) · [Quyết định của chủ sở hữu](PHASE3841_ACCEPTANCE_REPORT.md)

## 384-01 · ANR khi đổi chu kỳ Thống kê

| Thuộc tính | Ghi nhận |
|---|---|
| Trạng thái | **Inconclusive – Open – Monitoring Required**. Chưa khắc phục, chưa đóng. |
| Kết luận | **Inconclusive**. Chưa đủ căn cứ xác lập lỗi thuộc ứng dụng, emulator, driver hoặc Android Runtime. |
| Phạm vi | Sự cố 17/12 trên emulator GPU host. [Bằng chứng gốc](PHASE384_ACCEPTANCE_REPORT.md) và [điều tra đã kết thúc ở 3.8.4.1](PHASE3841_ANR_INVESTIGATION.md) giữ nguyên. |
| Quyết định | Chủ sở hữu chấp nhận rủi ro ở 3.8.4.1 và cho phép tiếp tục 3.8.5. Tạm dừng điều tra, theo dõi qua phản hồi sử dụng và sự cố phát sinh. Không triển khai giám sát nền. |
| Quan sát | Chưa tái hiện ANR của My Money trong các lượt nghiệm thu lại. Chủ sở hữu xác nhận sử dụng bình thường trên Samsung Galaxy S25 Ultra trong phạm vi thực tế. [Phiếu chi tiết](PHASE3841_REAL_DEVICE_CHECKLIST.md) vẫn còn 8 mục chưa xác minh. |

Chỉ mở lại điều tra khi xảy ra **ít nhất một** trong các điều kiện đã duyệt.

1. ANR tái xuất hiện trên thiết bị thật.
2. ANR tái xuất hiện trong các phase tiếp theo.
3. Phát hiện treo giao diện lặp lại.
4. Phát hiện ảnh hưởng đến tính toàn vẹn dữ liệu tài chính.
5. Có bằng chứng kỹ thuật mới đủ để xác định nguyên nhân.

Khi đó ưu tiên thu Perfetto trace, Main Thread stack, RenderThread stack, Binder, scheduling, gfx và FrameTimeline đồng thời với sự cố. Ghi nhận thời điểm, PID, phiên bản, thiết bị và thao tác. Bảo vệ dữ liệu tài chính. Dừng nghiệm thu và báo chủ sở hữu ngay khi nghi ngờ sai lệch dữ liệu.

## Sự kiện đã phân biệt với lỗi sản phẩm

- **3.8.4.1.** [SwiftShader lần đầu](../benchmarks/results/phase3841-20261222/swiftshader/runner.txt) FAIL do ngoại lệ từ callback đo. [Phiên chạy lại](../benchmarks/results/phase3841-20261222/swiftshader-retry/runner.txt) đạt sau khi chuyển assertion về test. Giữ nguyên kết quả FAIL và giới hạn về nguyên nhân tín hiệu đến trễ.
- **3.8.5.** [Hộp thoại ANR của Nexus Launcher](../benchmarks/results/phase385-20261222/apk/launcher-dialog.txt) che giao diện khi kiểm tra cài đè trên AVD. Sự kiện thuộc `com.google.android.apps.nexuslauncher`. Hai lần dò giao diện không hoàn tất. [Lần xác minh hoàn chỉnh](../benchmarks/results/phase385-20261222/apk/reinstall-final.txt) đạt. Không có ANR hoặc crash mới của `com.mymoney.app` trong [log đã thu](../benchmarks/results/phase385-20261222/app-events.txt). Không mở lại 384-01.

## Nợ kỹ thuật và giới hạn

| Điểm còn lại | Giới hạn quyết định |
|---|---|
| Hiệu năng khi sổ lớn | Chi phí phát lại sổ, kiểm tra toàn vẹn và độ trễ khung hình dưới tải còn đáng chú ý. Phạm vi cá nhân của [3.8.3](PHASE383_ACCEPTANCE_REPORT.md) không chứng nhận mọi ngưỡng 50k/100k. Đánh giá theo sự cố thực tế. |
| Lịch sử chung | Hiện tối đa 250 kết quả mới nhất theo bộ lọc. Chi tiết tài khoản có phân trang. Đề xuất mở rộng lịch sử chung chưa duyệt. |
| Khóa thuộc tính tài khoản | Điều kiện hiện dựa vào số bút toán còn trong ledger. Không suy rộng kết quả test thành cam kết khóa vĩnh viễn sau khi mọi bút toán đã bị xóa. |
| Nguồn ngân hàng | Chủ sở hữu xác nhận các mẫu đã gặp, không bao gồm Techcombank báo trừ hay chuyển giữa hai Techcombank không có tin. Nhập tay nếu không có tin. Bản 15 trên S25 Ultra vẫn NOT TESTED. |
| Hộp thư kiểm tra | Chỉ phát hiện lặp cấp thông báo. Đăng lại với mốc khác có thể tạo mục tương tự. Hộp thư giới hạn 200 mục, 7 ngày, xóa khi phát hiện thu hồi quyền. Trước khi lưu bền, ngắt dịch vụ, mất tiến trình hoặc quá tải có thể làm mất tin. Không dùng hộp thư làm sao kê. |
| [Tích hợp sổ](PHASE43_IMPLEMENTATION_REPORT.md) | Dấu yếu và ứng viên nhập tay cần người dùng phân biệt. Không suy ngân hàng gửi từ tên ngân hàng nhận. Với tin đến không rõ nguồn, chọn ví bằng tay hoặc đợi tin đối ứng. Không ghi phí hoặc tự bù chênh lệch. |
| Sau commit | Thông báo phụ thuộc quyền và cài đặt. Kill sau commit trước khi gửi có thể làm thiếu cảnh báo. Không phát lại khi tải dữ liệu. Lịch sử trong Room vẫn giữ. |
| Lưu trữ | Hàng chờ, kết quả và dấu chống trùng không hết hạn. Mất khóa hệ thống có thể chặn đọc bằng chứng. Chưa đo tải lớn, chưa có quy trình xuất/khôi phục. |
| Phí và sao lưu | Chuyển nội bộ chưa hỗ trợ phí liên kết. Database không được Android backup. Chưa có cơ chế sao lưu/khôi phục trong ứng dụng. Không gỡ ứng dụng hay xóa dữ liệu để xử lý lỗi cập nhật. |
| Bản cài | Dùng khóa debug QA cục bộ như bản trước. Chỉ dùng cá nhân, chưa thiết lập phát hành đại trà. Mất khóa có thể làm gián đoạn đường cập nhật. Chưa kiểm tra cài đè trực tiếp trên S25 Ultra. |

Các mục trên được ghi nhận theo phạm vi. Quyết định chấp nhận rủi ro của chủ sở hữu áp dụng cụ thể cho 384-01.

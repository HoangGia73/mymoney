# 3.8.3 — Kiểm toán Compose và luồng dữ liệu

## Môi trường và ranh giới đo

Pixel_9 API 37, debug, bộ dữ liệu riêng phase38-baseline-N.db, seed 381. Mỗi phiên dùng AndroidJUnitRunner của dự án thay Application bằng android.app.Application. Bản sao trong build/phase383-before và build/phase383-after cũng thay Application trong manifest để lệnh khởi động ngoài instrumentation không chạy bộ khởi tạo sổ thật. Không thay manifest sản phẩm, không thêm thư viện. Lượt đối chứng Engine và phép đo UI được chạy riêng.

scripts/phase383_lab.py gắn SideEffect vào thân các composable được chọn trong bản sao QA, không gắn trong app chính. Bộ đếm chỉ tăng khi Compose áp dụng thành công nội dung của phạm vi đó. Bao gồm lần dựng đầu và các lần chạy lại, bỏ qua lần bị skip. Không đo riêng số lần hàm con bị skip, recomposition bị hủy hoặc toàn bộ cây. Một dòng rời viewport rồi vào lại có thể được tạo mới. Không gọi 250 lần tạo dòng là 250 lần tái tổ hợp cùng một dòng. Cả hai bản đều gắn cùng loại probe. Chi phí của chính bộ đếm và duyệt semantics có thể ảnh hưởng kết quả. Các cột đếm là delta từ ngay trước đến ngay sau thao tác. Kết quả chi tiết trong [composition.csv](../benchmarks/results/phase383-20261215/composition.csv).

Từ 0 đến 50k, mỗi cỡ chạy 33 hành trình trong cùng Activity, 3 đầu làm nóng, giữ 30 mẫu mỗi thao tác áp dụng. Riêng 100k, sau khi các phiên dài trước sửa bị timeout ở bước chi tiết tài khoản hoặc giao dịch, chia cả hai phía thành ba phiên độc lập, mỗi phiên 3 vòng làm nóng và 10 vòng đo. Không ghép các phiên lỗi. Một lần emulator ngủ, nhưng timeout còn xảy ra khi máy thức, chưa xác định được nguyên nhân. Khác số lần khởi động Activity nên chỉ đối chiếu trong cùng cỡ. Bắt đầu trước khi đưa tác vụ semantics vào main, kết thúc sau khi thấy điều kiện đích và postOnAnimation kế tiếp. Kiểm tra lại mỗi 8 ms khi chưa sẵn sàng. Bao gồm thời gian đợi lịch và duyệt semantics. Không giả lập độ trễ để làm đẹp dữ liệu. Một số nút có thể ngoài viewport vì dùng semantics, không suy ra thời gian chạm vật lý. Giờ UI lấy từ thiết bị, chọn Tất cả cho lịch sử để tránh lệ thuộc kỳ của fixture cũ. Các lượt pilot hai vòng chỉ để xác thực harness.

| Màn hình | Từ hành động đến điều kiện | Phát hiện trước sửa |
|---|---|---|
| Trang chủ | Chọn tab đến Xem tất cả. homeMs ban đầu đo riêng từ startActivitySync đến cùng mốc | MainNavigation giữ cả luồng Thống kê và Ví khi không hiển thị. Cùng kỳ đã chia sẻ một snapshot. Không có bằng chứng bỏ guard toàn sổ là an toàn |
| Ví | Chọn Ví đến Tổng số dư | Bản đồ tài khoản dùng lại snapshot. Collector ngoài màn hình đọc state ở cấp ứng dụng. Tỷ lệ và định dạng phần trăm tính trong WalletContent, số tài khoản nhỏ |
| Thêm | Tab Thêm đến trường Số tiền | Có SELECT lịch sử ngoài nhu cầu. Mỗi lần gõ lặp parse ngày, giờ, lọc danh mục và tạo NumberFormat |
| Thống kê | Chọn tab đến Chênh lệch thu chi | Kỳ quá khứ vẫn được observe khi rời tab. Có sẵn kiểm tra cửa sổ khớp trước hiển thị |
| Cài đặt | Chọn tab đến Giao diện | Không có truy vấn tài chính riêng, tránh gắn thêm cache hoặc stability annotation |
| Chi tiết tài khoản | Chọn Techcombank đến Số dư khả dụng | ScreenColumn dựng tất cả 250 thẻ trước khi vẽ, mỗi dòng tạo formatter. Truy vấn trang vẫn cần balance và tổng kỳ trong transaction |
| Lịch sử | Xem tất cả đến kết quả hoặc empty. Scroll đo từ ScrollToIndex(12) đến lúc dòng đầu rời viewport, đã đưa về index 0 ngoài đồng hồ | Khóa ID và nhóm theo ngày đã có. Thiếu contentType, groupBy/mapping trên UI, list state chỉ tồn tại khi thành công |
| Tìm kiếm | SetText với QA seed381 42 đến dòng thỏa tiền tố | Có flatMapLatest từ trước, kết quả trước còn hiển thị trong lúc đổi bộ lọc. Tạo danh sách lựa chọn dù hộp thoại đóng |
| Chi tiết và Sửa | Chọn dòng đến Chỉnh sửa, sau đó chọn Chỉnh sửa đến tiêu đề form | Cả hai đều mở lịch sử do collector trước nhánh route. ViewModel detail có scope sống lâu hơn route |
| Chuyển tiền | Chọn chip đến trường Tài khoản đích | Chung form với Thêm, dùng số dư editor. Đo chuyển form, không bao gồm lưu |

Nút quay lại từ chi tiết tài khoản được đo riêng. Bộ rỗng không có dòng để cuộn, chọn sửa hoặc chờ tìm thấy, nên không đưa bốn thao tác đó vào mẫu số. Thời gian lưu chạm đến commit không nằm trong đo chuyển form. Đối chứng tạo thu/chuyển tiền chạy thực qua commit ở giai đoạn A. Kiểm tra lỗi ghi và thử lại dùng DB QA riêng.

## Khung hình và bộ nhớ

FrameMetrics trên Window, ghi TOTAL_DURATION, DEADLINE, LAYOUT_MEASURE_DURATION, DRAW_DURATION (ns), số callback mất và INTENDED_VSYNC_TIMESTAMP. Tổng hợp từ mốc bắt đầu vòng thứ tư với duration và deadline dương. Jank ước tính khi duration lớn hơn deadline từng frame. Gồm các bước chuẩn bị giữa thao tác và animation loading. Không cộng các phân vị thành tổng, không coi số callback là toàn bộ frame đã trình lên màn hình. ART bytes-allocated và gc-count là delta toàn tiến trình trong khoảng đo, không phải peak heap hay allocation riêng của Compose. Layout/draw và frame dài là chỉ báo áp lực UI, chưa quy được thời gian chặn main cho từng stack.

Khởi động đo riêng bằng am start -W, xác nhận COLD/WARM và PID. Framework TotalTime là hiển thị ban đầu. Đo thêm từ Activity.onCreate đến khi cả Home và Wallet có dữ liệu, qua một frame clock. Đây là tín hiệu sẵn sàng dữ liệu, không phải fully interactive. cold dùng force-stop, không xóa cache đĩa. Dữ liệu startup cũ 3 mẫu mỗi chế độ ngoài 50k, không suy ra P95 chắc chắn từ 3 mẫu.

## Điều kiện và giới hạn

Các lần hết thời gian hoặc gián đoạn có log riêng, không trộn mẫu với lượt thành công. Bộ đo có thể tác động chính đối tượng đo, nhất là khi cây semantics lớn. Không suy ra lỗi do thuật toán từ một P95 trên emulator. Không dùng composable compiler report để suy đoán số lần chạy thực. Chưa đo fully interactive theo input-to-display, full trace main thread, cold disk cache, release/thiết bị thật, rò rỉ hay tải kéo dài.

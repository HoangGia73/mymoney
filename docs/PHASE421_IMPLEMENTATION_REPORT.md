# Phase 4.2.1 · Hứng thông báo ngân hàng và thông báo giao dịch

**0.3.0-alpha.9 (13) · Room v3 · 23/12/2026**  
[Nghiệm thu](PHASE421_ACCEPTANCE_REPORT.md) · [Kiểm tra S25 Ultra](PHASE421_REAL_DEVICE_CHECKLIST.md) · [Bằng chứng](../benchmarks/results/phase421-20261223/README.md)

Chủ sở hữu thấy ngân hàng gửi thông báo trên S25 Ultra khi dùng bản 12 nhưng chưa thấy kết quả trong My Money. Hiện chưa xác định nguyên nhân. Trước đây chỉ kết quả Parser thành công mới tạo mục. Bản 13 bổ sung lịch sử gốc tự chọn để quan sát từng bước.

## Quyền và công tắc

| Mục trong Cài đặt | Quyền cần có | Tác dụng |
|---|---|---|
| Hứng thông báo ngân hàng | Quyền đọc thông báo của Android | Mặc định tắt. Khi bật, lưu bản gốc đã qua kiểm tra an toàn, chạy Parser kể cả khi hộp thư tắt và ghi trạng thái xử lý. |
| Tự động ghi nhận giao dịch | Cùng quyền đọc | Giữ công tắc cũ, hộp thư đã phân tích và giới hạn chống lặp. Có thể sử dụng độc lập với hứng gốc. |
| Thông báo giao dịch | Quyền gửi của My Money | Mặc định tắt. Người dùng tự bật, chọn loại giao dịch, hiển thị số dư và màn hình khóa. |

Khi cả hai công tắc đọc tắt, không trích văn bản. Tắt một công tắc giữ dữ liệu đã có. Khi phát hiện thu hồi quyền đọc, tắt cả hai và xóa cả hai tệp. Nếu tiến trình bị dừng, ứng dụng chỉ hành động khi chạy lại. Thu hồi rồi cấp lại trong lúc tiến trình dừng có thể không quan sát được. Xóa lịch sử gốc bằng tay không xóa hộp thư phân tích hay tác động sổ.

## Từ callback tới lịch sử và hộp thư

1. [BankNotificationListener](../app/src/main/kotlin/com/mymoney/app/notification/BankNotificationListener.kt) bỏ qua chính My Money và mọi gói ngoài `vn.com.techcombank.bb.app` và `com.VCB`. Giữ cặp package/chứng thư của [4.2](PHASE42_IMPLEMENTATION_REPORT.md). Phân biệt đăng thay, khác hồ sơ, summary, UID, gói không thấy, lỗi truy vấn và chứng thư. Không trích nội dung nếu chưa xác minh. Trên các API cũ, UID và opPkg được kiểm tra theo phạm vi Android cho phép như bản 12.
2. [CaptureController](../app/src/main/kotlin/com/mymoney/app/notification/CaptureController.kt) kiểm tra lại quyền, cờ bật và thế hệ công việc trên luồng IO nối tiếp. Có bộ đếm theo ngân hàng trong phiên hứng. Khi vượt 32 thông báo đang xử lý/chờ, bỏ payload và báo QUEUE_FULL. Kiểm tra lại quyền khi trở về ứng dụng. Không quét ngược thông báo cũ.
3. [Bộ lọc](../app/src/main/kotlin/com/mymoney/app/notification/BankParser.kt) xét Title, Text, BigText trước khi lưu. Chặn tín hiệu xác thực, đăng nhập, mật khẩu, OTP kể cả một số cách ngắt ký tự, quảng cáo đã biết và trường dài hơn 4.096 ký tự. Tin bị bộ lọc từ chối chỉ cộng bộ đếm theo mã và ngày UTC để tính hạn. Không giữ nội dung, ID, key hay giờ chính xác cho các tin này. Từ chối nguồn chỉ giữ mã lý do cùng định danh ngân hàng trong danh sách cho phép, thời điểm và ID nội bộ. Bộ lọc theo mẫu có thể loại nhầm hoặc bỏ sót cách diễn đạt chưa biết. Chỉ bật chẩn đoán khi cần.
4. [RawHistory và CapturePipeline](../app/src/main/kotlin/com/mymoney/app/notification/RawHistory.kt) ghi Title, Text, BigText, ID, key đã băm có khóa, tên gói qua mã ngân hàng, giờ nhận và trạng thái CAPTURED **trước** khi gọi Parser. Không lưu tag, key gốc, các extras khác hoặc ảnh. Lần ghi thứ hai cập nhật kết quả. Nếu bị gián đoạn giữa hai lần, bản đầu vẫn cho biết đã nhận nhưng chưa có trạng thái cuối. Nếu ghi lịch sử lỗi, vẫn thử xử lý hộp thư. Nếu ghi hộp thư lỗi, giữ bản gốc với INBOX_STORAGE khi có thể.
5. [Hộp thư](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt) giữ định dạng, đường dẫn, bí danh khóa và chính sách chống lặp bản 12. Hai tệp riêng trong noBackupFilesDir dùng AtomicFile, AES-GCM và Android Keystore. HMAC-SHA256 phân biệt callback lặp với đăng lại/cập nhật. Ở lịch sử gốc, cùng lần đăng và cùng trường chỉ tăng bộ đếm. Không gia hạn mốc nhận ban đầu. Mỗi kho tối đa 200 mục và 7 ngày, dọn khi đọc/làm mới. Không đảm bảo xóa vật lý đúng hạn khi Android dừng ứng dụng.
6. [Màn hình chẩn đoán](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/CaptureSettings.kt) tách số theo phiên khỏi số còn lưu. Hiển thị từng ngân hàng, kết nối, mã lỗi, lần nhận gần nhất, bộ lọc, chi tiết, xóa từng mục và xóa toàn bộ. Dữ liệu gốc được che mặc định. Hộp thoại dùng SecureOn và tôn trọng ẩn tiền chung. Khi sao chép, dựng lại mẫu với từ khóa định dạng, dấu câu và khoảng trắng, đổi chữ số thành 0, phần tự do thành X. Không chép ID, key, thời điểm thật, tên người, lời nhắn hay số tiền gốc. Báo cáo tổng hợp chỉ gồm trạng thái, số đếm, API và mã lỗi. Clipboard do hệ điều hành quản lý. Xem lại bản đã che trước khi chia sẻ.

| Mã | Cách đọc |
|---|---|
| SOURCE_PROFILE, SOURCE_DELEGATE, SOURCE_UID | Khác hồ sơ, đăng thay hoặc UID không khớp. |
| SOURCE_MISSING, SOURCE_CERT, SOURCE_DENIED, SOURCE_ERROR | Không tìm thấy gói, chứng thư không khớp, Android chặn truy vấn hoặc lỗi truy vấn. |
| FILTER_SECURITY, FILTER_AD, FILTER_SUMMARY, FILTER_LENGTH | Tín hiệu xác thực, quảng cáo, thông báo tổng hợp hoặc văn bản vượt giới hạn. |
| EXTRAS_ERROR, EMPTY | Lỗi lấy văn bản hoặc không có văn bản trong ba trường kiểm tra. |
| FORMAT, INVALID, PARSER_ERROR | Mẫu chưa hỗ trợ, trường thiếu/sai/mâu thuẫn hoặc lỗi thực thi Parser. |
| OK và SAVED, OFF, DUPLICATE | Đã nhận diện, sau đó lưu hộp thư, bỏ qua do tắt lưu hoặc phát hiện lặp. SKIPPED khi kết quả không đủ điều kiện lưu. |
| RAW_STORAGE, INBOX_STORAGE, SETTINGS_STORAGE | Lỗi ở lịch sử gốc, hộp thư hoặc lưu cấu hình. Khi không ghi được tệp chỉ có thể báo lỗi trong phiên. |

## Thông báo sau khi ghi sổ

[TransactionEditorViewModel](../app/src/main/kotlin/com/mymoney/app/ui/transaction/TransactionViewModels.kt) sử dụng [CreateAlerts và PostingAlerts](../app/src/main/kotlin/com/mymoney/app/notification/PostingAlerts.kt) ở thao tác tạo. Trước khi gọi use case, đọc xem UUID đã có trong DB chưa vì Engine trả cùng biên nhận khi thử lại. Khóa theo nhóm UUID trong tiến trình để hai lần thử cùng ID không cùng phát. Engine vẫn tự quyết định ghi, từ chối, xung đột hoặc trả biên nhận cũ. Không sửa Engine, use case, repository, DAO hoặc schema.

Chỉ sau khi trả Success mới đọc chi tiết đã lưu một lần, kiểm tra UUID, loại và tiền. Biên nhận của ID đã xóa không có chi tiết để phát. Không đăng ký phát từ UI, luồng quan sát lâu dài hoặc việc khôi phục. Điều chỉnh, sửa, xóa và nhận thông báo ngân hàng không gọi phát. Số dư tùy chọn là số dư hiện tại của ví đọc từ Engine sau commit. Với giao dịch nhập lùi ngày, đây không phải số dư lịch sử.

Tạo kênh riêng cho thu, chi, chuyển khi dùng. Một thông báo cho mỗi UUID. Khi có quyền, tiêu đề dùng VND theo vi-VN, nội dung gồm ví và ghi chú hoặc danh mục. Chuyển có hai ví trên cùng một thông báo. Mặc định bí mật trên màn hình khóa. Khi ẩn tiền chung, ẩn cả tiền và chi tiết trong thông báo mới. Bản tin dùng PendingIntent bất biến theo UUID. [MainActivity](../app/src/main/kotlin/com/mymoney/app/MainActivity.kt) nhận lúc mở mới hoặc đang chạy. [Điều hướng](../app/src/main/kotlin/com/mymoney/app/ui/navigation/MyMoneyApp.kt) tiêu thụ yêu cầu một lần và mở màn chi tiết hiện hữu.

Dùng [quyền gửi Android](https://developer.android.com/develop/ui/views/notifications/notification-permission) trên API 33+, [kênh và thiết lập hiển thị](https://developer.android.com/develop/ui/views/notifications/build-notification) do Android quản lý. Từ chối quyền, chặn kênh hoặc lỗi gửi không đảo giao dịch. Nếu tiến trình dừng sau commit trước khi phát, có thể thiếu thông báo. Không phát bù khi mở lại. Có thể tái sử dụng lớp này sau khi được duyệt cho đường tạo khác. Chưa triển khai 4.3 hay tự ghi.

## Thay đổi và kiểm chứng

Xem [đối chiếu tệp với bản 12](../benchmarks/results/phase421-20261223/audit.txt). Ngoài các tệp trên, thay đổi phiên bản, manifest, quy tắc sao lưu, biểu tượng đơn sắc, mục Cài đặt và chú thích hộp thư. Thêm [kiểm thử chính sách](../app/src/test/kotlin/com/mymoney/app/notification/NotificationPolicyTest.kt) và [kiểm thử Android](../app/src/androidTest/kotlin/com/mymoney/app/notification/CaptureAndAlertsTest.kt). Dữ liệu giả chỉ ở nguồn kiểm thử. Không thêm Internet, telemetry, Accessibility hoặc quyền đọc SMS.

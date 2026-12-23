# Phase 4 · Smart Automation

**Phase 4.3 · 23/12/2026 · [Triển khai](PHASE43_IMPLEMENTATION_REPORT.md) · [Nghiệm thu](PHASE43_ACCEPTANCE_REPORT.md)**

Theo xác nhận của chủ sở hữu, Listener và Parser 4.2/4.2.1 hoạt động với mẫu đã quan sát. Kiểm thử trên S25 Ultra của bản 15 là một mục riêng.

Bản 15 tiếp nối liên kết ví bản 14. Room v5 lưu bằng chứng mã hóa, hàng chờ và kết quả riêng với Inbox. Chỉ xác nhận tạo mới qua Engine mới thay đổi số dư. Mốc ngày do người dùng chọn, mặc định hôm nay theo giờ Việt Nam. Tin cũ cần đối chiếu. Dọn Inbox không dọn hàng chờ. Quyết định và cặp tin được ghi cùng transaction với sổ. Phần phân tích dưới đây lưu lại thiết kế ban đầu, khi khác nhau áp dụng [hợp đồng bản 15](PHASE43_IMPLEMENTATION_REPORT.md).

## 1. Mục tiêu và nguyên tắc

Giảm thao tác nhập giao dịch ngân hàng hằng ngày trên điện thoại cá nhân. Ưu tiên xử lý offline. Người dùng vẫn có thể nhập thủ công khi tắt quyền, mất thông báo hoặc không dùng tự động hóa. Không yêu cầu Developer Options, USB Debugging, root, đăng nhập ngân hàng, đọc SMS hay quyền Accessibility.

Thông báo là tín hiệu tham khảo. **Chỉ FinancialEngine có quyền xác nhận và ghi biến động tài chính.** Không lấy số dư được thông báo làm số dư ví. Không phát sinh bút toán từ thao tác đọc, phân tích hoặc đưa vào hàng chờ. Không quản lý công nợ MoMo, không tự phân bổ lương, không chuyển tiền thật và không kết nối máy chủ ngân hàng.

**Phạm vi nguồn theo [ma trận 4.1](PHASE41_NOTIFICATION_ANALYSIS.md).** Tại cấu hình S25 Ultra đã kiểm tra, Techcombank nhận từ bên ngoài có mẫu T-IN. Tin trừ khi chuyển trong app và tin hai chiều khi chuyển giữa hai Techcombank đều là **NOT AVAILABLE IN OBSERVED CONFIGURATION**. Giữ nhập tay cho giao dịch không có thông báo. Với VCB chỉ xét V-IN, V-OUT và loại V-AD. Không dùng Accessibility Service để đọc hoặc điều khiển ứng dụng ngân hàng, không truy cập dữ liệu riêng hoặc thu thập thông tin đăng nhập.

## 2. Khả năng tích hợp trên Android

| Thành phần | Thiết kế và điều kiện |
|---|---|
| Nhận thông báo | Đã khai báo Android NotificationListenerService. Khai báo service với `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` và action chuẩn. Chỉ xử lý sau khi kết nối, có đồng ý và đã xác minh nguồn. Callback chạy trên main ở dải Android của ứng dụng, nên chỉ lọc nguồn và chuyển dữ liệu tối thiểu sang worker. Không chạy regex phức tạp, Room hay Engine trên callback. [Android Developers](https://developer.android.com/reference/android/service/notification/NotificationListenerService). |
| Quyền truy cập | Giải thích phạm vi đọc trước khi người dùng tự bật trong [cài đặt quyền truy cập thông báo](https://developer.android.com/reference/android/provider/Settings#ACTION_NOTIFICATION_LISTENER_SETTINGS). Kiểm tra [trạng thái quyền](https://developer.android.com/reference/android/app/NotificationManager#isNotificationListenerAccessGranted(android.content.ComponentName)) trên API hỗ trợ, dùng danh sách ứng dụng có quyền trên API 26 và yêu cầu kết nối trước khi nhận. Khi tắt hoặc mất quyền, dừng nhận và dừng tự ghi, tiếp tục cho nhập tay. Không vượt hạn chế của hệ thống hoặc chính sách thiết bị. |
| Nội dung thiếu | Android có thể ẩn nội dung nhạy cảm, gồm OTP theo [thay đổi Android 15](https://developer.android.com/about/versions/15/behavior-changes-all#otp-redaction). Loại OTP, cảnh báo đăng nhập và quảng cáo trước khi lưu. Không suy đoán từ phần bị ẩn hoặc cố đọc lại nội dung được bảo vệ. |
| Techcombank Mobile | Gói tham chiếu [vn.com.techcombank.bb.app](https://play.google.com/store/apps/details?id=vn.com.techcombank.bb.app). Cần phân biệt Techcombank và Techcombank tích lũy. Không gán mặc định theo tên ứng dụng. |
| VCB Digibank | Gói tham chiếu [com.VCB](https://play.google.com/store/apps/details?id=com.VCB). Chỉ ánh xạ vào Vietcombank khi có định danh tài khoản đã được người dùng xác nhận. Hỗ trợ trường hợp nhiều tài khoản cùng ngân hàng bằng cách để chờ. |

Danh sách trên chỉ xác định ứng dụng tham chiếu. Một [ảnh từ S25 Ultra](PHASE41_NOTIFICATION_ANALYSIS.md) cho thấy bốn thông báo. Chưa xác minh extras, độ phủ, tính duy nhất của mã hoặc khả năng phân biệt hai tài khoản Techcombank. Bản 12 đối chiếu gói và chứng thư đã công bố trước khi trích nội dung. Cần xác minh bản cài thực tế trên máy. Nếu chưa xác minh được, bỏ qua nguồn. Quyền listener có thể cho phép thấy thông báo ngoài hai ngân hàng, nên loại ngay nguồn khác trước khi đọc nội dung.

## 3. Luồng đề xuất

1. **Tiếp nhận.** Chỉ nhận khi người dùng đã bật và nguồn được phép. Bỏ thông báo nhóm tổng hợp, nội dung không phải giao dịch và sự kiện bị chặn. Phân biệt bản cập nhật với thông báo mới. Mất kết nối không đồng nghĩa không có giao dịch. Không tự nhập toàn bộ thông báo cũ khi cấp lại quyền.
2. **Phân tích theo ngân hàng.** Dùng mẫu đã được kiểm chứng, có phiên bản và bộ ví dụ đã ẩn dữ liệu. Xác định chiều, số tiền giao dịch VND, thời điểm, mã giao dịch và dấu hiệu nhận dạng tài khoản. Phân biệt số tiền phát sinh, số dư sau giao dịch, số tài khoản và phí. Không dùng số cuối hay số lớn nhất làm số tiền. Loại định dạng mơ hồ, ngoài phạm vi Long hoặc ngoại tệ khỏi tự động hóa.
3. **Chuẩn hóa.** Tiền dương kiểu Long, hướng riêng, UTC epoch ms. Giữ khác biệt giữa giờ giao dịch và giờ nhận thông báo. Trường hợp không rõ giờ, nhập lùi ngày, sát biên kỳ hoặc nghi đảo giao dịch cần xác nhận. Không tự gán ngày nhận làm ngày giao dịch nếu có thể sai kỳ.
4. **Ánh xạ.** Dùng ngân hàng và số tài khoản đầy đủ đã chuẩn hóa để tìm liên kết với ID ví Room. Chỉ điền sẵn ví trên đề xuất khi có đúng một liên kết hợp lệ theo [quy tắc 4.3](#phase43). Nếu chỉ biết bốn số cuối, để trống ví và yêu cầu chọn.
5. **Chống trùng và đối chiếu giao dịch cũ.** Kiểm tra mã ngân hàng, liên kết nguồn, trạng thái đã xử lý, giao dịch nhập tay và cặp chuyển nội bộ trước khi đề xuất lệnh. Thông báo lặp không được tạo thêm bản ghi tài chính.
6. **Phân loại.** Áp dụng bảng quyết định bên dưới. Hàng chờ phải nêu lý do, cho sửa dữ liệu đề xuất, chọn tài khoản/danh mục, ghép với giao dịch có sẵn, xác nhận hoặc bỏ qua.
7. **Ghi sổ.** Tại thời điểm xác nhận hoặc tự xử lý, kiểm tra lại mọi điều kiện trong transaction. Chỉ hiển thị đã ghi nhận sau commit và xác minh liên kết với biên nhận. Thất bại giữ trạng thái có thể xử lý, không điều chỉnh số dư để ép lệnh thành công.

| Tình huống | Xử lý |
|---|---|
| OTP, quảng cáo, cảnh báo đăng nhập hoặc không có dấu hiệu phát sinh | Bỏ qua, không lưu nội dung. |
| Mẫu đã xác minh nhưng thiếu số tiền, thời điểm, tài khoản hoặc danh mục | Chờ xác nhận với thông tin đã giảm thiểu. Nếu không có đủ thông tin an toàn để tạo gợi ý thì nhập tay. |
| Định dạng lạ hoặc chưa xác minh | Không trích giao dịch, bỏ nội dung, giữ luồng nhập tay. |
| Không thể xác định duy nhất tài khoản đang hoạt động | Bắt buộc người dùng chọn. Không tự tạo tài khoản hay giao dịch. |
| Cùng định danh nguồn và cùng nội dung đã ghi | Trả kết quả đã xử lý. Không ghi lần hai. Nếu đã xóa hoặc chủ động bỏ qua, không tự phục hồi. |
| Cùng mã nhưng khác nội dung hoặc gần giống giao dịch nhập tay | Chờ đối chiếu. Cho liên kết bản cũ mà không tạo thêm giao dịch. |
| Một thông báo đủ nguồn, đích, chiều và tiền với hai ví khác nhau đã xác nhận sở hữu | Đề xuất một chuyển trong Chờ xác nhận, không suy ví nguồn. Chốt thời điểm trước khi ghi. |
| Không có thông báo | Nhập tay, kể cả chuyển giữa hai Techcombank. Không suy giao dịch từ biến động số dư. |
| Nghi chuyển nội bộ nhưng thiếu đầu đối ứng, nhiều cặp có thể ghép hoặc có phí | Chờ xác nhận. Không tạm hạch toán thành thu hay chi. |
| Cặp nội bộ rõ ràng | Một lệnh transfer, hai tài khoản khác nhau, đúng một OUT và một IN cùng số tiền. Liên kết cả hai sự kiện. Giai đoạn đầu yêu cầu xác nhận. |
| Thu hoặc chi đã xác định chắc chắn | Chỉ cho tự ghi sau khi chủ sở hữu phê duyệt chế độ đó và đáp ứng đủ điều kiện ở mục 4. |
| Engine từ chối, kể cả thiếu số dư, tràn số hoặc lịch sử không hợp lệ | Giữ lý do trong hàng chờ, không ghi một phần, không tự đổi số tiền, nguồn hoặc thứ tự thời gian. |

## 4. Chống trùng và nhận diện chuyển nội bộ

**Điều kiện tự ghi phải đồng thời đúng.** Chủ sở hữu đã bật tự động cho đúng ngân hàng và tài khoản. Nguồn được xác minh, mẫu đã duyệt, mã giao dịch ổn định, tài khoản duy nhất đang hoạt động, thời điểm và số tiền rõ ràng, có danh mục hợp lệ, không trùng, không còn khả năng hợp lý là chuyển nội bộ, phí hoặc hoàn tiền. Engine kiểm tra thành công. Không quyết định bằng một điểm tin cậy chung.

- Ưu tiên khóa gồm ngân hàng, phạm vi tài khoản và mã sự kiện ổn định của ngân hàng. Xác nhận phạm vi duy nhất trên mẫu thật trước khi dùng. [StatusBarNotification.getKey](https://developer.android.com/reference/android/service/notification/StatusBarNotification#getKey()) chỉ nhận diện bản thông báo Android, không bảo đảm nhận diện một giao dịch ngân hàng.
- Nếu không có mã đủ tin cậy, so khớp tài khoản, chiều, số tiền, thời điểm và mô tả đã rút gọn để **gợi ý** trùng. Không tự gộp hai giao dịch chỉ vì cùng số tiền và gần giờ. Hai khoản chi cùng giá trị có thể hợp lệ.
- Ưu tiên kiểm tra chuyển nội bộ trước thu/chi. Ghép hai thông báo trái chiều từ hai tài khoản thuộc chủ sở hữu bằng tham chiếu phù hợp, thông tin đối ứng, tiền và thời gian. Cho phép đến ngược thứ tự. Chỉ tiền và thời gian trùng nhau chưa đủ. Không tự ghi từng vế trong lúc chờ.
- Cặp quan sát được là VCB báo trừ và Techcombank báo cộng. Với một hoặc hai thông báo, luôn tìm chuyển thủ công đã nhập trước. Nếu tin thứ hai đến sau khi đã ghi, chỉ đối chiếu và liên kết với bản cũ sau xác nhận. Không giả định mọi chuyển liên ngân hàng có chung mã.
- Dùng một operation UUID ổn định cho một quyết định, tái dùng sau lỗi hoặc khởi động lại. Gắn một hoặc hai eventId thực có vào cùng operation UUID. Mã tham chiếu ngân hàng có thể thiếu. Không suy ra đã ghi chỉ từ receipt khi ID có tombstone.

## 5. Ranh giới tích hợp với Financial Core

**Mốc thiết kế trước bản 15.** [Engine tại baseline](../app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt) tạo lệnh thủ công và kiểm tra MANUAL khi replay. Unique `(source, external_reference)` trên header chưa đủ cho nhiều ngân hàng, sự kiện thiếu mã, hai thông báo trên một chuyển tiền và phát lại sau xóa.

- Tách cấu hình liên kết ví khỏi sự kiện chờ và liên kết sự kiện với operation UUID. Trạng thái nhập tối thiểu gồm chờ, đã ghi, đã liên kết giao dịch cũ, bỏ qua và lỗi cần xử lý. Thiết kế phải giữ được dấu chống trùng sau khi giao dịch bị xóa. Xem [đề xuất lưu trữ và migration 4.3](#phase43).
- Trước khi nhập thật, phê duyệt API có nguồn trong Engine. Dùng chung các quy tắc thu, chi và chuyển hiện có, bao gồm danh mục, thời gian, kiểm tra tràn, lịch sử và tombstone. Phân biệt sự kiện từ ngân hàng đã được xác nhận với giao dịch người dùng nhập hoàn toàn thủ công. Không dùng nguồn MANUAL để lách điều kiện replay.
- Engine điều phối một transaction Room chứa kiểm tra trùng, quyền xử lý sự kiện, tạo header và bút toán, ghi liên kết nguồn và cập nhật kết quả. Hai lần nhấn xác nhận hoặc worker chạy song song chỉ được commit một lần. Khi rollback, không được đánh dấu đã ghi. Sau gián đoạn phải tìm lại bằng khóa ổn định trước khi thử lại.
- Nếu cần schema mới, lập thiết kế riêng cho migration từ v3, bảo toàn đường từ v1 và v2, đối chiếu dữ liệu trước/sau và xét chính sách sửa, xóa giao dịch ngân hàng. Không dùng destructive fallback. Không thay đổi schema trong 3.8.5.
- Nhập thủ công tiếp tục hoạt động dù listener bị tắt. Có thể xác nhận, chỉnh gợi ý hoặc chọn giao dịch đã có. Không tự biến giao dịch nhập tay thành nguồn ngân hàng khi liên kết bằng chứng.

## 6. Quyền riêng tư và vận hành

Xử lý hoàn toàn trên máy. Không thêm quyền Internet, gửi dữ liệu, dùng phân tích đám mây hoặc yêu cầu mật khẩu, PIN hay OTP ngân hàng. Không lưu thông tin xác thực. Số tài khoản cần cho liên kết và xem lại chỉ được lưu dưới dạng mã hóa theo [mục 4.3](#phase43). Giữ [lịch sử gốc tự chọn của 4.2.1](PHASE421_IMPLEMENTATION_REPORT.md) độc lập với hàng chờ. Không sao chép toàn văn vào Room. Không đưa số tài khoản, thông báo, ghi chú, số tiền hay thông tin đối tác vào Logcat hoặc báo lỗi. Áp dụng ẩn số dư toàn cục cho hàng chờ. Không bật quyền tự động, không lấy mẫu từ điện thoại cá nhân nếu chưa được phép.

Cần duyệt thời hạn giữ gợi ý và dấu chống trùng, cách xóa dữ liệu khi thu hồi quyền, cách xử lý hàng chờ khi đổi liên kết và giới hạn hoạt động nền trên One UI. Khi mất quyền hoặc không bảo đảm đã nhận đủ thông báo, thông báo trạng thái cho người dùng, cho phép đối chiếu thủ công. Không cam kết thu nhận đầy đủ lịch sử ngân hàng.

## 7. Thứ tự và điều kiện nghiệm thu

**4.1 · GO cho thiết kế đã điều chỉnh.** Đã phân tích một ảnh với ba biến động, một quảng cáo và ghi nhận giới hạn do chủ sở hữu xác nhận. Không cần thêm giao dịch thử. Chủ sở hữu đã yêu cầu triển khai 4.2.

### 4.2 · Nhận và phân tích ngoại tuyến

- [Bản 0.3.0-alpha.8 (12)](PHASE42_IMPLEMENTATION_REPORT.md) có công tắc mặc định tắt, kiểm tra nguồn, [parser](PHASE42_NOTIFICATION_PARSER.md), lọc tin xác thực và quảng cáo, chống lặp cấp thông báo và màn hình xem kết quả. Không gọi ghi Engine.
- Yêu cầu 4.2 cần phục hồi sau khi tiến trình bị dừng, thay thế đề xuất chỉ giữ RAM của 4.1. Hộp thư dùng tệp mã hóa riêng trong noBackupFilesDir. Giữ dữ liệu đã trích, kể cả số dư sau giao dịch, tối đa 200 mục trong 7 ngày. Không lưu raw. Không đổi Room.
- Đang chờ [checklist S25 Ultra](PHASE42_REAL_DEVICE_CHECKLIST.md). Xác minh nguồn thực, trường Title/Text/BigText, vòng đời và hành vi One UI bằng giao dịch phát sinh tự nhiên. Không mở rộng sang Techcombank trừ hoặc yêu cầu giao dịch thử.

<a id="phase43"></a>

### 4.3 · Liên kết tài khoản ngân hàng với ví, chờ xác nhận và ghi qua Engine

Bản 14 hoàn tất liên kết. Bản 15 bổ sung kiểm tra trùng, ghép, duyệt, liên kết giao dịch đã có, lịch sử, dự kiến số dư và thông báo sau commit. Xem [audit](PHASE43_ACCOUNT_MAPPING_AUDIT.md).

Với V-OUT, chỉ đề xuất cặp ví khi nhận diện được ngân hàng đích và khớp đủ hai tài khoản. Với T-IN, tên ngân hàng sau `tai` là ngân hàng nhận. Để xác định ví gửi, cần đúng một V-OUT khớp cả hai dấu tài khoản, chiều, số tiền, ngân hàng đích và dấu tham chiếu. Khi thiếu căn cứ, chỉ gợi ý ví biến động nếu đủ điều kiện. Hai tin vẫn là hai mục kiểm tra riêng.

Chờ [kiểm tra thiết bị thật](PHASE43_REAL_DEVICE_CHECKLIST.md) và chủ sở hữu phê duyệt. Không chuyển sang 4.4.

- Chủ sở hữu đã duyệt phần ghi sau xác nhận. Xem [triển khai Room v5](PHASE43_IMPLEMENTATION_REPORT.md) và [kiểm thử nâng cấp](PHASE43_ACCEPTANCE_REPORT.md).
- Thực hiện mapping, hàng chờ bền, sửa gợi ý, từ chối, chọn riêng hay liên kết bản cũ, ghép chuyển và xác nhận. Mọi khoản ngân hàng mới cần duyệt rõ ràng. Không tự ghi. Engine kiểm tra lại và commit nguyên tử với liên kết cùng kết quả.
- Kiểm tra ba đường chuyển theo [kiến trúc mục 3.1](PHASE41_AUTOMATION_ARCHITECTURE.md). Hai tin ghép một chuyển. Một tin đủ hai đầu đã xác nhận chỉ tạo đề xuất. Không có tin thì nhập tay. Tin tới muộn phải tìm cả chuyển đã duyệt từ một tin và chuyển thủ công. Mỗi chuyển hợp lệ chỉ có một header, đủ OUT và IN.
- Thử đối soát số dư chỉ đọc theo đúng ví và thời điểm qua Engine. Bao phủ tin muộn, nhiều giao dịch cùng giây, khoản nhập tay, thiếu nhiều giao dịch và chênh lệch bù trừ. Cảnh báo khi lệch, báo chưa thể so khi thiếu mốc. Không tự chỉnh số dư hoặc sinh giao dịch.
- Kiểm tra nhấn lặp, nhập tay đồng thời, update khi đang duyệt, hai vế đảo thứ tự, lỗi ghi vế hai, thiếu tiền, lịch sử âm, ví lưu trữ, biên kỳ, xóa rồi phát lại và thay mapping. Kiểm tra dừng tiến trình thật trước/sau commit theo [giao thức dự án](PHASE37_FINAL_ACCEPTANCE.md). Yêu cầu không trùng, thiếu vế, sai ví, sai tiền, sai kỳ, mất dữ liệu hoặc ghi trước duyệt.

#### Liên kết trong Ví và Notification Inbox

Liên kết là tùy chọn. Ví dùng thủ công vẫn tạo, lưu, sửa và giao dịch được khi không liên kết, không cấp quyền đọc thông báo hoặc tắt thu nhận. Áp dụng cho cả ví mặc định và ví tạo thêm.

| Vị trí | Thao tác và kết quả |
|---|---|
| Tạo và chỉnh sửa ví | Trong [AccountEditorScreen](../app/src/main/kotlin/com/mymoney/app/ui/screens/account/AccountScreens.kt), ví ngân hàng (`BANK`) và tích lũy (`SAVINGS`) có nhóm **Liên kết ngân hàng**. Chọn **Techcombank** hoặc **Vietcombank**, nhập **Số tài khoản ngân hàng**, xem **Trạng thái liên kết** và đặt **Tiếp nhận giao dịch từ thông báo** cho riêng ví. Cho bỏ trống cả nhóm. Nếu đã bắt đầu liên kết, yêu cầu đủ ngân hàng và số hợp lệ trước khi lưu hoặc cho hủy thao tác. |
| Chi tiết ví | Trong `AccountDetailScreen`, hiển thị cùng bốn trường, cho xem/che số, bật/tắt thu nhận, chỉnh sửa và xác nhận hủy liên kết. Khóa loại ví, số dư đầu và ngày mở sau khi có lịch sử vẫn cho sửa liên kết. Hủy thao tác giữ nguyên liên kết cũ. |
| Tiền mặt | Ẩn toàn bộ nhóm trên cả ba màn hình với `CASH`. Loại khỏi danh sách liên kết và từ chối ghi mapping ở tầng nghiệp vụ. Nếu đổi loại sang tiền mặt còn được phép, yêu cầu xác nhận gỡ liên kết trong cùng lần lưu. |
| [Notification Inbox](../app/src/main/kotlin/com/mymoney/app/ui/screens/settings/NotificationSettings.kt) | Từ thông báo đã nhận diện, chọn **Liên kết với ví** cho tài khoản thực sự bị trừ hoặc được cộng. Hiển thị ngân hàng, số đã che, nút xem đầy đủ, danh sách ví hợp lệ đang hoạt động và công tắc của ví. Người dùng chọn ví, kiểm tra lại và nhấn **Xác nhận liên kết**. Không chọn sẵn ví đầu tiên, tạo ví mới hay coi số đối tác là của người dùng. Khi thay liên kết, hiển thị cả liên kết cũ và mới để xác nhận. |
| Giao dịch chờ | **Chọn ví cho giao dịch này** chỉ sửa đề xuất. Không tự lưu liên kết từ lựa chọn một lần. **Xác nhận liên kết** chỉ lưu cấu hình và đối chiếu lại. Người dùng vẫn cần duyệt từng giao dịch hoặc chọn liên kết với giao dịch cũ. |

| Trạng thái hiển thị | Ý nghĩa |
|---|---|
| **Chưa liên kết** | Ví chưa có cấu hình hoặc vừa hủy liên kết. Công tắc thu nhận chưa có hiệu lực. |
| **Đã liên kết** | Đã xác nhận ngân hàng và số tài khoản, thu nhận riêng đang bật. Hiển thị riêng tình trạng quyền Android và công tắc chung. |
| **Đã tắt thu nhận** | Giữ liên kết, ngừng gán thông báo cho ví. Tắt một ví không tắt các ví khác. Ví lưu trữ không đủ điều kiện nhận. |
| **Cần xác nhận** | Đề xuất liên kết chưa được duyệt, dữ kiện thiếu, mâu thuẫn, không có kết quả duy nhất hoặc liên kết đã thay đổi trong lúc duyệt. Hiển thị lý do và cho chọn lại. Không ghi đè cấu hình đã xác nhận bằng đề xuất. |

#### Định danh và lưu trữ

- [AccountEntity](../app/src/main/kotlin/com/mymoney/app/data/local/entity/AccountEntity.kt) hiện chứa UUID, loại, trạng thái hoạt động và thông tin mở sổ. Dùng `accounts.id` cho mọi ví. Không dựa vào tên, thứ tự, mô tả, khóa seed, từ “lương” hoặc loại tích lũy để suy đoán tài khoản ngân hàng.
- Dùng chung quy tắc chuẩn hóa cho nhập tay, Inbox và hai đầu chuyển. Giữ số dưới dạng **String**, kể cả số 0 đầu. Bỏ khoảng trắng thường và khoảng trắng không ngắt dòng khi nhập tay, sau đó kiểm tra theo [parser hiện tại](PHASE42_NOTIFICATION_PARSER.md) với 6–20 chữ số ASCII, không toàn 0. Đây là giới hạn kỹ thuật của mẫu hiện có. Không ép sang số nguyên, cắt ngắn, bỏ ký tự bất kỳ hoặc bổ sung chữ số bị che. Parser vẫn phải kiểm tra đúng cấu trúc mẫu trước khi chuẩn hóa.
- Mặc định chỉ hiện bốn số cuối, kể cả trên màn hình xác nhận. Chỉ hiện đầy đủ khi người dùng chủ động chọn xem, che lại khi rời màn hình hoặc ứng dụng chuyển nền. Không lưu số rõ vào trạng thái khôi phục Compose, tham số điều hướng, clipboard, thông báo do ứng dụng phát hoặc dữ liệu chẩn đoán xuất ra.
- [AccountVault](../app/src/main/kotlin/com/mymoney/app/notification/AccountVault.kt) dùng AES-GCM với IV mới mỗi lần mã hóa chuỗi, ràng buộc bản mã với bản ghi và ngân hàng. Dấu đối chiếu là HMAC-SHA256 trên mã ngân hàng và **toàn bộ** số chuẩn hóa, đóng khung từng trường theo độ dài. Dùng khóa riêng biệt trong Android Keystore, có phiên bản. Dấu không phụ thuộc ví, tên ví, IV hay thời điểm. Khi không xác minh được bản mã liên kết, ví đó không được gán. Ứng dụng chặn ghi liên kết mới cho tới khi xử lý liên kết lỗi, vẫn cho nhập giao dịch thủ công.
- Bảng Room `bank_account_mappings` lưu liên kết hiện hành. `wallet_id` là khóa chính và khóa ngoại tới `accounts.id`, `UNIQUE(bank, account_token)` chặn liên kết trùng kể cả khi lưu đồng thời. Lưu thêm số đã mã hóa kèm IV và phiên bản khóa, cờ thu nhận, UUID phiên bản liên kết và thời điểm xác nhận UTC epoch ms. Cho phép nhiều ví cùng ngân hàng khác số và cùng chuỗi số ở hai ngân hàng khác nhau. Liên kết tắt hoặc ví lưu trữ vẫn giữ chỗ cho đến khi hủy rõ ràng. Không tự chuyển quyền liên kết hoặc dùng REPLACE để chiếm liên kết của ví khác.
- [AccountManagementUseCase](../app/src/main/kotlin/com/mymoney/app/domain/account/AccountManagementUseCase.kt) và [AccountRepository](../app/src/main/kotlin/com/mymoney/app/data/repository/AccountRepository.kt) xử lý lưu ví và thay đổi liên kết nguyên tử trong Room. Nếu trùng, báo “Tài khoản ngân hàng này đã liên kết với ví khác”, giữ nguyên cả hai ví. Tách thay đổi cấu hình khỏi số dư và ledger. Khi hủy, xóa cấu hình hiện hành, giữ dấu chống phát lại và lịch sử quyết định đã ghi độc lập với bảng liên kết.
- [MyMoneyDatabase](../app/src/main/kotlin/com/mymoney/app/data/local/database/MyMoneyDatabase.kt) đã đăng ký đường nâng cấp 1 → 2 → 3 → 4 → 5 và xuất schema vào `app/schemas`. Migration 3 → 4 tạo bảng và chỉ mục trống, không suy liên kết từ seed. Mọi ví cũ mặc định **Chưa liên kết**, không cần tạo lại hoặc thiết lập lại. Không xóa DB khi thiếu migration. Giữ singleton, thao tác ngoài main thread và loại trừ sao lưu, chuyển thiết bị.

#### Đối chiếu sau parser

1. [BankParser](../app/src/main/kotlin/com/mymoney/app/notification/BankParser.kt) nhận nguồn đã xác minh, trích tài khoản biến động, chiều, nguồn và đích nếu có. Đối chiếu sau parser trên luồng nền. Không đọc Room trên callback, không tự mở rộng mẫu T-IN, V-IN, V-OUT hoặc bỏ bộ lọc bảo mật.
2. [Inbox v1](../app/src/main/kotlin/com/mymoney/app/notification/NotificationInbox.kt) chỉ có bốn số cuối và dấu có khóa trên số, chưa ghép ngân hàng vào dấu tài khoản. Không thể hiển thị lại số đầy đủ từ các trường này. Với tin cũ còn hạn, yêu cầu nhập đủ số và kiểm tra lại bằng dấu cũ cùng ngân hàng trước khi cho liên kết. Nếu không xác minh được, giữ chờ. Không khôi phục từ đuôi số hay quét lịch sử gốc. Với tin mới, giữ số tài khoản biến động đã mã hóa để người dùng có thể liên kết trực tiếp khi mở lại Inbox. Chỉ giữ dấu cần đối chiếu với đối tác. Áp dụng giới hạn hộp thư 200 mục, 7 ngày và quy tắc xóa khi thu hồi quyền. Xóa Inbox không xóa ví, liên kết người dùng đã lưu hay kết quả đã ghi.
3. Tra tất cả liên kết khớp ngân hàng và dấu đầy đủ trước khi xét điều kiện nhận. Chỉ điền ví vào giao dịch **chờ xác nhận** khi có đúng một kết quả đã xác nhận, thiết lập hoàn tất, ví tồn tại, đúng loại, còn hoạt động và bật thu nhận riêng. Quyền hệ thống và công tắc chung vẫn kiểm soát nhận tin mới. Công tắc chẩn đoán độc lập không cấp quyền gán ví. Không có hoặc có nhiều ứng viên thì để trống, yêu cầu chọn và xác nhận. Nếu ví tắt hoặc lưu trữ, nêu lý do, không tìm ví khác để thay thế.
4. Với chuyển nội bộ, kiểm tra độc lập ngân hàng và số đầy đủ ở cả nguồn OUT và đích IN. Ngân hàng phát tin chỉ xác định ngân hàng của tài khoản biến động. Cần căn cứ riêng cho ngân hàng đối ứng từ mẫu đã xác minh, thông báo đối ứng hoặc xác nhận của người dùng. Chỉ đề xuất chuyển khi hai đầu khớp hai ví khác nhau của chủ sở hữu và thỏa [quy tắc ghép](PHASE41_AUTOMATION_ARCHITECTURE.md). Thiếu một đầu, mâu thuẫn hoặc nhiều cách ghép thì giữ chờ, không tạm ghi thu hay chi.
5. Sau khi thêm, sửa, tắt, bật, hủy liên kết hoặc lưu trữ ví, đối chiếu lại tin chưa ghi và tin mới. Kiểm tra ID và phiên bản liên kết của từng đầu ngay trước khi duyệt trong transaction. Nếu quyết định đã cũ, kiểm tra kết quả commit theo UUID trước, yêu cầu duyệt lại khi chưa ghi. Không đổi ví trên giao dịch đã ghi, liên kết bản cũ, tombstone hoặc lịch sử. Không mở lại tin đã từ chối hay hết hạn.

#### Kiểm thử bổ sung bắt buộc trong 4.3

Dùng dữ liệu tổng hợp trong DB QA riêng, tối đa **1.000 giao dịch** mỗi bộ. Các ca dưới đây bổ sung cho kiểm thử Engine, rollback và phục hồi tiến trình ở trên. Mọi ca trước khi duyệt giao dịch phải có **0 header và 0 bút toán mới**.

| Ca | Thao tác | Kết quả cần kiểm tra |
|---|---|---|
| 01 | Tạo, chỉnh sửa, xem chi tiết BANK, SAVINGS, CASH và ví không liên kết | Hai loại ví ngân hàng có đủ trường. Tiền mặt không có trường hay đường liên kết từ Inbox. Nhập tay vẫn hoạt động. |
| 02 | Hai ví Techcombank khác số nhưng trùng bốn số cuối, đổi tên và đảo thứ tự | T-IN gán đúng ví theo đủ số. Chỉ có đuôi số thì cần xác nhận. Không suy ví lương hay tích lũy. |
| 03 | Nhập số có 0 đầu và khoảng trắng, mở lại, thử số toàn 0, quá ngắn/dài, ký tự lạ và số bị che | Giữ đúng chuỗi sau chuẩn hóa, từ chối dữ liệu sai. Hai số chỉ khác số 0 đầu vẫn khác nhau nếu đều hợp lệ. |
| 04 | Lưu đồng thời cùng ngân hàng và số từ hai ví, thử liên kết thứ hai trên cùng ví | Chỉ một liên kết thành công. Không thay ngầm hoặc tạo ví dở dang. Cùng số khác ngân hàng được phân biệt. |
| 05 | V-IN, V-OUT, T-IN khi chưa liên kết, có nhiều ứng viên, tắt riêng một ví hoặc lưu trữ ví | Không gán nhầm, nêu lý do và yêu cầu xác nhận. Ví đang bật khác vẫn hoạt động. VCB duy nhất cũng phải có liên kết hợp lệ. |
| 06 | Chọn ví một lần, hủy rồi xác nhận liên kết từ Inbox, khởi động lại, thử tin v1 | Chỉ lưu liên kết sau xác nhận. Tin mới còn hạn cho xem và liên kết, tin cũ không ghép theo đuôi. Không phát sinh giao dịch. |
| 07 | Sửa, tắt, bật, hủy rồi liên kết sang ví khác khi có cả tin đang duyệt và giao dịch đã ghi | Vô hiệu hóa duyệt cũ, tính lại gợi ý. Giữ nguyên ID, số dư, lịch sử, báo cáo và bằng chứng đã xử lý. |
| 08 | Chuyển VCB → Techcombank, một tin đủ hai đầu hoặc hai tin đến ngược thứ tự, thiếu ngân hàng đối ứng, hai đầu cùng ví, vế muộn | Chỉ đề xuất đúng cặp ví khác nhau. Ca mơ hồ giữ chờ. Sau duyệt chỉ một chuyển đủ hai vế, không đổi tổng tài sản hay thu chi. |
| 09 | Che/hiện số, đưa ứng dụng xuống nền, kiểm tra DB, tệp, Logcat, lỗi khóa, xóa Inbox và thu hồi quyền | Không lộ số đầy đủ ngoài thao tác xem. Không đối chiếu khi mất khóa, không mất dữ liệu tài chính hoặc gửi dữ liệu ra ngoài. |
| 10 | Cài mới, nâng cấp từ v1, v2, v3 có dữ liệu và mở lại | Bảng liên kết trống. So sánh ID, trạng thái thiết lập và lưu trữ, số dư mở sổ và hiện tại, lịch sử, tổng tài sản, thu chi, tombstone đã có, khóa ngoại, index, trigger và kiểm tra toàn vẹn. |

#### Kết quả kiểm tra phần liên kết ví · Bản Debug 14

Ngày 23/12/2026, build sạch, kiểm tra APK bằng aapt2, lint 0 lỗi, 7 cảnh báo và 1 gợi ý. APK `com.mymoney.app` giữ minSdk 26, targetSdk 37 và không khai báo quyền Internet. Đã chạy 49/49 kiểm thử JVM và 29/29 ca Android được chọn trên MyMoney384QA API 37. Không có ca bị bỏ qua trong danh sách chạy. Không chạy bộ stress vượt giới hạn 1.000 giao dịch.

- [Kiểm thử liên kết](../app/src/androidTest/kotlin/com/mymoney/app/notification/BankMappingIntegrationTest.kt) dùng Room trong RAM và tệp Inbox QA riêng. Bao gồm hai ví cùng đuôi, hai ngân hàng cùng số, tranh chấp khi lưu, mã hóa lỗi, liên kết cũ, tin đến ngược thứ tự và bảo toàn lịch sử. Không tìm thấy các số tài khoản mẫu đã kiểm tra trong Logcat của bộ chạy.
- [Migration](../app/src/androidTest/kotlin/com/mymoney/app/data/local/AccountMigrationTest.kt) kiểm tra đường từ v1, v2 và v3. Bộ v3 có giao dịch, bút toán, tombstone, số dư mở sổ và kiểm tra khi mở lại.
- [Giao diện](../app/src/androidTest/kotlin/com/mymoney/app/data/local/Phase383NavigationTest.kt) kiểm tra lưu và che số sau khi tạo lại Activity, xem rồi hủy liên kết, chọn ví một lần và xác nhận liên kết từ Inbox. Lần chạy đầu phát hiện hộp thoại xem số có thể đóng nhầm hộp thoại hủy vừa mở. Đã sửa và chạy lại đạt. Ca Inbox dùng dữ liệu tổng hợp và nguồn đọc tệp QA độc lập với quyền listener.
- Đã dừng tiến trình thật trước và sau commit bằng [giao thức Engine](../scripts/phase37_recovery.py) và sau khi lưu Inbox bằng [giao thức hộp thư](../benchmarks/results/phase42-20261222/recovery.py). Mở lại và kiểm tra lặp đều đạt. Chưa xác minh thông báo ngân hàng thực tế trên S25 Ultra. Kết quả này chỉ áp dụng cho phần đã triển khai của 4.3.

### 4.4 · Đánh giá điều kiện tự ghi

- Chỉ xem xét sau nghiệm thu 4.3 và phê duyệt riêng. Trước tiên chạy chế độ dự đoán không ghi trên tập độc lập, đối chiếu từng quyết định với người dùng theo ngân hàng, ví, mẫu và phiên bản. Công bố mẫu số, ca sai, bỏ sót, trùng và ca vẫn chờ. Không dùng điểm số chưa kiểm chứng.
- Chỉ cân nhắc thu/chi đơn giản đáp ứng đồng thời mục 4, có bằng chứng đủ theo phạm vi chủ sở hữu duyệt và có thể tắt riêng. Không áp dụng cho mẫu mới, sửa tay, thiếu mã mạnh, chuyển nội bộ, phí, rút tiền, hoàn tiền hoặc nghi trùng. Chưa đủ bằng chứng thì tiếp tục xác nhận thủ công.
- Đánh giá riêng từng mẫu có thông báo. T-IN thiếu thời điểm đầy đủ vẫn phải chờ. Loại khỏi tự ghi mọi chuyển nội bộ, kể cả đề xuất dựa trên một tin, và mọi ví còn lệch chưa giải quyết. Báo cáo riêng giao dịch phải nhập tay do nguồn không phát. Không lấy tỷ lệ nhận diện trên tin đã thấy làm tỷ lệ bao phủ toàn bộ giao dịch.
- Dùng lại đúng đường ghi 4.3. Kiểm tra mất quyền, thay khóa, đổi phiên bản, gián đoạn và phát lại. Bất kỳ sai lệch tài chính hoặc rò rỉ nào đều chặn tự ghi, chuyển về xác nhận hoặc ngừng nhận khi không an toàn.

**Giới hạn chung.** Dùng DB QA riêng, mẫu thật đã ẩn danh được cho phép và ca dựng gắn nhãn **Synthetic Test Data**. Mỗi bộ dữ liệu tích hợp tối đa **1.000 giao dịch**. Ưu tiên Unit Test parser và hồi quy theo thay đổi. Không chạy lại stress Financial Core trong 4.1. [384-01](KNOWN_ISSUES.md) tiếp tục theo dõi.

## 8. Quyết định cần chủ sở hữu phê duyệt

1. Hoàn tất [xác minh bản 4.2.1 trên S25 Ultra](PHASE421_REAL_DEVICE_CHECKLIST.md) và đánh giá lại phạm vi mẫu đã kiểm chứng.
2. Chủ sở hữu đã duyệt ghi từng giao dịch sau xác nhận trong 4.3. Phí, đối soát tự động và tự ghi vẫn ngoài phạm vi.
3. Chỉ ở 4.4 mới quyết định có cho phép tự ghi trong từng phạm vi hay tiếp tục duyệt tay. Không mặc định chuyển phase.

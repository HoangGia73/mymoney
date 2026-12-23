# Nghiệm thu Phase 3.8.3 cho sử dụng cá nhân ngày 15/12/2026

**GO cho một người dùng, tối đa 20 giao dịch/ngày, với bằng chứng đến 10.000 giao dịch.** Không phát hiện hồi quy nghiêm trọng cản trở công việc hằng ngày trong các kịch bản đã đo. Kết luận toàn dải 0–100.000 vẫn là NO-GO và được giữ bên dưới để đối chiếu.

## Vì sao điều chỉnh phạm vi

Ở mức tối đa 20 giao dịch/ngày, 1.000 giao dịch tương đương 50 ngày, 10.000 tương đương 500 ngày, 50.000 tương đương 2.500 ngày và 100.000 tương đương 5.000 ngày. Đây là quy đổi dung lượng, không phải mô phỏng phân bố theo ngày. Giữ fixture seed 381 để so sánh. Giới hạn theo ngày không giới hạn tổng lịch sử. Cần đánh giá lại khi sổ vượt 10.000 giao dịch hoặc xuất hiện chậm kéo dài.

Tiêu chí quyết định là tính đúng tài chính không đổi, thao tác hoàn thành và không có bằng chứng hồi quy nghiêm trọng làm gián đoạn sử dụng thường ngày. Đánh giá mức tăng tương đối cùng số mili giây tăng thực tế, lỗi, timeout và khả năng hoàn tất. Không đặt thêm ngưỡng đạt sau khi xem kết quả.

## Bằng chứng cho phạm vi mới

Đã khớp toàn bộ 110 tệp app/src với source-after.json, SHA-256 của APK với verification.txt và 314 tệp trong ba bộ bằng chứng. Đã đối chiếu XML cũ và hash cả hai APK trên emulator. Tái sử dụng UI, startup và hồi quy tài chính. Chạy mới Phase38BaselineTest với DatabaseTestRunner trên Pixel_9 debug ở 0, 1.000, 10.000, mỗi cỡ 20 phép đo × 30 mẫu sau 3 lượt làm nóng, tổng 1.800 mẫu. Dùng riêng DB QA, kiểm tra độc lập sau đo. Không sửa mã sản phẩm hay cấu hình.

### Khởi động và giao diện

[Startup](../benchmarks/results/phase383-20261215/startup.csv) có ba mẫu mỗi chế độ và cỡ. Dùng trung vị ms, không suy ra P95. TTID là hiển thị ban đầu. Mốc dữ liệu tính từ onCreate đến khung có dữ liệu Home và Ví. Hai đồng hồ khác gốc, không cộng với nhau.

| Giao dịch | TTID nguội | TTID ấm | Dữ liệu nguội | Dữ liệu ấm |
|---|---:|---:|---:|---:|
| 0 | 1.461 | 465 | 1.452 | 866 |
| 1.000 | 1.705 | 492 | 1.834 | 988 |
| 10.000 | 2.832 | 506 | 3.862 | 1.509 |

Ở 10k, TTID nguội tăng 158 ms và ấm tăng 103 ms so với 3.8.1. Dữ liệu nguội tăng 215 ms, dữ liệu ấm giảm 441 ms. Còn chờ đáng kể khi mở nguội. Mẫu nhỏ, khác phiên debug và probe nên chưa kết luận nguyên nhân.

[P95 giao diện tính bằng ms](../benchmarks/results/phase383-20261215/ui-comparison.csv), 30 mẫu mỗi ô áp dụng. Chuyển tab khi có snapshot và mở biểu mẫu được đo riêng với xử lý database. Dấu gạch chỉ khi không có bản ghi để chọn hoặc khớp tìm kiếm.

| Thao tác | 0 | 1.000 | 10.000 |
|---|---:|---:|---:|
| Trang chủ | 180 | 132 | 133 |
| Ví | 112 | 93 | 109 |
| Chi tiết tài khoản | 157 | 215 | 416 |
| Lịch sử | 203 | 217 | 215 |
| Tìm kiếm có kết quả | — | 118 | 164 |
| Mở form thêm | 181 | 166 | 133 |
| Mở form sửa | — | 149 | 150 |
| Chuyển sang form chuyển tiền | 82 | 79 | 68 |

Có 11/35 ô UI tăng P95 trên 10%. Bộ rỗng tăng ở chi tiết, thống kê, cài đặt, trang chủ và lịch sử. 1k tăng ở thống kê và cài đặt. 10k tăng ở thống kê, cài đặt, lịch sử và cuộn. Mức tăng lớn nhất khoảng 54 ms. 10k mở lịch sử 167 → 215 ms, cuộn 52 → 65 ms, mở chi tiết 1.465 → 416 ms. Không ghi nhận lỗi hay timeout trong các lượt này. [FrameMetrics](../benchmarks/results/phase383-20261215/frames.csv) cho thấy rủi ro giật hình thật sự trên debug, ở 10k tỷ lệ trễ deadline tăng 59,7% → 83,6%, dù P95 frame giảm 104,5 → 100,5 ms và max giảm 1.251 → 217 ms. Chưa xác nhận độ mượt trên máy thật.

### Đọc và ghi thực tế

[P95 backend tính bằng ms, có min, median, max và đối chiếu 3.8.2](../benchmarks/results/phase383-personal-20261215/comparison.csv). Ghi được đo qua Engine đến khi trả thành công sau commit. Chuẩn bị và dọn fixture nằm ngoài đồng hồ. Tại 0, sửa và xóa có bản ghi tạm chuẩn bị trước từng lượt. Không đo trọn thời gian từ chạm nút đến phản hồi UI.

| Tác vụ | 0 | 1.000 | 10.000 |
|---|---:|---:|---:|
| Dashboard | 10,3 | 29,3 | 144,1 |
| Lịch sử | 9,6 | 10,8 | 15,9 |
| Tìm kiếm | 12,8 | 7,0 | 55,9 |
| Thêm thu | 10,8 | 21,4 | 124,3 |
| Thêm chi | 9,0 | 20,1 | 125,9 |
| Sửa | 7,5 | 28,8 | 162,6 |
| Xóa | 22,2 | 22,5 | 331,9 |
| Chuyển khoản | 16,0 | 25,4 | 131,5 |

Hai trong 60 ô tăng trên 10% so với 3.8.2, đều ở bộ rỗng. Lọc ngày 8,2 → 16,6 ms và xóa 17,0 → 22,2 ms. Ở 10k, xóa có median 190 ms, P95 332 ms và max 432 ms. Vượt mốc tham chiếu 200 ms của 50k nhưng cải thiện so với 933 ms ở 10k trước đây. Khác phiên chạy nên không quy toàn bộ thay đổi cho tối ưu UI.

## Cổng tài chính giữ nguyên

| Nhóm | PASS | FAIL | SKIPPED | BLOCKED | Nguồn |
|---|---:|---:|---:|---:|---|
| Build, APK, lint | 3 | 0 | 0 | 0 | Tái sử dụng |
| Unit | 28 | 0 | 0 | 0 | Tái sử dụng |
| Instrumentation | 68 | 0 | 0 | 0 | Tái sử dụng |
| Kill thật trước và sau commit | 2 | 0 | 0 | 0 | Tái sử dụng |
| Audit DB toàn dải | 5 | 0 | 0 | 0 | Tái sử dụng |
| Phiên backend cá nhân hoàn tất | 3 | 0 | 0 | 0 | Chạy mới |
| Audit DB cá nhân | 3 | 0 | 0 | 0 | Chạy mới |

[Kiểm thử tài chính](../benchmarks/results/phase383-20261215/verification.txt) gồm 10.000 thao tác ngẫu nhiên, 900 yêu cầu đồng thời và 70 vòng tranh chấp. Không cộng lại ca con. **Financial mismatch = 0.** [Audit mới](../benchmarks/results/phase383-personal-20261215/final-qa-integrity.json) xác nhận schema v3, integrity_check, foreign_key_check, metadata mở sổ, lịch sử, hai vế chuyển, tổng tài sản và thu chi. Snapshot kiểm tra trước và sau mỗi bộ đo khớp nhau.

## Miễn trừ có giới hạn và nợ kỹ thuật

- Không dùng các ngưỡng P95 tại 50k để chặn nghiệm thu cá nhân. Sáu chỉ tiêu backend còn trượt là Dashboard 300 ms, thu và chi mỗi loại 150 ms, chuyển, sửa và xóa mỗi loại 200 ms. Hai ngưỡng TTID nguội 2.000 ms và ấm 500 ms cũng còn trượt. Kết quả gốc giữ nguyên.
- Tạm chấp nhận nợ hiệu năng 50k và 100k, gồm giật hình, startup, timeout trong phiên đo dài và chi tiết tài khoản P95 đối chứng 8,43 giây tại 100k. [Audit toàn dải](../benchmarks/results/phase383-20261215/final-audit/final-qa-integrity.json) đạt cả năm cỡ, không phát hiện hỏng dữ liệu. Chưa chứng minh ổn định dài hạn ở 50k–100k. Không miễn trừ crash, ANR thực tế, lỗi ghi, trùng giao dịch hay sai số dư ở bất kỳ cỡ nào.
- Giữ cảnh báo tăng P95 trên 10% để theo dõi. Không yêu cầu giải quyết toàn bộ cảnh báo ngoài phạm vi cá nhân để ra quyết định này. Giữ nguyên 57 trường hợp chưa rõ nguyên nhân. Chưa đo fully interactive hoặc release trên thiết bị thật.

Dừng sau nghiệm thu cá nhân, chưa triển khai Phase 3.8.4.

---

## Hồ sơ nghiệm thu ban đầu trên toàn dải 0–100.000 giao dịch

## A. Tóm tắt

**NO-GO cho nghiệm thu hiệu năng.** Kiểm thử tính đúng đạt. Rủi ro cao tái hiện ở 100k, gồm P95 mở chi tiết tài khoản 8,43 giây trong đối chứng. Không dùng mức giảm cấp phát để phủ nhận thời gian chờ tăng.

## B. Xác minh đầu vào

D:/Code/MyMoney, main 3e5d08e, cây thay đổi chưa commit của 3.8.2. Đọc sáu tài liệu gốc, đối chiếu mã và phương pháp. Kiểm tra SHA-256 trước và sau cho 106 tệp 3.8.1 và 71 tệp 3.8.2. Baseline 28 unit và 61 instrumentation được đối chiếu theo lớp và tên. Schema Room v3, com.mymoney.app 0.3.0-alpha.7 (11), không đổi phụ thuộc. Không commit, push hay reset.

## C. Điều tra 3.8.2

[Phân loại 64/105 ô](PHASE383_REGRESSION_INVESTIGATION.md) trước khi tối ưu. Có 7 BENCHMARK VARIABILITY, 57 INCONCLUSIVE, 0 CONFIRMED REGRESSION, 0 RESOLVED và 0 BLOCKED. Đối chứng riêng 480 mẫu thu và chuyển tiền không tái hiện nhất quán mức tăng 26,0% và 36,6% ở 50k. Không suy diễn đã giải quyết.

## D. Kiểm toán Compose

[10 màn hình và luồng](PHASE383_UI_PERFORMANCE_AUDIT.md). Đếm SideEffect ở các phạm vi đã chọn, có cả dựng lần đầu. Đo FrameMetrics, ART allocation, GC và truy vấn trên Pixel_9 API 37 debug. Chưa tách thời gian chặn main bằng trace.

## E. Trạng thái và tải dữ liệu

[Chi tiết thay đổi và kiểm tra](PHASE383_UI_OPTIMIZATION.md). Thu thập theo màn hình và vòng đời, thay lượt đọc cũ khi đổi bộ lọc, khôi phục lựa chọn qua recreate. Khóa nhấn lưu lặp trước khi khởi chạy, giữ UUID khi lỗi. Không thay đường ghi của Engine.

## F. Lịch sử và chi tiết tài khoản

Giữ keyset, giới hạn trang 250, tách nhóm ngày khỏi main, giữ khóa và phân loại dòng. Với dữ liệu, median dòng được dựng khi mở tài khoản giảm 250 → 4. Phân trang kiểm tra cả sau ghi, khi nhấn lặp và sau kill. Kiểm tra kill dùng DB QA và đọc lại trang, không chứng minh phục hồi chính xác vị trí pixel.

## G. Trang chủ và Ví

Giữ snapshot kỳ hiện tại chung. Phát chờ khi nhận invalidation. 50k P95 chuyển Trang chủ 181,5 → 181,9 ms, Ví 116,5 → 107,2 ms. Tính lại Dashboard trên Engine 1.856,89 → 2.214,23 ms. Không cắt kiểm tra lịch sử. Kiểm tra liên màn hình xác minh kết quả sau cập nhật, không định lượng độ trễ giữa commit và thông báo Room.

## H. Dựng UI và khung hình

50k P95 frame 117,8 → 168,3 ms. Trễ deadline 1.279/3.498 → 2.776/3.297. Chi tiết giảm cấp phát median 40,49 → 20,33 MB. Màn lịch sử tăng 2 → 3 lần áp dụng thân composable khi mở ở trung vị. Không có cải thiện đồng đều.

## I. Đối chiếu hiệu năng

[Bảng chi tiết và các mục tiêu](PHASE383_PERFORMANCE_COMPARISON.md). Trong 61 cặp UI, 26 giảm P95, 30 tăng trên 10%, 5 còn lại tăng tối đa 10%. Đối chứng riêng tái hiện 4/8 cảnh báo ở 50k và 8/11 ở 100k. Backend 50k đạt 4/10 mục tiêu gồm thống kê tháng, năm, lịch sử và tìm kiếm. Chưa đạt Dashboard, thu, chi, chuyển, sửa và xóa. Khởi động nguội và ấm đều trượt đích. Các phép đo không đạt vẫn được giữ nguyên.

## J. Toàn vẹn tài chính

10.000 thao tác, 7.419 chấp nhận và 2.581 bị từ chối, 0 sai lệch. Chín nhóm 100 yêu cầu và 10 × 7 tranh chấp đều qua. Kiểm tra số dư lịch sử không âm, số dư mở, hai vế chuyển, tổng tài sản, thu chi, kỳ 10–9 tại Asia/Ho_Chi_Minh, Long và overflow trong suite và audit. Tái lập độc lập 161.000 giao dịch QA trên năm cỡ, kiểm tra integrity_check, foreign_key_check, metadata và không sót dữ liệu thử. Hai lần audit cùng fixture không cộng đôi. [Bộ đếm và xác minh](../benchmarks/results/phase383-20261215/verification.txt).

## K. Ma trận hồi quy

| Nhóm | PASS | FAIL | SKIPPED | BLOCKED |
|---|---:|---:|---:|---:|
| Clean assembleDebug | 1 | 0 | 0 | 0 |
| APK debug và aapt | 1 | 0 | 0 | 0 |
| lintDebug | 1 | 0 | 0 | 0 |
| Unit cũ | 28 | 0 | 0 | 0 |
| Instrumentation cũ | 61 | 0 | 0 | 0 |
| Instrumentation mới | 7 | 0 | 0 | 0 |
| Dừng tiến trình thật trước/sau commit | 2 | 0 | 0 | 0 |
| Audit DB cuối | 5 | 0 | 0 | 0 |
| Ngưỡng backend 50k | 4 | 6 | 0 | 0 |
| Ngưỡng khởi động 50k | 0 | 2 | 0 | 0 |

Randomized, concurrency, race, thử lại khi lỗi và phân trang là ca con, không cộng lại. Lint 0 lỗi, 5 cảnh báo và 1 gợi ý, chỉ khác số dòng gợi ý. Thông báo Unsafe từ protobuf của runner không phải cảnh báo lint. Các lượt benchmark timeout và lỗi công cụ được lưu riêng, không tính là ca thành công. [Nhật ký và quy trình](../benchmarks/results/phase383-20261215/README.md).

## L. Tệp thay đổi so với cây đầu vào

- MainActivity, Finance, AccountViewModels, MyMoneyApp, OverviewViewModel, TransactionViewModels, AccountScreens, TransactionScreen, AccountManagementUseCase, AccountModels, FinancialEngine và TransactionManagementUseCase trong main.
- FinancialQaActivity, Phase38BenchmarkActivity trong debug. ProcessRecoveryTest và ba tệp mới Phase383NavigationTest, Phase383PageRecovery, Phase383RegressionTest trong androidTest.
- benchmarks/phase383/Phase383UiTest.kt, benchmarks/results/phase383-20261215/, scripts/phase383_*.py và năm tài liệu docs/PHASE383_*.md. Các thay đổi DAO và repository có từ trước. git diff --check sạch.

## M. Rủi ro và giới hạn

Chưa xác định nguyên nhân cho 57 ô cũ và nhiều cảnh báo mới. Phiên dài 100k có lần hết thời gian chờ. 50k phải đo lại khởi động ấm do UNKNOWN. Nhiều mốc bị ảnh hưởng bởi bản debug, probe, scheduling và bộ nhớ đệm. Chưa đo fully interactive, độ trễ chạm đến commit, trace main theo stack, peak memory, rò rỉ, tải dài hoặc release trên máy thật.

## N. Quyết định

**NO-GO.** Rủi ro cao lặp lại trong đối chứng lớn và hai ngưỡng khởi động đều trượt. Chưa đủ cơ sở chấp nhận hiệu năng. Quyết định này không phủ nhận kết quả kiểm tra tính đúng.

## O. Khuyến nghị trước 3.8.4

Ưu tiên trace riêng lúc mở tài khoản, đổi kỳ Thống kê, tìm kiếm và startup. So sánh từng thay đổi với đối chứng xen kẽ cùng cỡ dữ liệu, tách thời gian Room, lịch coroutine, dựng layout và GC. Đo lại các ngưỡng và chạy lại hồi quy sau khi xử lý. Chờ người dùng duyệt, chưa triển khai 3.8.4.

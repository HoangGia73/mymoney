# Phase 3.8.2 — So sánh hiệu năng

## Phương pháp

Đối chiếu JSON gốc [08/12](../benchmarks/results/phase38-20261208/) với [15/12](../benchmarks/results/phase382-20261215/). Pixel_9 API 37 x86_64, 4 CPU, 1080×2424, 420 dpi, NVIDIA GTX 1650, debug. Cấu hình AVD 2.048 MB, Android báo khoảng 4.006.180 kB như phiên tham chiếu. Seed 381, cùng phân bố và đồng hồ giả lập 08/12 cho backend, cùng callback đếm SQL. Mỗi ô 3 lượt làm nóng và 30 lượt đo. Median là trung bình hai giá trị giữa, P95 là mẫu thứ 29 sau sắp tăng. Chênh lệch bằng cũ trừ mới, tỷ lệ chia cho cũ. Số dương là nhanh hơn.

[comparison.csv](../benchmarks/results/phase382-20261215/comparison.csv) có 105 dòng gồm min, median, P95, max trước và sau, chênh lệch tuyệt đối và phần trăm cho từng đại lượng, CPU, GC, số truy vấn khi có. 100 ô backend tương ứng 3.000 mẫu, 5 ô chi tiết tài khoản thêm 150 mẫu. Chẩn đoán Account Detail tắt callback như baseline, đo từ lúc yêu cầu đến lần phát đầu. Kết quả mới trả trang đầu và tổng toàn kỳ, kết quả cũ mang theo toàn bộ lịch sử. Đây không phải so sánh tốc độ tải hết các trang.

Emulator ngắt khi chạy 100k lần đầu, adb trả 255. Bốn JSON đầu đã ghi completed=true và qua kiểm tra sau đo. Lưu 15 ô dở trong interrupted-phase38-results-100000.json, không ghép mẫu. Khởi động lại cùng AVD, xác minh GPU, chạy mới toàn bộ 100k và dùng duy nhất lần đủ 20 ô. Dashboard P95 lượt ngắt 7.566 ms, lượt mới 5.158 ms. Khác biệt phiên đo đáng kể. Lỗi compile1 khi sửa đồng thời chữ ký constructor đã hết ở compile2.

## Kết quả tại 50.000 giao dịch

Đơn vị ms. Truy vấn là median số câu lệnh callback quan sát, gồm cả điều khiển transaction. Ô đích trống khi không có ngưỡng công bố.

| Thao tác | Median cũ → mới | P95 cũ → mới | Giảm ms | Giảm % | SQL | Đích P95 |
|---|---:|---:|---:|---:|---:|---|
| dashboard_snapshot | 2225.77 → 1481.91 | 2636.00 → 1856.89 | +779.11 | +29.6% | 24.0 → 25.0 | 300 FAIL |
| all_account_balances | 1586.66 → 1498.69 | 1957.99 → 1581.69 | +376.30 | +19.2% | 11.0 → 11.0 |   |
| net_worth | 1520.87 → 1469.60 | 2062.13 → 1581.72 | +480.41 | +23.3% | 11.0 → 11.0 |   |
| account_balance | 956.35 → 964.36 | 1394.27 → 1025.67 | +368.60 | +26.4% | 11.0 → 11.0 |   |
| monthly_statistics | 301.32 → 308.49 | 349.57 → 326.56 | +23.01 | +6.6% | 10.0 → 10.0 | 300 FAIL |
| yearly_statistics | 421.25 → 328.17 | 583.02 → 361.54 | +221.48 | +38.0% | 10.0 → 10.0 | 500 PASS |
| history_latest_250 | 266.15 → 6.31 | 362.42 → 10.57 | +351.85 | +97.1% | 1.0 → 1.0 | 200 PASS |
| history_search | 313.13 → 31.24 | 492.99 → 34.50 | +458.49 | +93.0% | 1.0 → 1.0 | 300 PASS |
| history_account | 411.47 → 6.14 | 653.35 → 11.07 | +642.28 | +98.3% | 1.0 → 1.0 |   |
| history_category | 83.63 → 6.95 | 114.01 → 10.92 | +103.09 | +90.4% | 1.0 → 1.0 |   |
| history_dates | 87.39 → 6.10 | 156.95 → 10.19 | +146.76 | +93.5% | 1.0 → 1.0 |   |
| transaction_detail | 2.13 → 1.77 | 3.98 → 3.07 | +0.91 | +22.9% | 1.0 → 1.0 |   |
| create_income | 855.71 → 1476.68 | 1244.47 → 1567.99 | -323.53 | -26.0% | 27.0 → 27.0 | 150 FAIL |
| create_expense | 1017.35 → 1472.06 | 1989.99 → 1929.32 | +60.67 | +3.0% | 27.0 → 27.0 | 150 FAIL |
| transfer | 891.97 → 1496.57 | 1199.83 → 1638.43 | -438.59 | -36.6% | 26.0 → 26.0 | 200 FAIL |
| edit_transaction | 1566.35 → 959.61 | 2821.98 → 1101.66 | +1720.32 | +61.0% | 28.5 → 29.0 | 200 FAIL |
| delete_transaction | 1350.65 → 908.89 | 1781.13 → 1095.66 | +685.47 | +38.5% | 20.0 → 21.0 | 200 FAIL |
| update_opening | 908.80 → 808.78 | 1535.50 → 1109.61 | +425.89 | +27.7% | 21.0 → 21.0 |   |
| archive_account | 131.49 → 139.83 | 137.64 → 166.31 | -28.67 | -20.8% | 20.0 → 20.0 |   |
| reopen_first_overview_os_cache_warm | 1329.84 → 967.74 | 1599.74 → 1219.47 | +380.27 | +23.8% | 21.0 → 22.0 |   |

## Chi tiết tài khoản

| Giao dịch | Dòng lịch sử cũ → mới | Median ms cũ → mới | P95 ms cũ → mới | Giảm P95 |
|---:|---:|---:|---:|---:|
| 0 | 0 → 0 | 9.03 → 7.79 | 12.78 → 15.45 | -20.9% |
| 1000 | 799 → 250 | 24.25 → 20.15 | 36.33 → 28.73 | +20.9% |
| 10000 | 7999 → 250 | 138.44 → 115.31 | 177.99 → 123.92 | +30.4% |
| 50000 | 39999 → 250 | 1610.22 → 880.52 | 1827.77 → 1146.87 | +37.3% |
| 100000 | 79999 → 250 | 6213.16 → 2564.09 | 6569.37 → 3137.59 | +52.2% |

DAO lấy thêm tối đa một dòng thăm dò. Đối chiếu toàn bộ các ID ngoài đồng hồ đo. Tổng báo cáo và số dư không phụ thuộc trang. Tại 100k, Dashboard tạo tối đa 5 header đầy đủ thay vì 100.000, cộng thêm các dòng báo cáo trong kỳ. Timeline phục vụ kiểm tra vẫn có 139.999 bút toán. Không suy ra số hàng SQLite đã thăm từ số object trả về.

## Điều tra các trường hợp tăng P95 trên 10%

Có 64/105 ô trong [regressions.csv](../benchmarks/results/phase382-20261215/regressions.csv). Tệp này giữ số liệu từng ô, kể cả các thao tác có thời gian tuyệt đối nhỏ. Không loại ngoại lệ.

- 0 và 1k có 20 và 17 ô tăng. Trong đó lần lượt 19 và 14 ô cũng tăng median trên 10%. Hiện tượng xuất hiện ngay trên các truy vấn không sửa như số dư đơn. Lượt đầu chạy sau build, host còn ít RAM, Gradle daemon được dừng lúc vào bộ 10k. Đây là điều kiện gây nhiễu khả dĩ, chưa chứng minh quan hệ nhân quả. Các truy vấn báo cáo mới tốn chi phí thiết lập ngay cả khi không có dữ liệu. Trên bộ rỗng truy vấn phân trang không có lợi thế dừng sớm.
- 10k có 13 ô tăng. P95 tạo chi 1.000,7 ms so với median khoảng 404 ms, xóa 933,2 so với khoảng 250 ms. Archive không đổi cũng tăng 28,4 → 256,4 ms. Tìm kiếm chuỗi thưa vẫn có thể phải nối nhiều tài khoản trước khi đủ kết quả. Cần phân biệt đuôi dài do môi trường và chi phí thực của kiểu join này.
- 50k có 3 ô tăng. Tạo thu và chuyển tiền tốn khoảng 1.647 và 1.676 ms CPU median so với 1.060 và 977. GC chuyển tiền tăng từ 47 lên 240 sự kiện trong 30 mẫu. Chi phí chung đọc timeline vẫn chi phối. Archive dùng đường đọc không sửa tăng khoảng 29 ms. Việc giảm số lần phát lại ở Kotlin chưa đảm bảo giảm thời gian đầu cuối.
- 100k có 11 ô tăng. Đường đọc tổng tài sản không thay thuật toán cũng tăng CPU median từ 2.396 lên 4.375 ms và GC từ 86 lên 310. Ngay trong lượt mới, mở lại + Dashboard có P95 3.347 ms thấp hơn Dashboard 5.158 ms. Không dùng chênh lệch này để kết luận mở lại nhanh hơn. Chi phí cấp phát, JIT, SQLite cache và tải host chưa tách biệt. Xóa có P95 7.313 ms so với 4.048 ms cũ, trong khi sửa giảm từ 7.667 xuống 3.328 ms. Cần theo dõi riêng xóa, không gộp chung hai thao tác.

## Đối chứng bổ sung trong cùng tiến trình

[paired.csv](../benchmarks/results/phase382-20261215/paired.csv) và [mẫu thô](../benchmarks/results/phase382-20261215/phase382-control.json) dùng Engine lấy bằng git show 3e5d08e, đổi tên lớp chỉ trong androidTest. Tất cả phương thức repository mà Engine cũ gọi giữ đường đọc cũ. Chạy luân phiên AB/BA trên cùng DB và cùng clock, dọn đúng UUID thử nghiệm ngoài đồng hồ, 3 làm nóng + 30 mẫu mỗi biến thể, mỗi cỡ và mỗi thao tác. Đối chiếu cả snapshot, không chỉ net worth. So sánh này kiểm soát tốt hơn khác biệt giữa phiên nhưng hai biến thể chia sẻ JIT, bộ nhớ và cache SQLite. Không thay thế bảng chính hoặc dùng để đổi trạng thái đích.

| N | Thao tác | Median gốc → mới (ms) | P95 gốc → mới (ms) | Giảm P95 |
|---:|---|---:|---:|---:|
| 0 | dashboard_snapshot | 7.68 → 7.60 | 12.07 → 14.61 | -21.1% |
| 0 | create_income | 6.19 → 6.44 | 8.28 → 8.40 | -1.4% |
| 0 | create_expense | 5.84 → 5.79 | 10.07 → 9.30 | +7.7% |
| 0 | transfer | 5.06 → 4.94 | 7.10 → 6.94 | +2.2% |
| 1000 | dashboard_snapshot | 28.97 → 18.83 | 67.72 → 34.86 | +48.5% |
| 1000 | create_income | 15.36 → 15.87 | 20.50 → 20.76 | -1.3% |
| 1000 | create_expense | 17.34 → 17.11 | 48.64 → 29.19 | +40.0% |
| 1000 | transfer | 16.47 → 17.31 | 29.56 → 32.51 | -10.0% |
| 10000 | dashboard_snapshot | 210.81 → 126.97 | 272.25 → 151.95 | +44.2% |
| 10000 | create_income | 116.59 → 118.66 | 228.57 → 165.14 | +27.8% |
| 10000 | create_expense | 137.45 → 131.48 | 229.87 → 174.38 | +24.1% |
| 10000 | transfer | 112.61 → 110.10 | 170.71 → 151.54 | +11.2% |
| 50000 | dashboard_snapshot | 1425.64 → 930.47 | 1581.01 → 1331.21 | +15.8% |
| 50000 | create_income | 793.85 → 819.08 | 1007.84 → 967.08 | +4.0% |
| 50000 | create_expense | 885.86 → 902.68 | 1052.92 → 1274.39 | -21.0% |
| 50000 | transfer | 803.78 → 799.14 | 993.18 → 917.73 | +7.6% |
| 100000 | dashboard_snapshot | 4447.69 → 3211.49 | 5928.81 → 4083.49 | +31.1% |
| 100000 | create_income | 2398.27 → 2428.76 | 3877.36 → 3341.45 | +13.8% |
| 100000 | create_expense | 2371.92 → 2357.29 | 2458.56 → 2435.14 | +1.0% |
| 100000 | transfer | 2423.34 → 2390.61 | 2770.18 → 2783.67 | -0.5% |

Ở 50k và 100k, Dashboard nhanh hơn trong hai lượt đối chứng cùng tiến trình. Tạo thu và chuyển tiền không tái hiện mức chậm của bảng chính. Tuy nhiên P95 tạo chi ở 50k tăng từ 1.053 lên 1.274 ms trong khi median chỉ tăng khoảng 2%. Ở 100k tạo chi xấp xỉ ngang nhau. Không có bằng chứng đủ mạnh để tuyên bố mọi thao tác ghi đều nhanh hơn. Các chỉ số thời gian vẫn chịu ảnh hưởng của full replay, truy vấn kiểm tra toàn cục, GC và phiên emulator. Đối chứng này không đo lại sửa, xóa hoặc toàn bộ giao diện.

Trong đối chứng, Dashboard rỗng tăng P95 khoảng 21%. Không có header để tiết kiệm materialization trong khi vẫn phải truy vấn danh mục, kỳ và recent. Ở 1k chuyển tiền tăng xấp xỉ 10% với median tăng dưới 1 ms. Không bỏ số liệu này khi diễn giải bộ nhỏ.

## Khởi động ở 50.000 giao dịch

[30 mẫu mỗi chế độ sau 3 lượt làm nóng](../benchmarks/results/phase382-20261215/startup-50000.json) và [tóm tắt](../benchmarks/results/phase382-20261215/startup-summary.csv). am start -W xác nhận COLD/WARM. 30 PID khác nhau cho cold, một PID cho warm. So với 3 mẫu mỗi chế độ của 3.8.1, chỉ so trực tiếp median, không ước tính P95 cũ.

| Tín hiệu | Median cũ → mới (ms) | Min / P95 / max mới (ms) | Đích sơ bộ |
|---|---:|---:|---|
| Android TotalTime lạnh | 1.324 → 1.105 | 1.006 / 1.399 / 1.400 | 2.000 PASS |
| Android TotalTime ấm | 281 → 269,5 | 231 / 349 / 362 | 500 PASS |
| onCreate đến khung dữ liệu lạnh | 10.051 → 3.029 | 2.645 / 3.366 / 3.592 | Không có ngưỡng riêng |
| onCreate đến khung dữ liệu ấm | 5.144 → 1.742 | 1.558 / 2.200 / 2.259 | Không có ngưỡng riêng |

Số lần đọc timeline đến khung dữ liệu giảm từ 5 xuống 1 khi lạnh và 3 xuống 1 khi ấm, kiểm tra bằng callback SQL. Activity dùng giờ hệ thống như protocol gốc, nên kỳ ngày 15/12 khác kỳ 08/12 và không có giao dịch seed trong kỳ mới. Đây là yếu tố gây nhiễu cho so sánh khung dữ liệu. Đo backend dùng cùng clock cố định. TotalTime chỉ phản ánh hiển thị ban đầu. Fully interactive, peak memory thực, leak, recomposition, cold disk cache, thiết bị vật lý và release đều NOT MEASURED. Lượt này không lặp lại journey UI riêng hoặc trace CPU 3.8.1.

## Điều tra riêng thao tác xóa

Trong lượt chính 100k, median ba nhóm 10 mẫu của Engine mới lần lượt là 4.289, 4.660 và 3.308 ms. Engine gốc 3.829, 3.680 và 3.688 ms. Tổng số GC mới giảm từ 172 xuống 111 nhưng thời gian từng mẫu dao động lớn. Để tách ảnh hưởng phiên chạy, chạy thêm đối chứng AB/BA, 3 làm nóng + 30 mẫu mỗi bên. Tạo thu chuẩn bị và dọn tombstone nằm ngoài đồng hồ như harness gốc. Kiểm tra header đã biến mất và trạng thái cuối, rồi audit lại đủ năm DB.

| N | Median gốc → mới (ms) | P95 gốc → mới (ms) | Giảm P95 |
|---|---:|---:|---:|
| 10.000 | 189,59 → 125,16 | 221,83 → 153,66 | 30,7% |
| 100.000 | 3.701,25 → 2.587,98 | 3.857,61 → 2.650,67 | 31,3% |

[Mẫu gốc của đối chứng](../benchmarks/results/phase382-20261215/phase382-delete.json) và [tổng hợp](../benchmarks/results/phase382-20261215/paired-delete.csv). Không tái hiện được mức tăng của lượt chính ở hai kích thước. Kết quả phù hợp với giả thuyết chi phí phiên đo khác nhau, chưa xác định nguyên nhân duy nhất của các mẫu chậm. Giữ nguyên kết quả chính và tình trạng không đạt đích 50k.

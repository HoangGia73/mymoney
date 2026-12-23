# 3.8.3 — So sánh hiệu năng

[Thư mục mẫu](../benchmarks/results/phase383-20261215/) · [Quy trình](PHASE383_UI_PERFORMANCE_AUDIT.md) · [Điều tra ban đầu](PHASE383_REGRESSION_INVESTIGATION.md)

## Giao diện debug trên Pixel_9

Mỗi bên 1.830 quan sát, 61 cặp, 30 mẫu mỗi ô, P95 theo hạng 29. Mốc trước là cây 3.8.2 chưa commit. Các phiên chính chạy trước rồi sau, không ngẫu nhiên hóa thứ tự. Bảng dưới là P95 tính bằng ms. journeys.csv và ui-comparison.csv có min, median, P95, max, delta, SQL, GC và cấp phát. Bốn ô không có dòng để thao tác ở bộ rỗng ghi dấu gạch.

| Thao tác | 0 | 1k | 10k | 50k | 100k |
|---|---|---|---|---|---|
| wallet | 112.3 → 112.1 | 107.7 → 93.0 | 136.1 → 109.2 | 116.5 → 107.2 | 135.5 → 171.1 |
| account | 103.1 → 157.1 | 1266.3 → 214.7 | 1465.3 → 416.5 | 3566.6 → 3100.2 | 5336.7 → 7598.3 |
| back | 149.0 → 131.7 | 147.0 → 99.3 | 132.9 → 111.2 | 160.7 → 116.1 | 181.9 → 181.9 |
| statistics | 69.7 → 99.4 | 65.3 → 83.5 | 69.5 → 98.1 | 80.1 → 248.9 | 84.1 → 165.0 |
| settings | 97.8 → 114.7 | 84.1 → 114.4 | 66.3 → 98.8 | 80.6 → 134.8 | 82.7 → 129.4 |
| add | 182.7 → 181.3 | 195.5 → 165.7 | 130.5 → 132.5 | 266.5 → 200.2 | 334.1 → 312.1 |
| transfer | 79.8 → 82.4 | 104.9 → 78.8 | 67.7 → 67.9 | 99.9 → 215.3 | 97.4 → 115.3 |
| home | 133.9 → 179.8 | 166.1 → 132.1 | 135.4 → 133.2 | 181.5 → 181.9 | 130.0 → 316.6 |
| history | 179.4 → 202.9 | 248.8 → 216.6 | 166.6 → 215.1 | 278.4 → 317.6 | 231.0 → 416.5 |
| scroll | — | 59.3 → 50.3 | 51.7 → 64.6 | 102.9 → 148.2 | 50.1 → 66.4 |
| search | — | 107.4 → 118.0 | 189.2 → 164.4 | 239.7 → 367.6 | 483.9 → 800.8 |
| detail | — | 256.0 → 148.5 | 168.9 → 159.4 | 177.8 → 265.2 | 132.5 → 247.9 |
| edit | — | 182.6 → 149.3 | 240.2 → 150.3 | 251.7 → 326.6 | 212.8 → 276.0 |

Có 26 ô giảm P95 và 30 ô tăng trên 10%. Theo cỡ tăng dần có 5, 2, 4, 8 và 11 cảnh báo. Chưa đủ bằng chứng quy lỗi cho một thay đổi duy nhất. [Chi tiết từng cảnh báo](../benchmarks/results/phase383-20261215/ui-diagnostics.csv) ghi hai mẫu chậm nhất theo từng bản, số SQL và GC, phạm vi Compose, allocation và ba median liên tiếp. Không loại ngoại lệ.

## Chi tiết tài khoản và Compose

| N | Dòng dựng median | MB cấp phát median | GC tổng | SQL median | P95 mở (ms) |
|---|---|---|---|---|---|
| 0 | 0 → 0 | 0.60 → 0.74 | 1 → 2 | 18 → 18 | 103.1 → 157.1 |
| 1000 | 250 → 4 | 21.52 → 1.54 | 68 → 6 | 17 → 17 | 1266.3 → 214.7 |
| 10000 | 250 → 4 | 25.04 → 4.98 | 89 → 14 | 17 → 17 | 1465.3 → 416.5 |
| 50000 | 250 → 4 | 40.49 → 20.33 | 115 → 67 | 17 → 17 | 3566.6 → 3100.2 |
| 100000 | 250 → 4 | 59.30 → 39.52 | 150 → 99 | 17 → 17 | 5336.7 → 7598.3 |

Với dữ liệu, giảm công dựng hàng và cấp phát ở cả bốn cỡ. Không giải quyết chi phí đọc timeline. 100k có median ba phiên chi tiết trước 4.372 / 3.964 / 3.981 ms, sau 4.481 / 6.390 / 7.290 ms. Hai mẫu sau chậm nhất có 4 và 3 lần GC, trước có 6 và 5. Không có bằng chứng GC nhiều hơn ở hai mẫu đó. Bộ rỗng chịu thêm chi phí tạo danh sách dù không có dòng.

Ở 50k, median số lần áp dụng MainNavigation là 1 khi chuyển tab ở cả hai bản. TransactionEditorScreen khi mở Thêm vẫn 2, đổi sang chuyển tiền vẫn 1. TransactionHistoryScreen khi mở tăng 2 → 3, tương thích với thêm trạng thái chờ và đăng ký editor theo màn hình, chưa tách riêng tác động. Thêm và Sửa giảm một truy vấn lịch sử, chi tiết giao dịch giảm tổng SQL 4 → 1, nhưng P95 Sửa và chi tiết tăng. Tìm kiếm vẫn một truy vấn. Các thao tác Cài đặt, Thống kê, chuyển form có median SQL bằng 0 mà vẫn chậm hơn. Không thể giải thích toàn bộ thay đổi bằng số truy vấn. Xem composition.csv cho các lần áp dụng từng phạm vi, không diễn giải như số lần recomposition thuần.

## Khung hình

| N | Bản | Mẫu | P50 / P95 / max ms | Trễ / % | Layout P95 | Draw P95 | Callback mất |
|---|---|---|---|---|---|---|---|
| 0 | before | 570 | 44.4 / 101.2 / 167.9 | 453 / 79.5% | 33.2 | 11.3 | 0 |
| 0 | after | 611 | 51.5 / 102.0 / 168.7 | 528 / 86.4% | 36.6 | 11.3 | 0 |
| 1000 | before | 1222 | 42.6 / 187.3 / 1436.2 | 899 / 73.6% | 30.0 | 21.9 | 0 |
| 1000 | after | 1308 | 51.3 / 86.3 / 204.1 | 1106 / 84.6% | 36.2 | 13.2 | 0 |
| 10000 | before | 1589 | 34.4 / 104.5 / 1251.4 | 948 / 59.7% | 28.0 | 13.4 | 0 |
| 10000 | after | 1581 | 52.1 / 100.5 / 217.3 | 1321 / 83.6% | 35.4 | 9.7 | 0 |
| 50000 | before | 3498 | 31.8 / 117.8 / 1639.7 | 1279 / 36.6% | 20.4 | 7.9 | 0 |
| 50000 | after | 3297 | 71.3 / 168.3 / 495.8 | 2776 / 84.2% | 30.8 | 7.7 | 0 |
| 100000 | before | 5026 | 72.6 / 118.5 / 1317.8 | 4200 / 83.6% | 14.7 | 6.0 | 0 |
| 100000 | after | 7070 | 77.3 / 156.8 / 664.5 | 5896 / 83.4% | 18.3 | 6.5 | 0 |

action-frames.csv tách frame theo thời điểm intended vsync trong từng khoảng đo, không quy trách nhiệm cả frame cho một hàm. 10k lúc mở tài khoản, P95 frame 702,5 → 101,3 ms nhưng trễ 129/354 → 234/287. Mở lịch sử 74/101 → 99/108, layout median cùng khoảng 9,7 ms. Deadline biến đổi theo frame, thời gian chờ và số frame không cố định. 50k cả tỷ lệ lẫn số frame trễ tăng mạnh dù max giảm. Cần trace riêng trước khi kết luận nguyên nhân. frames.csv có thêm tín hiệu Home đầu tiên, chỉ 1 lần mỗi phiên.

## Khởi động

Pixel_9 debug, am start -W. So sánh gần nhất có sẵn từ 3.8.2 cho 50k và 3.8.1 cho cỡ khác. Bản QA lần này có probe Compose và bỏ khởi tạo Application thật. Phiên máy và instrumentation khác nhau, không dùng chênh lệch để kết luận nhân quả. 50k mỗi chế độ 3 lần làm nóng và 30 lần đo. Phiên ấm đầu nhận UNKNOWN sau timeout, giữ nguyên tệp, chỉ lấy 30 mẫu nguội hợp lệ từ đó. Lần tạo tiến trình kế tiếp lỗi in Unicode của host sau một lượt nguội. Phiên thay thế tạo lại tiến trình, bỏ mẫu tạo tiến trình, xác minh WARM cùng PID 33 lần. Các cỡ khác chỉ có 3 lần mỗi chế độ, không ước lượng P95.

| N | Chế độ | Mốc | Median trước → sau (ms) | P95 trước → sau | Đích P95 |
|---|---|---|---|---|---|
| 0 | COLD | TTID | 2811 → 1461 | — | — |
| 0 | COLD | Dữ liệu | 2271 → 1452 | — | — |
| 0 | WARM | TTID | 289 → 465 | — | — |
| 0 | WARM | Dữ liệu | 912 → 866 | — | — |
| 1000 | COLD | TTID | 2790 → 1705 | — | — |
| 1000 | COLD | Dữ liệu | 3155 → 1834 | — | — |
| 1000 | WARM | TTID | 404 → 492 | — | — |
| 1000 | WARM | Dữ liệu | 1377 → 988 | — | — |
| 10000 | COLD | TTID | 2674 → 2832 | — | — |
| 10000 | COLD | Dữ liệu | 3647 → 3862 | — | — |
| 10000 | WARM | TTID | 403 → 506 | — | — |
| 10000 | WARM | Dữ liệu | 1950 → 1509 | — | — |
| 50000 | COLD | TTID | 1105.0 → 1557.0 | 1399 → 2261 | 2000 FAIL |
| 50000 | COLD | Dữ liệu | 3029.0 → 4202.0 | 3366 → 5656 | — |
| 50000 | WARM | TTID | 269.5 → 1232.0 | 349 → 1647 | 500 FAIL |
| 50000 | WARM | Dữ liệu | 1742.0 → 3786.5 | 2200 → 5194 | — |
| 100000 | COLD | TTID | 1280 → 2612 | — | — |
| 100000 | COLD | Dữ liệu | 22441 → 11026 | — | — |
| 100000 | WARM | TTID | 325 → 1437 | — | — |
| 100000 | WARM | Dữ liệu | 27842 → 8169 | — | — |

Bốn P95 50k tăng trên 10%. Cả TTID trước khi có đủ dữ liệu và tín hiệu sau đọc đều chậm, đặc biệt ở phiên ấm phải chạy lại. Không có trace tách lịch CPU, bộ nhớ đệm đĩa và thời gian chờ hệ thống. Giữ INCONCLUSIVE về nguyên nhân. Chưa đo fully interactive.

## Backend tại 50.000 giao dịch

Chạy lại Phase38BaselineTest trên bản QA sau sửa, seed 381, debug, SQL callback bật, 3 làm nóng + 30 mẫu mỗi phép đo. Cột CPU và SQL là median, GC là tổng 30 mẫu. Đích dùng nguyên ngưỡng sơ bộ. Các hàng trống không có ngưỡng. backend-comparison.csv có cả min và max. Không cộng lượt đối chứng AB/BA vào mẫu chính.

| Tác vụ | Median ms | P95 ms | CPU ms | SQL | GC | Đích ms |
|---|---|---|---|---|---|---|
| dashboard_snapshot | 1481.9 → 1788.9 | 1856.9 → 2214.2 | 1645.5 → 1893.5 | 25.0 → 25.0 | 215 → 253 | 300 FAIL |
| all_account_balances | 1498.7 → 1585.4 | 1581.7 → 2687.0 | 1658.5 → 1694.0 | 11.0 → 11.0 | 198 → 187 |   |
| net_worth | 1469.6 → 1046.1 | 1581.7 → 1682.5 | 1655.5 → 1032.0 | 11.0 → 11.0 | 222 → 32 |   |
| account_balance | 964.4 → 484.1 | 1025.7 → 592.2 | 1080.0 → 487.5 | 11.0 → 11.0 | 180 → 16 |   |
| monthly_statistics | 308.5 → 141.9 | 326.6 → 191.7 | 307.5 → 138.5 | 10.0 → 10.0 | 1 → 0 | 300 PASS |
| yearly_statistics | 328.2 → 157.2 | 361.5 → 210.0 | 354.0 → 153.0 | 10.0 → 10.0 | 57 → 2 | 500 PASS |
| history_latest_250 | 6.3 → 6.6 | 10.6 → 8.6 | 7.0 → 6.0 | 1.0 → 1.0 | 6 → 0 | 200 PASS |
| history_search | 31.2 → 30.6 | 34.5 → 36.8 | 31.0 → 29.5 | 1.0 → 1.0 | 7 → 0 | 300 PASS |
| history_account | 6.1 → 6.4 | 11.1 → 10.7 | 8.0 → 6.0 | 1.0 → 1.0 | 7 → 0 |   |
| history_category | 7.0 → 7.8 | 10.9 → 15.5 | 7.0 → 7.5 | 1.0 → 1.0 | 5 → 1 |   |
| history_dates | 6.1 → 6.6 | 10.2 → 8.5 | 6.5 → 6.0 | 1.0 → 1.0 | 6 → 0 |   |
| transaction_detail | 1.8 → 2.4 | 3.1 → 3.4 | 2.0 → 2.0 | 1.0 → 1.0 | 1 → 0 |   |
| create_income | 1476.7 → 870.6 | 1568.0 → 1214.5 | 1647.0 → 866.5 | 27.0 → 27.0 | 223 → 30 | 150 FAIL |
| create_expense | 1472.1 → 742.4 | 1929.3 → 967.9 | 1652.5 → 736.0 | 27.0 → 27.0 | 232 → 30 | 150 FAIL |
| transfer | 1496.6 → 726.3 | 1638.4 → 950.1 | 1676.5 → 718.0 | 26.0 → 26.0 | 240 → 30 | 200 FAIL |
| edit_transaction | 959.6 → 796.2 | 1101.7 → 1062.5 | 1148.0 → 847.0 | 29.0 → 28.0 | 222 → 47 | 200 FAIL |
| delete_transaction | 908.9 → 863.5 | 1095.7 → 989.0 | 1086.5 → 867.0 | 21.0 → 20.0 | 212 → 30 | 200 FAIL |
| update_opening | 808.8 → 813.0 | 1109.6 → 915.3 | 970.0 → 808.5 | 21.0 → 21.0 | 198 → 30 |   |
| archive_account | 139.8 → 124.8 | 166.3 → 153.8 | 139.0 → 120.0 | 20.0 → 20.0 | 1 → 0 |   |
| reopen_first_overview_os_cache_warm | 967.7 → 862.5 | 1219.5 → 1049.7 | 1152.5 → 863.5 | 22.0 → 22.0 | 232 → 33 |   |

Đạt 4/10. Lịch sử, tìm kiếm, sửa và xóa vẫn nhanh hơn 3.8.1 (362,42 / 492,99 / 2.821,98 / 1.781,13 ms). Tạo thu và chuyển tiền lần này nhanh hơn 3.8.2 nhưng vẫn vượt xa 150 / 200 ms. Không gán mức giảm cho UI vì bộ đo gọi trực tiếp Engine. Không thay kiểm tra số dư lịch sử, overflow hay transaction. Không chạy lại toàn bộ ma trận backend năm cỡ.

Bốn P95 tăng trên 10% so với 3.8.2, đều INCONCLUSIVE về nguyên nhân. Dashboard có CPU tại mẫu hạng 29 tăng 2.074 → 2.361 ms, GC 8 → 6, SQL 29 → 25. Median nhóm 10 mẫu đầu 1.476 → 1.842 ms. Tất cả số dư có CPU hạng 29 tăng 1.741 → 2.775 ms, GC giữ 6, SQL 11 → 10. Số câu lệnh không giải thích phần thời gian tăng. Truy vấn lịch sử theo danh mục và chi tiết giao dịch cùng một SQL và không có GC ở hai mẫu chậm nhất mỗi bên. Danh mục có max 48,2 ms với 7 ms CPU, chi tiết tăng P95 dưới 0,4 ms. Không có bằng chứng thay đổi câu truy vấn hoặc xác định thời gian chờ do cache hay scheduler.

## Chẩn đoán đổi thứ tự

Cài lại APK QA bằng adb install -r mỗi phiên, giữ nguyên dữ liệu. Mỗi bên thêm 30 mẫu cho từng thao tác, không ghép vào phiên chính. 50k chạy sau / trước / trước / sau, mỗi phiên 3 làm nóng + 15 đo. 100k chạy trước / sau / sau / trước / trước / sau, mỗi phiên 3 + 10. ui-control.csv và ui-control-100000.csv có min, median, P95, max và median theo phiên. Bảng ghi P95 đối chứng tính bằng ms. Cột cuối chỉ liệt kê cỡ có tăng trên 10% trong cả hai bộ.

| Thao tác | 50k | 100k | Cảnh báo lặp |
|---|---|---|---|
| wallet | 148.8 → 145.4 | 123.9 → 198.8 | 100000 |
| account | 3382.6 → 2484.1 | 5332.6 → 8431.9 | 100000 |
| back | 154.8 → 164.4 | 179.8 → 220.3 | — |
| statistics | 147.2 → 398.1 | 82.1 → 451.3 | 50000, 100000 |
| settings | 197.6 → 232.6 | 83.3 → 174.5 | 50000, 100000 |
| add | 497.5 → 548.1 | 298.6 → 397.0 | — |
| transfer | 232.1 → 430.9 | 397.7 → 182.2 | 50000 |
| home | 233.6 → 216.9 | 155.1 → 248.7 | 100000 |
| history | 546.7 → 452.8 | 461.4 → 379.9 | — |
| scroll | 232.2 → 201.4 | 99.1 → 100.9 | — |
| search | 628.9 → 466.3 | 829.7 → 1230.1 | 100000 |
| detail | 474.4 → 546.0 | 322.6 → 643.2 | 50000, 100000 |
| edit | 483.2 → 498.3 | 349.8 → 548.6 | 100000 |

Tái hiện 4/8 cảnh báo tại 50k và 8/11 tại 100k. 100k có median ba phiên mở chi tiết 4.648 / 4.708 / 4.683 ms trước và 4.482 / 7.026 / 7.515 ms sau, cùng 17 SQL và một lần đọc timeline ở trung vị. Thống kê tăng từ 51–57 lên 156–164 ms theo median phiên. Tìm kiếm tăng từ 507–592 lên 608–750 ms. Các mức tăng lặp lại được xem là rủi ro hiệu năng cao, đặc biệt khi chi tiết vượt 8 giây theo P95. Kết quả không tách được chi phí từng thay đổi khỏi quá trình biên dịch JIT, tải host hoặc chờ I/O. Không gọi các trường hợp đảo chiều là đã khắc phục. Cần phân tích trace trước khi chấp nhận.

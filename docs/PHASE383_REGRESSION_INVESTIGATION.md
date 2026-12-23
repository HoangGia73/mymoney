# 3.8.3-A — Điều tra 64 ô tăng P95

## Nguồn và cách phân loại

Đã đọc sáu tài liệu 3.8.1–2 và xác minh SHA-256 của 106 + 71 tệp. Mã đầu vào ở main 3e5d08e có thay đổi 3.8.2 chưa commit. File source-before.json định danh mã thực tế. Kiểm tra XML cho 28 unit và 61 instrumentation, bộ đếm randomized ghi 0 sai lệch. Không dùng git HEAD thay cho mã 3.8.2.

[Từng trường hợp](../benchmarks/results/phase383-20261215/investigation.csv) có P95 tính lại từ 30 mẫu, CPU, số SQL và GC median cùng chỉ số của hai mẫu chậm nhất khi có callback. Đối chiếu 105 ô theo cùng seed 381, bỏ đúng 3 warmup. P95 là phần tử 29. Không suy luận nguyên nhân GC, tranh chấp I/O, cache SQLite hoặc lịch coroutine chỉ từ tương quan CPU. Trong phép đo Engine trực tiếp không có collector UI, nên không quy chi phí cho Compose hoặc invalidation giao diện.

Dùng cặp AB/BA cùng tiến trình 3.8.2 (phase382-control.json và phase382-delete.json). 18 ô trong 64 có đối chứng. Ghép theo iteration, lấy mẫu lại 2.000 lần theo cặp với seed 383, ghi dải percentile 2,5–97,5% của tỷ số P95 mới/cũ. Đây là chẩn đoán với N nhỏ, không phải chứng minh nhân quả. Chỉ dùng BENCHMARK VARIABILITY khi P95 cùng mã thay đổi hơn 10% giữa phiên, tỷ số gốc vượt dải và cận trên dưới 1,10. CONFIRMED REGRESSION nếu cận dưới vượt 1,10 và lượt kiểm tra mới không mâu thuẫn. Không tự gán RESOLVED cho kết quả chưa tái hiện. Không có A/B hoặc bằng chứng mâu thuẫn thì INCONCLUSIVE.

## Đối chứng mới cho hai thao tác ưu tiên

Chạy scripts/phase383_control.py với Engine 3e5d08e và mã trước khi sửa UI, cùng Room, clock cố định, callback và giao dịch thử. Mỗi biến thể có 3 lượt làm nóng, 30 lượt đo qua commit. Dọn UUID ngoài đồng hồ. Tổng 480 mẫu đo, 48 làm nóng, không dùng dữ liệu cá nhân. [Mẫu](../benchmarks/results/phase383-20261215/phase383-control.json) và [min/median/P95/max](../benchmarks/results/phase383-20261215/control-summary.csv).

| N | Thao tác | Median cũ → mới, ms | P95 cũ → mới, ms |
|---|---|---:|---:|
| 0 | create_income | 6.77 → 7.02 | 12.63 → 13.11 |
| 0 | transfer | 4.29 → 4.28 | 7.09 → 6.00 |
| 1000 | create_income | 15.42 → 14.23 | 21.01 → 19.07 |
| 1000 | transfer | 15.31 → 14.50 | 26.50 → 21.36 |
| 10000 | create_income | 127.07 → 122.59 | 225.43 → 236.78 |
| 10000 | transfer | 113.32 → 110.67 | 163.34 → 271.65 |
| 50000 | create_income | 800.76 → 808.02 | 1525.57 → 1435.62 |
| 50000 | transfer | 814.28 → 852.24 | 1248.62 → 1240.25 |

Tại 50k, mức tăng 26,0% và 36,6% của lượt chính không lặp lại ở cả hai đối chứng. Cận trên dải A/B gốc vẫn lần lượt khoảng 1,26 và 1,12. Ở 10k, P95 chuyển tăng khoảng 66% lần hai dù median giảm, trái chiều với lượt đối chứng đầu. Không thay Engine khi chưa có bằng chứng quy chi phí cho một thay đổi cụ thể. Cả hai bản vẫn trả chi phí kiểm tra storage và phát lại toàn bộ ledger.

## Kết luận từng ô

7 BENCHMARK VARIABILITY, 57 INCONCLUSIVE, 0 CONFIRMED REGRESSION, 0 RESOLVED, 0 BLOCKED. Danh sách dưới đây rút gọn, lý do và số liệu từng ô nằm trong CSV. Các đường không đổi vẫn cần đo nhiều phiên, đặc biệt tại 100k và khi bộ nhớ host thấp. Không coi 57 ô chưa kết luận là PASS.

| N | Thao tác | P95 cũ → mới, ms | Phân loại |
|---|---|---:|---|
| 0 | dashboard_snapshot | 12.27 → 68.41 | INCONCLUSIVE |
| 0 | all_account_balances | 7.98 → 16.43 | INCONCLUSIVE |
| 0 | account_balance | 13.79 → 18.95 | INCONCLUSIVE |
| 0 | monthly_statistics | 7.64 → 15.83 | INCONCLUSIVE |
| 0 | yearly_statistics | 6.17 → 22.24 | INCONCLUSIVE |
| 0 | history_latest_250 | 4.38 → 10.68 | INCONCLUSIVE |
| 0 | history_search | 5.15 → 16.25 | INCONCLUSIVE |
| 0 | history_account | 4.70 → 9.55 | INCONCLUSIVE |
| 0 | history_category | 3.70 → 15.12 | INCONCLUSIVE |
| 0 | history_dates | 5.21 → 8.15 | INCONCLUSIVE |
| 0 | transaction_detail | 3.82 → 8.98 | INCONCLUSIVE |
| 0 | create_income | 16.37 → 24.35 | INCONCLUSIVE |
| 0 | create_expense | 12.76 → 29.01 | BENCHMARK VARIABILITY |
| 0 | transfer | 11.36 → 19.89 | INCONCLUSIVE |
| 0 | edit_transaction | 10.98 → 21.70 | INCONCLUSIVE |
| 0 | delete_transaction | 9.26 → 16.95 | INCONCLUSIVE |
| 0 | update_opening | 7.07 → 26.61 | INCONCLUSIVE |
| 0 | archive_account | 6.83 → 44.74 | INCONCLUSIVE |
| 0 | reopen_first_overview_os_cache_warm | 15.04 → 26.91 | INCONCLUSIVE |
| 0 | account_detail_read_model | 12.78 → 15.45 | INCONCLUSIVE |
| 1000 | dashboard_snapshot | 47.37 → 52.67 | BENCHMARK VARIABILITY |
| 1000 | all_account_balances | 20.67 → 31.22 | INCONCLUSIVE |
| 1000 | net_worth | 18.37 → 34.74 | INCONCLUSIVE |
| 1000 | account_balance | 11.55 → 29.43 | INCONCLUSIVE |
| 1000 | monthly_statistics | 6.95 → 16.50 | INCONCLUSIVE |
| 1000 | yearly_statistics | 13.51 → 15.65 | INCONCLUSIVE |
| 1000 | history_latest_250 | 19.45 → 27.93 | INCONCLUSIVE |
| 1000 | history_search | 8.10 → 19.12 | INCONCLUSIVE |
| 1000 | history_account | 14.42 → 23.88 | INCONCLUSIVE |
| 1000 | history_category | 8.33 → 30.85 | INCONCLUSIVE |
| 1000 | history_dates | 5.97 → 10.53 | INCONCLUSIVE |
| 1000 | transaction_detail | 4.26 → 6.08 | INCONCLUSIVE |
| 1000 | create_expense | 27.48 → 66.90 | INCONCLUSIVE |
| 1000 | transfer | 19.68 → 50.09 | INCONCLUSIVE |
| 1000 | edit_transaction | 46.85 → 53.67 | INCONCLUSIVE |
| 1000 | update_opening | 16.89 → 56.23 | INCONCLUSIVE |
| 1000 | archive_account | 8.77 → 16.86 | INCONCLUSIVE |
| 10000 | all_account_balances | 148.06 → 284.64 | INCONCLUSIVE |
| 10000 | net_worth | 231.41 → 292.57 | INCONCLUSIVE |
| 10000 | account_balance | 97.84 → 207.61 | INCONCLUSIVE |
| 10000 | monthly_statistics | 50.90 → 103.34 | INCONCLUSIVE |
| 10000 | history_search | 105.42 → 199.56 | INCONCLUSIVE |
| 10000 | transaction_detail | 2.75 → 18.71 | INCONCLUSIVE |
| 10000 | create_income | 157.72 → 401.24 | INCONCLUSIVE |
| 10000 | create_expense | 176.13 → 1000.71 | INCONCLUSIVE |
| 10000 | transfer | 203.85 → 763.15 | INCONCLUSIVE |
| 10000 | edit_transaction | 416.66 → 915.43 | INCONCLUSIVE |
| 10000 | delete_transaction | 321.85 → 933.24 | BENCHMARK VARIABILITY |
| 10000 | update_opening | 137.31 → 334.58 | INCONCLUSIVE |
| 10000 | archive_account | 28.39 → 256.39 | INCONCLUSIVE |
| 50000 | create_income | 1244.47 → 1567.99 | INCONCLUSIVE |
| 50000 | transfer | 1199.83 → 1638.43 | INCONCLUSIVE |
| 50000 | archive_account | 137.64 → 166.31 | INCONCLUSIVE |
| 100000 | dashboard_snapshot | 3769.08 → 5158.39 | BENCHMARK VARIABILITY |
| 100000 | all_account_balances | 2905.59 → 7697.93 | INCONCLUSIVE |
| 100000 | net_worth | 2391.28 → 5118.59 | INCONCLUSIVE |
| 100000 | account_balance | 1402.18 → 2609.50 | INCONCLUSIVE |
| 100000 | monthly_statistics | 523.75 → 627.17 | INCONCLUSIVE |
| 100000 | yearly_statistics | 555.84 → 659.59 | INCONCLUSIVE |
| 100000 | create_income | 3545.39 → 5197.41 | INCONCLUSIVE |
| 100000 | create_expense | 3539.99 → 4393.37 | BENCHMARK VARIABILITY |
| 100000 | transfer | 4618.50 → 5652.12 | BENCHMARK VARIABILITY |
| 100000 | delete_transaction | 4047.52 → 7313.32 | BENCHMARK VARIABILITY |
| 100000 | update_opening | 2695.72 → 3273.47 | INCONCLUSIVE |

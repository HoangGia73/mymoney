# My Money — Nghiệm thu Phase 3.8.2

## A. Tóm tắt điều hành

Tối ưu đọc Room, giữ nguyên kiểm tra tài chính. Tại 50k, P95 lịch sử 250 dòng giảm 97,1%, Dashboard giảm 29,6%, sửa giảm 61,0%, xóa giảm 38,5%. Không có sai lệch tài chính quan sát được. Chỉ 3/10 ngưỡng backend sơ bộ đạt. Không coi ngưỡng hiệu năng là kết quả kiểm thử nghiệp vụ.

## B. Xác minh baseline

- Repo D:/Code/MyMoney, main tại 3e5d08e07f5445bc355af2c6fcadc8cce733db73. Cây làm việc ban đầu đã có manifest debug sửa, Activity QA, test, script, tài liệu và kết quả 3.8.1 chưa commit. Đối chiếu trực tiếp mã, bốn tài liệu do người dùng chỉ định, JSON, XML, SQL và 106 checksum của baseline. Không thay đổi bộ kết quả 08/12.
- APK do aapt kiểm tra là com.mymoney.app 0.3.0-alpha.7 (11), min 26, target 37. Room v3, không thêm chỉ mục, migration, phụ thuộc hoặc thay đổi cấu hình tài chính. Kết quả gốc 28 unit và 55 instrumentation. Đã so khớp từng tên lớp/test của cả 55 trong XML mới.

## C. Phạm vi tối ưu đã xác nhận

P38-01 giảm header và công việc phát lại lặp. P38-02 thay truy vấn lịch sử. P38-03 chia sẻ luồng. P38-04 phân trang tài khoản. Giữ guard P38-05, chưa đổi chỉ mục P38-06 hoặc isolation P38-07. Không thay nghiệp vụ, không thực hiện 3.8.3.

## D. Chi tiết triển khai

Xem [phân tích truy cập dữ liệu](PHASE382_DATABASE_OPTIMIZATION.md). Tiền VND vẫn là Long với phép cộng trừ có kiểm tra. Lịch sử không giới hạn vẫn được phát lại để kiểm tra tiền tố và số dư. Chỉ dữ liệu phục vụ hiển thị được phân trang. Không đưa dữ liệu tài chính vào log ứng dụng.

## E. SQLite và kế hoạch truy vấn

Kế hoạch [EXPLAIN thực trên Android](../benchmarks/results/phase382-20261215/phase38-extra-query-plans.json) cho thấy lịch sử chung bỏ bước GROUP BY và quét ngoài ledger. Đầu vào chuyển sang tìm khoảng thời gian rồi tra các chân sổ qua khóa duy nhất. B-tree sắp hai khóa cuối và scan chọn 5 header mới nhất vẫn tồn tại. Truy vấn báo cáo dùng index thời gian, danh mục dùng covering index. Không suy ra mức giảm riêng từng bước từ thời gian tổng.

## F. Kiểm tra đọc giới hạn

Đối chiếu trang rỗng, một dòng, đúng cuối trang, các khóa trùng timestamp, đầu/giữa/cuối, cả hai phía chuyển tiền, thay đổi thứ tự, thêm, sửa, xóa. Khi thay đổi DB, ViewModel chi tiết tài khoản trở về đầu. Trang 250 + 1 thăm dò. Ở 100k, kiểm tra đủ 79.999 ID của tài khoản salary ngoài khoảng đo. Giao diện lịch sử chung giữ mức 250 mục như cũ. Không cam kết snapshot cố định giữa hai trang nếu bên gọi tự giữ cursor qua một lần sửa.

## G. Dashboard và chi tiết tài khoản

Tất cả thành phần cùng trạng thái Room. Không dùng tổng của trang làm tổng kỳ. Đo chi tiết tài khoản ở 100k từ 6.213,16 còn 2.564,09 ms median cho lần phát đầu, không phải đọc hết lịch sử. Ở 50k, callback đến khung dữ liệu ghi nhận 5 → 1 lần đọc timeline khi khởi động lạnh và 3 → 1 khi ấm. Khung dữ liệu còn trễ so với hiển thị ban đầu.

## H. Ghi giao dịch

Nối cuối chỉ tính thêm tiền tố mới sau khi kiểm tra mọi tiền tố cũ, ghi lùi ngày vẫn phát lại. Sửa/xóa vẫn kiểm tra toàn bộ lịch sử đề xuất và cộng chính xác theo từng kỳ. Truy vấn đề xuất lọc thu/chi từ DB. Vẫn dùng transaction Room, khóa phiên bản, UUID, tombstone và cả hai chân chuyển tiền. Chi phí đọc ledger toàn sổ còn lớn.

## I. Hiệu năng trước và sau

[Báo cáo chi tiết](PHASE382_PERFORMANCE_COMPARISON.md) và [105 ô kết quả](../benchmarks/results/phase382-20261215/comparison.csv). Mỗi ô có 30 mẫu sau 3 lượt làm nóng. Đã lưu cả lượt ngắt 100k và chạy lại đủ bộ. Ở 50k, lịch sử, tìm kiếm và thống kê năm đạt ngưỡng. Dashboard, thống kê tháng và năm thao tác ghi chưa đạt. Hai ngưỡng hiển thị ban đầu lạnh/ấm đạt trên AVD QA. Không có P95 cũ đáng tin cậy cho khởi động.

## J. Toàn vẹn tài chính

- Oracle BigInteger đã đối chiếu 10.000 thao tác, 7.419 chấp nhận, 2.581 từ chối theo luật, 0 sai lệch. Chín nhóm 100 yêu cầu đồng thời. Bảy cặp tranh chấp chạy 10 vòng mỗi cặp. Kiểm tra hủy create/edit/delete và rollback trong bộ instrumentation.
- Mỗi bộ QA có 0/0, 1.000/1.399, 10.000/13.999, 50.000/69.999 hoặc 100.000/139.999 giao dịch/bút toán. Kiểm tra metadata mở sổ, tài khoản lưu trữ, từng tiền tố, net worth, thu chi tháng/năm, chuyển tiền, integrity_check và foreign_key_check. Biên kỳ là [00:00 ngày 10, 00:00 ngày 10 tháng sau) tại Asia/Ho_Chi_Minh.
- Kill tiến trình thật trước và sau commit (PID 11053 và 11148), xác minh mở lại, thử lại cùng ID, tính toàn vẹn và không ghi trùng. Không dùng mock thay thế.

## K. Ma trận hồi quy

| Nhóm | PASS | FAIL | SKIPPED | BLOCKED |
|---|---:|---:|---:|---:|
| Clean build APK | 1 | 0 | 0 | 0 |
| Kiểm tra APK bằng aapt | 1 | 0 | 0 | 0 |
| Lint | 1 | 0 | 0 | 0 |
| Unit | 28 | 0 | 0 | 0 |
| Instrumentation gốc | 55 | 0 | 0 | 0 |
| Instrumentation mới | 6 | 0 | 0 | 0 |
| Kill trước và sau commit, giao thức host riêng | 2 | 0 | 0 | 0 |
| Audit DB QA theo kích thước | 5 | 0 | 0 | 0 |

Không cộng lại randomized, concurrency, race, cancellation hay các bất biến đã nằm trong 61 test. Lint có 0 lỗi, 5 cảnh báo phiên bản công cụ/thư viện và 1 gợi ý AutoboxingStateCreation cũ. Cảnh báo Unsafe từ protobuf của runner host không phải lint sản phẩm. Bộ connected tách protocol kill và sáu protocol chẩn đoán có tham số của 3.8.1. Backend, kế hoạch, Account Detail và kill chạy riêng. Không tính trace CPU, journey UI hoặc profile thành phần không chạy lại là PASS. [Thư mục chứng cứ](../benchmarks/results/phase382-20261215/) giữ log, XML, bộ đếm và lần chạy lỗi.

## L. Tệp thay đổi

- Production gồm MainActivity.kt, TransactionDao.kt, AccountRepository.kt, FinancialRepository.kt, AccountManagementUseCase.kt, AccountModels.kt, FinancialEngine.kt, TransactionManagementUseCase.kt, AccountViewModels.kt, MyMoneyApp.kt, OverviewViewModel.kt, AccountScreens.kt, TransactionViewModels.kt.
- Kiểm thử gồm Phase382RegressionTest.kt mới, cập nhật Phase38AccountDetailBenchmarkTest.kt, Phase38QueryAuditTest.kt và Phase38BenchmarkActivity.kt của cây làm việc 3.8.1. Phase38BaselineTest.kt giữ nguyên ranh giới đo. Manifest debug có sẵn từ trước.
- Công cụ gồm scripts/phase382_benchmark.py, phase382_compare.py, phase382_control.py, phase382_startup.py, phase382_regression.py và tham số thư mục cho phase38_integrity_audit.py. Ba tài liệu PHASE382 và thư mục benchmarks/results/phase382-20261215. Không tạo commit, nhánh hoặc push.

## M. Rủi ro còn lại

64/105 ô tăng P95 trên 10% so với lần đo cũ. Đã phân nhóm theo cỡ, kiểm tra CPU, GC, đường không sửa và làm đối chứng AB/BA. Vẫn cần theo dõi biến thiên đuôi phân phối, kiểm tra toàn sổ, tìm chuỗi thưa, sắp timestamp trùng và chi phí dựng 250 mục Compose. Peak memory thực, leak, recomposition, fully interactive, build release và thiết bị vật lý đều NOT MEASURED. Không dùng kết quả AVD debug để cam kết SLA production.

## N. Quyết định GO/NO-GO

**Đề xuất GO cho phạm vi tối ưu dữ liệu của Phase 3.8.2.** Đủ bằng chứng hồi quy, không có sai lệch tài chính, không đổi schema hoặc luật nghiệp vụ. Cải thiện lớn có thể lặp lại ở lịch sử, trang tài khoản và Dashboard trong đối chứng. Khi đo xen kẽ cùng tiến trình, mức tăng P95 xóa 100k không lặp lại (3.858 → 2.651 ms). Các rủi ro hiệu năng còn lại được giữ công khai, gồm tạo chi 50k tăng 21% trong đối chứng, bảy ngưỡng backend chưa đạt và thời gian chờ nhiều giây ở bộ lớn. Chưa xác định lỗi nghiêm trọng còn mở về chức năng hoặc toàn vẹn dữ liệu. Quyết định chỉ áp dụng cho thay đổi Phase 3.8.2, chưa đủ bằng chứng để phê duyệt phát hành production hay chứng nhận mọi SLA.

## O. Khuyến nghị cho Phase 3.8.3

Sau khi người dùng phê duyệt, ưu tiên tách chi phí tải timeline và kiểm tra ledger khỏi thời gian chờ khóa, đo bộ dữ liệu thưa và dày với nhiều phiên kiểm soát nhiệt độ/GC. So sánh phương án lấy 5 header đầu theo chỉ mục và replay ít cấp phát mà vẫn kiểm tra đầy đủ tiền tố. Đánh giá trên thiết bị thật với release, đo fully interactive, bộ nhớ đỉnh, leak và recomposition. Chỉ đề xuất chỉ mục mới sau khi có thử nghiệm về dung lượng, ghi, WAL và kế hoạch migration. Chưa bắt đầu 3.8.3.

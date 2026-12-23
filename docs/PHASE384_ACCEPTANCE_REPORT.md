# Phase 3.8.4 · Kiểm thử tải, tài nguyên và độ ổn định

**NO-GO · Đề xuất kỹ thuật ngày 22/12/2026, chờ Product Owner duyệt.**

## 1. Tóm tắt điều hành

Android xác nhận **một ANR** của MainActivity khi đổi kỳ Thống kê trong phiên GPU NVIDIA trên sổ rỗng. Trước đó đã có một khung kéo dài 11,567 giây. Hai lần chạy dài trên SwiftShader đạt nhưng chưa xác minh được cách khắc phục trên cấu hình gặp lỗi. Đây là lý do chặn nghiệm thu.

Không tìm thấy sai lệch tài chính trong các phép đối chiếu đã hoàn tất. Bốn ca dừng giữa thao tác ghi, hai ca trước/sau commit và luồng lưu rồi mở lại trên Release đều đạt. Phạm vi cá nhân là một người dùng, tối đa 20 giao dịch/ngày, kiểm tra đến 10.000 giao dịch. Tần suất thao tác stress cao hơn sử dụng thường ngày.

Ngày 22/12 chủ dự án yêu cầu chỉ làm các bài chính. Đã dừng chủ động phiên 60 phút sau 25 vòng hoàn chỉnh. Không tính phiên đó đạt 60 phút. **Thiết bị thật và pin thực tế — NOT TESTED.** Không sửa sản phẩm, schema, signing, logic tài chính hoặc chuyển sang 3.8.5.

## 2. Môi trường và baseline

- Windows 11 x64, khoảng 16 GiB RAM, main tại 3e5d08e. [Cây ban đầu](../benchmarks/results/phase384-20261217/baseline/before.txt) có 352 đường dẫn thay đổi hoặc chưa theo dõi. [110 tệp app/src](../benchmarks/results/phase384-20261217/source.json) khớp SHA-256 của source-after.json Phase 3.8.3.
- com.mymoney.app 0.3.0-alpha.7 (11), Room 2.8.5 schema 3, KSP 2.3.14, Kotlin 2.4.21 theo catalog, AGP 9.5.3, Gradle Wrapper 9.6.1, Java 17, daemon JVM 25. SDK 37.2/37/26, Build Tools 37.0.0. Release không minify.
- [AVD riêng](../benchmarks/results/phase384-20261217/baseline/device.txt) MyMoney384QA, Android 17 API 37 x86_64, Pixel 6, WHPX, 4 vCPU, MemTotal 4.006.176 kB, 1080×2400, 420 dpi. GPU host GTX 1650, sau đó [SwiftShader](../benchmarks/results/phase384-20261217/device-software.txt), [khởi động lại ngày 22](../benchmarks/results/phase384-20261217/device-resume.txt). Không dùng Pixel_9 cá nhân. Các ANR dịch vụ Google lúc khởi động được phân loại riêng theo tiến trình.
- [Baseline 17/12](../benchmarks/results/phase384-20261217/baseline/) qua clean assembleDebug lintDebug testDebugUnitTest, aapt, assembleRelease và connectedDebugAndroidTest giữ APK. Chạy lại unit không dùng cache. Lint 0 lỗi, 5 cảnh báo, 1 gợi ý. Không phát hiện baseline failure. Bản lab dùng DatabaseTestRunner và DB riêng. Bản Release chỉ nhập qua UI trên AVD trống đã kiểm tra không có DB sản phẩm trước khi cài.

## 3. Tổng hợp kiểm thử chính

| Đơn vị đếm | PASS | FAIL | Bằng chứng |
|---|---:|---:|---|
| Unit | 28 | 0 | [XML và log](../benchmarks/results/phase384-20261217/baseline/) |
| Instrumentation thông thường | 68 | 0 | [Đối chiếu từng tên](../benchmarks/results/phase384-20261217/regression.csv) |
| Host kill trước và sau commit | 2 | 0 | [Verifier](../benchmarks/results/phase384-20261217/baseline/baseline-recovery.txt) |
| Dừng giữa lưu, sửa, xóa, chuyển | 4 | 0 | [Lưu](../benchmarks/results/phase384-20261217/recovery/save-verify.txt) và [ba verifier](../benchmarks/results/phase384-20261217/recovery-fixed/) |
| Backend ở 0, 1k, 10k | 3 | 0 | [60 phép đo](../benchmarks/results/phase384-20261217/performance.csv) |
| Stress GPU host và hai phiên SwiftShader đủ thời lượng | 2 | 1 | [ANR](../benchmarks/results/phase384-20261217/long/stress-0/lastanr.txt) và [số đo](../benchmarks/results/phase384-20261217/stress.csv) |
| Release từ cài đến mở lại và xoay màn hình | 1 | 0 | [Release](../benchmarks/results/phase384-20261217/release/) |
| **Đã thực thi có kết luận** | **108** | **1** | **108/109 = 99,08%** |

Tổng kiểm kê 119 đơn vị, gồm 109 có kết luận, 0 BLOCKED, 9 NOT TESTED hoặc chưa hoàn tất và 1 NOT APPLICABLE (R8). Chín mục gồm 60 phút, điện thoại thật, pin thực, phần lifecycle mở rộng và năm giao thức chẩn đoán 3.8.1 chưa chạy lại (AccountDetailBenchmark, ComponentProfile, CpuWorkload, QueryAudit, UiAudit). Không lấy tỷ lệ đạt thay thế điều kiện không ANR.

XML connected liệt kê 75 phương thức, trong đó 7 yêu cầu tham số và tự báo skipped theo thiết kế. ProcessRecovery và Baseline được chạy riêng. Không tắt test hay sửa assertion. Không cộng lần chạy thử, bước chuẩn bị bị kill, các vòng con, bản ghi bị ngắt hoặc kiểm tra build vào mẫu số. 96 ca regression là kết quả chạy mới đầu phase trên nguồn sản phẩm giữ nguyên. Theo phạm vi rút gọn không chạy toàn bộ suite lần thứ hai sau khi chỉ sửa công cụ QA.

## 4. Tài nguyên

So sánh cùng tiến trình ở phiên 1k hoàn tất, đơn vị KiB trừ CPU. Baseline là ngay sau khoảng idle, peak là giá trị cao nhất bắt được, sau là sau khi đóng Activity và Room. [Mẫu gốc](../benchmarks/results/phase384-20261217/software/stress-1000/samples.csv) và [các cửa sổ đo](../benchmarks/results/phase384-20261217/groups.csv).

| Chỉ số | Baseline | Peak | Sau | Đánh giá |
|---|---:|---:|---:|---|
| RAM RSS | 242.812 | 262.288 | 237.496 | Giảm sau tải |
| Java/Kotlin heap đã dùng | 5.568 | 14.412 | 6.080 | Gần mức ban đầu |
| Native heap đã cấp | 20.241 | 28.668 | 22.247 | Còn cao hơn 2.006 |
| Total PSS | 118.099 | 158.765 | 134.108 | Còn cao hơn 16.009 |
| CPU, % một lõi | 1,23% idle | 146,60% lúc audit | 34,32% trong 169 ms dọn tài nguyên | Trung bình tải 88,38% |
| Activity và đối tượng theo dõi | 1 Activity | 55 thế hệ qua toàn phiên | 0 đối tượng cũ còn giữ qua kiểm tra cuối | Không xác nhận leak |
| CPU nền | 54 khoảng | 3,80% | 1,26% trung bình nền | 0 callback SQL và 0 lần áp dụng MainNavigation trong các khoảng |
| File descriptor | 151 | 172 | 122 | Giảm sau đóng |

CPU dùng chênh lệch thời gian CPU tiến trình chia thời gian thực, có thể vượt 100% khi dùng nhiều lõi. Ở 1k, nhóm lịch sử 109,76%, Thống kê 90,69%, lưu 97,93%, sửa 105,49%, xóa 104,63%. Tính cả dựng UI, điều hướng, tự động hóa và truy vấn đối soát trong khoảng. ART cấp phát cộng dồn 9.326,5 MB, ghi nhận 1.702 GC gồm cả GC do bài kiểm tra yêu cầu. PSS trung vị sau thu gom ở phần tư đầu/cuối tăng 132.691 → 136.736 KiB, luồng ở hai mốc đều 45. Chưa thấy tăng mất kiểm soát, cần theo dõi mức nền.

[ADB](../benchmarks/results/phase384-20261217/software/stress-1000/adb.txt) có mẫu kết nối SQLite và wake lock. Không thấy truy vấn hay áp dụng lại MainNavigation liên tục khi idle/nền. Scope cũ được kiểm tra hủy và dùng tham chiếu yếu với Activity, Job, Overview, Wallet, History. Đây là bằng chứng gián tiếp với Context, Flow, Cursor và wake lock, không phải thống kê toàn bộ heap hoặc mọi lần recomposition. Không quy đổi CPU ra pin.

## 5. Độ ổn định và vòng đời

| Cấu hình | Thời lượng tải | Chuyển tab | Vòng đã audit | Chuyển khoản trong vòng | Trạng thái |
|---|---:|---:|---:|---:|---|
| NVIDIA, 0 | 805,2 giây đến audit cuối | 1.786 đến mẫu cuối | 119 | 39 | FAIL, ANR |
| SwiftShader, 0 | 903,033 giây | 2.580 | 172 | 57 | PASS |
| SwiftShader, 1k | 1.808,875 giây | 3.990 | 266 | 88 | PASS |
| SwiftShader, 10k | 204,055 giây | 375 | 25 | 8 | Dừng theo yêu cầu, không đủ 60 phút |

**0 crash ngoài ý muốn, 1 ANR, 0 OOM quan sát được.** Một lần đứng hình đã hồi phục trên 5 giây trước lần ANR riêng. Khoảng 100 ms giữa các nhịp main dùng để phát hiện chậm, không dùng để quyết định ANR thay Android. SwiftShader ghi 4/16/2 khoảng từ 700 ms trở lên tương ứng 0/1k/10k, gồm khởi động, không có khoảng từ 5 giây. Không kết luận giao diện luôn mượt.

Mỗi vòng đi qua năm tab, mở chi tiết, thay kỳ, mở form, Back nhanh, lịch sử, cuộn khi có dữ liệu, lưu 2 hoặc 10 lần liên tiếp, sửa 3 lần nhấn rồi xóa. Các lần chuyển nền và tạo lại Activity định kỳ đã qua. Phiên 1k ngày 17 bị gián đoạn, bỏ khỏi thời lượng, [DB khi khởi động lại](../benchmarks/results/phase384-20261217/software/interrupted-1000/reopen.json) đủ 1.000 header và 1.399 chân. Ở 10k, runner báo Process crashed do lệnh dừng của host, [exit-info PID 11083](../benchmarks/results/phase384-20261217/software/stress-10000/exit.txt) xác nhận FORCE STOP ngay sau [audit 25](../benchmarks/results/phase384-20261217/software/stress-10000/stop-at.txt).

[Release](../benchmarks/results/phase384-20261217/release/reopen.txt) dùng bản sao ký QA của APK unsigned, không đổi cấu hình. Đã thử setup, lưu thu nhập, force-stop, Home, trở lại, 5 tab, Ví, chi tiết và xoay ngang/dọc. Cold 1.083 ms, hot 203 ms, warm 208 ms theo am start -W, một mẫu mỗi chế độ sau setup. Lần đầu vào setup 1.231 ms. Sau xoay và về nền, số Activity từ 2 về 1. Không suy rộng kết quả cho phát hành hay cho toàn bộ CRUD Release. Recent Apps, khóa/mở khóa và kill khi nhập hoặc đang tải truy vấn chưa có xác minh riêng trong phạm vi rút gọn.

## 6. Toàn vẹn tài chính và dữ liệu

**Trong phần đã đối chiếu**, sai lệch tài chính, sai số dư, thất lạc, trùng ngoài dự kiến, orphan, chuyển thiếu vế, số dư âm, hỏng DB và vi phạm integrity/FK đều bằng 0. Không khẳng định các thao tác chưa quan sát.

- [Bộ đếm](../benchmarks/results/phase384-20261217/baseline/counters.txt) ghi nhận 10.000 thao tác ngẫu nhiên, 7.419 chấp nhận, 2.581 từ chối đúng, 0 mismatch. Suite có 900 yêu cầu đồng thời, 70 cặp tranh chấp và rollback khi hủy.
- [Audit độc lập](../benchmarks/results/phase384-20261217/financial-audit.json) khớp ID, opening, mọi tiền tố lịch sử, tổng tài sản, kỳ 10–9 tại Asia/Ho_Chi_Minh và PRAGMA. Sau khi dừng ở 10k còn đúng 10.000 header, 13.999 chân, 3.999 transfer và 25 tombstone dự kiến. [Sau ANR](../benchmarks/results/phase384-20261217/long/stress-0/after-anr.txt) có 119 tombstone đúng, 0 header, 0 chân dư.
- Kiểm tra chéo DB, Engine, Home, Ví, chi tiết, lịch sử và Thống kê theo từng vòng. Transfer không tăng thu/chi. Đối chiếu sau sửa và trở lại số dư ban đầu sau xóa. Khi kill trong thao tác, verifier mở lại kiểm tra số dư, số chân, tombstone, PRAGMA và giao diện. Protocol trước/sau commit còn thử lại UUID.

## 7. Vấn đề và xử lý

| ID, mức độ | Tái hiện và nguyên nhân | Xử lý, kiểm tra lại, trạng thái |
|---|---|---|
| 384-01 · High | Sổ rỗng trên NVIDIA, lặp Ví → Thống kê → đổi kỳ. Vòng 28 có [khung 11.567 ms](../benchmarks/results/phase384-20261217/long/stress-0/frame-events.txt). Sau vòng 119, Android chờ mất focus 60.015 ms. [Log renderer](../benchmarks/results/phase384-20261217/long/stress-0/system.txt) có timeout hủy context, [watchdog sau đó](../benchmarks/results/phase384-20261217/long/stress-0/watchdog.txt) cho thấy WindowManager giữ khóa ở nativeCaptureLayers. Chưa có stack main đúng lúc ANR, chưa xác định nguyên nhân gốc. | Thêm bộ lấy mẫu luồng chính trong QA, đổi renderer để đối chứng, không tăng timeout. Hai phiên đủ thời lượng đạt. **OPEN, chặn GO.** Cần tái hiện cùng GPU với trace render, xác định nguyên nhân và xác minh sửa trước khi đóng. |
| 384-02 · QA | Nhấn liên tiếp khi dialog cũ đang đóng, nhãn ngày trùng với lựa chọn trong dialog, Back hai lần từ Cài đặt kỳ vọng sai màn đích. Xem pilot2, stress-0 và run trong [log](../benchmarks/results/phase384-20261217/). | Đợi đúng trường và trạng thái chọn, bắt đầu bài Back từ Home. Đã qua các vòng SwiftShader. CLOSED trong công cụ. |
| 384-03 · QA | [Chuẩn bị sửa](../benchmarks/results/phase384-20261217/recovery/edit-prepare.txt) dùng Instant có phần nhỏ hơn ms, Engine từ chối đúng. | Tạo timestamp ms trong test, giữ nguyên Engine. Sửa, xóa, chuyển đều qua. CLOSED. |

## 8. Nợ kỹ thuật và giới hạn

[4/60 ô](../benchmarks/results/phase384-20261217/performance.csv) tăng P95 trên 10% so với 3.8.3, gồm số dư 1k, tìm kiếm, lịch sử tài khoản và tạo thu 10k. Tìm kiếm 55,91 → 72,49 ms, tạo thu 124,26 → 143,56 ms. Khác AVD và phiên đo, chưa đủ căn cứ quy hồi quy cho mã. Giữ nợ hiệu năng 50k/100k cùng các điểm chưa kết luận của 3.8.3. Đánh giá lại khi vượt 10k hoặc có chậm thực tế. ANR 384-01 vẫn là lỗi chặn.

Trên máy thật cần kiểm tra Release ký phù hợp, mở lạnh/ấm/nóng, đổi kỳ liên tục, CRUD và chuyển khoản sau kill, đa nhiệm, khóa/mở khóa, xoay, khởi động lại, RAM, nhiệt và pin dài hạn. Không dùng số liệu emulator thay cho các mục này.

## 9. Tệp thay đổi

Chỉ tạo mới trong phase này. Không sửa hoặc xóa tệp đầu vào.

- `benchmarks/phase384/Phase384StressTest.kt`, `Probe.kt` cho thao tác UI, đối soát, bắt điểm kill và đo tài nguyên trên bản lab.
- `scripts/phase384.py`, `phase384_device.py`, `phase384_summary.py` để dựng lab, điều khiển ADB, kiểm tra Release và tổng hợp CSV.
- Báo cáo này và [thư mục kết quả](../benchmarks/results/phase384-20261217/README.md). [Danh mục từng tệp kèm SHA-256](../benchmarks/results/phase384-20261217/SHA256SUMS.txt) bao phủ bộ bằng chứng trừ chính tệp danh mục.

## 10. Bằng chứng và tái lập

[Chỉ mục, cách đọc và lệnh tái lập](../benchmarks/results/phase384-20261217/README.md). Giữ riêng lần lỗi, lần bị ngắt và lần hoàn tất. Không commit, push, reset hay revert.

## 11. Checklist cuối

- [x] Baseline, build Debug, build Release, APK và lint
- [x] Đo bộ nhớ, tài nguyên, CPU và hoạt động nền trong các cửa sổ đã ghi
- [x] Kiểm thử stress tài chính, toàn vẹn DB và hồi quy chính
- [x] Process death và xác minh sau mở lại tại các điểm ghi đã chọn
- [x] Kiểm tra bằng chứng, ghi nợ kỹ thuật và báo cáo
- [ ] Ổn định toàn bộ phiên stress trên GPU host, còn ANR
- [ ] Tải dài đủ cả ba mốc, chưa hoàn tất 60 phút
- [ ] Ma trận lifecycle mở rộng và máy thật
- [ ] Product Owner phê duyệt GO

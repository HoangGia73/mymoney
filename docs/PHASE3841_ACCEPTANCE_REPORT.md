# Phase 3.8.4.1 · Nghiệm thu ổn định và điều tra ANR

**CONDITIONAL GO – Owner Approved** · 22/12/2026 · My Money 0.3.0-alpha.7 (11)

## Quyết định của chủ sở hữu

Sau khi xem xét báo cáo điều tra, kết quả hồi quy và trải nghiệm thực tế trên Samsung Galaxy S25 Ultra, chủ sở hữu My Money phê duyệt có điều kiện Phase 3.8.4.1 và chấp nhận rủi ro còn lại của ANR 384-01. Tạm dừng điều tra, không yêu cầu kiểm thử bổ sung. Quyết định này chỉ áp dụng cho Phase 3.8.4.1.

| Nội dung | Kết luận |
|---|---|
| Nghiệm thu kỹ thuật ban đầu | **NO-GO** theo tiêu chí ban đầu. Giữ nguyên kết quả, bằng chứng và giới hạn bên dưới. |
| Nguyên nhân ANR 384-01 | **Inconclusive**. Chưa đủ bằng chứng xác lập lỗi thuộc ứng dụng. |
| Trạng thái 384-01 | **Known Issue – Open – Monitoring Required**. Chưa khắc phục. Chỉ mở lại điều tra theo [các điều kiện đã duyệt](PHASE3841_ANR_INVESTIGATION.md#theo-doi-384-01). |
| Quyết định hiện hành | **CONDITIONAL GO – Owner Approved** theo quyết định chấp nhận rủi ro của chủ sở hữu. |

## Tóm tắt kỹ thuật và phản hồi máy thật

Chưa đủ bằng chứng phân loại nguyên nhân ANR ngày 17/12. Thiếu stack main và RenderThread của tiến trình gặp ANR đúng lúc mất focus. Lần chạy mới trên NVIDIA bắt được một lần chậm ở HardwareRenderer khi trở lại từ nền. Chưa chứng minh hai sự kiện có chung nguyên nhân. Không sửa mã ứng dụng.

Hai phiên hoàn chỉnh đều đạt 10 phút, 50 lần đổi kỳ, 0 ANR và 0 crash. **Toàn phase có một crash ở lần SwiftShader đầu do ngoại lệ từ mã kiểm thử.** Đã sửa cách báo lỗi của công cụ và chạy lại trên sổ sau crash. Giữ nguyên phiên lỗi trong kết quả. Đối soát tài chính 5/5 đạt.

**Samsung Galaxy S25 Ultra.** Người dùng xác nhận ứng dụng hoạt động bình thường và không gặp lại ANR trong phạm vi sử dụng thực tế. Chưa xác minh riêng bản APK đã cài hoặc từng ca trên phiếu, kể cả đổi nhanh chu kỳ Thống kê. Không suy ra PASS cho các mục đó.

[Điều tra chi tiết](PHASE3841_ANR_INVESTIGATION.md) · [Bằng chứng và phương pháp](../benchmarks/results/phase3841-20261222/README.md) · [Checklist máy thật](PHASE3841_REAL_DEVICE_CHECKLIST.md)

## Đối chiếu trước và sau

| Hạng mục | [Phase 3.8.4](PHASE384_ACCEPTANCE_REPORT.md) | Phase 3.8.4.1 |
|---|---|---|
| Debug / Release | PASS / PASS | [Debug](../benchmarks/results/phase3841-20261222/regression/debug.txt) và [Release](../benchmarks/results/phase3841-20261222/regression/release.txt) PASS |
| Lint Debug | Không chặn build | [0 lỗi, 5 cảnh báo, 1 gợi ý](../benchmarks/results/phase3841-20261222/regression/lint-results-debug.txt) |
| Unit | 28/28 | 28/28 PASS, đã chạy lại sau lượt dùng cache |
| Instrumentation | 68/68 | [68/68 PASS](../benchmarks/results/phase3841-20261222/regression/connected.txt), không thiếu hoặc đổi kết quả test nào |
| Process death | 6/6 | 6/6 PASS với PID đã dừng và xác minh sau mở lại |
| Đối soát theo phạm vi | 25 vòng ở 10.000 giao dịch | 5/5 vòng ở 1.000 giao dịch |
| Sai lệch / trùng / mất / chuyển thiếu vế / số dư âm | Không phát hiện | **0 / 0 / 0 / 0 / 0** trong phạm vi đã kiểm tra |
| Stress | SwiftShader 15 và 30 phút đạt, NVIDIA có ANR | NVIDIA đạt 600,110 giây. SwiftShader lần đầu FAIL, chạy lại đạt 600,053 giây |
| ANR | 1 | 0 mới. ANR cũ **Inconclusive**, vẫn mở |
| Crash | Không ghi nhận crash độc lập với ANR | 1 ở callback QA, 0 ở hai lượt hoàn chỉnh. Không đạt điều kiện 0 nếu xét toàn phase |
| Máy thật | NOT TESTED | Samsung Galaxy S25 Ultra hoạt động bình thường theo người dùng trong phạm vi sử dụng thực tế. Chưa xác minh từng mục checklist. |
| Nghiệm thu kỹ thuật ban đầu | NO-GO | **NO-GO** |
| Quyết định của chủ sở hữu cho 3.8.4.1 | — | **CONDITIONAL GO – Owner Approved** |

[Kết quả từng test](../benchmarks/results/phase3841-20261222/regression.csv) đối chiếu theo tên lớp và phương thức với phiên trước. XML instrumentation có 75 mục, 0 failure, 0 error và 7 skipped theo điều kiện vốn có. Sáu benchmark chuyên biệt không bật và ProcessRecoveryTest cần giao thức host chạy riêng. Không tính 7 mục này là PASS trong suite. [Bộ đếm](../benchmarks/results/phase3841-20261222/regression/counters.txt) ghi 10.000 thao tác ngẫu nhiên trên 10 seed, 7.419 chấp nhận, 2.581 từ chối và 0 mismatch. Bài FinancialPerformanceTest.isolatedDatasets thuộc 68 test sẵn có vẫn chạy các cỡ nội bộ. Không chạy lại chiến dịch stress 10.000 giao dịch.

## Phục hồi và dữ liệu

| Điểm dừng thực tế | PID | Kết quả |
|---|---:|---|
| Trước commit | 4509 | [PASS](../benchmarks/results/phase3841-20261222/regression/process-false.txt) |
| Sau commit | 4605 | [PASS](../benchmarks/results/phase3841-20261222/regression/process-true.txt) |
| Đang lưu | 5714 | [Marker](../benchmarks/results/phase3841-20261222/recovery/save-prepare.txt) · [PASS](../benchmarks/results/phase3841-20261222/recovery/save-verify.txt) |
| Đang sửa | 5883 | [Marker](../benchmarks/results/phase3841-20261222/recovery/edit-prepare.txt) · [PASS](../benchmarks/results/phase3841-20261222/recovery/edit-verify.txt) |
| Đang xóa | 6045 | [Marker](../benchmarks/results/phase3841-20261222/recovery/delete-prepare.txt) · [PASS](../benchmarks/results/phase3841-20261222/recovery/delete-verify.txt) |
| Đang chuyển tiền | 6209 | [Marker](../benchmarks/results/phase3841-20261222/recovery/transfer-prepare.txt) · [PASS](../benchmarks/results/phase3841-20261222/recovery/transfer-verify.txt) |

Ba vòng [NVIDIA](../benchmarks/results/phase3841-20261222/host/samples.csv) gồm thu, chi, chuyển nội bộ. Hai vòng [SwiftShader](../benchmarks/results/phase3841-20261222/swiftshader/samples.csv) gồm chi và chuyển nội bộ. Cả hai vòng đó hoàn tất trước crash, có mốc audit riêng. Mỗi vòng tạo với thao tác Lưu lặp, sửa, kiểm tra bút toán, đối chiếu Engine với Trang chủ, Ví, Thống kê, xóa và kiểm tra tombstone. Replay độc lập đối chiếu UUID theo thứ tự, chiều và giá trị hai vế, số dư từng bước, tài sản, thu chi theo kỳ và giao dịch gần nhất. PRAGMA integrity_check và foreign_key_check đạt.

[Sổ ngay sau crash](../benchmarks/results/phase3841-20261222/swiftshader/after-crash.txt) còn đúng 1.000 giao dịch, 1.399 bút toán, 399 chuyển khoản và 2 tombstone. Lần chạy lại mở chính sổ đó, xác minh bốn kỳ trước và sau phiên cùng hai tombstone. Không tính thêm vòng ghi. DB dùng cho đo tách biệt với DB sản phẩm.

## Hai cấu hình GPU và một lần chạy lại

Cùng AVD MyMoney384QA Android 17 API 37 x86_64, 4 CPU, RAM khách khoảng 4 GB, 1080 × 2400, 420 dpi. [NVIDIA GTX 1650](../benchmarks/results/phase3841-20261222/host-device.txt), [SwiftShader](../benchmarks/results/phase3841-20261222/swiftshader-device.txt) và [SwiftShader sau khởi động lại](../benchmarks/results/phase3841-20261222/swiftshader-retry-device.txt) xác nhận qua SurfaceFlinger. Máy chủ có tải nền thay đổi và có thời điểm ít RAM trống. Các lần chạy không phải phép đo cô lập hiệu năng driver.

| Chỉ số từ [summary.csv](../benchmarks/results/phase3841-20261222/summary.csv) | [NVIDIA](../benchmarks/results/phase3841-20261222/host/runner.txt) | [SwiftShader đầu](../benchmarks/results/phase3841-20261222/swiftshader/runner.txt) | [SwiftShader chạy lại](../benchmarks/results/phase3841-20261222/swiftshader-retry/runner.txt) |
|---|---:|---:|---:|
| Kết quả | PASS | **FAIL** | PASS |
| Thời gian lấy mẫu (giây) | 600,110 | 480,403 tới mẫu cuối | 600,053 |
| Tab / lần trở lại từ nền | 6.165 / 10 | 2.712 / 8 | 3.951 / 10 |
| Chọn kỳ / kết quả hiển thị đã đối chiếu / hủy khi tải đã xác nhận | [50 / 40 / 10](../benchmarks/results/phase3841-20261222/host/switches.csv) | [44 / 35 / 8](../benchmarks/results/phase3841-20261222/swiftshader/switches.csv) | [50 / 40 / 10](../benchmarks/results/phase3841-20261222/swiftshader-retry/switches.csv) |
| Đổi kỳ thường P50 / P95 / tối đa (ms) | 188 / 390 / 603 | 515 / 1.419 / 1.884 | 491 / 1.295 / 1.500 |
| Quay về kỳ hiện tại khi đang tải P50 / P95 (ms) | 178 / 310 | 677 / 1.768 | 536 / 2.055 |
| CPU tiến trình theo một lõi | 72,17% | 109,17% | 97,23% |
| PSS / RSS đỉnh mẫu (KiB) | 149.644 / 285.320 | 138.400 / 278.344 | 137.413 / 278.524 |
| Java / native đỉnh mẫu (KiB) | 33.370 / 25.811 | 12.296 / 25.405 | 11.712 / 23.327 |
| Heartbeat lớn nhất gồm khởi động (ms) | 1.239 | 1.781 | 2.332 |
| Số gap ≥ 5 giây trong mẫu | 0 | 0 | 0 |
| Callback SQL trên main quan sát được | 0 | 0 | 0 |
| SideEffect Thống kê / lần vẽ Canvas đến lựa chọn cuối | 3.787 / 31 | 1.926 / 28 | 2.473 / 30 |
| Gfxinfo khung giật / khung đã đo, P95 | 10.866 / 16.430, 65 ms | 7.072 / 8.630, 150 ms | 9.670 / 12.367, 109 ms |
| ANR / crash | 0 / 0 | 0 / 1 | 0 / 0 |

Trong mỗi lượt đủ thời gian, 30 lựa chọn thường và 10 lần quay về kỳ hiện tại đều khớp nhãn, thu, chi và chênh lệch. 10 lựa chọn còn lại bắt buộc ở trạng thái đang tải, không hiện tổng cũ. Đổi tiếp khi worker đang đọc, kiểm tra hủy Flow và kết quả cuối. Không suy ra SQLite dừng tức thì. Gfxinfo là mẫu cuối, có khung giật rõ rệt dưới tải thao tác liên tục. Chưa thể kết luận trải nghiệm mượt trên máy thật.

- [Main NVIDIA](../benchmarks/results/phase3841-20261222/host/main-thread.txt) có HardwareRenderer.nSetStopped khi resume, cùng [hai cảnh báo SurfaceSyncGroup](../benchmarks/results/phase3841-20261222/host/window-context.txt). Không tăng số callback SQL trong đoạn chậm đó. [Main SwiftShader](../benchmarks/results/phase3841-20261222/swiftshader-retry/main-thread.txt) cũng có nSetStopped và nSyncAndDrawFrame khi khởi động trước mốc start. Tên hàm này không định danh lỗi NVIDIA.
- [Crash SwiftShader](../benchmarks/results/phase3841-20261222/swiftshader/exit.txt) thuộc PID 2429, xảy ra ở lựa chọn đang tải thứ 9. Worker hết 5 giây chờ, assertion của công cụ thoát khỏi callback Room. Chưa biết vì sao tín hiệu đến trễ. Chuyển assertion về JUnit, giữ mốc 5 giây. Lần chạy lại có PID 2459. Không ghép thời gian, không bỏ log gốc và không dùng lần chạy lại để đổi trạng thái FAIL đầu tiên.

## APK và kiểm tra cài đặt

- `D:\Code\MyMoney\dist\phase3841\MyMoney-0.3.0-alpha.7-11-release.apk`
- `com.mymoney.app` · versionName `0.3.0-alpha.7` · versionCode `11` · 9.948.455 byte (9,49 MiB).
- SHA-256 `6D82C3B621BB49C40DC9BEBAE15618E9B9D7A04109BB44E8E1B8D27B51A30ACD`.
- [Chữ ký và SDK](../benchmarks/results/phase3841-20261222/apk/verification.txt) và [nội dung](../benchmarks/results/phase3841-20261222/apk/payload.txt) xác minh Release không debuggable, có arm64-v8a, không có DB mẫu hoặc probe QA. Ký ngoài Gradle bằng khóa debug cục bộ hiện có cho QA, không thay đổi cấu hình ký. APK trùng SHA-256 với Release QA trước. Chỉ dùng nội bộ, không bảo đảm cài đè bản có khóa khác.
- [Cài đè AVD](../benchmarks/results/phase3841-20261222/apk/install.txt) thành công, base.apk khớp SHA-256, mở lạnh 2.387 ms. [Trạng thái gói](../benchmarks/results/phase3841-20261222/apk/installed-package.txt) xác nhận version, PID và Activity. Phép dò chuỗi đầu dùng nhãn có dấu qua PowerShell và kiểm tra cả “Xem tất cả” ngoài phần nội dung quan sát được, trả về False. [Kiểm tra lại XML giao diện](../benchmarks/results/phase3841-20261222/apk/home-verified.txt) bằng Unicode xác nhận tám nhãn hiển thị thuộc đúng package. Không kiểm tra được nút “Xem tất cả” trong phép đo Release này.
- [Hướng dẫn và phiếu kiểm tra trên S25 Ultra](PHASE3841_REAL_DEVICE_CHECKLIST.md) không yêu cầu Developer Options, USB Debugging hay root. Phiếu đã ghi nhận phản hồi sử dụng trên điện thoại.

## Tệp thay đổi và lý do

| Đường dẫn | Lý do |
|---|---|
| `scripts/phase384.py` | Thêm callback tùy chọn trước khi biên dịch bản sao QA để tái sử dụng quy trình cũ. |
| `scripts/phase3841.py` | Cài bộ đếm trong bản sao, kiểm tra renderer, chạy đúng ca, lưu log từng phiên và hỗ trợ mở lại sổ. |
| `benchmarks/phase3841/StatisticsScenario.kt.inc` | Tạo đợt đổi kỳ nhanh, kiểm soát truy vấn đang tải và kiểm tra hủy, lifecycle, dữ liệu và thời lượng. |
| `benchmarks/phase3841/summarize.py` | Kiểm tra cấu trúc phiên và tính số đo từ log, tách phiên chưa đủ thời lượng. |
| `docs/PHASE3841_ANR_INVESTIGATION.md` | Dòng thời gian, stack, kiểm tra mã và giới hạn phân loại. |
| `docs/PHASE3841_ACCEPTANCE_REPORT.md` | Tổng hợp tiêu chí và quyết định nghiệm thu. |
| `docs/PHASE3841_REAL_DEVICE_CHECKLIST.md` | Cài đặt, ca thử, cách báo lỗi và trạng thái máy thật. |
| `benchmarks/results/phase3841-20261222/` | [Chỉ mục theo nhóm tệp](../benchmarks/results/phase3841-20261222/README.md) và [danh sách từng tệp kèm SHA-256](../benchmarks/results/phase3841-20261222/SHA256SUMS.txt) để truy nguyên kết quả. |
| `dist/phase3841/MyMoney-0.3.0-alpha.7-11-release.apk` | Tệp cục bộ để cài thử, Git bỏ qua. |

[Đối chiếu cuối](../benchmarks/results/phase3841-20261222/final-source-check.txt) xác nhận mã trong app/src và chứng cứ cũ không đổi. Không thay đổi schema, Financial Engine, giao diện, quy tắc tài chính, test gốc hoặc cấu hình ký. Không commit, push hoặc merge.

## Rủi ro còn lại và điểm dừng

Không chạy stress 15, 30, 60 phút, bộ 10.000 giao dịch riêng hoặc benchmark mở rộng. Thời lượng ngắn và sổ khác lần ANR ban đầu hạn chế khả năng tái hiện. Tỷ lệ khung chậm, một lần chờ quá hạn trong QA và thiếu stack lúc ANR vẫn cần theo dõi.

**Kết luận hiện hành · CONDITIONAL GO – Owner Approved.** Theo dõi 384-01 trong quá trình sử dụng. Không yêu cầu chạy lại mục 06–07 hoặc bất kỳ bài kiểm thử nào để hoàn tất quyết định này.

**Cập nhật lộ trình sau nghiệm thu.** Chủ sở hữu đã cho phép thực hiện [Phase 3.8.5 · Final Acceptance & Financial Core Baseline](PHASE385_ACCEPTANCE_REPORT.md). [Đề xuất phân trang](PHASE385_PLAN.md) đã được thay thế. Quyết định và toàn bộ số liệu của 3.8.4.1 được giữ nguyên.

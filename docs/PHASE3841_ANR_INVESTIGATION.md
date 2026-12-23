# Phase 3.8.4.1 · Điều tra ANR 384-01

Ngày 22/12/2026 · Sự cố 17/12/2026 · Giờ Việt Nam (UTC+7)

**384-01 · Known Issue – Open – Monitoring Required**

Chủ sở hữu đã [chấp nhận rủi ro của Phase 3.8.4.1](PHASE3841_ACCEPTANCE_REPORT.md) ở mức **CONDITIONAL GO – Owner Approved**. Kết luận kỹ thuật vẫn là **Inconclusive**. Tạm dừng điều tra, chưa khắc phục và chưa đóng lỗi.

## Tóm tắt kỹ thuật

**Inconclusive · chưa đóng 384-01.** Android đã chờ cửa sổ chính xác nhận mất focus 60.015 ms khi mở hộp chọn kỳ. Có dấu hiệu nghẽn đồng bộ khung hình trong PID ứng dụng ngay lúc sự cố và có bằng chứng độc lập về tắc nghẽn đồ họa của emulator sau khi PID đã chết. Đây là hướng điều tra ưu tiên. Thiếu stack main và RenderThread cùng thời điểm để chứng minh vì sao main không xử lý sự kiện. Chưa đủ căn cứ quy lỗi cho ứng dụng, driver NVIDIA hoặc Android Runtime. Giữ nguyên mã sản phẩm.

Đối chiếu [báo cáo 3.8.4](PHASE384_ACCEPTANCE_REPORT.md) và [chỉ mục gốc](../benchmarks/results/phase384-20261217/README.md). [Kiểm tra hash](../benchmarks/results/phase3841-20261222/source-check.txt) khớp đủ 114 tệp trong danh mục cũ và 110 tệp app/src. Bổ sung hai nguồn lưu cục bộ của ngày 17/12, có SHA-256 và số dòng gốc trong các trích đoạn. Không thay đổi kết quả FAIL cũ.

## Diễn tiến quan sát được

Mốc giờ và số dòng dưới đây theo [system.txt](../benchmarks/results/phase384-20261217/long/stress-0/system.txt). PID ứng dụng 9292, Android 17 x86_64, GPU host GTX 1650.

| Thời điểm | Bằng chứng | Giới hạn diễn giải |
|---|---|---|
| Trước sự cố | [samples.csv](../benchmarks/results/phase384-20261217/long/stress-0/samples.csv) kết thúc ở wallet sau 119 vòng, 1.786 lượt chuyển tab, chưa ghi mốc statistics kế tiếp. | Kịch bản tiếp theo vào Thống kê và mở chọn kỳ. Không có dấu xác nhận người dùng đã chọn xong kỳ mới. |
| 15:40:37.737–.751 | Dòng 928–936, main đăng ký callback Dialog, cửa sổ 2619f6e yêu cầu focus, tạo Surface #620 và gọi applyTransactionOnDraw. | Main còn chạy tại mốc này. |
| 15:40:37.916–15:40:38.766 | Cửa sổ db45a77 mất focus khi chưa có cửa sổ mới hiển thị. Hai SurfaceSyncGroup #88, #89 không nhận transaction trong 1.000 ms. reportDrawFinished đến từ TID 9322. | Callback dự phòng của luồng khác không chứng minh main đã xử lý focus. |
| 15:41:17.252 | GC có hai khoảng dừng 240 µs và 3,084 ms, tổng 295,924 ms. | Không giải thích được 60 giây. |
| 15:41:37.513 | Dòng 953, ReferenceQueueDaemon timeout khi nhắm tới HardwareRenderer$DestroyContextRunnable sau khoảng 10,07 giây. | Thêm dấu hiệu nghẽn renderer, chưa biết hàm đang chặn main. |
| 15:41:37.936–15:41:38.045 | Dòng 954–976, [InputDispatcher](../benchmarks/results/phase384-20261217/long/stress-0/lastanr.txt) chờ FocusEvent(hasFocus=false) 60.015 ms, [runner](../benchmarks/results/phase384-20261217/long/stress-0/runner.txt) nhận keyDispatchingTimedOut. Hệ thống kết thúc instrumentation và PID 9292 chết bởi SIGKILL. | ANR có thật. Đây không phải lỗi assertion hoặc timeout chờ nhãn trong test. |
| 15:42:07.865–15:42:35.359 | pre_watchdog ghi monitor, display và animation bị chặn. Dòng 981 ghi WindowManager mới gửi chuyển cảnh CLOSE #106 được tạo lúc 15:41:37.953. | Hệ thống còn gặp trục trặc sau khi tiến trình đã chết. Có thể là hệ quả của xử lý đóng cửa sổ. |

### Phát hiện bổ sung từ dump đầy đủ

[Trích đoạn pre_watchdog có số dòng](../benchmarks/results/phase3841-20261222/pre-watchdog.txt) mở rộng [watchdog cũ](../benchmarks/results/phase384-20261217/long/stress-0/watchdog.txt). Các tiến trình được lấy mẫu nối tiếp, không đồng thời.

- PID 672 lúc 15:42:08. Luồng android.anim tid 17 giữ WindowManagerGlobalLock trong đường xử lý snapshot qua TaskSnapshotController và nativeCaptureLayers. watchdog.monitor và android.display cùng chờ khóa đó.
- PID 525 lúc 15:42:22. Trong SurfaceFlinger, luồng Binder có captureLayersSync và captureScreenCommon. RenderEngine sysTid 557 đang đọc qemu_pipe_read qua libEGL_emulation, QemuPipeStream, glBufferDataSyncAEMU_enc và SkiaGLRenderEngine. Một luồng RegionSampling đi qua renderScreenImpl. Không suy ra các luồng này xử lý cùng một yêu cầu chỉ từ stack.
- PID 533 lúc 15:42:23. Luồng sysTid 599 của allocator ranchu có qemu_pipe_read, rcCreateColorBufferDMA_enc và GoldfishAllocator. Đây là dấu vết đường cấp phát đồ họa ảo hóa. Một mẫu native không đo được thời lượng của từng lần đọc.
- [Log máy chủ](../benchmarks/results/phase3841-20261222/host-incident.txt) có lỗi ColorBuffer 3509 và bind texture trước thông báo tắt emulator, không có timestamp từng dòng. Không thể ghép ID đó với Surface #620. Không thấy sự kiện Windows khớp bộ lọc driver, treo hoặc cạn tài nguyên trong khoảng 15:39:30–15:44:00. Không loại trừ lỗi driver.
- [Lần lấy stack cũ](../benchmarks/results/phase384-20261217/long/stress-0/main-thread.txt) bị debuggerd từ chối. Dump pre_watchdog bắt đầu khoảng 30 giây sau khi PID 9292 đã chết và không có stack của PID này. Khoảng trống này ngăn kết luận nhân quả.

### CPU, bộ nhớ và khung hình

Mẫu cuối tại elapsed 2.027.213 ms ghi RSS 279.248 KiB, PSS 137.516 KiB, Java dùng 10.488 KiB và native 24.454 KiB. Không thấy OOM hay lý do kill vì thiếu bộ nhớ trong log sự cố. Mẫu CPU 59% trong [adb.txt](../benchmarks/results/phase384-20261217/long/stress-0/adb.txt) thuộc 15:37:16–15:37:37, không đại diện phút mất focus. Không có mức sử dụng GPU vật lý đúng thời điểm đó.

[Khung chậm 11.567 ms](../benchmarks/results/phase384-20261217/long/stress-0/frame-events.txt) ở vòng 28 kết thúc quanh elapsed 1.363 giây, sớm hơn sự cố khoảng 11 phút. DrawStart trừ PerformTraversalsStart khoảng 11.466 ms. Phần lớn thời gian trôi qua trước lúc vẽ. Không được cộng khung này vào timeout cuối hoặc quy toàn bộ cho GPU. Nhịp main dài nhất 11.717 ms trong mẫu cuối là cực đại tích lũy. [Đối soát sau ANR](../benchmarks/results/phase384-20261217/long/stress-0/after-anr.txt) còn 119 tombstone đúng, không còn header hay chân giao dịch, kiểm tra toàn vẹn và khóa ngoại đạt.

## Đường xử lý trong ứng dụng

1. [MainActivity](../app/src/main/kotlin/com/mymoney/app/MainActivity.kt) dùng SupervisorJob và Main.immediate cho scope UI, hủy khi hủy Activity. [MyMoneyApp](../app/src/main/kotlin/com/mymoney/app/ui/navigation/MyMoneyApp.kt) thu state theo lifecycle. Không thấy lệnh chờ đồng bộ DB trong callback chọn kỳ.
2. [OverviewViewModel](../app/src/main/kotlin/com/mymoney/app/ui/overview/OverviewViewModel.kt) chia sẻ kỳ hiện tại bằng StateFlow chạy chủ động. Kết hợp danh sách kỳ và chỉ số chọn, dùng flatMapLatest cho kỳ trước và WhileSubscribed với replayExpirationMillis bằng 0. [FinancialEngine](../app/src/main/kotlin/com/mymoney/app/domain/finance/FinancialEngine.kt#L210) phát null trước khi tính lại bằng transformLatest. Cơ chế hủy áp dụng cho đọc. Không sửa vòng đời lệnh ghi.
3. [FinancialRepository](../app/src/main/kotlin/com/mymoney/app/data/repository/FinancialRepository.kt#L86) dùng Room withTransaction và ném lại CancellationException. Engine đọc số dư, danh mục, giao dịch trong kỳ và giao dịch gần nhất. Cộng Long có kiểm tra, loại chuyển nội bộ và điều chỉnh khỏi thu chi. Replay lịch sử vẫn tốn công theo kích thước sổ. Hủy Flow không bảo đảm cắt ngay một truy vấn native hay một đoạn CPU không có điểm tạm dừng.
4. [AnalyticsScreen](../app/src/main/kotlin/com/mymoney/app/ui/screens/analytics/AnalyticsScreen.kt#L60) giữ trạng thái hộp chọn cục bộ, chỉ hiện số liệu khi window trùng kỳ chọn. Các nhóm chi tạo tỷ trọng, màu và cung trên Canvas. Phiên lỗi chạy sổ rỗng sau xóa nên nhánh không có chi tiêu hiển thị nội dung trống. Không có căn cứ gán lần treo này cho phép tính hay vẽ biểu đồ. Việc mở cửa sổ Dialog vẫn cần đồng bộ Surface.

## Lần chậm đo được trên NVIDIA ngày 22/12

Đợt thứ sáu có một đoạn treo ngắn tự hồi phục. [Năm lựa chọn](../benchmarks/results/phase3841-20261222/host/switches.csv) đã hoàn tất tại elapsed 1.315.614 ms. [Mẫu vòng đời](../benchmarks/results/phase3841-20261222/host/samples.csv) ghi vào nền tại 1.316.438 và trở lại tại 1.317.676 ms. Trong khoảng này, số callback SQL đứng yên ở 26.297, số lần SideEffect của điều hướng vẫn là 4.873.

[Log cửa sổ](../benchmarks/results/phase3841-20261222/host/window-context.txt) ghi resume lúc 16:08:28.399. Hai SurfaceSyncGroup #90 và #91 timeout lúc 16:08:29.439–.441. Main bỏ lỡ 66 khung, tiến trình hệ thống PID 938 cũng báo bỏ lỡ 63 khung. HWUI báo khung 1.124 ms. Từ PerformTraversalsStart đến DrawStart mất 1.070,33 ms.

Tại uptime 1.317.541 ms, sau 1.150 ms không nhận heartbeat, [stack main](../benchmarks/results/phase3841-20261222/host/main-thread.txt) nằm ở HardwareRenderer.nSetStopped qua ViewRootImpl.draw và performTraversals. Mẫu rơi trong khoảng traversal trước DrawStart của khung này. Đây là bằng chứng main đi vào lời gọi native của renderer khi giao diện bị chậm. Một mẫu không chứng minh toàn bộ 1.070 ms ở cùng một hàm. Lần chậm xảy ra **khi resume**, sau khi đã xác minh kỳ mới. Cặp timeout giống lần trước nhưng lần này tự hồi phục, không có ANR. Không thể dùng stack mới thay cho stack bị thiếu của PID 9292.

## Sự cố riêng của phép đo trên SwiftShader

Ngày 22/12 lúc 16:23:59, [Android ghi am_crash](../benchmarks/results/phase3841-20261222/swiftshader/logcat.txt) cho PID 2429. [Lịch sử thoát](../benchmarks/results/phase3841-20261222/swiftshader/exit.txt) ghi APP CRASH(EXCEPTION). [Stack](../benchmarks/results/phase3841-20261222/swiftshader/runner.txt) cho thấy IllegalStateException xuất phát từ Phase384StressTest.kt dòng 585 trong callback Probe.query của Room. [Mã đo ban đầu](../benchmarks/results/phase3841-20261222/swiftshader/original-scenario.kt.inc) dùng check trực tiếp trên kết quả chờ tín hiệu đổi kỳ trong 5 giây. Khi quá hạn ở đợt 9, ngoại lệ thoát khỏi coroutine callback và làm chết tiến trình. Chưa xác định vì sao thao tác không phát tín hiệu đúng hạn. Không có bằng chứng xác nhận lỗi ghi dữ liệu hoặc ANR ở sự kiện này.

Giữ nguyên lần thất bại. [Kiểm tra DB và WAL sau crash](../benchmarks/results/phase3841-20261222/swiftshader/after-crash.txt) ghi 1.000 ID khác nhau, 1.399 chân, 399 chuyển khoản, không có chuyển khoản lỗi theo truy vấn và 2 tombstone. [Bản đo sửa](../benchmarks/phase3841/StatisticsScenario.kt.inc) chuyển kết quả chờ từ callback sang luồng JUnit qua CompletableFuture. Điều kiện worker, hạn 5 giây của callback, kiểm tra hủy, nội dung UI và số lượt vẫn bắt buộc. Lần chạy lại dùng sổ đã có hai vòng đối soát và kiểm tra lại bốn kỳ, không lặp thêm thao tác ghi. APK ứng dụng đo không đổi, chỉ thay APK androidTest. Không suy rộng crash do callback đo sang bản Release.

## Đánh giá giả thuyết

| Phân loại | Nhận định |
|---|---|
| Application Issue | Chưa xác lập. Thiếu stack tại thời điểm treo để loại trừ công việc main, khóa, vòng lặp Compose hay tác động của instrumentation. |
| Emulator/Environment Issue | Hướng có nhiều bằng chứng nhất. Có sự cố hệ thống cửa sổ và dấu vết đồ họa ảo hóa sau khi app đã dừng. Chưa chứng minh được chiều nhân quả với sự kiện mất focus. |
| GPU/Driver Issue | Thiếu trace driver hoặc reset có thời điểm tương ứng. Cấu hình host bao gồm cả tầng dịch đồ họa emulator. |
| Android Runtime Issue | Không thấy khoảng dừng ART tương ứng. Timeout dọn context không đủ để xác nhận lỗi ART. |
| **Inconclusive** | **Kết luận cho ANR ban đầu.** Không thay đổi Engine, Room, UI, timeout hoặc nghiệp vụ dựa trên giả thuyết. |

Xem [nghiệm thu và số đo hai renderer](PHASE3841_ACCEPTANCE_REPORT.md). Phiên 1.000 giao dịch trong 10 phút không tái tạo toàn bộ lịch sử cửa sổ của lần lỗi cũ. Không tăng tải lên 10.000 vì lần gốc xảy ra trên sổ rỗng và chưa có dấu hiệu phụ thuộc số dòng.

<a id="theo-doi-384-01"></a>
## Theo dõi và điều kiện mở lại điều tra

Chưa tái hiện ANR trong các lần kiểm thử lại. Người dùng xác nhận Samsung Galaxy S25 Ultra hoạt động bình thường trong phạm vi sử dụng thực tế. Chưa có bằng chứng xác lập lỗi thuộc ứng dụng. Chủ sở hữu không yêu cầu kiểm thử bổ sung hay thu trace thường trực.

Chỉ mở lại điều tra khi có ít nhất một trong năm điều kiện sau.

1. ANR tái xuất hiện trên thiết bị thật.
2. ANR tái xuất hiện trong các phase tiếp theo.
3. Phát hiện treo giao diện lặp lại.
4. Phát hiện ảnh hưởng đến tính toàn vẹn dữ liệu tài chính.
5. Có bằng chứng kỹ thuật mới đủ để xác định nguyên nhân.

Khi mở lại, ưu tiên thu **Perfetto trace, Main Thread stack và RenderThread stack đồng thời với sự cố**. Ghi Binder, scheduling, gfx và FrameTimeline trên cùng trục thời gian. Đối chiếu với mốc mất focus, PID, cửa sổ, thao tác, phiên bản và cấu hình thiết bị trước khi kết luận. Bảo toàn bằng chứng gốc, tránh ghi dữ liệu tài chính cá nhân. Nếu phát hiện sai lệch tài chính, dừng nghiệm thu và báo ngay cho chủ sở hữu.

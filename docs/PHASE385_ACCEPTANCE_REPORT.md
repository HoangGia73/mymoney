# Phase 3.8.5 · Final Acceptance & Financial Core Baseline

**CONDITIONAL GO · 22/12/2026 · My Money 0.3.0-alpha.7 (11) · Room v3**

[Financial Core Baseline](FINANCIAL_CORE_BASELINE.md) · [Bằng chứng](../benchmarks/results/phase385-20261222/README.md) · [Known issues](KNOWN_ISSUES.md) · [Roadmap](ROADMAP.md) · [Kế hoạch Phase 4](PHASE4_IMPLEMENTATION_PLAN.md)

## 1. Kết luận nghiệm thu

Đạt các tiêu chí kỹ thuật trong phạm vi có giới hạn mà chủ sở hữu quy định. Không phát hiện sai lệch tài chính hoặc lỗi nghiêm trọng mới. Giữ **CONDITIONAL GO** vì ANR 384-01 còn mở và chủ sở hữu đã chấp nhận rủi ro này. Kết luận dành cho Financial Core phục vụ cá nhân. Chưa phê duyệt phát hành đại trà hoặc triển khai Phase 4.

[Nghiệm thu 3.8.4.1](PHASE3841_ACCEPTANCE_REPORT.md) đã ghi rõ NO-GO kỹ thuật ban đầu và **CONDITIONAL GO – Owner Approved**. Không đổi kết quả cũ. Chủ sở hữu xác định phạm vi 3.8.5 là nghiệm thu và xác lập baseline. [Đề xuất phân trang](PHASE385_PLAN.md) đã được thay thế.

**Cách hiểu phạm vi kiểm thử.** Chủ sở hữu yêu cầu bao phủ toàn bộ bộ test hiện hành, đồng thời giới hạn mỗi dataset ở 1.000 giao dịch và cấm lặp lại các bài lớn. Có 64/64 instrumentation chạy mới, 4/4 phương thức nặng dùng kết quả PASS đã xác minh trên cùng nguồn. Vì vậy 68/68 phương thức chuẩn có bằng chứng đạt, trong đó 4 phương thức không chạy trong phiên này. Không chuyển bất kỳ NOT TESTED nào thành PASS.

## 2. Kết quả và bằng chứng

| Tiêu chí | Kết quả | Bằng chứng |
|---|---|---|
| Debug và lint | PASS, 0 lỗi, 5 cảnh báo, 1 gợi ý | [Gradle](../benchmarks/results/phase385-20261222/regression/debug.txt), [lint](../benchmarks/results/phase385-20261222/regression/lint-results-debug.txt), [aapt](../benchmarks/results/phase385-20261222/apk/debug.txt) |
| Release | PASS, xác minh chữ ký v2/v3 và căn chỉnh APK | [Build](../benchmarks/results/phase385-20261222/regression/release.txt), [APK](../benchmarks/results/phase385-20261222/apk/verify.txt) |
| Unit | **28/28 PASS** trong lượt chạy lại task unit | [Kết quả từng phương thức](../benchmarks/results/phase385-20261222/regression.csv) |
| Instrumentation mới | **64/64 PASS**, 0 lỗi, 0 bỏ qua trong tập đã chọn | [Connected](../benchmarks/results/phase385-20261222/regression/connected.txt), [phạm vi](../benchmarks/results/phase385-20261222/regression/selection.txt), [runner](../benchmarks/results/phase385-20261222/app-events.txt) |
| Instrumentation kế thừa | **4/4 PASS cũ** | [Bảng phân nguồn](../benchmarks/results/phase385-20261222/regression.csv) |
| Phục hồi tiến trình | **6/6 PASS kế thừa**, không chạy lại | [Hai phía commit](../benchmarks/results/phase3841-20261222/regression/recovery.txt), [bốn tình huống ghi](../benchmarks/results/phase3841-20261222/recovery/) |
| Đối soát 1.000 giao dịch | **1/1 PASS mới** trên DB QA, không stress | [JUnit](../benchmarks/results/phase385-20261222/audit/runner.txt), [các chốt kiểm tra](../benchmarks/results/phase385-20261222/coverage.txt) |
| Sai lệch / mất / trùng / thiếu vế / số dư âm | **0 / 0 / 0 / 0 / 0** trong phạm vi đã kiểm tra | [Trình tự đối soát](../benchmarks/results/phase385-20261222/audit/one_round.py), [kiểm tra độc lập](../benchmarks/phase384/Phase384StressTest.kt) |
| Database / khóa ngoại | PASS. integrity_check trả ok, foreign_key_check rỗng, bật enforcement, đủ 9 trigger, không có ledger sai cấu trúc phát hiện được | [Kết quả DB](../benchmarks/results/phase385-20261222/audit/checks.txt) |
| Smoke chức năng chính và đồng bộ | PASS trên AVD. UI đọc sổ 1.000 dòng, thao tác ghi trên DB test riêng | [Tổng hợp](../benchmarks/results/phase385-20261222/coverage.txt), [hồi quy từng ca](../benchmarks/results/phase385-20261222/regression.csv) |
| ANR / crash mới thuộc My Money | **0 / 0** trong các lượt hiện tại. Có một ANR riêng của launcher AVD | [Log theo package và PID](../benchmarks/results/phase385-20261222/app-events.txt) |
| Cài đè Release QA | PASS trên AVD, cùng thời điểm cài đầu và 7 trường tiền hiển thị | [Kiểm tra hoàn chỉnh](../benchmarks/results/phase385-20261222/apk/reinstall-final.txt) |
| Máy thật | Người dùng xác nhận hoạt động bình thường trên S25 Ultra trong phạm vi thực tế. Cài đè trực tiếp bản 3.8.5 trên điện thoại **NOT TESTED** | [Phiếu máy thật](PHASE3841_REAL_DEVICE_CHECKLIST.md), 8 mục chưa có xác minh riêng |

### Phạm vi chạy mới

Một AVD riêng MyMoney384QA, API 37 x86_64. Tổng số 64 phương thức chuẩn gồm AccountManagementTest (4), AccountMigrationTest (2), FinancialAcceptanceTest (1), FinancialEngineTest (30), FinancialOverviewIntegrationTest (1), MyMoneyDatabaseTest (12), Phase382RegressionTest (6), Phase383NavigationTest (2), Phase383RegressionTest (5) và TransferQaEmulatorTest (1). Ca coreBaseline chạy độc lập, không cộng vào mẫu số 64 hoặc 68.

| Nhóm rà soát | Kết quả thực tế |
|---|---|
| Tài khoản | Thiết lập nguyên tử, số dư đầu 0 hợp lệ, từ chối âm và tràn, thêm, sửa, sắp xếp, khóa thuộc tính khi có bút toán, lưu trữ số dư 0 và khôi phục. |
| Giao dịch | Thu, chi, sửa, xóa, điều chỉnh, số dư trước/sau, ghi lùi ngày, chống ghi lại và xử lý phiên bản cũ. Ca hủy ghi kiểm tra rollback tạo, sửa và xóa. |
| Chuyển nội bộ | Kiểm tra khác tài khoản, đủ tiền, hai vế bằng nhau, rollback khi vế hai lỗi, bảo toàn tài sản, không tính vào thu chi. |
| Engine và UI | Kiểm tra Long, tràn số, thứ tự khi trùng thời gian, biên ngày 10, điều hướng nhanh, khôi phục Activity, đọc sau ghi và thử lại khi gặp lỗi DB. |
| Database | Kiểm tra khóa ngoại, unique, chiều bút toán, tính nguyên tử, mở lại DB riêng, schema xuất, migration 1 → 2 và 2 → 3. Không đổi schema. |

**Một vòng tổng thể.** [Bản sao QA](../benchmarks/results/phase385-20261222/audit/build.txt) dùng `phase385-audit.db` tách khỏi `mymoney.db`. Dữ liệu chia qua nhiều kỳ, có thu và chi trong kỳ hiện tại. Đối chiếu UUID dự kiến theo thứ tự, 1.000 header riêng biệt, 1.399 bút toán và 399 chuyển khoản. Kiểm tra số dư từng bước, tài sản, thu chi, tài khoản và 5 ID gần nhất với Engine. Xác minh Trang chủ, Ví, chi tiết Techcombank, Thống kê, Lịch sử và mở chi tiết giao dịch. Đếm lại header và bút toán sau khi xem. Không ghi thêm giao dịch thứ 1.001.

## 3. Bằng chứng kế thừa và giới hạn

- [Phase 3.7](PHASE37_FINAL_ACCEPTANCE.md) cung cấp giao thức dừng tiến trình thật, tranh chấp, hủy, offline và kiểm tra độc lập. [Phase 3.8.4](PHASE384_ACCEPTANCE_REPORT.md) cung cấp đo tải, tài nguyên và ca ANR lịch sử. Không lặp lại các chiến dịch này.
- [Phase 3.8.4.1](PHASE3841_ACCEPTANCE_REPORT.md) cung cấp 5 vòng đối soát cũ, 6 ca dừng tiến trình, 2 lượt đầy đủ và một lượt SwiftShader FAIL do ngoại lệ công cụ đo. Giữ nguyên cả PASS lẫn FAIL. Không cộng các vòng cũ vào số vòng mới.
- Bốn ca kế thừa là `accountAndTransactionRacesSerialize` (70 cặp), `randomizedTenSeedsThousandOperationsEach`, `hundredConcurrentExpensesTransfersAndRetries` và `isolatedDatasets` có 10k/50k. [Đối chiếu](../benchmarks/results/phase385-20261222/source-check.txt) khớp toàn bộ 110 tệp app/src và 184 tệp trong hai danh mục bằng chứng cũ. Debug và Release chưa ký cũng khớp hash 3.8.4.1. Sáu benchmark tùy chọn và một phương thức cần host điều khiển không thuộc 68 test chuẩn, không cộng thành PASS mới.
- Không stress theo thời lượng, không chạy 10k, không đo GPU chuyên sâu, không điều tra lại ANR cũ và không chạy lại process death. Không suy ra hiệu năng sổ lớn hoặc xác nhận toàn bộ máy thật từ emulator.

## 4. APK Release cho sử dụng cá nhân

| Thuộc tính | Giá trị |
|---|---|
| Tệp | `D:\Code\MyMoney\dist\phase385\MyMoney-0.3.0-alpha.7-11-release.apk` |
| Danh tính | `com.mymoney.app` · 0.3.0-alpha.7 · versionCode 11 · Room v3 |
| Kích thước | 9.948.455 byte, khoảng 9,49 MiB |
| SHA-256 | `6D82C3B621BB49C40DC9BEBAE15618E9B9D7A04109BB44E8E1B8D27B51A30ACD` |
| Hỗ trợ | Min SDK 26, target 37, có arm64-v8a. Không bật debuggable. [Kiểm tra gói](../benchmarks/results/phase385-20261222/apk/verify.txt) |
| Chữ ký | Ký ngoài Gradle bằng khóa debug QA cục bộ đang dùng. Không đổi cấu hình, không phát hành rộng rãi. Cùng hash toàn APK với Release QA 3.8.4.1. |

Gói đã ký giữ nguyên 144 mục của bản build chưa ký, chỉ thêm metadata chữ ký. Không tìm thấy tệp DB hoặc dấu hiệu công cụ và fixture QA đã kiểm tra trong DEX. Bản thử có dữ liệu mẫu không phải tệp bàn giao. [Đối chiếu nội dung](../benchmarks/results/phase385-20261222/source-check.txt).

**Kiểm tra cài đè.** Hai lượt dò UI đầu bị hộp thoại ANR của Nexus Launcher che trước hoặc sau cài, giữ [lần đầu](../benchmarks/results/phase385-20261222/apk/update.txt), [lần hai](../benchmarks/results/phase385-20261222/apk/reinstall.txt) và [focus cửa sổ](../benchmarks/results/phase385-20261222/apk/focus-after.txt). Sau khi đóng hộp thoại trên máy QA, đã kiểm tra cài lại cùng phiên bản bằng install -r. Thời điểm cài đầu vẫn là 17/12/2026 15:09:32, thời điểm cập nhật thay đổi, 7 trường tiền hiển thị khớp và hash base.apk đúng. Đây là kiểm tra các giá trị quan sát được, không phải so sánh toàn bộ DB riêng trên điện thoại. Đã [đặt lại đúng APK Release](../benchmarks/results/phase385-20261222/apk/restored.txt) trên AVD sau kiểm thử.

### Cập nhật an toàn trên Samsung Galaxy S25 Ultra

1. **Nếu đang dùng đúng Release QA 3.8.4.1 có cùng SHA-256, có thể giữ nguyên bản đang cài.** Tệp 3.8.5 giống hệt. Không cần cài lại để nhận thay đổi tính năng.
2. Nếu cần cài, chỉ dùng tệp đã đối chiếu bằng `Get-FileHash -Algorithm SHA256 -LiteralPath 'D:\Code\MyMoney\dist\phase385\MyMoney-0.3.0-alpha.7-11-release.apk'`. Chuyển APK qua kênh tin cậy. Không chuyển kho khóa.
3. Mở File của bạn, chọn APK và chọn Cập nhật nếu đang có bản phù hợp. Android kiểm tra package, chứng thư ký tương thích và versionCode không thấp hơn bản đã cài. Không bảo đảm đường cập nhật từ bản ký khác hoặc code cao hơn. Xem [điều kiện cập nhật Android](https://developer.android.com/google/play/app-updates) và [hướng dẫn Samsung](https://www.samsung.com/us/support/troubleshoot/TSG10001914/).
4. Chỉ cấp quyền cài từ nguồn đã chọn nếu được phép và thu hồi sau đó. Không cần Developer Options, USB Debugging hoặc root. Nếu bị chính sách bảo vệ chặn, báo xung đột chữ ký hoặc yêu cầu gỡ bản cũ, **dừng lại, không gỡ ứng dụng, không xóa dữ liệu**. Database bị loại khỏi Android backup. Xem [hướng dẫn máy thật](PHASE3841_REAL_DEVICE_CHECKLIST.md).
5. Sau khi mở lại, kiểm tra trạng thái thiết lập, tổng tài sản, số dư từng tài khoản và một vài giao dịch gần nhất trước khi nhập mới. Nếu có chênh lệch, dừng ghi và giữ bằng chứng đã che thông tin cá nhân.

## 5. Baseline, nợ kỹ thuật và bàn giao

[Financial Core Baseline](FINANCIAL_CORE_BASELINE.md) xác định FinancialEngine là nguồn có thẩm quyền. Không cho phép Phase 4 ghi trực tiếp ledger. [Known Issues](KNOWN_ISSUES.md) giữ **384-01 · Inconclusive · Known Issue – Open – Monitoring Required** cùng năm điều kiện mở lại. Chưa khắc phục. Các giới hạn chính gồm đọc lịch sử chung 250 dòng, chi phí phát lại khi sổ lớn, khóa ký QA, chưa có cơ chế sao lưu và chưa có hợp đồng nhập sự kiện ngân hàng an toàn.

| Tệp hoặc nhóm | Thay đổi trong phiên |
|---|---|
| `README.md`, `docs/ROADMAP.md` | Cập nhật trạng thái dự án, tổng hợp lộ trình do không tìm thấy tệp roadmap gốc riêng. |
| `docs/PHASE385_PLAN.md`, `docs/PHASE3841_ACCEPTANCE_REPORT.md` | Đánh dấu đề xuất phân trang đã được thay thế và cập nhật đường dẫn chuyển tiếp. Không sửa quyết định hoặc kết quả cũ. |
| `docs/PHASE385_ACCEPTANCE_REPORT.md` | Báo cáo này, phạm vi, kết quả, cài đè và quyết định. |
| `docs/FINANCIAL_CORE_BASELINE.md` | Mốc kiến trúc, API, nghiệp vụ, schema và ranh giới quyền ghi. |
| `docs/KNOWN_ISSUES.md` | Trạng thái, điều kiện theo dõi và giới hạn. |
| `docs/PHASE4_IMPLEMENTATION_PLAN.md` | Kế hoạch tích hợp và điều kiện duyệt từng bước. |
| `benchmarks/results/phase385-20261222/` | [Chỉ mục](../benchmarks/results/phase385-20261222/README.md), log, XML, so khớp test, kịch bản audit và kiểm tra cài đè, [danh mục SHA-256](../benchmarks/results/phase385-20261222/SHA256SUMS.txt). |
| `dist/phase385/MyMoney-0.3.0-alpha.7-11-release.apk` | APK Release ký QA cục bộ, Git bỏ qua. |

## 6. Quyết định tiếp theo

[Kế hoạch Phase 4](PHASE4_IMPLEMENTATION_PLAN.md) đề xuất xác minh mẫu Techcombank Mobile và VCB Digibank, nhận diện ngoại tuyến, chờ xác nhận và chống trùng trước khi tự ghi. Chủ sở hữu cần chọn ngân hàng ưu tiên, chế độ xác nhận, quy tắc liên kết tài khoản, thời hạn lưu dữ liệu và phạm vi duyệt thay đổi Engine hoặc schema nếu cần. Không quản lý công nợ MoMo hoặc tự động phân bổ lương.

Dừng tại Phase 3.8.5. Không thay đổi mã ứng dụng, Engine, schema, UI, số phiên bản hoặc cấu hình ký. Không triển khai listener, parser hay bất kỳ tính năng Phase 4 nào. Không commit, push hoặc merge.

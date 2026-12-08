# PHASE 3.7 — HOÀN TẤT VÀ NGHIỆM THU

Ngày kiểm tra: 08/12/2026. Quyết định đề xuất: **GO cho Phase 3.7**, chờ người dùng phê duyệt. Chưa triển khai Phase 3.8.

## A. Executive summary

Các nhóm bắt buộc đã thực thi thành công: process death thật trước/sau commit, cancellation/rollback, bảy loại race, offline mutations, lỗi database/retry/loading trên UI thật, final regression và audit integrity. Không phát hiện lỗi ứng dụng mới ảnh hưởng tính toàn vẹn tài chính. FIN-37-001 từ lượt trước được giữ nguyên và regression tiếp tục pass.

## B. Baseline verification

Source xác nhận versionName 0.3.0-alpha.7, versionCode 11 và Room schema 3. Working tree đã có nhiều thay đổi Phase 3.3–3.7 trước lượt này; không reset/ghi đè chúng. Inventory cũ là 28 unit và 53 instrumentation tests. Kết quả 20.000 randomized operation trước đây là lịch sử; lượt cuối mới thực thi 10.000 operation, không cộng lịch sử thành số mới hoặc số seed độc lập.

Emulator Pixel_9 ban đầu chưa chạy; đã khởi động API 37, không clear data. Baseline clean build/lint/unit thành công. Final regression bên dưới xác minh lại toàn bộ inventory cũ cùng test mới trên mã cuối.

## C. Mandatory test execution matrix

| Nhóm / đơn vị đếm | PASS | FAIL | SKIPPED | BLOCKED |
|---|---:|---:|---:|---:|
| Process death — hai scenario host | 2 | 0 | 0 | 0 |
| Cancellation — create transfer, edit, delete | 3 | 0 | 0 | 0 |
| Race — 7 loại × 10 lượt | 70 | 0 | 0 | 0 |
| Offline — income, expense, edit, delete, transfer, reopen, chuyển trạng thái mạng | 7 | 0 | 0 | 0 |
| UI — validation, DB failure, retry, double save, chưa báo thành công trước commit, giải phóng loading | 6 | 0 | 0 | 0 |
| Audit database hiện tại — bản sao chỉ đọc | 1 | 0 | 0 | 0 |
| Unit tests cuối — JUnit | 28 | 0 | 0 | 0 |
| Instrumentation thông thường cuối — JUnit | 55 | 0 | 0 | 0 |
| Verifier process-death cuối — JUnit chạy bởi host | 2 | 0 | 0 | 0 |

Các nhóm scenario chồng lấp các test JUnit; **không cộng các hàng thành tổng test**. Cancellation và 70 cặp race nằm trong hai phương thức JUnit mới. Hai lần prepare instrumentation bị host chủ động kill là bước gây lỗi của protocol, không phải test pass hoặc lỗi ngoài dự kiến; hai verifier chạy ở tiến trình mới mới là kết quả được tính.

### Process death thực tế

`ProcessRecoveryTest` và `scripts/phase37_recovery.py` dùng file `phase37-process-recovery.db`. Host đợi marker được fsync rồi `am force-stop` tiến trình Android thật; xác nhận PID tồn tại trước và không còn sau kill. Marker trước commit nằm sau các ghi Engine lồng trong Room transaction ngoài nhưng transaction SQLite vẫn chưa commit. Marker sau commit chỉ được ghi khi `withTransaction` đã trả về.

Verifier mở cùng file ở tiến trình mới, kiểm tra 0 header/0 ledger trước commit hoặc 1 header/2 ledger sau commit, số dư cả hai tài khoản, retry cùng UUID chỉ còn một posting và PRAGMA integrity/FK. Không dùng mock để thay persistence/process death. PID hai lần kill cuối: 18908 và 19003; raw output đều `OK (1 test)`.

### Cancellation và race

Cancellation diễn ra sau các ghi Engine và trước commit của transaction Room ngoài, dùng coroutine cancellation thật: header/timeline phải bằng snapshot trước đó, tombstone delete không được tồn tại sau rollback và UUID create đã rollback phải dùng lại được. Đây là điểm suspension rõ ràng trong transaction, không tuyên bố đã kill ở từng câu lệnh SQL.

Race gồm archive/income, archive/transfer, opening update/create, opening update/edit, edit/delete, edit/edit, delete/delete. Chỉ các lỗi nghiệp vụ được liệt kê cụ thể mới được chấp nhận; DATABASE_ERROR không được tính như một rejection đúng. Các trạng thái cuối được kiểm tra theo thứ tự serialize hợp lệ, cùng PRAGMA, số dư không âm, archived balance = 0 và tổng tài sản.

### UI/offline thật và fixture QA

`FinancialQaActivity` chỉ ở `src/debug`, dùng **MyMoneyApp production composable**, Repository và Engine thật với `phase37-ui-qa.db` và preferences QA riêng. Trigger SQLite gây lỗi insert; intent QA có thể bỏ trigger khi form vẫn mở. Writer transaction riêng giữ lock để kiểm tra UI chưa báo thành công. Không thêm fault injection vào `src/main` hoặc release build.

Lỗi insert hiển thị thông báo tiếng Việt, giữ form, không chuyển sang lịch sử. Retry trên form đó commit đúng một income/ledger. Double save commit đúng một expense. Khi writer lock chưa thả, chưa có posting mới; UI hiển thị saving hoặc lỗi database khi SQLite hết thời gian đợi. Sau thả lock/retry, chỉ một posting được commit và loading được giải phóng. Không yêu cầu SQLite tự retry sau lỗi bận.

Offline đã tạo income 1 VND và expense, sửa/xóa expense, tạo transfer, force-stop/reopen rồi đối chiếu file/WAL SQLite QA. Mạng được khôi phục về airplane_mode_on=0 trong finally. Chuyển lại online rồi lưu/retry vẫn đúng. Không có SQL mutation lên `mymoney.db`.

## D. Bugs discovered and fixes

Lỗi ứng dụng mới xác nhận: **0**. Lỗi ứng dụng sửa trong lượt này: **0**. Không thay đổi business rules, Engine hay schema để làm test pass.

Có bốn lần chạy host UI bị gián đoạn bởi harness: cú nhấn thứ hai mở dòng lịch sử, editor chưa tải, snapshot UI tới sau busy timeout và assertion ban đầu đòi tự thành công sau thả lock. Đã xử lý navigation/wait và chấp nhận đường lỗi database + explicit retry vốn hợp lệ. Expected amount, số header/ledger và rollback không bị sửa. Các scenario cuối đều pass; log các lần gián đoạn được giữ riêng, không gọi chúng là product defect hoặc giấu như PASS.

## E. Financial invariants verification

Final randomized dùng BigInteger độc lập, seed 3700..3709: **10.000 attempted, 7.419 accepted, 2.581 rejected đúng expected, 0 mismatch**. Mỗi operation đối chiếu current balances, assets, cycle income/expense, header/ledger và historical cutoff; reference replay kiểm tra mọi prefix. Giữ nguyên giới hạn generator đã ghi trong TESTING_STRATEGY.md.

Concurrency cũ chạy lại 3 lượt × 3 scenario × 100 requests = **900 requests**, tất cả scenario pass. Thêm 70 cặp race = 140 requests riêng, không gộp vào 900.

Các bài cũ và mới kiểm tra opening, số dư hiện tại/lịch sử, transfer atomicity, duplicate prevention, checked Long VND, aggregation, archived accounts và ranh giới chu kỳ ngày 10 theo Asia/Ho_Chi_Minh. Unit boundary bao gồm đủ tháng/năm/múi giờ đã có.

`scripts/phase37_readonly_audit.py` sao chép database hiện tại/WAL sang thư mục tạm rồi kiểm tra SQLite/FK, loại/amount/category, hình dạng ledger, mọi prefix lịch sử, opening/current không âm, overflow, tài khoản archived và orphan. PASS; không xuất số tiền người dùng ra report và không ghi SQL vào file trên thiết bị.

## F. Final regression results

- `clean assembleDebug lintDebug testDebugUnitTest --rerun-tasks`: **BUILD SUCCESSFUL**, 57/57 task executed; 28/28 unit PASS, 0 fail/skipped.
- Connected suite: **BUILD SUCCESSFUL**, 75/75 task executed, 55/55 PASS, 0 fail/skipped, 8m 6s. Bao gồm toàn bộ 53 test cũ, 2 test mới và chạy lại randomized/concurrency/performance.
- Process host protocol sau connected suite: hai verifier PASS trên APK cuối. Class này cần orchestrator kill/reopen nên chạy riêng có tham số, không coi việc exclude khỏi suite thường là bỏ kiểm thử.
- APK được aapt đọc đúng com.mymoney.app, alpha.7/code 11, minSdk 26. Schema v3, không migration.
- `git diff --check`: không có lỗi whitespace. Không commit/branch/push.

Lệnh chạy lại:

```powershell
.\gradlew.bat clean assembleDebug lintDebug testDebugUnitTest --rerun-tasks
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.notClass=com.mymoney.app.data.local.ProcessRecoveryTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true" --rerun-tasks
python scripts/phase37_recovery.py
python scripts/phase37_readonly_audit.py
```

Bằng chứng:

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/lint-results-debug.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `app/build/reports/phase37-acceptance/`: logs build/test, UI, offline, audit, raw verifier process-false.txt/process-true.txt và final-logcat.txt.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.

Các script UI có precondition fixture/state cụ thể ghi trong assertion. Chỉ dùng database QA riêng để chạy lại; không reset database người dùng. Script offline_resume và commit_retry giữ chuỗi phục hồi của các lượt host bị gián đoạn. Không coi các script này là một test runner không trạng thái.

## G. Files changed trong lượt hoàn tất

- Mới: `app/src/androidTest/.../FinancialAcceptanceTest.kt`, `ProcessRecoveryTest.kt`.
- Mới: `app/src/debug/AndroidManifest.xml`, `app/src/debug/kotlin/com/mymoney/app/FinancialQaActivity.kt`.
- Mới: các script `scripts/phase37_*.py` và `.gitignore` cho __pycache__.
- Tài liệu: report này, README.md, AGENTS.md, TESTING_STRATEGY.md, FINANCIAL_TEST_REPORT.md.
- Không sửa source nghiệp vụ `src/main`; không thay version, schema hoặc dependencies. Các thay đổi từ phase trước trong working tree được giữ nguyên.

## H. Remaining risks and blockers

**Không còn blocker của mandatory matrix trong yêu cầu hoàn tất này.** Test không chứng minh mọi lịch schedule/điểm SQL hoặc lỗi phần cứng: chưa mô phỏng mất điện thiết bị hay hỏng storage vật lý. Không có line/branch coverage percentage đo được. Account Detail kết hợp Flow riêng vẫn là technical debt về các interleaving UI chưa được chứng minh toàn diện; không có mismatch được tái hiện trong các gate đã chạy.

Hiệu năng 50.000 giao dịch vẫn chậm: overview median 1.561,7 ms/P95 1.744,5 ms; cặp create/delete median 1.940,8 ms/P95 2.154,2 ms. Dataset 10.000 overview median 178,9 ms/P95 189,3 ms. Benchmark có 7 mẫu, income-only và mutation theo cặp; không suy ra P95 mutation đơn lẻ hay hiệu năng mọi UI. Không có crash trong suite; không tuyên bố đã phân tích ANR toàn diện.

QA còn giữ: `phase37-process-recovery.db` có một transfer sau verifier/retry; `phase37-ui-qa.db` có 5 header/6 ledger (2 income, 2 expense, 1 transfer), openings synthetic riêng. Các file QA từ phase trước vẫn giữ nguyên. File performance đã được test đóng/xóa theo thiết kế. Không xóa database người dùng hoặc reset onboarding.

Transfer fee, parser, sync, backup/restore và biometrics vẫn deferred. Không có yêu cầu người dùng phải quyết định thay đổi business rule/schema trong lượt này.

## I. Final GO/NO-GO decision

**Đề xuất GO cho nghiệm thu Phase 3.7 theo mandatory matrix hiện tại.** Tất cả nhóm bắt buộc đã chạy thành công; không còn lỗi Critical/High đã xác nhận liên quan financial integrity, không có mismatch/invariant violation hoặc partial/duplicate posting trong các phép kiểm tra. Đây là đề xuất kỹ thuật, không tuyên bố người dùng đã nghiệm thu 100%.

## J. Phase 3.8 readiness

Đủ bằng chứng để trình người dùng phê duyệt chuyển phase. Phase 3.8 có thể ưu tiên profiling full-history replay/materialization và read-model/query consistency, giữ historical validation, atomicity và checked arithmetic. **Chưa triển khai Phase 3.8; dừng và chờ phê duyệt.**

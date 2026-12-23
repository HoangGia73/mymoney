# Phase 4.3 · Nghiệm thu tích hợp tài chính

**PENDING REAL DEVICE VALIDATION · 23/12/2026**

Đã xác minh bản QA trên máy phát triển và máy ảo Android 17 API 37 x86_64. **Samsung Galaxy S25 Ultra với bản 15 là NOT TESTED.** Chờ chủ sở hữu thực hiện [checklist ngắn](PHASE43_REAL_DEVICE_CHECKLIST.md) và phê duyệt. Không chuyển sang Phase 4.4.

## APK dành cho chủ sở hữu

[APK Release QA](../dist/phase43/MyMoney-0.3.0-alpha.11-15-release.apk) · [SHA-256](../dist/phase43/SHA256SUMS.txt)

| Thuộc tính | Đã kiểm tra |
|---|---|
| Tệp | D:\Code\MyMoney\dist\phase43\MyMoney-0.3.0-alpha.11-15-release.apk |
| Định danh | com.mymoney.app · 0.3.0-alpha.11 · versionCode 15 · Room v5 |
| Dung lượng | 10.337.746 byte |
| SHA-256 APK | BE01A993B5AF8F92286200CD8D129825C45263358A5DB090B71EF02E04655754 |
| [Chứng thư QA](../benchmarks/phase43-final/signature.txt) | A28B1015292CE31201CC937FBA6D411B3D22F3BF1FA7EB8786C1827793EF8C48 · v2, v3 hợp lệ. Một chứng thư Android Debug hiện hữu như hai bản 13 và bản 14. Release không bật debug. Chỉ dùng QA cá nhân. |
| [Tương thích](../benchmarks/phase43-final/audit.txt) | minSdk 26, target 37, ARM64 ELF64 AArch64, [zipalign](../benchmarks/phase43-final/alignment.txt) 16 KiB. Đã kiểm tra tĩnh. Chưa chạy trên CPU của điện thoại. |

Mở tệp và chọn **Cập nhật**. Không cần USB debugging hay chế độ nhà phát triển. Nếu máy yêu cầu gỡ, dừng lại để bảo toàn dữ liệu. Không hạ cấp, gỡ ứng dụng hoặc xóa dữ liệu. Chưa có sao lưu/khôi phục.

## Kết quả đo

| Kiểm tra | Kết quả | Bằng chứng và phạm vi |
|---|---|---|
| Account Mapping | PASS trong phạm vi | [Audit](PHASE43_ACCOUNT_MAPPING_AUDIT.md). Giữ mã hóa, định danh đầy đủ, ràng buộc và riêng tư. Sửa ghép thiếu mã, hiển thị liên kết, màu và trạng thái. Không thấy lỗi nghiêm trọng còn mở ở phần đã kiểm tra. |
| Debug và Release | PASS | [Debug](../benchmarks/phase43-final/debug.txt), [kiểm tra APK Debug](../benchmarks/phase43-final/debug-info.txt), [Release](../benchmarks/phase43-final/release.txt), [metadata](../benchmarks/phase43-final/release-info.txt). Không có quyền Internet hoặc dấu fixture được kiểm tra trong bản bàn giao. |
| JVM | PASS 52/52 | [10 lớp](../benchmarks/phase43-final/unit.csv), gồm 49 ca cũ và 3 ca mới. |
| Android có chọn lọc | PASS 78/78 | [Gradle](../benchmarks/phase43-final/android.txt), [XML](../benchmarks/phase43-final/instrumentation.xml), 0 lỗi, 0 bỏ qua. Gồm 12 ca mới về ngân hàng, 7 mapping, 7 Inbox và cảnh báo, 3 migration, 12 DB, 30 Engine, 4 tài khoản, 1 overview và 2 UI mapping. |
| Lint | 0 lỗi, 12 cảnh báo, 1 gợi ý | [Kết quả](../benchmarks/phase43-final/lint.txt). 7 khuyến nghị cập nhật công cụ/thư viện, 3 biểu tượng, 2 UseKtx cùng vị trí. Không ẩn cảnh báo hoặc đổi phụ thuộc. |
| Pending, đối chiếu, thời gian | PASS các kịch bản đã chạy | Có thử tạo đề xuất trước liên kết, nhận lại, thay mô tả, từ chối, liên kết nhập tay, giữ khoản cùng tiền và cùng mô tả, thiếu tiền, đổi revision, dọn Inbox và raw, sửa/xóa, ranh giới 23:59:59 ngày 9 và 00:00:00 ngày 10. Kiểm tra ngày bắt đầu độc lập. |
| Chuyển và cạnh tranh | PASS | VCB trừ, Techcombank cộng, chỉ một mã, nhận ngược thứ tự, thiếu một tin, nhiều ứng viên, khác mã, sai đầu và quá khoảng thời gian. Sáu lệnh xác nhận cùng đề xuất trả một ID và chỉ một cảnh báo. Có thử tin muộn đến trong lúc ghi và rollback sau ledger. |
| Phục hồi | PASS | [Bốn lần dừng tiến trình thật](../benchmarks/phase43-final/kill.txt) và [hai lần theo giao thức cũ](../benchmarks/phase43-final/phase37.txt). Trước commit giữ pending và không có ledger mới. Sau commit còn một chuyển đủ hai vế. Có đối chiếu lại ba liên kết và phát lại sự kiện. |
| Thông báo | PASS | [Được phép](../benchmarks/phase43-final/permission-True.txt) và [bị từ chối](../benchmarks/phase43-final/permission-False.txt). Thu, chi và một chuyển, không lặp ở retry. Đã thử lỗi gửi sau commit. Chưa kiểm tra chính sách One UI. |
| Đồng bộ | PASS theo các phép kiểm tra | Compose mở cặp, xem dự kiến, xác nhận, về danh sách trống và lịch sử. Room, số dư, overview, kỳ, mục gần đây, ví và truy vấn ledger được kiểm tra bằng test. Kế thừa đường hiển thị dùng chung của Dashboard và Statistics. Chuyển qua đủ màn hình sau một tin ngân hàng thật NOT TESTED. |
| Ổn định | Không thấy crash/ANR mới của ứng dụng trong phạm vi quan sát | [Bộ đệm sự kiện](../benchmarks/phase43-final/postcheck.txt) và hai phiên Release. Không kết luận ngoài khoảng kiểm tra. |

[Kiểm tra clean cuối](../benchmarks/phase43-final/clean-final.txt) và [build lại](../benchmarks/phase43-final/rebuild.txt) đều đạt. [Đối chiếu SHA-256](../benchmarks/phase43-final/recheck.txt) cho thấy APK Release chưa ký và APK androidTest giống hệt lần trước. APK Debug có SHA-256 khác sau clean. Đã [kiểm tra lại Debug bằng SDK](../benchmarks/phase43-final/debug-final.txt) và [chạy lại 12/12 ca tích hợp ngân hàng](../benchmarks/phase43-final/final-bank.xml) trên bản này, không tính hai lần vào 78 ca. Chưa xác định nguyên nhân khác biệt nhị phân của Debug.

## Cập nhật và bảo toàn dữ liệu

- [Release alpha.9 bản thay biểu tượng → alpha.11](../benchmarks/phase43-final/upgrade-3.txt) đi qua Room 3 → 4 → 5. Bản 13 gốc cùng chứng thư, không chạy lại cài đè trực tiếp từ biến thể gốc trong đợt này.
- [Release alpha.10 → alpha.11](../benchmarks/phase43-final/upgrade-4.txt) đi qua Room 4 → 5 với một liên kết QA mã hóa. Dấu toàn bộ hàng và kiểm tra giải mã đều khớp.
- Hai phiên riêng, cài đè bằng install -r, so SHA-256 thực cài và giữ nguyên thời điểm cài lần đầu. Không gỡ, không xóa dữ liệu. Trong DB QA riêng đối chiếu 31 hàng của sáu bảng, gồm 5 tài khoản, 1 trạng thái thiết lập, 15 danh mục, 4 header, 5 bút toán, 1 tombstone. Dấu từng bảng, cấu trúc và lịch sử khớp. integrity_check trả ok, foreign_keys bật, foreign_key_check không có vi phạm. So sánh riêng các trường hiển thị trên Trang chủ, danh sách Ví, chi tiết bốn ví và lịch sử. Mở được màn hình chờ và lịch sử xử lý trống trên Release.

**Gián đoạn khi đo bản 14.** Lượt đầu dừng trước khi cài bản 15 vì hộp thoại System UI che Trang chủ. [Đếm sự kiện trong phiên](../benchmarks/phase43-final/upgrade-events.txt) có một am_anr của com.android.systemui và không có am_anr hoặc am_crash của com.mymoney.app. Sau khi hệ thống đáp ứng lại, đã kiểm tra SHA-256 của bản 14 và APK kiểm thử đang cài, tạo lại mốc trong DB QA mới và chạy trọn phép so sánh. Không tính [lượt gián đoạn](../benchmarks/phase43-final/upgrade-4-interrupted.txt) là PASS. Đây là sự kiện riêng trên máy ảo, không thay đổi kết luận 384-01.

Trong dữ liệu thử đã kiểm tra, **0 sai lệch tài chính, 0 mất giao dịch, 0 ghi trùng, 0 chuyển thiếu vế, 0 ví âm**. Chờ duyệt không ảnh hưởng số dư. Thu/chi thay đổi đúng ví và đúng kỳ. Chuyển giữ tổng tài sản và không đổi thu chi. Đây là kết quả theo các kỳ vọng được kiểm tra, không phải phép đo toàn bộ lịch sử của chủ sở hữu.

## Phạm vi kế thừa và rủi ro

Kế thừa [Financial Core](FINANCIAL_CORE_BASELINE.md), [3.8.5](PHASE385_ACCEPTANCE_REPORT.md), [xác minh nguồn và Parser](PHASE42_IMPLEMENTATION_REPORT.md), [chẩn đoán](PHASE421_IMPLEMENTATION_REPORT.md) và [đối chiếu bản 14](PHASE43_ACCOUNT_MAPPING_ACCEPTANCE.md) cho phần giữ nguyên. Không cộng dồn số test cũ, không chạy stress hoặc bộ lớn. Lần bổ sung test Compose ban đầu thiếu tham số theme, đã sửa và chạy lại thành công.

Xem [kiến trúc, vòng đời, giới hạn dấu trùng và danh sách tệp](PHASE43_IMPLEMENTATION_REPORT.md), [hồ sơ](../benchmarks/phase43-final/README.md) và [giới hạn còn lại](KNOWN_ISSUES.md). Nếu tiến trình bị dừng giữa commit và gửi cảnh báo, cảnh báo có thể không tới. Không phát lại khi tải dữ liệu. ANR 384-01 giữ **Inconclusive – Open – Monitoring Required**, quyết định chấp nhận rủi ro trước đó không đổi. Không điều tra lại.

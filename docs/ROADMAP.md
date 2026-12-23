# My Money · Lộ trình dự án

Cập nhật 23/12/2026. [Phase 4.3 · Release QA alpha.11 (15)](PHASE43_ACCEPTANCE_REPORT.md) · [Checklist S25 Ultra](PHASE43_REAL_DEVICE_CHECKLIST.md).

## Căn cứ

Kho mã và lịch sử Git không có tệp roadmap gốc riêng xác định phạm vi 3.8.5. Bản tổng hợp này cập nhật lộ trình từ [README](../README.md), các hồ sơ nghiệm thu và chỉ định trực tiếp của chủ sở hữu ngày 22/12. [Đề xuất phân trang trước đây](PHASE385_PLAN.md) đã được thay thế. Không gán tính năng đó cho 3.8.5 hoặc Phase 4.

| Mốc | Kết quả và phạm vi |
|---|---|
| Đến 3.6 | Room, Financial Engine, tài khoản, giao dịch thủ công, chuyển nội bộ và các màn hình dùng dữ liệu thật. Xem [quy tắc](FINANCIAL_RULES.md) và [schema](DATABASE_SCHEMA.md). |
| [3.7](PHASE37_FINAL_ACCEPTANCE.md) | Kiểm tra độc lập, tranh chấp, hủy lệnh và phục hồi tiến trình trên dữ liệu QA. |
| [3.8.1](PHASE38_OPTIMIZATION_PLAN.md) | Đo ban đầu và xác định các điểm tốn chi phí đọc, truy vấn và UI. |
| [3.8.2](PHASE382_ACCEPTANCE_REPORT.md) | Tối ưu đường đọc, chia sẻ dữ liệu và phân trang chi tiết tài khoản. Giữ schema v3. |
| [3.8.3](PHASE383_ACCEPTANCE_REPORT.md) | GO cho sử dụng cá nhân theo phạm vi đã đo. Không mở rộng kết luận đến quy mô 100.000 giao dịch. |
| [3.8.4](PHASE384_ACCEPTANCE_REPORT.md) | NO-GO kỹ thuật, có ANR 384-01 trên emulator. Giữ nguyên báo cáo gốc. |
| [3.8.4.1](PHASE3841_ACCEPTANCE_REPORT.md) | NO-GO kỹ thuật ban đầu. **CONDITIONAL GO – Owner Approved** theo quyết định chấp nhận rủi ro. Tạm dừng điều tra. |
| [3.8.5](PHASE385_ACCEPTANCE_REPORT.md) | **CONDITIONAL GO** cho [Financial Core](FINANCIAL_CORE_BASELINE.md) cá nhân. Không bổ sung tính năng. Bản 0.3.0-alpha.7 (11), Room v3. |
| [4.1 · Phân tích và thiết kế](PHASE41_ACCEPTANCE_REPORT.md) | **GO cho thiết kế**. Techcombank nhận từ ngoài, VCB cộng/trừ theo mẫu đã thấy. Giữ nhập tay cho các giao dịch không có thông báo. Chưa thay đổi ứng dụng. |
| [4.2 · Thu nhận và phân tích](PHASE42_IMPLEMENTATION_REPORT.md) | Hộp thư kiểm tra được mã hóa, không ghi sổ. Room v3. Chủ sở hữu thấy thông báo ngân hàng trên S25 Ultra nhưng chưa thấy kết quả phân tích ở bản 12. |
| [4.2.1 · Chẩn đoán và thông báo](PHASE421_IMPLEMENTATION_REPORT.md) | Chủ sở hữu xác nhận Listener và Parser với mẫu thực tế đã quan sát. Không suy rộng sang mẫu khác. |
| [4.3 · Liên kết ví và chờ xác nhận](PHASE43_IMPLEMENTATION_REPORT.md) | Room v5, ghép hai đầu, chống trùng, đối chiếu nhập tay, duyệt qua Engine, lịch sử và thông báo sau commit. Chờ kiểm tra thiết bị thật. |
| [4.4 · Đánh giá điều kiện tự ghi](PHASE4_IMPLEMENTATION_PLAN.md) | Chỉ đánh giá sau nghiệm thu 4.3 và phê duyệt riêng. |

## Điều kiện chuyển tiếp

Chờ chủ sở hữu thử [bản 15 trên S25 Ultra](PHASE43_REAL_DEVICE_CHECKLIST.md) và phê duyệt riêng trước Phase 4.4.

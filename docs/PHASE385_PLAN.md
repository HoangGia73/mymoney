# Đề xuất cũ · Tra cứu lịch sử giao dịch quá 250 kết quả

**Đã được thay thế · Chưa triển khai.** Chủ sở hữu xác định Phase 3.8.5 là [Final Acceptance & Financial Core Baseline](PHASE385_ACCEPTANCE_REPORT.md). Phần dưới đây được lưu để tham khảo. Phân trang lịch sử chung chưa được duyệt và chưa có mốc thực hiện trong [roadmap](ROADMAP.md).

## Căn cứ và giới hạn của việc rà soát roadmap

Chưa tìm thấy tài liệu roadmap gốc ấn định tên hoặc phạm vi 3.8.5 trong kho mã, lịch sử Git và Google Drive đã tra cứu. Đây là đề xuất dựa trên các tài liệu dự án hiện có. Nếu roadmap gốc quy định mục tiêu khác, cần đối chiếu trước khi duyệt.

| Mốc | Điều có thể xác nhận |
|---|---|
| [3.8.1 · Kế hoạch tối ưu](PHASE38_OPTIMIZATION_PLAN.md) | P38-02 ưu tiên đọc lịch sử có giới hạn và giữ đúng tìm kiếm, lọc, thứ tự. Thêm phân trang cho người dùng cần phạm vi riêng. |
| [3.8.2 · Tối ưu dữ liệu](PHASE382_ACCEPTANCE_REPORT.md) | Đã phân trang chi tiết tài khoản. Lịch sử chung vẫn giới hạn 250 kết quả. |
| [3.8.3 · Sử dụng cá nhân](PHASE383_ACCEPTANCE_REPORT.md) | Mốc tham chiếu là một người dùng, tối đa 20 giao dịch/ngày, đã có bằng chứng đến 10.000 giao dịch. Đây không phải hạn mức trong ứng dụng. |
| [3.8.4 · Độ ổn định](PHASE384_ACCEPTANCE_REPORT.md) và [3.8.4.1 · Quyết định của chủ sở hữu](PHASE3841_ACCEPTANCE_REPORT.md) | Đã có bằng chứng hồi quy tài chính và sử dụng thực tế trên S25 Ultra. ANR 384-01 vẫn mở, chỉ điều tra lại theo [năm điều kiện đã duyệt](PHASE3841_ANR_INVESTIGATION.md#theo-doi-384-01). |

## 1. Mục tiêu và phạm vi chức năng

Người dùng có thể tìm và mở giao dịch thứ 251 trở đi mà không phải đoán khoảng ngày để thu hẹp kết quả. Ví dụ, với 251 khoản khớp cùng bộ lọc, trang đầu có 250 khoản, trang sau có đúng một khoản, quay lại thấy đúng 250 khoản ban đầu nếu dữ liệu chưa đổi.

- Giữ kỳ mặc định và các bộ lọc hiện có. Áp dụng tìm kiếm, loại, tài khoản, danh mục và khoảng ngày cho toàn bộ dữ liệu trước khi chia trang.
- Dùng **Trang trước** và **Trang sau** như trong chi tiết tài khoản. Chỉ hiện hướng còn dữ liệu, ghi rõ trang hiện tại và bỏ dòng “Tối đa 250 kết quả mới nhất”. Mỗi lần chuyển trang đưa danh sách về đầu trang mới.
- Giữ nhóm ngày theo giờ Việt Nam. Nếu một ngày trải qua hai trang, mỗi trang có tiêu đề ngày riêng. Chuyển nội bộ chỉ hiện một dòng, tìm được từ cả hai tài khoản. Mở chi tiết theo đúng ID.
- Về trang đầu khi thay đổi bộ lọc hoặc khi có cập nhật làm thay đổi tập kết quả. Sau khi tiến trình bị hủy, phục hồi lựa chọn lọc theo cơ chế hiện có và đọc lại trang đầu từ Room. Không hứa khôi phục vị trí cuộn chính xác.
- Giữ cách hiển thị lỗi, trạng thái trống, quyền riêng tư số dư và kiểu giao diện hiện hành. Không dùng tổng các dòng trên trang để tính số dư hay thống kê.

**Ngoài phạm vi** gồm thay đổi đường ghi, Financial Engine, schema, chỉ mục, quy tắc kỳ, giao diện ngoài Lịch sử, thư viện phân trang mới, đồng bộ, sao lưu, phí chuyển khoản, phát hành hoặc đổi phiên bản. Không mở lại điều tra 384-01 chỉ vì bắt đầu phase mới.

## 2. Thành phần và tệp dự kiến

Đường dẫn mã chính tính từ `app/src/main/kotlin/com/mymoney/app/`. Danh sách dưới đây chỉ là dự kiến nếu được duyệt.

| Tệp | Công việc |
|---|---|
| [data/repository/TransactionRepository.kt](../app/src/main/kotlin/com/mymoney/app/data/repository/TransactionRepository.kt) | Truyền giới hạn và ba trường của mốc phân trang vào DAO. Theo dõi thay đổi liên quan giao dịch, bút toán, tài khoản và danh mục. |
| [domain/transaction/TransactionModels.kt](../app/src/main/kotlin/com/mymoney/app/domain/transaction/TransactionModels.kt) | Mô tả trang gồm các dòng hiển thị, mốc đầu và mốc tiếp theo. Tận dụng các trường thời gian và ID đã có. |
| [domain/transaction/TransactionManagementUseCase.kt](../app/src/main/kotlin/com/mymoney/app/domain/transaction/TransactionManagementUseCase.kt) | Tái sử dụng cách tính khoảng lọc hiện tại. Đọc tối đa 251 dòng, hiển thị tối đa 250. Chỉ tạo mốc từ dòng thứ 250 khi có dòng 251. |
| [ui/transaction/TransactionViewModels.kt](../app/src/main/kotlin/com/mymoney/app/ui/transaction/TransactionViewModels.kt) | Quản lý bộ lọc, mốc trang trước và trạng thái đang tải. Hủy yêu cầu đọc cũ, chặn nhấn lặp, nhóm ngày ngoài main và cập nhật danh sách cùng nút điều hướng. |
| [ui/navigation/MyMoneyApp.kt](../app/src/main/kotlin/com/mymoney/app/ui/navigation/MyMoneyApp.kt) | Truyền trạng thái và sự kiện chuyển trang vào màn hình hiện tại. |
| [ui/screens/transaction/TransactionScreen.kt](../app/src/main/kotlin/com/mymoney/app/ui/screens/transaction/TransactionScreen.kt) | Cập nhật nhãn giới hạn, thêm điều hướng trong danh sách và giữ khóa dòng theo ID. |
| `app/src/androidTest/kotlin/com/mymoney/app/data/local/Phase385HistoryTest.kt` (dự kiến tạo) | Kiểm tra đường đọc từ Room tới trạng thái màn hình trên DB QA, gồm ranh giới trang và bộ lọc. |
| `docs/PHASE385_ACCEPTANCE_REPORT.md` (dự kiến tạo) | Ghi kết quả thực tế, ca chưa thực hiện, rủi ro và quyết định sau triển khai. |

[TransactionDao.observeHistory](../app/src/main/kotlin/com/mymoney/app/data/local/dao/TransactionDao.kt#L151) đã hỗ trợ `limit`, `beforeMillis`, `beforeCreated` và `beforeId`. Dự kiến giữ nguyên DAO. Tham khảo [phân trang chi tiết tài khoản](../app/src/main/kotlin/com/mymoney/app/ui/account/AccountViewModels.kt#L47). Giữ tối đa một trang dữ liệu hiển thị cùng danh sách mốc quay lại. Không nạp cả sổ vào bộ nhớ.

## 3. Rủi ro và cách xử lý

| Rủi ro | Kiểm soát |
|---|---|
| Bỏ sót hoặc trùng tại ranh giới có thời gian bằng nhau | Dùng đúng thứ tự giảm dần `occurred_at, created_at, id` và điều kiện trước mốc nghiêm ngặt. Dòng thăm dò 251 phải xuất hiện đầu trang kế. |
| Kết quả cũ ghi đè tìm kiếm mới hoặc nhấn hai lần nhảy trang | Chỉ nhận kết quả khớp bộ lọc và mốc đang chờ. Vô hiệu thao tác chuyển trang trong lúc tải. |
| Sửa hoặc xóa đẩy dòng qua ranh giới | Xóa các mốc cũ và đọc lại từ đầu khi Room báo thay đổi. Chỉ so thứ tự xuyên trang trên sổ không đổi. |
| Lỗi tải bị hiểu nhầm thành hết giao dịch | Tách rõ trạng thái tải, lỗi và rỗng. Cho phép thử lại đúng bộ lọc, không tiến mốc khi lỗi. |
| Ảnh hưởng màn hình tài chính khác | Giữ nguyên luồng tính tiền và thao tác ghi, không lưu các dòng tài chính vào trạng thái khôi phục hoặc log. |

## 4. Kiểm thử đề xuất sau khi được duyệt

Chỉ thực hiện khi 3.8.5 đã được duyệt và có thay đổi Android. Không bổ sung kiểm thử cho 3.8.4.1.

1. **Đường đọc.** Dùng một DB QA biệt lập 501 giao dịch. Tạo bộ lọc cho 0, 1, 250, 251 và 501 kết quả, đặt các dòng có cùng hai mốc thời gian tại biên. So danh sách ID theo thứ tự với danh sách kỳ vọng độc lập. Kiểm tra 250 + 250 + 1, quay lại, lọc cả hai phía chuyển khoản, ngày 9/10 và nhóm ngày vắt qua trang.
2. **Trạng thái và giao diện.** Một lượt trên emulator QA để chuyển nhanh, bấm lặp, đổi tìm kiếm khi đang tải, mở chi tiết từ trang sau, trở lại, thử lỗi đọc và kiểm tra sau sửa hoặc xóa. Đối chiếu Trang chủ, Ví và Thống kê sau thao tác. Kiểm tra khôi phục bộ lọc khi tạo lại màn hình, phân biệt với dừng tiến trình thật.
3. **Hồi quy chuẩn.** Một lượt build Debug, lint và unit theo `AGENTS.md`. Khi có emulator, chạy một lượt instrumentation chuẩn gồm ca mới cùng giao thức dừng tiến trình thật của dự án. Tái sử dụng các ca đã có, không chạy riêng lần nữa những ca nằm trong suite. Giữ nguyên kỳ vọng test cũ.
4. **Giới hạn chi phí.** Không có chiến dịch stress theo thời lượng, ma trận GPU, benchmark riêng 10k–100k hoặc yêu cầu kiểm thử điện thoại bổ sung. Chỉ thu thập thêm bằng chứng khi có lỗi cụ thể.

## 5. Tiêu chí quyết định

**GO cho phạm vi lịch sử cá nhân** khi tất cả điều kiện sau đạt.

- Tất cả ID khớp đúng bộ lọc, đúng thứ tự, không thiếu, không trùng. Không có trang rỗng giả ở đúng bội số 250. Mỗi truy vấn trang trả về tối đa 251 dòng.
- Không hiển thị nhầm kết quả cũ, mở sai giao dịch hoặc nhảy trang khi bấm lặp. Sau cập nhật sổ, dữ liệu và điều hướng nhất quán.
- Build và hồi quy bắt buộc đạt, không có sai lệch tài chính, crash, ANR mới hoặc treo lặp lại trong phạm vi kiểm tra. Kết quả được ghi kèm bằng chứng.

**NO-GO** nếu thiếu bằng chứng cho điều kiện bắt buộc hoặc có điều kiện không đạt. Nếu nghi ngờ ảnh hưởng dữ liệu tài chính, dừng nghiệm thu, giữ bằng chứng và báo chủ sở hữu ngay. Việc 384-01 còn mở theo quyết định chấp nhận rủi ro hiện hành không tự động chặn 3.8.5.

Đề xuất phân trang này không phải tiêu chí nghiệm thu 3.8.5.

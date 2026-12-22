# Chính sách quyền riêng tư — Driving Assistant

> **Bản nháp.** Google Play yêu cầu chính sách này ở một **URL công khai** (ví dụ GitHub Pages, Google Sites). Trước khi công bố cần điền các chỗ `<...>` và cho người hướng dẫn hoặc nhóm duyệt lại. Nội dung dưới đây mô tả đúng mã hiện có (2026-12-22); mã thay đổi về dữ liệu thu thập thì phải sửa chính sách này và form Data Safety.

Ngày hiệu lực: `<ngày công bố>`
Đơn vị phát triển: `<tên nhóm / Học viện Công nghệ Bưu chính Viễn thông>`
Liên hệ: `<email liên hệ>`

## 1. Ứng dụng làm gì

Driving Assistant là ứng dụng hỗ trợ lái xe dùng camera sau của điện thoại: nhận diện biển báo, đèn giao thông, phương tiện và người đi bộ phía trước, ước lượng khoảng cách và cảnh báo nguy cơ va chạm. Ứng dụng chỉ hỗ trợ, **không thay thế sự chú ý của người lái**.

## 2. Dữ liệu thu thập và mục đích

| Dữ liệu | Khi nào | Mục đích | Gửi lên máy chủ |
| --- | --- | --- | --- |
| Email, họ tên, mật khẩu | Khi đăng ký và đăng nhập | Tạo tài khoản, đăng nhập, khôi phục mật khẩu | Có. Mật khẩu chỉ lưu dạng băm (PBKDF2), không lưu bản gốc |
| Vị trí (GPS), tốc độ | Khi đang có hành trình, kể cả tối đa 1 phút sau khi chuyển sang app khác (dịch vụ chạy nền có thông báo) | Tính tốc độ, quãng đường, cảnh báo khoảng cách an toàn | Vị trí: **không**, chỉ dùng trên điện thoại. Tốc độ tại thời điểm cảnh báo: có |
| Thống kê hành trình | Khi kết thúc hành trình | Hiện lịch sử và thống kê cho người dùng | Có: thời gian, quãng đường, tốc độ trung bình và cao nhất |
| Sự kiện cảnh báo | Khi app phát cảnh báo | Lịch sử cảnh báo của hành trình | Có: loại, mức độ, nội dung, tốc độ, khoảng cách, tốc độ tiếp cận, thời điểm |
| Hình ảnh camera | Khi màn lái xe hoặc hiệu chỉnh đang mở | Nhận diện đối tượng ngay trên điện thoại | **Không.** Khung hình được xử lý trên máy và không được lưu hay gửi đi |
| Hồ sơ xe (tên xe, chiều cao camera, khoảng cách tới mũi xe, đường chân trời) và tiêu cự đã hiệu chỉnh | Khi người dùng thêm xe hoặc hiệu chỉnh | Ước lượng khoảng cách; dùng lại xe khi đăng nhập trên điện thoại khác | Có, lưu theo tài khoản |
| Mã máy (app tự tạo khi cài) | Khi hiệu chỉnh camera cho xe | Biết hiệu chỉnh làm trên điện thoại nào, vì kết quả chỉ đúng với camera của máy đó | Có, kèm hồ sơ xe |
| Cảnh báo chưa gửi được (mất mạng) | Khi gửi lỗi | Gửi lại sau | Lưu tạm trên điện thoại (Room), gửi lại khi có mạng |

Ứng dụng **không** dùng quảng cáo, không dùng SDK phân tích của bên thứ ba và không bán hay chia sẻ dữ liệu cho bên thứ ba. Email khôi phục mật khẩu được gửi qua dịch vụ email SMTP của đơn vị phát triển (mặc định Gmail SMTP).

## 3. Quyền ứng dụng yêu cầu

- **Camera:** nhận diện biển báo, đèn và phương tiện.
- **Vị trí (chính xác và gần đúng):** tính tốc độ và quãng đường trong hành trình. Ứng dụng không xin quyền vị trí nền (`ACCESS_BACKGROUND_LOCATION`). Vị trí chỉ được lấy khi người dùng đang có hành trình, qua dịch vụ chạy nền có thông báo hiển thị.
- **Thông báo:** hiện thông báo khi hành trình đang chạy.
- **Rung, Internet:** cảnh báo bằng rung, đồng bộ dữ liệu với máy chủ.

## 4. Bảo mật

Dữ liệu truyền tới máy chủ qua HTTPS khi địa chỉ máy chủ của bản build là `https://...`; bản build trỏ tới `http://...` (mạng LAN, emulator) mới cho phép HTTP không mã hoá. Token đăng nhập trên máy chủ chỉ lưu dạng băm SHA-256 và hết hạn sau 30 ngày. Token trên điện thoại không được sao lưu lên đám mây hay chuyển sang máy mới.

## 5. Lưu trữ và xoá dữ liệu

- Dữ liệu được giữ cho tới khi người dùng xoá xe hoặc xoá tài khoản.
- **Xoá xe:** Trang chủ → sửa xe → **Xoá xe này**. Máy chủ xoá ngay xe cùng toàn bộ hành trình và cảnh báo của xe.
- **Xoá trong ứng dụng:** Cài đặt → Tài khoản → **Xoá tài khoản**, nhập mật khẩu để xác nhận. Máy chủ xoá ngay tài khoản, toàn bộ xe, hành trình, cảnh báo, phiên đăng nhập và mã khôi phục. Thao tác không hoàn tác được.
- **Xoá không cần ứng dụng:** gửi email tới `<email liên hệ>` từ địa chỉ email của tài khoản, tiêu đề "Xoá tài khoản". Yêu cầu được xử lý trong vòng `<số>` ngày.

## 6. Trẻ em

Ứng dụng dành cho người lái xe đã đủ tuổi điều khiển phương tiện, không hướng tới trẻ em dưới 13 tuổi.

## 7. Pháp luật áp dụng

Việc xử lý dữ liệu cá nhân tuân theo pháp luật Việt Nam về bảo vệ dữ liệu cá nhân (Nghị định 13/2023/NĐ-CP và Luật Bảo vệ dữ liệu cá nhân). `<Cần đối chiếu văn bản hiện hành trước khi công bố.>`

## 8. Thay đổi chính sách

Khi chính sách thay đổi, ngày hiệu lực ở đầu trang sẽ được cập nhật và ứng dụng sẽ thông báo nếu thay đổi ảnh hưởng tới dữ liệu đã thu thập.

---

## Phụ lục: gợi ý điền form Data Safety trên Play Console

Không thuộc chính sách công bố; dùng khi điền Play Console.

| Mục trong form | Điền |
| --- | --- |
| Có thu thập hoặc chia sẻ dữ liệu? | Có thu thập; không chia sẻ với bên thứ ba |
| Mã hoá khi truyền | Có (HTTPS). Bản build phải dùng `api.baseUrl=https://...` |
| Người dùng yêu cầu xoá được? | Có, trong app và qua email |
| Personal info → Email address, Name | Thu thập; bắt buộc; mục đích: Account management |
| Location → Precise location, Approximate location | Chỉ xử lý trên máy, không gửi toạ độ lên máy chủ. `<Đối chiếu định nghĩa "thu thập" của Google Play trước khi điền.>` |
| Device or other IDs | Thu thập mã máy do app tạo (không phải ID quảng cáo); mục đích: App functionality |
| App activity → Other actions (hành trình, cảnh báo) | Thu thập; mục đích: App functionality |
| Photos and videos | **Không** thu thập (chỉ xử lý trên máy, không rời thiết bị) |

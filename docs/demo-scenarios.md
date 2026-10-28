# Kịch bản demo (timeline #2)

Mỗi kịch bản gồm chuẩn bị, thao tác và kết quả mong đợi. Kịch bản 1–7 dùng chức năng **đã có trong app**; kịch bản 8 là **dự kiến**, chỉ demo khi nhánh va chạm hoàn thành.

## Chuẩn bị chung

- Backend chạy trên máy tính cùng mạng Wi-Fi với điện thoại; IP trong `network/RetrofitClient.kt` trùng IP máy tính.
- Điện thoại cố định trên giá, camera sau hướng về phía trước.
- Bản in hoặc màn hình hiển thị: biển P.127 (40/50/60/80), biển cấm/nguy hiểm thông dụng (P.102, P.123a, W.224…), ảnh/video đèn giao thông đỏ–vàng–xanh.
- **Giả lập tốc độ khi demo trong phòng**: GPS đứng yên cho tốc độ 0, nên cảnh báo đèn đỏ và quá tốc độ sẽ không kích hoạt. Dùng ứng dụng giả lập vị trí di chuyển (Tuỳ chọn nhà phát triển → *Chọn ứng dụng vị trí mô phỏng*) hoặc chiếu video quay sẵn trong khi xe chạy thật. Ghi rõ cách đã dùng khi trình bày.

## Kịch bản

| # | Tên | Thao tác | Kết quả mong đợi |
| --- | --- | --- | --- |
| 1 | Khởi động và trạng thái hệ thống | Mở app; xem thẻ *Trạng thái hệ thống*; bấm *Bắt đầu hành trình* | Backend "Đã kết nối", GPS "Đã xác định", 2 quyền "Đã cấp"; chuyển sang màn lái xe, chip "GPS Tốt", "AI hoạt động" |
| 2 | Nhận diện biển báo | Đưa lần lượt 3–4 biển báo vào khung hình | Có khung màu quanh biển; thẻ *Biển báo* góc dưới trái hiện mã + tên tiếng Việt; app đọc tên biển một lần (không lặp liên tục) |
| 3 | Giới hạn tốc độ và cảnh báo quá tốc độ | Đưa biển P.127 "50" vào khung hình; giả lập tốc độ 60 km/h | Biển tròn "50" hiện cạnh đồng hồ tốc độ; số tốc độ chuyển đỏ; banner vàng "Bạn đang chạy quá tốc độ cho phép 50 km/h" + giọng đọc; sự kiện `OVER_SPEED` lưu backend |
| 4 | Đèn giao thông đỏ / vàng / xanh | Chiếu lần lượt ảnh đèn đỏ, vàng, xanh | Đèn tương ứng trên chỉ báo góc trên phải sáng lên, đổi đúng màu |
| 5 | Cảnh báo đèn đỏ | Đèn đỏ trong khung hình, giả lập tốc độ ≥ 15 km/h | Banner đỏ "Đèn đỏ phía trước, hãy giảm tốc độ" + giọng đọc + rung; sự kiện `RED_LIGHT` lưu backend. Nói rõ đây là cảnh báo **trạng thái đèn**, chưa phải phát hiện vượt đèn đỏ |
| 6 | Mất mạng và đồng bộ lại | Tắt Wi-Fi, gây ra 1 cảnh báo, bật lại Wi-Fi | Cảnh báo vẫn phát; sau khi có mạng, sự kiện xuất hiện trong Chi tiết hành trình |
| 7 | Lịch sử và thống kê | Kết thúc hành trình (xác nhận trong hộp thoại) → *Xem lịch sử* → mở hành trình vừa đi | Danh sách có hành trình mới; chi tiết hiện thời lượng, số cảnh báo theo mức và **theo loại**, danh sách từng cảnh báo |
| 8 | *(Dự kiến)* Cảnh báo va chạm | Video xe phía trước tiến gần | Hiện khoảng cách, TTC; cảnh báo theo mức nguy cơ — chỉ demo khi YOLO11-dist + tracking + TTC đã tích hợp |

## Kịch bản dự phòng

Quay sẵn một video màn hình app chạy kịch bản 2–7 (timeline #59) để dùng khi demo trực tiếp gặp sự cố mạng, ánh sáng hoặc GPS.

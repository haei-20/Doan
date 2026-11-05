# Kịch bản demo (timeline #2)

Mỗi kịch bản gồm chuẩn bị, thao tác và kết quả mong đợi. Kịch bản 1–7 dùng chức năng **đã có trong app**; kịch bản 8 là **dự kiến**, chỉ demo khi nhánh va chạm hoàn thành.

## Chuẩn bị chung

- Backend chạy trên máy tính cùng mạng Wi-Fi với điện thoại; IP trong `network/RetrofitClient.kt` trùng IP máy tính.
- Điện thoại cố định trên giá, camera sau hướng về phía trước.
- Bản in hoặc màn hình hiển thị: biển P.127 (40/50/60/80), biển cấm/nguy hiểm thông dụng (P.102, P.123a, W.224…), ảnh/video đèn giao thông đỏ–vàng–xanh.

## Kịch bản

| # | Tên | Thao tác | Kết quả mong đợi |
| --- | --- | --- | --- |
| 1 | Khởi động và trạng thái hệ thống | Mở app; xem thẻ *Trạng thái hệ thống*; bấm *Bắt đầu hành trình* | Backend "Đã kết nối", GPS "Đã xác định", 2 quyền "Đã cấp"; chuyển sang màn lái xe, chip "GPS Tốt", "AI hoạt động" |
| 2 | Nhận diện biển báo | Đưa lần lượt 3–4 biển báo vào khung hình | Có khung màu quanh biển; thẻ *Biển báo* góc dưới trái hiện mã + tên tiếng Việt; app đọc tên biển một lần (không lặp liên tục) |
| 3 | Biển giới hạn tốc độ | Đưa biển P.127 "50" vào khung hình | Thẻ biển "50" hiện như biển khác và được đọc tên; app không cảnh báo quá tốc độ (ngoài phạm vi đồ án) |
| 4 | Đèn giao thông đỏ / vàng / xanh | Chiếu lần lượt ảnh đèn đỏ, vàng, xanh | Đèn tương ứng trên chỉ báo góc trên phải sáng lên, đổi đúng màu |
| 6 | *(Dự kiến)* Mất mạng và đồng bộ lại | Tắt Wi-Fi, gây ra 1 cảnh báo (cần cảnh báo va chạm/khoảng cách), bật lại Wi-Fi | Cảnh báo vẫn phát; sau khi có mạng, sự kiện xuất hiện trong Chi tiết hành trình |
| 7 | Lịch sử và thống kê | Kết thúc hành trình (xác nhận trong hộp thoại) → *Xem lịch sử* → mở hành trình vừa đi | Danh sách có hành trình mới; chi tiết hiện thời lượng, số cảnh báo theo mức và **theo loại**, danh sách từng cảnh báo |
| 8 | *(Dự kiến)* Cảnh báo va chạm | Video xe phía trước tiến gần | Hiện khoảng cách, TTC; cảnh báo theo mức nguy cơ — chỉ demo khi YOLO11-dist + tracking + TTC đã tích hợp |

## Kịch bản dự phòng

Quay sẵn một video màn hình app chạy kịch bản 2–7 (timeline #59) để dùng khi demo trực tiếp gặp sự cố mạng, ánh sáng hoặc GPS.

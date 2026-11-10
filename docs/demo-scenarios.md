# Kịch bản demo (timeline #2)

Mỗi kịch bản gồm chuẩn bị, thao tác và kết quả mong đợi. Kịch bản 1–7 dùng chức năng **đã có trong app**; kịch bản 8 dùng nhánh va chạm **đã cài trong mã nhưng chưa test trên điện thoại** (file model `vehicle_yolo11n.tflite` đã có trong repo); chỉ demo sau khi đã chạy thử và hiệu chỉnh tiêu cự.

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
| 8 | Nhánh va chạm (chưa test trên thiết bị) | Xem các bước 8a–8e bên dưới | Khoảng cách, TTC, cảnh báo `DISTANCE`/`COLLISION` và số xe; mọi ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh |

## Kịch bản 8 chi tiết: nhánh va chạm

Điều kiện: đã chép `vehicle_yolo11n.tflite` vào `app/src/main/assets/`, đã chạy migration `003_trip_vehicle_counts.sql`, điện thoại gắn giữa kính nhìn thẳng. Chưa kiểm chứng bước nào dưới đây trên thiết bị; ghi kết quả thật vào `docs/test-checklist.md` (V1–V4), không điền trước.

| Bước | Thao tác | Kết quả mong đợi |
| --- | --- | --- |
| 8a. Phát hiện | Hướng camera tới ô tô, xe máy, xe tải/buýt, xe đạp hoặc người đi bộ (6 lớp COCO: person, bicycle, car, motorcycle, bus, truck) | Có khung đúng lớp trên overlay; track giữ cùng ID khi vật di chuyển nhẹ |
| 8b. Hiệu chỉnh | **Cài đặt → Hiệu chỉnh khoảng cách**: đặt xe ở khoảng cách đã đo bằng thước (2–50 m), nhập khoảng cách | HUD không còn ghi "chưa hiệu chỉnh"; nói rõ f lưu một lần và phụ thuộc `H` giả định (ô tô 1.5 m) |
| 8c. Kiểm tra khoảng cách | Đặt xe ở vài khoảng cách đã biết khác (ví dụ 10, 20, 30 m) | So khoảng cách hiển thị với số đo thật; ghi sai số thật, không nêu số trước khi đo |
| 8d. TTC | Cho một vật tiến lại gần camera trong vùng làn trước mặt (ví dụ đi bộ hoặc đẩy xe tiến lại gần, hoặc video quay sẵn xe phía trước phanh/tiến gần) | Sau vài khung hình có TTC; TTC `< 3 s` cảnh báo `COLLISION` `ATTENTION`, `< 1.5 s` `DANGER`; vật đứng yên hoặc đi xa thì không có TTC |
| 8e. Đếm và lưu | Cho vài xe khác nhau đi qua; kết thúc hành trình, mở Tổng kết, Chi tiết, Lịch sử | Số xe theo từng loại hiện ở Tổng kết/Chi tiết; thẻ "Thống kê" ở Lịch sử có tổng số xe; ghi nhận giới hạn: xe mất dấu > 1 s rồi hiện lại bị đếm thêm |

**Lưu ý trong nhà / GPS đứng yên:**
- Cảnh báo khoảng cách `DISTANCE` (quy tắc 2 giây) chỉ chạy khi tốc độ GPS `>= 10` km/h. Trong phòng GPS cho tốc độ 0 nên cảnh báo này **không kích hoạt**; dùng ứng dụng giả lập vị trí di chuyển hoặc video quay sẵn trong khi xe chạy thật.
- TTC (`COLLISION`) **không phụ thuộc GPS**, nên demo được trong nhà bằng vật tiến lại gần camera.
- Vùng làn trước mặt là hình thang cố định; đặt vật gần giữa khung hình, đáy hộp dưới đường chân trời, nếu không vật không tính vào cảnh báo.

## Kịch bản dự phòng

Quay sẵn một video màn hình app chạy kịch bản 2–7 (timeline #59) để dùng khi demo trực tiếp gặp sự cố mạng, ánh sáng hoặc GPS.

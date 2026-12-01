# Kịch bản demo (timeline #2)

Mỗi kịch bản gồm thao tác và kết quả mong đợi theo mã hiện có. Nhánh va chạm (kịch bản 7) chưa chạy trên điện thoại thật; chỉ demo sau khi đã chạy thử và hiệu chỉnh.

## Chuẩn bị chung

- Backend đang chạy; `local.properties` của máy build app có `api.baseUrl` trỏ tới backend (IP máy tính cùng Wi-Fi, hoặc domain ngrok), đã build và cài lại APK.
- Đã có tài khoản để đăng nhập.
- Điện thoại cố định nằm ngang trên giá, camera sau hướng về phía trước.
- Bản in hoặc màn hình hiển thị: biển P.127 (40/50/60/80), biển cấm/nguy hiểm thông dụng (P.102, P.123a, W.224…), ảnh/video đèn giao thông đỏ–vàng–xanh.

## Kịch bản

| # | Tên | Thao tác | Kết quả mong đợi |
| --- | --- | --- | --- |
| 1 | Hồ sơ xe | Trang chủ → **Xe của tôi** → **Thêm xe**: nhập tên, chiều cao camera, camera → mũi xe, bấm Lưu; thêm xe thứ hai rồi bấm chọn lại xe đầu | Thẻ xe hiện tên và thông số; xe đang chọn có viền xanh; thẻ Bắt đầu ghi "Xe: <tên xe>" |
| 2 | Bắt đầu hành trình | Bấm **Bắt đầu hành trình**, cấp quyền Camera và Vị trí nếu được hỏi | Chuyển sang màn lái xe nằm ngang, camera chạy; khi chưa có GPS tốt, HUD báo "Đang tìm tín hiệu GPS..." hoặc "Tín hiệu GPS yếu" |
| 3 | Nhận diện biển báo | Đưa lần lượt 3–4 biển báo vào khung hình | Có khung quanh biển; HUD hiện mã và tên tiếng Việt (tối đa 3 thẻ); app đọc tên biển mới một lần, không lặp liên tục |
| 4 | Biển giới hạn tốc độ | Đưa biển P.127 "50" vào khung hình, sau đó biển "60" | Thẻ "50" giữ lại sau khi biển khuất; thấy biển "60" thì thẻ "50" được thay ngay |
| 5 | Đèn giao thông | Chiếu lần lượt ảnh đèn đỏ, vàng, xanh | Chỉ báo đèn trên HUD đổi đúng màu |
| 6 | Mất mạng và đồng bộ lại | Tắt mạng, bắt đầu hành trình và gây ra cảnh báo (kịch bản 7d), kết thúc hành trình, bật lại mạng | Hành trình và cảnh báo vẫn chạy khi mất mạng; có mạng lại thì xuất hiện trong Lịch sử |
| 7 | Nhánh va chạm | Xem các bước 7a–7d bên dưới | Khoảng cách, TTC, cảnh báo `DISTANCE`/`COLLISION` |
| 8 | Lịch sử và thống kê | Kết thúc hành trình (xác nhận trong hộp thoại) → **Xem lịch sử hành trình** → mở hành trình vừa đi | Danh sách có hành trình mới; chi tiết hiện quãng đường, thời lượng, tốc độ, số cảnh báo theo mức và theo loại |

## Kịch bản 7 chi tiết: nhánh va chạm

Điều kiện: điện thoại gắn giữa kính, nhìn thẳng; đã chọn xe ở Trang chủ. Ghi kết quả thật vào `docs/test-checklist.md` (V1–V4), không điền trước.

| Bước | Thao tác | Kết quả mong đợi |
| --- | --- | --- |
| 7a. Phát hiện | Hướng camera tới ô tô, xe máy, xe tải/buýt, xe đạp hoặc người đi bộ | Có khung đúng 1 trong 6 lớp COCO (person, bicycle, car, motorcycle, bus, truck); track giữ cùng ID khi vật di chuyển nhẹ |
| 7b. Chọn cách tính | **Cài đặt → Cách tính khoảng cách → Đo từng vật**; xe chưa hiệu chỉnh thì app mở màn Hiệu chỉnh (hoặc bấm "Hiệu chỉnh" trên thẻ xe). Gắn máy nằm ngang, đỗ một ô tô phía trước, bấm **Hiệu chỉnh** | Thẻ xe ghi "Đã hiệu chỉnh camera"; màn lái xe không còn "Xe chưa hiệu chỉnh, khoảng cách tính theo loại vật"; khung xe ghi thêm "cao … m" khi đã đo được |
| 7c. Kiểm tra khoảng cách | Đặt xe ở vài khoảng cách đã biết khác (ví dụ 10, 20, 30 m) | So khoảng cách hiển thị với số đo thật; ghi sai số thật |
| 7d. TTC | Cho một vật tiến lại gần camera trong vùng làn trước mặt (người đi bộ tiến lại, hoặc video quay sẵn xe phía trước phanh) | Có TTC trên HUD; TTC (tính tới mũi xe) `< 3 s` cảnh báo `COLLISION` `ATTENTION`, `< 2.0 s` `DANGER`; vật đứng yên hoặc đi xa thì không có TTC |

**Lưu ý trong nhà / GPS đứng yên:**
- Cảnh báo khoảng cách `DISTANCE` (quy tắc 2 giây) chỉ chạy khi tốc độ GPS `>= 10` km/h; trong phòng GPS cho tốc độ 0 nên cảnh báo này không kích hoạt.
- TTC (`COLLISION`) không phụ thuộc GPS, nên demo được trong nhà bằng vật tiến lại gần camera.
- Vùng làn trước mặt là hình thang giữa khung hình (không vẽ trên màn hình); đặt vật gần giữa khung, đáy hộp dưới đường chân trời, nếu không vật không tính vào cảnh báo.

## Kịch bản dự phòng

Quay sẵn một video màn hình app chạy kịch bản 1–6 và 8 (timeline #59) để dùng khi demo trực tiếp gặp sự cố mạng, ánh sáng hoặc GPS.

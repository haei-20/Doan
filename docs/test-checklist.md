# Checklist kiểm thử chức năng (timeline #50)

Điền cột **Thực tế** và **Kết quả** (Pass / Fail / Chưa test) mỗi lần kiểm thử. Ghi phiên bản (commit) và thiết bị ở đầu mỗi lần chạy.

- Commit: `________`  Thiết bị: `________`  Ngày: `________`  Người test: `________`

## Kiểm thử tự động

| Lệnh | Nội dung | Ghi chú |
| --- | --- | --- |
| `gradlew :app:testDebugUnitTest` | `TrafficSignCatalogTest`: đọc giới hạn tốc độ, màu đèn, tên biển; `TripStatsTrackerTest`: quãng đường, bỏ GPS trôi khi đứng yên, bỏ điểm sai số lớn / nhảy vị trí; `collision/*Test`: tracker, khoảng cách, TTC, vùng làn, đếm (28 test mới, cùng 19 test cũ đã qua ngày 2026-11-10) | Chạy trên máy tính |
| `gradlew :app:connectedDebugAndroidTest` | `SignLightDetectorTest`: nạp model thật, chạy trên ảnh cố định `test_speed_limit_40.jpg`, mong đợi `P.127*40`, confidence > 0.8, đúng vị trí | Cần điện thoại kết nối USB |

## Kiểm thử thủ công

| ID | Chức năng | Bước | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| C1 | Camera | Mở màn lái xe 10 phút | Preview mượt, không crash | | |
| C2 | Camera | Chuyển sang app khác rồi quay lại | Camera và AI chạy lại bình thường | | |
| C3 | Camera | Xoay ngang / dọc | Bố cục HUD đúng, khung AI bám đúng vật | | |
| G1 | GPS | Bắt đầu hành trình ngoài trời | Chip GPS "Tốt", tốc độ cập nhật | | |
| G2 | GPS | Thu hồi quyền vị trí | Thông báo "Không có quyền GPS", app không crash | | |
| B1 | Backend | Mở app khi backend tắt | Trang chủ "Mất kết nối", nút làm mới hoạt động | | |
| B2 | Backend | Bắt đầu / kết thúc hành trình | Hành trình xuất hiện trong Lịch sử với giờ đúng | | |
| B4 | Số liệu hành trình | Lái một đoạn đã biết độ dài (đo bằng Google Maps); dừng đèn đỏ giữa đường | Quãng đường lệch ít so với bản đồ, không tăng khi đứng yên; Tổng kết và Chi tiết hiện quãng đường, tốc độ TB, tốc độ cao nhất | | |
| B3 | Đồng bộ offline | Tắt mạng → có cảnh báo → bật mạng | Sự kiện được đồng bộ, không mất | | |
| S1 | Biển báo | Đưa biển P.102, P.123a, W.224 vào khung hình | Đúng mã + tên, khung bám đúng biển | | |
| S2 | Biển báo | Lia nhanh qua biển (1 khung hình) | Không đổi hiển thị do nhiễu 1 khung hình | | |
| S3 | Giới hạn tốc độ | Biển P.127 40/50/60/80 | Hiện đúng số trên biển tròn cạnh tốc độ | | |
| S4 | Quá tốc độ | Tốc độ > giới hạn + 5 km/h | Banner + giọng đọc 1 lần / 15 s; sự kiện `OVER_SPEED` | | |
| L1 | Đèn | Đèn đỏ / vàng / xanh | Chỉ báo đúng màu | | |
| L2 | Đèn đỏ | Đèn đỏ + tốc độ ≥ 15 km/h | Banner đỏ + giọng + rung; sự kiện `RED_LIGHT` | | |
| L3 | Đèn đỏ | Đèn đỏ khi đứng yên | Không cảnh báo | | |
| A1 | Âm thanh | Cảnh báo lặp liên tục | Có cooldown, không spam | | |
| H1 | Lịch sử | Mở Lịch sử / Chi tiết | Có loading, lỗi, danh sách rỗng; thống kê theo loại đúng | | |
| U1 | Giao diện | Màn hình rộng / ô tô (≥ 600 dp) | Trang chủ và Chi tiết chia 2 cột; HUD to hơn | | |
| U2 | Giao diện | Bấm *Kết thúc* | Có hộp thoại xác nhận | | |
| P1 | Hiệu năng | Chạy 20–30 phút; Logcat lọc `tag:SignLightAnalyzer` | Ghi lại "Suy luận TB … ms, … FPS"; không crash, máy không quá nóng | | |
| V1 | Vật cản (nhánh va chạm, chưa test trên thiết bị; cần file model) | Hướng camera tới ô tô, xe máy, xe tải/buýt, xe đạp, người đi bộ | Khung đúng 1 trong 6 lớp COCO (person, bicycle, car, motorcycle, bus, truck); không có model thì app báo "Chưa có model phát hiện xe" và nhánh biển báo vẫn chạy | | |
| V2 | Khoảng cách | Hiệu chỉnh tiêu cự ở Cài đặt với xe ở khoảng cách đã biết; sau đó đặt xe ở vài khoảng cách đo bằng thước (ví dụ 10/20/30 m) | HUD hết "chưa hiệu chỉnh"; ghi `d_thật`, `d_đo` từng điểm và tính MAE/RMSE/MRE theo `.claude/workflow.md` mục C (không điền số trước khi đo) | | |
| V3 | Cảnh báo khoảng cách | GPS `>= 10` km/h (xe chạy thật hoặc giả lập vị trí), xe phía trước trong vùng làn gần hơn `v × 2 s` | `DISTANCE` `ATTENTION`, cooldown 10 s, `details` có `distance_m`, `safe_distance_m`. Đứng yên trong nhà (GPS < 10 km/h): không cảnh báo | | |
| V4 | TTC | Cho vật trong vùng làn tiến lại gần camera (không cần GPS) | `COLLISION` `ATTENTION` khi TTC `< 3 s`, `DANGER` khi `< 1.5 s`; vật đứng yên/đi xa: không có TTC. Ghi độ trễ và cảnh báo sai/bỏ sót | | |
| V5 | Đếm xe | Cho vài xe thuộc nhiều loại đi qua, kết thúc hành trình | Số xe từng loại ở Tổng kết, Chi tiết, thẻ "Thống kê" ở Lịch sử khớp số xe đếm tay; không đếm người; ghi lệch do xe mất dấu rồi hiện lại. Cần migration 003 đã chạy; `GET /stats/vehicles` trả `counted_trips` và `totals` | | |

Phát hiện làn đường / lệch làn là **hướng phát triển tương lai**, không thuộc phạm vi kiểm thử của đồ án.

## Ghi chú kết quả đã biết

- Model biển báo nhận đúng ảnh biển "40" tổng hợp (confidence ~0.97), nhưng các ảnh "50/60/80" vẽ bằng font máy tính bị nhận nhầm thành `P.127*40` hoặc `P.124a`. Cần kiểm tra lại với ảnh/video biển thật trước khi kết luận về độ chính xác.

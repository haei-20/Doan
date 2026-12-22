# Checklist kiểm thử chức năng (timeline #50)

Điền cột **Thực tế** và **Kết quả** (Pass / Fail / Chưa test) mỗi lần kiểm thử. Ghi phiên bản (commit) và thiết bị ở đầu mỗi lần chạy.

- Commit: `________`  Thiết bị: `________`  Ngày: `________`  Người test: `________`

## Kiểm thử tự động

| Lệnh | Nội dung | Ghi chú |
| --- | --- | --- |
| `gradlew :app:testDebugUnitTest` | `TrafficSignCatalogTest`: mã biển giới hạn tốc độ, màu đèn, tên biển, thứ tự ưu tiên; `TrafficSceneTrackerTest`: xác nhận biển/đèn qua nhiều khung hình; `TripStatsTrackerTest`: quãng đường, bỏ GPS trôi khi đứng yên, bỏ điểm sai số lớn / nhảy vị trí; `collision/*Test`: tracker, khoảng cách, TTC, vùng làn, hiệu chỉnh; `VehicleProfileTest`: hồ sơ xe; `GpsDataTest`; `WarningStatsResponseTest`, `TripTextsTest`; các `*ViewModelTest` của màn hình (đăng nhập, Trang chủ, hiệu chỉnh, lái xe, lịch sử, cài đặt...) | Chạy trên máy tính |
| `gradlew :app:connectedDebugAndroidTest` | `SignLightDetectorTest`: nạp model thật, chạy trên ảnh cố định `test_speed_limit_40.jpg`, mong đợi `P.127*40`, confidence > 0.8, đúng vị trí | Cần điện thoại hoặc máy ảo |

## Kiểm thử thủ công

| ID | Chức năng | Bước | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| C1 | Camera | Mở màn lái xe 10 phút | Preview mượt, không crash | | |
| C2 | Camera | Chuyển sang app khác rồi quay lại trong 1 phút | Camera và AI chạy lại bình thường, hành trình chạy tiếp | | |
| C3 | Tự kết thúc | Đang lái, về màn hình chính 30 giây rồi mở lại | Thông báo đổi thành "Hành trình sẽ tự động tắt sau 1 phút"; mở lại thì vẫn là chuyến cũ, quãng đường và số cảnh báo còn đủ | | |
| C4 | Tự kết thúc | Đang lái, về màn hình chính (hoặc tắt màn hình) hơn 1 phút rồi mở lại | Sang màn Tổng kết có ghi chú tự kết thúc; giờ kết thúc và quãng đường là của lúc rời app; Lịch sử chỉ có 1 chuyến | | |
| C5 | Tự kết thúc | Đang lái, vuốt tắt app khỏi đa nhiệm rồi mở lại | Hành trình đã kết thúc ngay lúc tắt; app mở ở Trang chủ | | |
| C3 | Camera | Xoay điện thoại khi ở màn lái xe và màn hiệu chỉnh | Màn hình giữ hướng ngang, khung AI bám đúng vật | | |
| G1 | GPS | Bắt đầu hành trình ngoài trời | Không còn thông báo "Đang tìm tín hiệu GPS..." / "Tín hiệu GPS yếu" | | |
| G2 | GPS | Thu hồi quyền vị trí | Thông báo "Chưa cấp quyền vị trí", app không crash | | |
| X1 | Hồ sơ xe | Trang chủ → Thêm xe (tên, camera → mũi xe), thêm xe thứ hai, chọn lại xe đầu, sửa, xoá | Lưu ngay; xe đang chọn có viền xanh và hiện trên thẻ Bắt đầu; nhập sai (tên trống, quá 40 ký tự hoặc trùng tên xe khác, mũi xe ngoài 0–5 m) thì báo lỗi; xoá có hỏi lại, xoá xong hành trình của xe cũng mất khỏi Lịch sử | | |
| X4 | Hồ sơ xe theo tài khoản | Đăng xuất, đăng nhập tài khoản khác; rồi đăng nhập lại tài khoản đầu | Tài khoản khác không thấy xe của tài khoản đầu; đăng nhập lại thì xe còn đủ | | |
| X5 | Hồ sơ xe trên 2 điện thoại | Hiệu chỉnh xe trên máy A, đăng nhập cùng tài khoản trên máy B | Máy B thấy xe, ghi "Đã hiệu chỉnh trên điện thoại khác, cần hiệu chỉnh lại trên máy này"; đổi tên xe ở máy B không làm mất hiệu chỉnh của máy A | | |
| X6 | Hồ sơ xe khi mất mạng | Tắt mạng: thêm xe, chạy 1 hành trình; thử xoá xe; bật mạng | Lái được; xoá báo không kết nối được máy chủ; có mạng thì xe rồi hành trình được gửi lên | | |
| X7 | Nâng cấp từ bản cũ | Cài đè bản mới lên bản có sẵn xe, đăng nhập | Xe cũ và hiệu chỉnh còn nguyên, thuộc tài khoản đăng nhập đầu tiên; app không crash khi còn cảnh báo chờ gửi | | |
| X8 | Hồ sơ xe | Chưa có xe, bấm Bắt đầu hành trình | Báo "Hãy thêm xe trước khi bắt đầu hành trình." | | |
| X2 | Hồ sơ xe | Chọn cách Đường chân trời, hiệu chỉnh cho xe A, chọn xe B rồi vào màn lái xe | Thông số của xe B được dùng (khoảng cách tới mũi xe, trạng thái hiệu chỉnh); xe A vẫn giữ hiệu chỉnh | | |
| X3 | Hồ sơ xe | Chọn cách Đường chân trời; ở màn Hiệu chỉnh của xe đã hiệu chỉnh bấm **Xoá hiệu chỉnh** | Thẻ xe đổi sang "Chưa hiệu chỉnh, đang dùng chiều cao trung bình"; khi lái tạm dùng `H` theo loại; chiều cao đã nhập được giữ để điền sẵn lần sau | | |
| B1 | Backend | Mở app khi backend tắt | Đăng nhập báo "Không kết nối được máy chủ..."; đã đăng nhập thì Trang chủ vẫn mở, mục Hành trình gần đây ẩn | | |
| B2 | Backend | Bắt đầu / kết thúc hành trình | Hành trình xuất hiện trong Lịch sử với giờ đúng | | |
| B3 | Đồng bộ offline | Tắt mạng → bắt đầu hành trình, có cảnh báo, kết thúc → bật mạng | Hành trình và cảnh báo được gửi lên, không mất | | |
| B4 | Số liệu hành trình | Lái một đoạn đã biết độ dài (đo bằng Google Maps); dừng đèn đỏ giữa đường | Quãng đường lệch ít so với bản đồ, không tăng khi đứng yên; Tổng kết và Chi tiết hiện quãng đường, tốc độ trung bình, tốc độ cao nhất | | |
| S1 | Biển báo | Đưa biển P.102, P.123a, W.224 vào khung hình | Đúng mã + tên, khung bám đúng biển | | |
| S2 | Biển báo | Lia nhanh qua biển (1 khung hình) | Không đổi hiển thị do nhiễu 1 khung hình | | |
| S3 | Biển giới hạn tốc độ | Biển P.127 40/50/60/80 | Thẻ hiện đúng mã + số, đọc đúng tên; thấy biển giới hạn khác thì thẻ cũ được thay ngay | | |
| L1 | Đèn | Đèn đỏ / vàng / xanh | Chỉ báo đúng màu | | |
| A1 | Âm thanh | Cảnh báo lặp liên tục | Có cooldown, không spam | | |
| H1 | Lịch sử | Mở Lịch sử / Chi tiết | Có loading, lỗi, danh sách rỗng; thống kê theo loại đúng | | |
| U1 | Giao diện | Màn hình rộng / ô tô (≥ 600 dp) | Trang chủ và Chi tiết chia 2 cột; HUD to hơn | | |
| U2 | Giao diện | Bấm *Kết thúc* | Có hộp thoại xác nhận | | |
| T1 | Xoá tài khoản | Cài đặt → Xoá tài khoản; thử mật khẩu sai, rồi mật khẩu đúng | Sai: báo "Mật khẩu không đúng", không xoá. Đúng: về màn Đăng nhập; đăng nhập lại báo sai thông tin; trong DB không còn dòng `users`, `vehicles`, `trips`, `warning_events`, `auth_tokens` của tài khoản đó | | |
| R1 | Bản release | `gradlew :app:assembleRelease` (R8 bật), cài APK, đăng nhập, chạy 1 hành trình, xem Lịch sử; tắt app khi đang lái rồi mở lại | Không crash; JSON gửi/nhận đúng; hành trình bị gián đoạn vẫn được kết thúc hộ | | |
| R2 | Sao lưu | `adb shell bmgr backupnow vn.edu.ptit.drivingassistant`, gỡ app, cài lại và khôi phục | Phiên đăng nhập và mã máy **không** được khôi phục (phải đăng nhập lại); đăng nhập xong thấy lại xe, hiệu chỉnh ghi là của điện thoại khác nên phải hiệu chỉnh lại | | |
| P1 | Hiệu năng | Chạy 20–30 phút; Logcat lọc `tag:SignLightAnalyzer` và `tag:VehicleAnalyzer` | Ghi lại thời gian suy luận trung bình và FPS (in mỗi 5 giây); không crash, máy không quá nóng | | |
| V1 | Vật cản | Hướng camera tới ô tô, xe máy, xe tải/buýt, xe đạp, người đi bộ | Khung đúng 1 trong 6 lớp COCO (person, bicycle, car, motorcycle, bus, truck); không có model thì app báo "Chưa có model phát hiện xe" và nhánh biển báo vẫn chạy | | |
| V2 | Khoảng cách | Cách mặc định: đặt xe ở vài khoảng cách đo bằng thước (ví dụ 10/20/30 m). Cách Đường chân trời: hiệu chỉnh với xe ở khoảng cách đã biết rồi đo tương tự | Cách Đường chân trời: thẻ xe ghi "Đã hiệu chỉnh camera"; ghi `d_thật`, `d_đo` từng điểm và tính MAE/RMSE/MRE (không điền số trước khi đo) | | |
| V3 | Cảnh báo khoảng cách | GPS `>= 10` km/h (xe chạy thật hoặc giả lập vị trí), xe phía trước trong vùng làn gần hơn `v × 4 s` | `DISTANCE` `ATTENTION`, cooldown 10 s, `details` có `distance_m` (tới mũi xe), `safe_distance_m`, `bumper_offset_m`. Đứng yên trong nhà (GPS < 10 km/h): không cảnh báo | | |
| V4 | TTC | Cho vật trong vùng làn tiến lại gần camera (không cần GPS) | `COLLISION` `ATTENTION` khi TTC `< 3 s`, `DANGER` khi `< 2.0 s` (TTC tính tới mũi xe, `details.bumper_offset_m` đúng giá trị của xe đang chọn); vật đứng yên/đi xa: không có TTC. Ghi độ trễ và cảnh báo sai/bỏ sót | | |
| V5 | Xe ngược chiều | Đường 2 chiều không dải phân cách, xe mình `>= 10` km/h, GPS tốt; xe ngược chiều đi tới ở làn bên trái | Không có `COLLISION` cho xe ngược chiều, xe ngược chiều không được chọn làm xe phía trước (không có `DISTANCE` cho nó). Xe cùng chiều phía trước phanh: vẫn cảnh báo. Mất GPS hoặc xe mình đứng yên: cảnh báo như trước (không lọc) | | |

## Ghi chú kết quả đã biết

- Model biển báo nhận đúng ảnh biển "40" tổng hợp (confidence ~0.97), nhưng các ảnh "50/60/80" vẽ bằng font máy tính bị nhận nhầm thành `P.127*40` hoặc `P.124a`. Cần kiểm tra lại với ảnh/video biển thật trước khi kết luận về độ chính xác.
- Bản debug đã build, cài và mở được trên máy ảo Pixel 8 (Android 17, API 37) ngày 2026-11-24.

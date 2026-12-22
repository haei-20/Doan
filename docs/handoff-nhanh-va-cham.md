# Bàn giao: nhánh cảnh báo va chạm

## Tóm tắt

App có nhánh va chạm gồm: YOLO11n COCO (6 lớp) → tracking IoU → khoảng cách `d = f × H / h` → cảnh báo khoảng cách theo quy tắc 4 giây → cảnh báo TTC → gửi backend. Bản debug build được, cài và mở được trên máy ảo. **Chưa chạy với camera thật trên điện thoại, chưa đo sai số khoảng cách.**

## Mã hiện có

| Phần | Nội dung | File chính |
| --- | --- | --- |
| Logic va chạm (Kotlin thuần) | Tracking IoU, khoảng cách lỗ kim, chiều cao theo track (chỉ khi chọn cách Đường chân trời và xe đã hiệu chỉnh), làm mượt EMA, tốc độ tiếp cận + TTC, vùng làn trước mặt, quy tắc 4 giây | `app/src/main/java/com/example/drivingassistant/collision/` |
| Model | `vehicle_yolo11n.tflite`: YOLO11n COCO, Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32, 10.3 MB | `app/src/main/assets/vehicle_yolo11n.tflite` |
| Chạy model | Model xe chạy trên luồng riêng song song model biển báo; thiếu model thì nhánh này tắt, biển báo vẫn chạy | `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`, `detection/TfliteModels.kt` |
| Màn lái xe | Khung xe + khoảng cách + TTC trên camera (vùng làn không vẽ ra); khi có `COLLISION`/`DISTANCE`, banner cảnh báo ở giữa phía trên (tự ẩn sau 4 giây); cảnh báo giọng nói + rung | `ui/driving/DrivingScreen.kt`, `DrivingHud.kt`, `ui/widget/DetectionOverlay.kt`, `ui/widget/CameraPreview.kt` |
| Cảnh báo | `COLLISION` (DANGER < 2.0 s, ATTENTION < 3 s, TTC tính tới mũi xe), `DISTANCE` (ATTENTION khi gần hơn v × 4 s, chỉ khi ≥ 10 km/h), gửi `POST /trips/{id}/warnings` | `collision/CollisionWarnings.kt` |
| Hồ sơ xe | Mỗi xe một bộ camera → mũi xe (nhập ở hộp thoại Thêm/Sửa xe), chiều cao camera, chiều cao xe mẫu và đường chân trời (nhập và tính ở màn Hiệu chỉnh); chọn xe ở Trang chủ. Xe thuộc tài khoản, đồng bộ qua `/vehicles`; hiệu chỉnh chỉ dùng trên điện thoại đã hiệu chỉnh | `data/local/VehicleProfile.kt`, `data/local/AppSettings.kt`, `ui/home/VehicleSection.kt` |
| Cách tính khoảng cách | **Cài đặt → Cách tính khoảng cách**: "Chiều cao trung bình theo loại xe" (mặc định, `DistanceMethod.CLASS_AVERAGE`, không cần hiệu chỉnh) hoặc "Đường chân trời (cần hiệu chỉnh)" (`DistanceMethod.HORIZON`: đo `H` riêng từng vật, cần hiệu chỉnh từng xe) | `data/local/AppSettings.kt`, `ui/settings/SettingsScreen.kt` |
| Hiệu chỉnh | Chỉ dùng cho cách Đường chân trời. Nhập chiều cao camera (0,5–3 m), chiều cao xe mẫu (0,8–4,5 m, để trống thì dùng `H` của lớp), đỗ ô tô mẫu phía trước rồi bấm **Hiệu chỉnh**: app lưu đường chân trời vào hồ sơ xe đang chọn. Máy không báo tiêu cự thì có thêm ô "Khoảng cách đã đo (m)" (2–50 m, từ điện thoại tới đuôi xe) để tính và lưu tiêu cự `f = d × h / H` | `ui/calibration/CalibrationScreen.kt`, `ui/calibration/CalibrationViewModel.kt`, `collision/CalibrationMeasurement.kt` |
| Thống kê | Số cảnh báo `COLLISION`/`DISTANCE` theo loại ở Lịch sử và Chi tiết hành trình | `ui/history/`, `data/remote/StatsApiModels.kt` |

Backend nhận `warning_type` `COLLISION` và `DISTANCE` qua `POST /trips/{id}/warnings`, không cần migration riêng cho nhánh này.

## Đã kiểm chứng

- Unit test JVM cho `collision/` (`gradlew :app:testDebugUnitTest`).
- `gradlew :app:assembleDebug` build được, APK có cả hai model; cài và mở được trên máy ảo Pixel 8 (API 37).

## Chưa kiểm chứng

- Khung xe, khoảng cách, TTC và FPS khi chạy 2 model trên điện thoại thật với camera thật.
- Sai số khoảng cách. Mọi ngưỡng và bảng chiều cao `H` là giá trị khởi đầu, chưa hiệu chỉnh.

## Việc cần làm

1. Đặt `api.baseUrl` trong `local.properties` trỏ tới backend, build và cài app lên điện thoại.
2. Trang chủ → **Thêm xe**: nhập tên xe và khoảng cách camera → mũi xe (mặc định 2 m, tối đa 5 m) của xe dùng thử.
3. Muốn thử cách đo `H` từng vật: **Cài đặt → Cách tính khoảng cách → Đường chân trời (cần hiệu chỉnh)**. Gắn điện thoại giữa kính, bấm "Hiệu chỉnh" trên thẻ xe (nút chỉ hiện khi chọn cách này) hoặc **Hiệu chỉnh ngay** trong Cài đặt: đỗ một ô tô đứng yên phía trước cách 10–15 m (đo bằng thước), nhập chiều cao camera, chiều cao xe mẫu và (nếu có ô) khoảng cách đã đo, bấm **Hiệu chỉnh**. Dùng cách mặc định thì bỏ qua bước này.
4. Thử theo `docs/test-checklist.md` mục V1–V4 và X1–X3, ghi kết quả:
   - Khoảng cách ở 10, 20, 30 m so với thước.
   - TTC: một người đi chậm về phía camera.
   - Cảnh báo khoảng cách khi chạy ≥ 10 km/h.
   - Kết thúc 1 hành trình: hành trình có trong Lịch sử, thống kê có số cảnh báo `COLLISION`/`DISTANCE`.
5. Xem log hiệu năng trong Logcat (tag `VehicleAnalyzer` và `SignLightAnalyzer`, in mỗi 5 giây).
6. Chỉnh ngưỡng (vùng làn, TTC, 10 km/h) theo kết quả thật và ghi lại lý do; đo sai số khoảng cách (MAE, RMSE, MRE trên khoảng cách đo bằng thước) trước khi đưa số vào báo cáo.

## Giới hạn

- Vùng làn trước mặt là hình thang, giả định điện thoại gắn giữa kính; không có phát hiện làn đường.
- Hộp chạm mép trên/dưới ảnh thì không đo khoảng cách, nên xe quá gần sẽ không có số.
- Xe mất dấu hơn 1 giây rồi xuất hiện lại nhận track ID mới (lịch sử khoảng cách và TTC bắt đầu lại).
- Cảnh báo khoảng cách cần GPS ≥ 10 km/h (thử trong nhà sẽ không kích hoạt); TTC không phụ thuộc GPS.
- Khi chọn cách mặc định, hoặc chọn Đường chân trời nhưng xe chưa hiệu chỉnh, hoặc track chưa đủ 5 mẫu đo thì `H` dùng giá trị trung bình theo lớp: ô tô 1.5 m, xe máy 1.6 m, xe tải 3.0 m, xe buýt 3.2 m, xe đạp 1.6 m, người 1.65 m. Xe thật khác `H` bao nhiêu phần trăm thì khoảng cách lệch bấy nhiêu.
- `H` đo theo track giả định mặt đường phẳng; nhạy với góc nghiêng của xe và với đường chân trời hiệu chỉnh sai; người đứng trên vỉa hè bị báo xa hơn.

# Bàn giao: nhánh cảnh báo va chạm

## Tóm tắt

App có nhánh va chạm gồm: YOLO11n COCO (6 lớp) → tracking IoU → khoảng cách `d = f × H / h` → cảnh báo khoảng cách theo quy tắc 2 giây → cảnh báo TTC → gửi backend. Bản debug build được, cài và mở được trên máy ảo. **Chưa chạy với camera thật trên điện thoại, chưa đo sai số khoảng cách.**

## Mã hiện có

| Phần | Nội dung | File chính |
| --- | --- | --- |
| Logic va chạm (Kotlin thuần) | Tracking IoU, khoảng cách lỗ kim, chiều cao theo track, làm mượt EMA, tốc độ tiếp cận + TTC, vùng làn trước mặt, quy tắc 2 giây | `app/src/main/java/com/example/drivingassistant/collision/` |
| Model | `vehicle_yolo11n.tflite`: YOLO11n COCO, Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32, 10.3 MB | `app/src/main/assets/vehicle_yolo11n.tflite` |
| Chạy model | Model xe chạy trên luồng riêng song song model biển báo; thiếu model thì nhánh này tắt, biển báo vẫn chạy | `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`, `detection/TfliteModels.kt` |
| Màn lái xe | Khung xe + khoảng cách + TTC trên camera, ô "Xe trước … m / TTC … s" (ẩn khi chưa có xe phía trước; vùng làn không vẽ ra), cảnh báo giọng nói + rung | `screen/driving/DrivingScreen.kt`, `DrivingHud.kt`, `widget/DetectionOverlay.kt`, `widget/CameraPreview.kt` |
| Cảnh báo | `COLLISION` (DANGER < 2.0 s, ATTENTION < 3 s, TTC tính tới mũi xe), `DISTANCE` (ATTENTION khi gần hơn v × 2 s, chỉ khi ≥ 10 km/h), gửi `POST /trips/{id}/warnings` | `collision/CollisionWarnings.kt` |
| Hồ sơ xe | Mỗi xe một bộ camera → mũi xe, chiều cao camera, chiều cao xe mẫu, đường chân trời; chọn xe ở Trang chủ | `data/local/VehicleProfile.kt`, `data/local/AppSettings.kt`, `screen/home/VehicleSection.kt` |
| Cách tính khoảng cách | Cài đặt: Theo loại vật (mặc định) hoặc Đo từng vật (cần hiệu chỉnh) | `collision/DistanceMethod.kt`, `screen/settings/SettingsScreen.kt` |
| Hiệu chỉnh | Chỉ dùng cho Đo từng vật: đỗ một ô tô phía trước, app tính đường chân trời và lưu vào hồ sơ xe đang chọn; không hiệu chỉnh tiêu cự | `screen/calibration/`, `detection/CalibrationVision.kt`, `collision/CalibrationMeasurement.kt` |
| Thống kê | Số cảnh báo `COLLISION`/`DISTANCE` theo loại ở Lịch sử và Chi tiết hành trình | `screen/history/`, `network/StatsApiModels.kt` |

Backend nhận `warning_type` `COLLISION` và `DISTANCE` qua `POST /trips/{id}/warnings`, không cần migration riêng cho nhánh này.

## Đã kiểm chứng

- Unit test JVM cho `collision/` (`gradlew :app:testDebugUnitTest`).
- `gradlew :app:assembleDebug` build được, APK có cả hai model; cài và mở được trên máy ảo Pixel 8 (API 37).
- Luồng chọn cách tính và hiệu chỉnh trên máy ảo Pixel 8 (2026-11-30), model xe thật, ảnh ô tô ghép vào khung hình theo đúng phép chiếu: hiệu chỉnh xong, một ô tô cao 1,9 m đặt ở 10 m được tính 10,05 m khi Đo từng vật và 7,88 m khi Theo loại vật. Đây là kiểm tra luồng chạy và công thức, **không phải** sai số trên camera thật.

## Chưa kiểm chứng

- Khung xe, khoảng cách, TTC và FPS khi chạy 2 model trên điện thoại thật với camera thật.
- Sai số khoảng cách. Mọi ngưỡng và bảng chiều cao `H` là giá trị khởi đầu, chưa hiệu chỉnh.

## Việc cần làm

1. Đặt `api.baseUrl` trong `local.properties` trỏ tới backend, build và cài app lên điện thoại.
2. Trang chủ → **Thêm xe**: nhập khoảng cách camera → mũi xe của xe dùng thử. Cách mặc định (Theo loại vật) dùng được ngay.
3. Muốn thử Đo từng vật: Cài đặt → **Cách tính khoảng cách** → Đo từng vật, sửa xe để nhập chiều cao camera và chiều cao thật của ô tô mẫu, gắn điện thoại nằm ngang giữa kính, đỗ ô tô mẫu đứng yên phía trước (cách khoảng 8–15 m, đường bằng), bấm **Hiệu chỉnh**.
4. Thử theo `docs/test-checklist.md` mục V1–V4 và X1–X3, ghi kết quả:
   - Khoảng cách ở 10, 20, 30 m so với thước.
   - TTC: một người đi chậm về phía camera.
   - Cảnh báo khoảng cách khi chạy ≥ 10 km/h.
   - Kết thúc 1 hành trình: hành trình có trong Lịch sử, thống kê có số cảnh báo `COLLISION`/`DISTANCE`.
5. Xem log hiệu năng trong Logcat (tag `VehicleAnalyzer` và `SignLightAnalyzer`, in mỗi 5 giây).
6. Chỉnh ngưỡng (vùng làn, TTC, 10 km/h) theo kết quả thật và ghi lại lý do; đo sai số khoảng cách theo `.claude/workflow.md` mục C trước khi đưa số vào báo cáo.

## Giới hạn

- Vùng làn trước mặt là hình thang, giả định điện thoại gắn giữa kính; không có phát hiện làn đường.
- Hộp chạm mép trên/dưới ảnh thì không đo khoảng cách, nên xe quá gần sẽ không có số.
- Xe mất dấu hơn 1 giây rồi xuất hiện lại nhận track ID mới (lịch sử khoảng cách và TTC bắt đầu lại).
- Cảnh báo khoảng cách cần GPS ≥ 10 km/h (thử trong nhà sẽ không kích hoạt); TTC không phụ thuộc GPS.
- Theo loại vật (mặc định), hoặc Đo từng vật mà xe chưa hiệu chỉnh hay track chưa đủ 5 mẫu, thì `H` dùng giá trị trung bình theo lớp: ô tô 1.5 m, xe máy 1.6 m, xe tải 3.0 m, xe buýt 3.2 m, xe đạp 1.6 m, người 1.65 m. Xe thật khác `H` bao nhiêu phần trăm thì khoảng cách lệch bấy nhiêu.
- Đo từng vật giả định mặt đường phẳng; chỉ lấy mẫu khi vật ở 4–20 m; nhạy với góc nghiêng của xe và với đường chân trời hiệu chỉnh sai; người đứng trên vỉa hè bị báo xa hơn (xem `.claude/workflow.md` mục B).

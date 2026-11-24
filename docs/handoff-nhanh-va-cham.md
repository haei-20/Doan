# Bàn giao: nhánh cảnh báo va chạm (2026-11-10)

> **Cập nhật 2026-11-24:** chức năng đếm xe theo hành trình đã bị gỡ (app, backend `vehicle_counts`, `GET /stats/vehicles`, migration 003) vì chỉ phục vụ thống kê. Các dòng về đếm xe bên dưới là lịch sử; không cần chạy migration 003 nữa. Unit test còn 79.

## Tóm tắt

App đã có nhánh va chạm theo phương pháp 7 bước: YOLO11n COCO (6 lớp) → tracking IoU → khoảng cách `d = f × H / h` → cảnh báo khoảng cách theo quy tắc 2 giây → cảnh báo TTC → đếm xe theo hành trình → gửi backend. Phương án YOLO11-dist/PHENIKAA cũ đã bỏ. Code, model và tài liệu đã xong, 83 unit test qua, APK debug build được. **Chưa chạy trên điện thoại và chưa nối với backend thật.** Muốn nối được, người giữ backend phải chạy migration 003 và khởi động lại backend (mục "Việc cần làm").

## Đã làm

| Phần | Nội dung | File chính |
| --- | --- | --- |
| Logic va chạm (Kotlin thuần) | Tracking IoU, khoảng cách lỗ kim, làm mượt EMA, tốc độ tiếp cận + TTC, vùng làn trước mặt, quy tắc 2 giây, đếm xe | `app/src/main/java/com/example/drivingassistant/collision/` |
| Model | `vehicle_yolo11n.tflite`: YOLO11n COCO, Ultralytics 8.4.208, xuất LiteRT trên Kaggle, input `[1,3,640,640]`, output `[1,84,8400]` float32, 10.3 MB | `app/src/main/assets/vehicle_yolo11n.tflite` |
| Chạy model | Model xe chạy song song model biển báo trên luồng riêng; thiếu model thì nhánh này tắt, biển báo vẫn chạy | `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`, `detection/TfliteModels.kt` |
| Màn lái xe | Khung xe + khoảng cách + TTC trên camera, hình thang vùng làn, ô "Xe trước … m / TTC … s / Đã đếm … xe", cảnh báo giọng nói + rung | `screen/driving/DrivingScreen.kt`, `DrivingHud.kt`, `widget/DetectionOverlay.kt`, `widget/CameraPreview.kt` |
| Cảnh báo | `COLLISION` (DANGER < 2.0 s, ATTENTION < 3 s; từ 2026-11-24 TTC tính tới mũi xe, trước đó DANGER < 1.5 s tính tới camera), `DISTANCE` (ATTENTION khi gần hơn v × 2 s, chỉ khi ≥ 10 km/h), gửi `POST /trips/{id}/warnings` | `collision/CollisionWarnings.kt` |
| Hiệu chỉnh | Cài đặt → Hiệu chỉnh khoảng cách: đặt xe ở khoảng cách đã đo, app tính và lưu tiêu cự `f`; nhập thêm chiều cao xe mẫu và chiều cao camera thì lưu luôn đường chân trời để đo chiều cao từng đối tượng | `screen/calibration/CalibrationScreen.kt`, `collision/CalibrationMeasurement.kt` |
| Hiển thị | Số xe theo loại ở màn Tổng kết, Chi tiết hành trình; thẻ "Thống kê" ở màn Lịch sử | `screen/summary/`, `screen/history/`, `network/StatsApiModels.kt` |
| Backend | Lưu số xe khi kết thúc hành trình, trả `vehicle_counts`, thêm `GET /stats/vehicles` | `backend/app/models.py`, `schemas.py`, `main.py`, `backend/sql/003_trip_vehicle_counts.sql` |
| Tài liệu | Viết lại theo phương pháp mới | `README.md`, `.claude/project-context.md`, `.claude/workflow.md`, `docs/ai-output-interface.md`, `docs/demo-scenarios.md`, `docs/test-checklist.md` |

### Thay đổi API backend

| Endpoint | Thay đổi |
| --- | --- |
| `PATCH /trips/{id}/end` | Nhận thêm `vehicle_counts: {"motorcycle", "car", "truck", "bus", "bicycle"}` (số nguyên ≥ 0). Không gửi thì để NULL, app cũ vẫn chạy |
| `GET /trips`, `GET /trips/{id}` | Trả thêm `vehicle_counts` (`null` nếu hành trình không đếm, khác với 0 xe) |
| `GET /stats/vehicles` (mới) | `{"counted_trips": int, "totals": {"motorcycle", "car", "truck", "bus", "bicycle"}}`, cùng cách xác thực như `/stats/warnings` |
| `POST /trips/{id}/warnings` | Không đổi schema. Có thêm 2 loại `warning_type`: `COLLISION`, `DISTANCE` |

Bảng `trips` thêm 5 cột `INTEGER NULL`: `motorcycle_count`, `car_count`, `truck_count`, `bus_count`, `bicycle_count`. Backend không cần thêm thư viện mới.

## Đã kiểm chứng

- 83/83 unit test JVM qua: 60 cho `collision/` (16 thêm 2026-11-12 cho chiều cao đo theo track), 4 cho màn lịch sử, 19 cũ. Thử đảo dấu tốc độ tiếp cận thì 4 test đỏ; thử bỏ bước đổi tỉ lệ chuỗi khoảng cách khi `H` đổi thì 3 test đỏ (em bé đứng yên bị báo va chạm giả ở khung 5), nên test bắt được lỗi thật.
- `gradlew :app:assembleDebug` build được, APK có cả hai model.
- Model đọc đúng shape và kiểu dữ liệu như trên.
- Backend: import được, các schema và route `/stats/vehicles` kiểm bằng script, không chạm DB.

## Chưa kiểm chứng

- Chưa chạy app trên điện thoại: khung xe, khoảng cách, FPS khi chạy 2 model, giao diện mới.
- Migration 003 chưa chạy trên DB nào; câu SQL của `/stats/vehicles` và việc ghi 5 cột chưa chạy trên PostgreSQL thật.
- Chưa đo sai số khoảng cách. Mọi ngưỡng và bảng chiều cao `H` là giá trị khởi đầu, chưa hiệu chỉnh.

## Việc cần làm

### 1. Người giữ backend (để app kết nối được)

1. Lấy code mới: `git fetch origin`, rồi `git switch feat/collision-warning` (hoặc `git pull` trên `main` sau khi PR được merge).
2. Chạy migration trong thư mục `backend/`, với môi trường ảo và file `.env` đang dùng:
   ```powershell
   cd backend
   .venv\Scripts\activate
   python -m app.migrate
   ```
   Migration chạy lại nhiều lần không sao (dùng `IF NOT EXISTS`). Sau khi gỡ đếm xe, bước này chỉ cần nếu DB còn thiếu migration 001/002.
3. Khởi động lại backend: đóng cửa sổ backend cũ rồi chạy `.\run-public.ps1` ở thư mục repo.
4. Kiểm tra:
   - `GET https://<domain>/health` trả 200.
5. Gửi địa chỉ backend công khai (ví dụ `https://<domain>.ngrok-free.dev/`) cho người làm app.

### 2. Người làm app

1. Thêm vào `local.properties` (file này không commit): `api.baseUrl=https://<domain>/`, rồi build và cài lại app.
2. Gắn điện thoại giữa kính, vào **Cài đặt → Hiệu chỉnh khoảng cách**: đỗ một ô tô đứng yên cách 10–15 m (đo bằng thước), nhập khoảng cách, chiều cao thật của xe và chiều cao camera so với mặt đường, bấm **Hiệu chỉnh**.
3. Thử theo `docs/test-checklist.md` mục V1–V4 và ghi kết quả:
   - Khoảng cách ở 10, 20, 30 m so với thước.
   - TTC: một người đi chậm về phía camera (không thử bằng xe đang chạy).
   - Cảnh báo khoảng cách khi chạy ≥ 10 km/h.
   - Kết thúc 1 hành trình: hành trình có trong Lịch sử, thẻ "Thống kê" có số cảnh báo `COLLISION`/`DISTANCE`.
4. Xem log hiệu năng trong Logcat (tag `VehicleAnalyzer` và `SignLightAnalyzer`, in mỗi 5 giây).

### 3. Sau khi thử

- Chỉnh ngưỡng (vùng làn, TTC, 10 km/h) theo kết quả thật, ghi lại lý do.
- Đo sai số khoảng cách theo `.claude/workflow.md` mục C trước khi đưa số vào báo cáo.

## Giới hạn đã biết

- Vùng làn trước mặt là hình thang cố định, giả định điện thoại gắn giữa kính; chưa có lane detection.
- Hộp chạm mép trên/dưới ảnh thì không đo khoảng cách, nên xe quá gần sẽ không có số.
- Xe mất dấu hơn 1 giây rồi xuất hiện lại nhận track ID mới (lịch sử khoảng cách và TTC bắt đầu lại).
- Cảnh báo khoảng cách cần GPS ≥ 10 km/h (thử trong nhà sẽ không kích hoạt); TTC không phụ thuộc GPS.
- Chưa hiệu chỉnh vị trí camera (hoặc track chưa đủ 5 mẫu đo) thì `H` dùng giá trị trung bình theo lớp: ô tô 1.5 m, xe máy 1.6 m, xe tải 3.0 m, xe buýt 3.2 m, xe đạp 1.6 m, người 1.65 m. Xe thật khác `H` bao nhiêu phần trăm thì khoảng cách lệch bấy nhiêu.
- `H` đo theo track giả định mặt đường phẳng; nhạy với góc nghiêng của xe và với đường chân trời hiệu chỉnh sai; người đứng trên vỉa hè bị báo xa hơn (xem `.claude/workflow.md` mục B).

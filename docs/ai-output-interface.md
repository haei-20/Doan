# Chuẩn giao tiếp đầu ra AI (timeline #30)

Tài liệu thống nhất dữ liệu mà các model AI trả cho app mỗi khung hình, và dữ liệu cảnh báo app gửi lên backend. Mục 1 mô tả nhánh biển báo (đã triển khai và dùng trên thiết bị); mục 3 mô tả nhánh va chạm **đã cài trong mã** (`collision/`), nhưng **chưa chạy trên điện thoại, chưa đo sai số khoảng cách thật, migration 003 chưa chạy** (file model `vehicle_yolo11n.tflite` đã có trong repo). Mọi ngưỡng ở mục 2 và 3 là giá trị khởi đầu, chưa hiệu chỉnh. <!-- updated 261110 -->

## 1. Nhánh biển báo / đèn giao thông — Đã triển khai

### 1.1. Model

| Mục | Giá trị |
| --- | --- |
| File | `app/src/main/assets/sign_light_v3.tflite` (YOLO11n, xuất từ `D:\trainAI3\release_model_v3`, sha256 `c403d0cf…7600ba`) |
| Lớp | 64 lớp theo `app/src/main/assets/labels.txt`: id 0–51 biển báo giữ như v1, 52–54 `light_green`, `light_red`, `light_yellow`, 55–62 `DP.127`, `DP.135`, `P.127*30/70/90/100/110/120` (từ v2), 63 `sign_other` (biển không thuộc danh sách, từ v3) |
| Input | `[1, 3, 640, 640]` float32, RGB chia 255, NCHW, letterbox nền xám 114 |
| Output | `[1, 68, 8400]`: hàng 0–3 là `cx, cy, w, h` chuẩn hoá 0..1 theo ảnh 640; hàng 4–67 là điểm từng lớp (đã qua sigmoid) |
| Hậu xử lý | Lấy lớp điểm cao nhất, bỏ nếu `< 0.4`; nếu lớp cao nhất là `sign_other` thì bỏ cả box (không lấy lớp thứ hai); NMS theo từng lớp với IoU `0.5`, tối đa 50 box |
| Runtime | LiteRT `com.google.ai.edge.litert:litert:1.4.0`, CPU 4 luồng |
| Mã | `detection/SignLightDetector.kt` |

### 1.2. Kết quả mỗi khung hình — `DetectionResult`

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `detections` | `List<Detection>` | Các đối tượng sau NMS, sắp theo confidence giảm dần |
| `frameWidth`, `frameHeight` | `Int` | Kích thước khung hình đã xoay đúng chiều và cắt theo vùng preview |
| `inferenceTimeMs` | `Long` | Thời gian tiền xử lý + suy luận + hậu xử lý |

`Detection`:

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `classId` | `Int` | Chỉ số dòng trong `labels.txt` |
| `label` | `String` | Ví dụ `P.127*50`, `W.224`, `light_red` |
| `confidence` | `Float` | 0..1 |
| `box` | `RectF` | `left, top, right, bottom` chuẩn hoá 0..1 theo khung hình (không phải ảnh 640) |

### 1.3. Trạng thái sau khi làm mượt — `TrafficSceneState`

Tạo bởi `detection/TrafficSceneTracker.kt`; mỗi nhãn biển được theo dõi riêng và chỉ xác nhận khi xuất hiện **2 khung hình liên tiếp**, nên một cột có nhiều biển vẫn xác nhận được tất cả.

| Trường | Ý nghĩa | Thời gian giữ |
| --- | --- | --- |
| `currentSigns` | Danh sách biển báo đã xác nhận (không tính đèn), xếp theo ưu tiên `TrafficSignCatalog.priority`: giới hạn tốc độ, cấm (P), nguy hiểm (W), hiệu lệnh (R), chỉ dẫn/phụ (I, S); HUD hiện tối đa 3 thẻ | Mỗi biển 3 giây sau lần thấy cuối |
| `lightColor` | `RED` / `YELLOW` / `GREEN`, lấy đèn có box lớn nhất | 1,5 giây |
| `speedLimitKmh` | Giới hạn từ biển `P.127*xx` gần nhất; chỉ dùng cho cảnh báo `OVER_SPEED` và tô đỏ ô tốc độ, không ghim biển cố định trên HUD (biển tốc độ hiện thẻ như biển khác) | Tới khi gặp biển giới hạn khác, gặp `DP.127`/`DP.135`, xe đi thêm quá 2 km (GPS) kể từ lúc thấy biển, hoặc kết thúc hành trình |
| `newSigns` | Các biển vừa được xác nhận ở khung hình này, cùng thứ tự ưu tiên; giọng nói đọc nối tiếp (`QUEUE_ADD`), cảnh báo `DANGER` ngắt ngang (`QUEUE_FLUSH`) | 1 khung hình |

### 1.4. Quy ước nhãn

- `P.127*NN` → giới hạn tốc độ `NN` km/h.
- `DP.127` (hết hạn chế tốc độ tối đa), `DP.135` (hết tất cả các lệnh cấm) → bỏ giới hạn tốc độ đang áp dụng; nếu cùng lúc thấy biển giới hạn mới thì áp dụng biển mới.
- Phần sau `*` là chú thích phụ của bộ dữ liệu (ví dụ `P.106a*Xe tải`); mã biển là phần trước `*`.
- `light_*` là đèn giao thông. Đây là **trạng thái đèn**, không phải sự kiện vượt đèn đỏ.

## 2. Sự kiện cảnh báo gửi backend — Đã triển khai

`POST /trips/{trip_id}/warnings`, gửi qua `network/WarningSender.kt`; khi lỗi mạng thì lưu Room và đồng bộ lại bằng WorkManager.

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| `warning_type` | Có | Xem bảng dưới |
| `severity` | Có | `ATTENTION` hoặc `DANGER` |
| `message` | Không | Câu đã đọc cho người lái |
| `speed_kmh`, `latitude`, `longitude` | Không | Từ GPS tại thời điểm cảnh báo |
| `confidence` | Không | Confidence của detection liên quan, nếu có |
| `details` | Không | JSON tuỳ loại |
| `occurred_at` | Không | ISO 8601; app luôn gửi thời điểm thật lúc phát cảnh báo |

| `warning_type` | Trạng thái | Điều kiện hiện tại trong app | `severity` | `details` |
| --- | --- | --- | --- | --- |
| `RED_LIGHT` | Đã có | `lightColor == RED` và tốc độ GPS `>= 15` km/h; cooldown 8 s | `DANGER` | `{"light_color": "red"}` |
| `OVER_SPEED` | Đã có | Tốc độ GPS `> speedLimitKmh + 5`; cooldown 15 s, tính riêng cho từng mức giới hạn | `ATTENTION` | `{"speed_limit_kmh", "speed_kmh"}` |
| `COLLISION` | Đã cài, chưa test trên thiết bị | Đối tượng trong vùng làn trước mặt (kể cả người), TTC nhỏ nhất `< 3 s` ATTENTION (cooldown 6 s), `< 1.5 s` DANGER (cooldown 4 s); không phụ thuộc tốc độ GPS | `ATTENTION` hoặc `DANGER` | `{"track_id", "class", "distance_m", "ttc_s", "closing_speed_mps", "focal_calibrated"}` |
| `DISTANCE` | Đã cài, chưa test trên thiết bị | Tốc độ GPS `>= 10` km/h và xe phía trước gần hơn `v × 2 s`; cooldown 10 s; chỉ khi không có `COLLISION` cùng lúc | `ATTENTION` | `{"track_id", "class", "distance_m", "safe_distance_m", "speed_kmh", "focal_calibrated"}` |

Với `COLLISION`/`DISTANCE`, `confidence` là confidence của đối tượng liên quan; `class` là khóa lớp (`person`, `bicycle`, `car`, `motorcycle`, `bus`, `truck` theo `VehicleClass`); `focal_calibrated = false` nghĩa là khoảng cách tính bằng tiêu cự mặc định chưa hiệu chỉnh.

Các ngưỡng 15 km/h, 5 km/h, 2 km, 10 km/h, 2 s, 1.5 s, 3 s và các cooldown là giá trị khởi đầu, **chưa hiệu chỉnh** trên dữ liệu kiểm thử.

Thống kê: `GET /trips/{trip_id}` trả thêm `warnings_by_type`; `GET /stats/warnings` trả số cảnh báo theo loại trên toàn bộ hành trình.

### Số xe theo hành trình (`vehicle_counts`)

- `PATCH /trips/{trip_id}/end` nhận `vehicle_counts: {motorcycle, car, truck, bus, bicycle}` (mỗi giá trị `>= 0`). Bỏ trống = `NULL` (không đếm, khác 0 xe); app không gửi khi thiếu model xe.
- Bảng `trips` có 5 cột INTEGER NULL `motorcycle_count`, `car_count`, `truck_count`, `bus_count`, `bicycle_count` (migration `backend/sql/003_trip_vehicle_counts.sql`, `python -m app.migrate`, **chưa chạy**).
- `GET /trips` và `GET /trips/{trip_id}` trả `vehicle_counts` (`null` nếu không đếm).
- `GET /stats/vehicles` → `{"counted_trips": <số hành trình có đếm>, "totals": {motorcycle, car, truck, bus, bicycle}}`.
- Không đếm người đi bộ. Mỗi track ID đếm một lần khi được xác nhận; xe mất dấu > 1 s rồi xuất hiện lại bị đếm thêm.

## 3. Nhánh va chạm — Đã cài trong mã, chưa kiểm chứng trên thiết bị

Mã: `collision/` (logic thuần Kotlin, chạy được trong unit test JVM), `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`. Model `app/src/main/assets/vehicle_yolo11n.tflite` (YOLO11n COCO, Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32) đã có trong repo; thiếu model thì nhánh này tắt và nhánh biển báo vẫn chạy. Tất cả ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh. Quy ước số liệu và công thức: `.claude/project-context.md`, `README.md`.

### 3.1. Đầu vào mỗi khung hình — `VehicleFrame`

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `detections` | `List<VehicleDetection>` | Mỗi phần tử: `vehicleClass`, `confidence`, `box` |
| `frameWidth`, `frameHeight` | `Int` | Kích thước khung hình đưa vào model (pixel) |
| `sourceLongSidePx` | `Int` | Cạnh dài ảnh camera trước khi cắt theo vùng preview; dùng cho tiêu cự mặc định |
| `timestampMs` | `Long` | Timestamp cảm biến camera, không dùng FPS danh nghĩa |
| `inferenceTimeMs` | `Long` | |

`box` là `NormBox(left, top, right, bottom)` chuẩn hóa 0..1 theo khung hình, cùng quy ước `Detection.box` ở mục 1.2. `vehicleClass` là `VehicleClass`: `PERSON` (COCO 0), `BICYCLE` (1), `CAR` (2), `MOTORCYCLE` (3), `BUS` (5), `TRUCK` (7).

### 3.2. Trạng thái sau xử lý — `CollisionSceneState`

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `objects` | `List<TrackedObject>` | Các track đã xác nhận đang thấy ở khung hình này |
| `leadVehicle` | `TrackedObject?` | Phương tiện (không tính người) gần nhất trong vùng làn trước mặt có khoảng cách |
| `collisionRisk` | `CollisionRisk?` | `null` khi không có nguy cơ TTC |
| `distanceRisk` | `DistanceRisk?` | `null` khi không vi phạm quy tắc 2 giây |
| `focal` | `FocalLength?` | `pixels` và `calibrated` (false = tiêu cự mặc định, chưa hiệu chỉnh) |
| `frameTimestampMs` | `Long` | |
| `vehicleCounts` | `Map<VehicleClass, Int>` | Số xe đã đếm trong hành trình, đủ 5 lớp (kể cả 0) |

`TrackedObject`:

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `trackId` | `Int` | Tăng dần, không dùng lại |
| `vehicleClass` | `VehicleClass` | Lớp có tổng confidence cao nhất qua các lần thấy |
| `confidence` | `Float` | 0..1 |
| `box` | `NormBox` | |
| `inFrontZone` | `Boolean` | Trong vùng làn trước mặt cố định (`FrontZone`) |
| `motion` | `MotionState` | Xem dưới |

`MotionState`:

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `distanceMeters` | `Double?` | Khoảng cách đã làm mượt (EMA); `null` khi chưa đo được |
| `closingSpeedMps` | `Double?` | Tốc độ tiếp cận (m/s), dương khi đang lại gần |
| `ttcSeconds` | `Double?` | Chỉ có khi `ttcStatus == VALID`; không dùng 0 hay Infinity |
| `ttcStatus` | `TtcStatus` | `VALID` / `NOT_APPROACHING` / `INSUFFICIENT_HISTORY` / `NO_DISTANCE` |

`CollisionRisk(target, ttcSeconds, severity)` và `DistanceRisk(target, distanceMeters, safeDistanceMeters)` mang theo `TrackedObject` gây ra cảnh báo. Mỗi khung hình tối đa một cảnh báo nhánh va chạm, `COLLISION` ưu tiên trước `DISTANCE`.

### 3.3. Không có trong hợp đồng

- Không có `risk_level` bốn mức: chỉ `ATTENTION`/`DANGER` qua `WarningSeverity`; kế hoạch bốn mức không được chọn.
- Không có `LOST` trong `TtcStatus` (track mất thì bị xoá sau 1000 ms).
- Không có depth từ model: khoảng cách tính từ chiều cao hộp (`d = f × H / h`), không phải đầu ra của detector.
- Lưu ý: khoảng cách chỉ đo được khi hộp không chạm mép trên/dưới, cao `>= 8` px và `d <= 150` m.

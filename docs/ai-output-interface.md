# Chuẩn giao tiếp đầu ra AI (timeline #30)

Dữ liệu các model AI trả cho app mỗi khung hình, và dữ liệu cảnh báo app gửi lên backend, theo mã hiện có. Nhánh va chạm (mục 3) chưa chạy trên điện thoại thật và chưa đo sai số khoảng cách; mọi ngưỡng ở mục 2 và 3 là giá trị khởi đầu, chưa hiệu chỉnh.

## 1. Nhánh biển báo / đèn giao thông

### 1.1. Model

| Mục | Giá trị |
| --- | --- |
| File | `app/src/main/assets/sign_light_v3.tflite` (YOLO11n, xuất từ `D:\trainAI3\release_model_v3`, sha256 `c403d0cf…7600ba`) |
| Lớp | 64 lớp theo `app/src/main/assets/labels.txt`: id 0–51 biển báo, 52–54 `light_green`, `light_red`, `light_yellow`, 55–62 `DP.127`, `DP.135`, `P.127*30/70/90/100/110/120`, 63 `sign_other` (biển không thuộc danh sách, app bỏ qua) |
| Input | `[1, 3, 640, 640]` float32, RGB chia 255, NCHW, letterbox nền xám 114 |
| Output | `[1, 68, 8400]`: hàng 0–3 là `cx, cy, w, h` chuẩn hoá 0..1 theo ảnh 640; hàng 4–67 là điểm từng lớp (đã qua sigmoid) |
| Hậu xử lý | Lấy lớp điểm cao nhất, bỏ nếu `< 0.25`; nếu lớp cao nhất là `sign_other` thì bỏ cả box (không lấy lớp thứ hai); NMS theo từng lớp với IoU `0.5`, tối đa 50 box |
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
| `currentSigns` | Danh sách biển báo đã xác nhận (không tính đèn), xếp theo ưu tiên `TrafficSignCatalog.priority`: giới hạn tốc độ, cấm (P), nguy hiểm (W), hiệu lệnh (R), chỉ dẫn/phụ (I, S); HUD hiện tối đa 3 thẻ ở hàng dưới, kể cả biển giới hạn tốc độ | Mỗi biển 3 giây sau lần thấy cuối, kể cả biển giới hạn tốc độ; thẻ giới hạn tốc độ đang giữ bị bỏ ngay khi xác nhận biển giới hạn khác hoặc `DP.127`/`DP.135` |
| `lightColor` | `RED` / `YELLOW` / `GREEN`, lấy đèn có box lớn nhất | 1,5 giây |
| `newSigns` | Các biển vừa được xác nhận ở khung hình này, cùng thứ tự ưu tiên; giọng nói đọc nối tiếp (`QUEUE_ADD`), cảnh báo `DANGER` ngắt ngang (`QUEUE_FLUSH`) | 1 khung hình |
| `newLightColor` | Màu đèn vừa đổi ở khung hình này (thấy đèn mới hoặc đèn chuyển màu); `null` khi màu không đổi hoặc không thấy đèn. Dùng để đọc màu đèn | 1 khung hình |

### 1.4. Quy ước nhãn

- `P.127*NN` → biển giới hạn tốc độ `NN` km/h (`TrafficSignCatalog.speedLimitKmh`); hiển thị thành thẻ (mã + tên) ở hàng dưới HUD như các biển khác và đọc tên.
- `DP.127` (hết hạn chế tốc độ tối đa), `DP.135` (hết tất cả các lệnh cấm) → chỉ hiển thị/đọc tên như biển khác.
- Phần sau `*` là chú thích phụ của bộ dữ liệu (ví dụ `P.106a*Xe tải`); mã biển là phần trước `*`.
- `light_*` là đèn giao thông; màu đèn hiển thị trên HUD.

## 2. Sự kiện cảnh báo gửi backend

`POST /trips/{trip_id}/warnings`, gửi qua `data/remote/WarningSender.kt`; khi lỗi mạng thì lưu Room và đồng bộ lại bằng WorkManager.

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| `warning_type` | Có | Xem bảng dưới |
| `severity` | Có | `ATTENTION` hoặc `DANGER` |
| `message` | Không | Câu đã đọc cho người lái |
| `speed_kmh` | Không | Từ GPS tại thời điểm cảnh báo |
| `details` | Không | JSON tuỳ loại |
| `occurred_at` | Không | ISO 8601; app luôn gửi thời điểm thật lúc phát cảnh báo |

| `warning_type` | Điều kiện trong app | `severity` | `details` |
| --- | --- | --- | --- |
| `COLLISION` | Đối tượng trong vùng làn trước mặt (kể cả người, trừ xe ngược chiều), TTC nhỏ nhất (tính tới mũi xe) `< 3 s` ATTENTION (cooldown 6 s), `< 2.0 s` DANGER (cooldown 4 s); không phụ thuộc tốc độ GPS | `ATTENTION` hoặc `DANGER` | `{"track_id", "class", "distance_m", "closing_speed_mps", "focal_calibrated", "focal_source", "bumper_offset_m", "center_x"}` |
| `DISTANCE` | Tốc độ GPS `>= 10` km/h và xe phía trước (tính tới mũi xe) gần hơn `v × 4 s`; cooldown 10 s; chỉ khi không có `COLLISION` cùng lúc | `ATTENTION` | `{"track_id", "class", "distance_m", "safe_distance_m", "speed_kmh", "focal_calibrated", "focal_source", "bumper_offset_m", "center_x"}` |

Với `COLLISION`/`DISTANCE`, `class` là khóa lớp (`person`, `bicycle`, `car`, `motorcycle`, `bus`, `truck` theo `VehicleClass`); `focal_source` là nguồn tiêu cự: `device` (tính từ thông số ống kính / cảm biến điện thoại báo, ưu tiên), `calibrated` (hiệu chỉnh bằng xe ở khoảng cách đã biết, chỉ dùng khi máy không báo thông số và chỉ khi đang chọn cách tính theo đường chân trời) hoặc `estimated` (ước lượng chung); `focal_calibrated = false` nghĩa là `focal_source = estimated`.

`distance_m` tính tới mũi xe mình (khoảng cách từ camera trừ `bumper_offset_m`, không âm). `bumper_offset_m` lấy từ hồ sơ xe đang chọn (`VehicleProfile.bumperOffsetMeters`), chưa chọn xe thì 2.0 m. `distance_m` không có khi đối tượng chưa đo được khoảng cách. `center_x` là tâm ngang của hộp (0 = mép trái khung hình), dùng đối chiếu bộ lọc xe ngược chiều. TTC không lưu vì suy ra được: `distance_m / closing_speed_mps`.

Các ngưỡng 10 km/h, 4 s, 2.0 s, 3 s, các cooldown và `bumper_offset_m` mặc định 2.0 m là giá trị khởi đầu, **chưa hiệu chỉnh** trên dữ liệu kiểm thử.

Thống kê: `GET /trips/{trip_id}` trả thêm `warnings_by_type`; `GET /stats/warnings` trả số cảnh báo theo loại trên toàn bộ hành trình (thêm `?vehicle_id=` để chỉ tính 1 xe; `GET /trips` cũng nhận tham số này). `POST /trips` nhận `started_at` và `vehicle_id` (bắt buộc, xe phải thuộc người dùng, không thì `404`); hành trình trả về kèm `vehicle_name` là tên hiện tại của xe. `PATCH /trips/{trip_id}/end` nhận `ended_at`, `distance_km`, `average_speed_kmh`, `max_speed_kmh`. App chỉ hiển thị các loại trong `ACTIVE_WARNING_TYPES` (`COLLISION`, `DISTANCE`, `data/remote/StatsApiModels.kt`).

### Hồ sơ xe

`GET /vehicles` trả các xe của tài khoản; `PUT /vehicles/{vehicle_id}` thêm hoặc ghi đè toàn bộ xe (mã xe do app tạo, trường trống = xoá giá trị cũ); `DELETE /vehicles/{vehicle_id}` xoá xe cùng hành trình và cảnh báo của xe. App: `data/remote/VehicleApiModels.kt`, `data/repository/VehicleSync.kt`.

| Trường | Bắt buộc | Ghi chú |
| --- | --- | --- |
| `name` | Có | 1–40 ký tự; trùng tên xe khác của cùng người thì `409` |
| `bumper_offset_m` | Có | Camera → mũi xe, 0–5 m |
| `camera_height_m`, `reference_height_m` | Không | Chiều cao camera, chiều cao xe mẫu (m) |
| `horizon_offset_px`, `horizon_landscape` | Không | Đường chân trời (pixel lệch khỏi tâm khung) và hướng khung lúc hiệu chỉnh |
| `calibrated_focal_px` | Không | Tiêu cự hiệu chỉnh, chỉ có khi máy không báo tiêu cự |
| `calibrated_device_id` | Không | Mã điện thoại đã hiệu chỉnh; điện thoại khác không dùng các số hiệu chỉnh này |

## 3. Nhánh va chạm

Mã: `collision/` (logic thuần Kotlin, chạy được trong unit test JVM), `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`. Model `app/src/main/assets/vehicle_yolo11n.tflite` (YOLO11n COCO, Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32); thiếu model thì nhánh này tắt và nhánh biển báo vẫn chạy. Tất cả ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh. Quy ước số liệu và công thức: `README.md`.

### 3.1. Đầu vào mỗi khung hình — `VehicleFrame`

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `detections` | `List<VehicleDetection>` | Mỗi phần tử: `vehicleClass`, `confidence`, `box` |
| `frameWidth`, `frameHeight` | `Int` | Kích thước khung hình đưa vào model (pixel) |
| `sourceLongSidePx` | `Int` | Cạnh dài ảnh camera trước khi cắt theo vùng preview; dùng cho tiêu cự mặc định |
| `deviceFocalPx` | `Double?` | Tiêu cự (pixel) tính từ thông số máy báo; `null` = máy không báo |
| `timestampMs` | `Long` | Timestamp cảm biến camera, không dùng FPS danh nghĩa |
| `inferenceTimeMs` | `Long` | |
| `stageTimes` | `StageTimes` | Thời gian từng bước (chuẩn bị ảnh, model, lọc kết quả), phục vụ log hiệu năng |

`box` là `NormBox(left, top, right, bottom)` chuẩn hóa 0..1 theo khung hình, cùng quy ước `Detection.box` ở mục 1.2. `vehicleClass` là `VehicleClass`: `PERSON` (COCO 0), `BICYCLE` (1), `CAR` (2), `MOTORCYCLE` (3), `BUS` (5), `TRUCK` (7).

### 3.2. Trạng thái sau xử lý — `CollisionSceneState`

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `objects` | `List<TrackedObject>` | Các track đã xác nhận đang thấy ở khung hình này |
| `leadVehicle` | `TrackedObject?` | Phương tiện cùng chiều (không tính người, không tính xe ngược chiều) gần nhất trong vùng làn trước mặt có khoảng cách |
| `collisionRisk` | `CollisionRisk?` | `null` khi không có nguy cơ TTC |
| `distanceRisk` | `DistanceRisk?` | `null` khi không vi phạm quy tắc 4 giây |
| `focal` | `FocalLength?` | `pixels`, `source` (`DEVICE` / `CALIBRATED` / `ESTIMATED`) và `calibrated` (false = `ESTIMATED`) |
| `frameTimestampMs` | `Long` | |
| `frontZone` | `FrontZone` | Vùng làn đã dùng ở khung hình này (đã dời theo đường chân trời đã hiệu chỉnh nếu có) |
| `geometryApplied` | `Boolean` | Đã dùng hiệu chỉnh vị trí camera (`CameraGeometry`) ở khung hình này |
| `bumperOffsetMeters` | `Double` | Khoảng cách camera → mũi xe đã trừ; khoảng cách và TTC trong `objects` tính tới mũi xe. 0 = tính từ camera |

`TrackedObject`:

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `trackId` | `Int` | Tăng dần, không dùng lại |
| `vehicleClass` | `VehicleClass` | Lớp có tổng confidence cao nhất qua các lần thấy |
| `confidence` | `Float` | 0..1 |
| `box` | `NormBox` | |
| `inFrontZone` | `Boolean` | Trong vùng làn trước mặt cố định (`FrontZone`) |
| `motion` | `MotionState` | Xem dưới |
| `height` | `ObjectHeight` | Chiều cao `H` đã dùng để tính khoảng cách (`meters`) và nguồn của nó (`source`: `CLASS_DEFAULT` = trung bình theo lớp, `MEASURED` = đo riêng cho track, chỉ khi chọn cách đường chân trời và xe đã hiệu chỉnh) |
| `oncoming` | `Boolean` | Xe ngược chiều (`CollisionRiskEvaluator.isOncoming`); không được chọn làm xe phía trước và không gây cảnh báo |

`MotionState`:

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `distanceMeters` | `Double?` | Khoảng cách đã làm mượt (EMA); `null` khi chưa đo được |
| `closingSpeedMps` | `Double?` | Tốc độ tiếp cận (m/s), dương khi đang lại gần |
| `ttcSeconds` | `Double?` | Chỉ có khi `ttcStatus == VALID`; không dùng 0 hay Infinity |
| `ttcStatus` | `TtcStatus` | `VALID` / `NOT_APPROACHING` / `INSUFFICIENT_HISTORY` / `NO_DISTANCE` |

`CollisionRisk(target, ttcSeconds, severity)` và `DistanceRisk(target, distanceMeters, safeDistanceMeters)` mang theo `TrackedObject` gây ra cảnh báo. Mỗi khung hình tối đa một cảnh báo nhánh va chạm, `COLLISION` ưu tiên trước `DISTANCE`.

### 3.3. Lưu ý

- Mức cảnh báo chỉ có `ATTENTION`/`DANGER` (`WarningSeverity`).
- Track mất dấu quá 1000 ms bị xoá; xuất hiện lại thì nhận ID mới, lịch sử khoảng cách và TTC bắt đầu lại.
- Khoảng cách tính từ chiều cao hộp (`d = f × H / h`), không phải đầu ra của detector; `H` là trung bình theo lớp (cách mặc định `CLASS_AVERAGE`) hoặc đo riêng theo track khi chọn `HORIZON` và xe đã hiệu chỉnh; chỉ đo được khi hộp không chạm mép trên/dưới, cao `>= 8` px và `d <= 150` m.

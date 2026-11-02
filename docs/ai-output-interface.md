# Chuẩn giao tiếp đầu ra AI (timeline #30)

Tài liệu thống nhất dữ liệu mà các model AI trả cho app mỗi khung hình, và dữ liệu cảnh báo app gửi lên backend. Mục **Đã triển khai** mô tả đúng mã hiện có; mục **Dự kiến** là thiết kế cho nhánh va chạm, chưa có trong mã.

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
| `COLLISION` | Dự kiến | Theo TTC và vùng nguy cơ (mục 3) | theo mức | `{"track_id", "class", "depth_m", "ttc_s"}` |
| `DISTANCE` | Dự kiến | Khoảng cách nhỏ hơn khoảng cách an toàn | theo mức | `{"track_id", "depth_m"}` |

Các ngưỡng 15 km/h, 5 km/h, 2 km và cooldown là giá trị khởi đầu, **chưa hiệu chỉnh** trên dữ liệu kiểm thử.

Thống kê: `GET /trips/{trip_id}` trả thêm `warnings_by_type`; `GET /stats/warnings` trả số cảnh báo theo loại trên toàn bộ hành trình.

## 3. Nhánh va chạm — Dự kiến (chưa có trong mã)

Theo README và `.claude/workflow.md`. Mỗi detection/track nên có:

| Trường | Kiểu | Ghi chú |
| --- | --- | --- |
| `frame_id`, `timestamp_ms` | số | Dùng timestamp thật của khung hình, không dùng FPS danh nghĩa |
| `class_id` | `0 Car`, `1 Rider`, `2 Pedestrian` | Theo bảng ID mục tiêu |
| `confidence` | 0..1 | |
| `box` | xyxy chuẩn hoá theo khung hình | Cùng quy ước mục 1.2 |
| `depth_m` | mét | `Z_camera` từ YOLO11-dist; kiểm tra đầu ra TFLite đã nhân `max_dist` hay chưa, tránh nhân hai lần |
| `track_id` | số nguyên | Từ ByteTrack/DeepSORT |
| `ttc_s` | số hoặc `null` | `null` khi không tiếp cận hoặc chưa đủ lịch sử; không dùng 0 hay Infinity |
| `ttc_status` | `VALID` / `NOT_APPROACHING` / `INSUFFICIENT_HISTORY` / `LOST` | |
| `risk_level` | `SAFE` / `ATTENTION` / `WARNING` / `DANGER` | Bốn mức thiết kế; app hiện chỉ có `ATTENTION`, `DANGER` |

Khi có model, nên thêm một lớp riêng (ví dụ `detection/CollisionDetector.kt`) trả về cấu trúc trên, để HUD và logic cảnh báo không phụ thuộc chi tiết model.

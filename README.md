# Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình

Đồ án xây dựng hệ thống hỗ trợ lái xe từ một camera RGB phía trước: phát hiện phương tiện/người đi bộ, ước lượng khoảng cách bằng mô hình camera lỗ kim, theo dõi vật thể, cảnh báo khoảng cách an toàn và Time-To-Collision (TTC), đếm phương tiện theo hành trình. Nhánh nhận diện biển báo Việt Nam và đèn giao thông hoạt động song song.

## Trạng thái và phạm vi

Repository hiện gồm:

- **Ứng dụng Android** (Kotlin, Jetpack Compose, CameraX): các màn hình home, driving, summary, history, trip detail và settings; camera preview; GPS và tốc độ thời gian thực trên HUD; cảnh báo bằng giọng nói tiếng Việt và rung với hai mức `ATTENTION`, `DANGER`; đồng bộ bắt đầu/kết thúc hành trình và lịch sử với backend; hàng đợi cảnh báo offline (Room + WorkManager).
- **Backend** `backend/` (FastAPI, SQLAlchemy, PostgreSQL): API `/health`, quản lý hành trình (`/trips`, `/trips/{trip_id}`, `/trips/{trip_id}/end`), sự kiện cảnh báo (`/trips/{trip_id}/warnings`), thống kê (`/stats/warnings`, `/stats/vehicles`); hai bảng `trips`, `warning_events`.
- **Notebook** nghiên cứu nhận diện biển báo, và `kaggle/` (notebook fine-tune YOLO11-dist, **đã bỏ, chỉ giữ làm lịch sử**, xem mục cuối).

**Nhánh biển báo/đèn giao thông (đã tích hợp):** model YOLO11n `sign_light_v3.tflite` (64 lớp, gồm `DP.127`/`DP.135`; lớp `sign_other` bị bỏ qua) chạy bằng LiteRT trên khung hình CameraX, vẽ bbox, hiển thị biển đang thấy và trạng thái đèn trên HUD; cảnh báo `RED_LIGHT` (thấy đèn đỏ khi xe còn chạy ≥ 15 km/h, đây là trạng thái đèn, chưa phải phát hiện sự kiện vượt đèn đỏ) và `OVER_SPEED` (vượt biển P.127 quá 5 km/h). Mã nằm trong `app/src/main/java/.../detection/`.

**Nhánh va chạm (đã cài trong mã, chưa kiểm chứng trên thiết bị):** thay cho phương án YOLO11-dist/PHENIKAA đã bỏ, nhánh này dùng YOLO11n COCO + tracking IoU + khoảng cách lỗ kim + cảnh báo khoảng cách 2 giây + cảnh báo TTC + đếm xe. Logic thuần Kotlin nằm trong `app/src/main/java/.../collision/`, detector ở `detection/VehicleDetector.kt` và `detection/VehicleAnalyzer.kt`.

Tình trạng kiểm chứng (2026-11-10):

| Hạng mục | Trạng thái |
| --- | --- |
| Unit test JVM: 83 test (60 cho `collision/`, trong đó 16 cho chiều cao đo theo track; 4 cho màn lịch sử; 19 cũ) | Đã qua (`gradlew :app:testDebugUnitTest`) |
| Chạy trên điện thoại thật | **Chưa** |
| File model `vehicle_yolo11n.tflite` | Đã có trong repo: Ultralytics 8.4.208, xuất LiteRT trên Kaggle 2026-11-10, input `[1,3,640,640]` và output `[1,84,8400]` float32, sha256 `5d5e7f57…bca066e8`. APK debug build được kèm model |
| Sai số khoảng cách so với đo thật | **Chưa đo** |
| Migration `backend/sql/003_trip_vehicle_counts.sql` | **Chưa chạy** |
| Mọi ngưỡng trong mã | Giá trị khởi đầu, **chưa hiệu chỉnh** |

## Pipeline va chạm (7 bước)

```text
Camera hành trình phía trước (mỗi khung hình đưa cho cả hai model)
        ├── 1. YOLO11n COCO (6 lớp)
        │       ↓
        │   2. Tracking IoU (ID, xác nhận sau 3 lần thấy)
        │       ↓
        │   3. Khoảng cách d = f × H / h (f hiệu chỉnh 1 lần), làm mượt EMA
        │       ├── 4. Cảnh báo khoảng cách: d < v × 2 s (v từ GPS)
        │       ├── 5. Tốc độ tiếp cận → TTC → cảnh báo va chạm
        │       └── 6. Đếm xe theo hành trình
        │               ↓
        │   7. Backend: cảnh báo COLLISION/DISTANCE, vehicle_counts, /stats/vehicles
        │
        └── Model biển báo/đèn → cảnh báo biển báo, đèn đỏ, quá tốc độ
```

1. **Phát hiện** (`detection/VehicleDetector.kt`): YOLO11n pretrained COCO của Ultralytics, giữ 6 lớp: person 0, bicycle 1, car 2, motorcycle 3, bus 5, truck 7. Tự nhận input NCHW hoặc NHWC (bắt buộc float32), output `[1,84,N]` hoặc `[1,N,84]`; ngưỡng confidence 0.4, NMS theo lớp IoU 0.5, thêm một lượt gộp box cùng nhóm (ô tô/tải/buýt hoặc đạp/máy) IoU > 0.7. Model xe chạy trên luồng riêng, bỏ khung nếu đang bận. Timestamp khung hình là timestamp cảm biến camera, không dùng FPS danh nghĩa. Thiếu model: app báo "Chưa có model phát hiện xe (vehicle_yolo11n.tflite), cảnh báo va chạm đang tắt"; nhánh biển báo vẫn chạy và không gửi số đếm (`vehicle_counts = null`).
2. **Tracking** (`collision/VehicleTracker.kt`): ghép tham lam theo IoU giảm dần, IoU ≥ 0.25, chỉ trong cùng nhóm lớp {người}, {xe đạp, xe máy}, {ô tô, xe buýt, xe tải}. Track ID tăng dần, không dùng lại; xác nhận sau 3 lần thấy; xoá khi mất > 1000 ms. Lớp của track là lớp có tổng confidence cao nhất qua các lần thấy.
3. **Khoảng cách** (`collision/DistanceEstimator.kt`, `DistanceHistory.kt`): `d = f × H / h`, trong đó `h` là chiều cao hộp (pixel) trên khung hình đưa vào model, `H` là chiều cao thực của đối tượng, `f` là tiêu cự pixel. Khi đã hiệu chỉnh vị trí camera, `H` đo riêng cho từng track từ hình học mặt đường (`collision/TrackHeightEstimator.kt`), nên trẻ em hay xe cao không bị đo lệch theo chiều cao trung bình; chưa hiệu chỉnh hoặc chưa đủ mẫu thì dùng `H` trung bình theo lớp (bảng trong `.claude/project-context.md`). Không đo khi hộp chạm mép trên/dưới, cao < 8 px hoặc d > 150 m. Làm mượt EMA α = 0.4 theo từng track; mẫu lệch > 50% so với giá trị mượt bị bỏ, lệch 3 lần liên tiếp thì bắt đầu lại chuỗi.
4. **Cảnh báo khoảng cách** (`collision/CollisionRiskEvaluator.kt`, `FrontZone.kt`): xe phía trước là phương tiện (không tính người) gần nhất trong vùng làn trước mặt (hình thang cố định, giả định điện thoại gắn giữa kính). `d_an_toàn = v × 2 s`, chỉ xét khi GPS ≥ 10 km/h. `d < d_an_toàn` → `DISTANCE`, `ATTENTION`, cooldown 10 s, chỉ khi không có cảnh báo va chạm cùng lúc.
5. **TTC**: tốc độ tiếp cận là độ dốc bình phương tối thiểu của khoảng cách theo timestamp trong cửa sổ 1.5 s (cần ≥ 4 mẫu và ≥ 0.5 s; mất mẫu > 0.7 s thì xoá lịch sử). `TTC = d_mượt / v`, chỉ khi v > 0.5 m/s. Xét mọi lớp trong vùng (kể cả người), lấy TTC nhỏ nhất: < 1.5 s → `COLLISION` `DANGER` (cooldown 4 s); < 3 s → `COLLISION` `ATTENTION` (cooldown 6 s). **Không phụ thuộc tốc độ GPS.** Tối đa 1 cảnh báo nhánh va chạm mỗi khung hình, va chạm ưu tiên trước khoảng cách.
6. **Đếm** (`collision/VehicleCounter.kt`): đếm khi track được xác nhận, mỗi ID một lần: xe máy, ô tô, xe tải, xe buýt, xe đạp (không đếm người). Giới hạn đã biết: xe mất dấu > 1 s rồi xuất hiện lại bị đếm thêm.
7. **Backend**: xem mục dưới.

Mọi ngưỡng ở trên (0.4, IoU 0.25, 3 lần thấy, 1 s, EMA 0.4, cửa sổ 1.5 s, 0.5 m/s, 1.5 s/3 s, 2 s, 10 km/h, vùng làn) và bảng `H` là **giá trị khởi đầu, chưa hiệu chỉnh** trên dữ liệu có nhãn.

### Lấy file model

File `app/src/main/assets/vehicle_yolo11n.tflite` đã có trong repo. Khi cần xuất lại, chạy trên Kaggle (hoặc máy có Python):

```python
!pip install ultralytics
from ultralytics import YOLO
YOLO("yolo11n.pt").export(format="tflite", imgsz=640)
```

Ultralytics từ 8.4.83 lưu thẳng `yolo11n.tflite` (bản cũ hơn: `yolo11n_saved_model/yolo11n_float32.tflite`); đổi tên thành `vehicle_yolo11n.tflite`, chép vào `app/src/main/assets/`, rồi build lại app. Phải là bản float32.

### Hiệu chỉnh tiêu cự

Chưa hiệu chỉnh thì app dùng `f = 0.75 × cạnh dài ảnh camera` (ước lượng cho camera ~26 mm quy đổi) và HUD ghi "chưa hiệu chỉnh"; sai số theo từng máy. Hiệu chỉnh một lần ở **Cài đặt → Hiệu chỉnh khoảng cách**: đặt một xe ở khoảng cách đã biết (2–50 m), nhập khoảng cách; app tự chọn xe phía trước (không có thì phương tiện có hộp cao nhất), lấy trung bình chiều cao hộp của track đó trong tối đa 10 khung gần nhất (ít nhất 3 khung, không khung nào chạm mép trên/dưới) và tính `f = d × h / H`, lưu vào `AppSettings.calibratedFocalPx`. Nhập thêm chiều cao thật của xe mẫu (để trống thì dùng `H` của lớp) và chiều cao camera so với mặt đường thì app hiệu chỉnh luôn đường chân trời (`AppSettings.cameraGeometry`) để đo `H` theo từng đối tượng. Quy trình chi tiết: `.claude/workflow.md`.

## Backend: trường và endpoint mới

Cần chạy migration trước khi dùng (**chưa chạy**): `python -m app.migrate` trong `backend/` (áp dụng `backend/sql/003_trip_vehicle_counts.sql`).

- `PATCH /trips/{id}/end` nhận thêm `vehicle_counts: {motorcycle, car, truck, bus, bicycle}` (mỗi giá trị ≥ 0). Bỏ trống = `NULL` (không đếm), khác với 0 xe.
- Bảng `trips` thêm 5 cột INTEGER NULL: `motorcycle_count`, `car_count`, `truck_count`, `bus_count`, `bicycle_count`.
- `GET /trips`, `GET /trips/{id}` trả `vehicle_counts` (null nếu không đếm).
- `GET /stats/vehicles` → `{counted_trips, totals{...}}`.
- `POST /trips/{id}/warnings` thêm `warning_type` `COLLISION` và `DISTANCE`; trường `details` xem `docs/ai-output-interface.md`.
- App hiển thị số xe ở màn Tổng kết, Chi tiết hành trình và thẻ "Thống kê" ở màn Lịch sử (dùng `/stats/warnings` + `/stats/vehicles`).

## Cấu trúc hiện có và hướng dẫn làm việc

```text
Doan/
├── app/                    # Ứng dụng Android (detection/, collision/, network/, screen/)
├── backend/                # API FastAPI + PostgreSQL; sql/ chứa migration
├── docs/                   # Chuẩn đầu ra AI, kịch bản demo, checklist kiểm thử
├── gradle/                 # Gradle wrapper và cấu hình phiên bản
├── kaggle/                 # Lịch sử: notebook fine-tune YOLO11-dist (đã bỏ)
├── *.ipynb                 # Notebook nghiên cứu
├── README.md               # Mô tả dự án
├── CLAUDE.md               # Điểm vào hướng dẫn trợ lý
└── .claude/
    ├── project-context.md  # Phạm vi, quy ước và mã tham chiếu
    └── workflow.md         # Quy trình xuất model, hiệu chỉnh và đánh giá
```

Mở repository trong Android Studio để làm việc với app. Backend đọc cấu hình kết nối PostgreSQL từ biến môi trường theo `backend/.env.example` (`APP_ENV`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`); không commit file `.env` thật.

### Địa chỉ backend và chạy thử ngoài đường (ngrok)

App đọc địa chỉ backend từ `local.properties` (không commit), dòng `api.baseUrl=...`; không khai báo thì dùng `http://10.0.2.2:8000/` (emulator). Đổi địa chỉ xong phải build và cài lại APK.

- Cùng Wi-Fi với máy tính: `api.baseUrl=http://<IP máy tính>:8000/`.
- Điện thoại dùng 4G ngoài đường: backend chạy trên máy tính ở nhà và được mở ra Internet qua ngrok.
  1. Cài ngrok (`winget install Ngrok.Ngrok`), lưu authtoken: `ngrok config add-authtoken <token>`.
  2. Lấy domain tĩnh miễn phí ở dashboard ngrok (mục Domains), đặt `api.baseUrl=https://<domain>/`, build và cài APK.
  3. Mỗi lần đi test chạy `.\run-public.ps1` ở thư mục repo: script bật PostgreSQL nếu đang tắt, bật backend ở cửa sổ riêng (cổng 8000) và mở ngrok tới domain trên. Kiểm tra bằng `https://<domain>/health`.

Máy tính phải bật (không ngủ) và giữ cả hai cửa sổ trong suốt lúc test. Mất kết nối thì cảnh báo vẫn được lưu offline và gửi lại sau, nhưng đăng nhập, bắt đầu và kết thúc hành trình sẽ lỗi.

## Phương án đã bỏ: YOLO11-dist + PHENIKAA

Phương án ban đầu là fine-tune [YOLO11-distance-estimation](https://github.com/daflh/yolo11-distance-estimation) trên dữ liệu PHENIKAA để dự đoán trực tiếp `Z_camera`. Người dùng quyết định thay hẳn bằng phương pháp ở trên. Tài liệu cũ không còn là kế hoạch và không được dùng để mô tả kết quả của đồ án; vật liệu còn lại chỉ để tham khảo:

- Notebook và script `kaggle/` (chuyển đổi PHENIKAA, fine-tune, adapter validation).
- Bản mã tham chiếu `D:\my_git\yolo11-distance-estimation` (ngoài repo).
- Số MAE 0.981 m / MRE 4.48% trên KITTI do tác giả YOLO11-dist công bố: không liên quan tới phương pháp hiện tại và không phải kết quả của nhóm.

## Nguồn tham khảo

- [Ultralytics YOLO11](https://docs.ultralytics.com/models/yolo11/): model phát hiện COCO pretrained dùng cho nhánh va chạm (không do nhóm huấn luyện).
- [YOLO11-distance-estimation](https://github.com/daflh/yolo11-distance-estimation) và [PHENIKAA devkit](https://github.com/phenikaa-dataset/phenikaa-devkit/tree/main/): chỉ còn là tài liệu lịch sử của phương án đã bỏ.

# Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình

Ứng dụng Android hỗ trợ lái xe từ camera sau của điện thoại gắn trên kính lái: phát hiện phương tiện và người đi bộ phía trước, ước lượng khoảng cách bằng mô hình camera lỗ kim, theo dõi đối tượng, cảnh báo khoảng cách an toàn và Time-To-Collision (TTC). Nhánh nhận diện biển báo Việt Nam và đèn giao thông chạy song song.

## Thành phần

- **Ứng dụng Android** (Kotlin, Jetpack Compose, CameraX, LiteRT): đăng nhập/đăng ký, Trang chủ (bắt đầu hành trình, hồ sơ xe, hành trình gần đây), màn lái xe (camera, HUD, cảnh báo), tổng kết, lịch sử, chi tiết hành trình, cài đặt, hiệu chỉnh khoảng cách. GPS và tốc độ thời gian thực; cảnh báo bằng giọng nói tiếng Việt và rung, hai mức `ATTENTION`, `DANGER`; hành trình và cảnh báo lưu trên máy khi mất mạng rồi tự gửi lại (Room, WorkManager).
- **Backend** `backend/` (FastAPI, SQLAlchemy, PostgreSQL): `/health`; tài khoản (`/auth/register`, `/auth/login`, `/auth/logout`, `/auth/me` xem/sửa/xoá, `/auth/change-password`, `/auth/forgot-password`, `/auth/reset-password`); hành trình (`/trips`, `/trips/{trip_id}`, `/trips/{trip_id}/end`); cảnh báo (`/trips/{trip_id}/warnings`); thống kê (`/stats/warnings`).

### Nhánh biển báo / đèn giao thông

Model YOLO11n `sign_light_v3.tflite` (64 lớp, gồm `DP.127`, `DP.135`; lớp `sign_other` bị bỏ qua) chạy bằng LiteRT trên khung hình CameraX (`detection/SignLightDetector.kt`, `SignLightAnalyzer.kt`). App vẽ khung quanh biển/đèn, hiển thị tối đa 3 biển đang thấy và màu đèn trên HUD, đọc tên biển mới bằng giọng nói. Chi tiết: `docs/ai-output-interface.md` mục 1.

### Nhánh va chạm

YOLO11n COCO + tracking IoU + khoảng cách lỗ kim + cảnh báo khoảng cách 2 giây + cảnh báo TTC. Logic thuần Kotlin nằm trong `app/src/main/java/.../collision/`, detector ở `detection/VehicleDetector.kt` và `detection/VehicleAnalyzer.kt`. Model YOLO11n là bản pretrained COCO của Ultralytics, nhóm không huấn luyện lại.

### Tình trạng kiểm chứng

| Hạng mục | Trạng thái |
| --- | --- |
| Unit test JVM (`app/src/test/`) | Chạy bằng `gradlew :app:testDebugUnitTest` |
| Build và cài bản debug lên máy ảo Pixel 8 (API 37) | Đã chạy, mở được app |
| Chạy trên điện thoại thật, camera thật ngoài đường | **Chưa** |
| Sai số khoảng cách so với đo thật | **Chưa đo** |
| Mọi ngưỡng trong mã | Giá trị khởi đầu, **chưa hiệu chỉnh** |

## Pipeline va chạm

```text
Khung hình camera phía trước
        ├── SignLightAnalyzer: model biển báo/đèn → HUD, đọc tên biển
        └── VehicleAnalyzer (luồng riêng, đang bận thì bỏ khung)
                1. YOLO11n COCO (6 lớp)
                2. Tracking IoU (xác nhận sau 3 lần thấy)
                3. Khoảng cách d = f × H / h, làm mượt EMA
                   ├── 4. Cảnh báo khoảng cách: d_mũi < v × 2 s (v từ GPS)
                   └── 5. Tốc độ tiếp cận → TTC → cảnh báo va chạm
                6. Cảnh báo COLLISION / DISTANCE → giọng nói, rung, backend
```

1. **Phát hiện** (`detection/VehicleDetector.kt`): giữ 6 lớp COCO: person 0, bicycle 1, car 2, motorcycle 3, bus 5, truck 7. Tự nhận input NCHW hoặc NHWC (bắt buộc float32), output `[1,84,N]` hoặc `[1,N,84]`; ngưỡng confidence 0.4, NMS theo lớp IoU 0.5, rồi gộp box cùng nhóm (ô tô/tải/buýt hoặc đạp/máy) có IoU > 0.7. Timestamp khung hình là timestamp cảm biến camera. Thiếu model thì app báo "Chưa có model phát hiện xe (vehicle_yolo11n.tflite), cảnh báo va chạm đang tắt" và nhánh biển báo vẫn chạy.
2. **Tracking** (`collision/VehicleTracker.kt`): ghép tham lam theo IoU giảm dần, IoU ≥ 0.25, chỉ trong cùng nhóm lớp {người}, {xe đạp, xe máy}, {ô tô, xe buýt, xe tải}. Track ID tăng dần, không dùng lại; xác nhận sau 3 lần thấy; xoá khi mất > 1000 ms. Lớp của track là lớp có tổng confidence cao nhất qua các lần thấy.
3. **Khoảng cách** (`collision/DistanceEstimator.kt`, `DistanceHistory.kt`): `d = f × H / h`, với `h` là chiều cao hộp (pixel) trên khung hình đưa vào model, `H` là chiều cao thực của đối tượng, `f` là tiêu cự (pixel). Cách lấy `H` do người dùng chọn trong Cài đặt (`collision/DistanceMethod.kt`): mặc định **Theo loại vật** dùng `H` trung bình theo lớp (bảng trong `.claude/project-context.md`); **Đo từng vật** đo `H` riêng cho từng track từ hình học mặt đường (`collision/TrackHeightEstimator.kt`), chỉ chạy khi xe đang chọn đã hiệu chỉnh camera, chưa hiệu chỉnh hoặc track chưa đủ mẫu thì vẫn dùng `H` theo lớp. Không đo khi hộp chạm mép trên/dưới, cao < 8 px hoặc d > 150 m. Làm mượt EMA α = 0.4 theo từng track; mẫu lệch > 50% so với giá trị mượt bị bỏ, lệch 3 lần liên tiếp thì bắt đầu lại chuỗi.
4. **Cảnh báo khoảng cách** (`collision/CollisionRiskEvaluator.kt`, `FrontZone.kt`): xe phía trước là phương tiện cùng chiều (không tính người, không tính xe ngược chiều, xem bước 5b) gần nhất trong vùng làn trước mặt (hình thang; đường chân trời `y = 0.40`, chọn Đo từng vật và đã hiệu chỉnh thì lấy đường chân trời của xe đang chọn). `d_an_toàn = v × 2 s`, chỉ xét khi GPS ≥ 10 km/h. `d_mũi < d_an_toàn` → `DISTANCE` `ATTENTION`, cooldown 10 s, chỉ khi không có cảnh báo va chạm cùng lúc.
5. **TTC**: tốc độ tiếp cận là độ dốc bình phương tối thiểu của khoảng cách theo timestamp trong cửa sổ 1.5 s (cần ≥ 4 mẫu và ≥ 0.5 s; mất mẫu > 0.7 s thì xoá lịch sử). `TTC = d_mũi / v_closing`, chỉ khi `v_closing > 0.5` m/s. Khoảng cách cho cảnh báo và HUD tính **tới mũi xe**: `d_mũi = max(d − L, 0)`, `L` là khoảng cách camera → cản trước của xe đang chọn (chưa có xe thì 2.0 m). Lịch sử, làm mượt và tốc độ tiếp cận vẫn tính từ camera (`MotionState.fromBumper` áp sau cùng); màn hiệu chỉnh hiển thị khoảng cách từ camera. Xét mọi lớp trong vùng (kể cả người), lấy TTC nhỏ nhất: < 2.0 s → `COLLISION` `DANGER` (cooldown 4 s); < 3 s → `COLLISION` `ATTENTION` (cooldown 6 s). Không phụ thuộc tốc độ GPS. Tối đa 1 cảnh báo nhánh va chạm mỗi khung hình, va chạm ưu tiên trước khoảng cách.
5b. **Lọc xe ngược chiều** (`CollisionRiskEvaluator.isOncoming`): xe cùng chiều có `v_closing = v_mình − v_xe_trước ≤ v_mình`, nên phương tiện có `v_closing > v_mình + 15 km/h` là đang chạy về phía mình. Chỉ kết luận ngược chiều khi đủ cả 3 điều kiện: tốc độ GPS tin được (`GpsData.trustedSpeedKmh`: trạng thái GOOD, có đo tốc độ, bản đo mới trong 3 s) và `≥ 10` km/h; là phương tiện (người luôn cảnh báo); tâm hộp ở nửa trái khung hình (`center_x < 0.5`, phía làn ngược chiều khi đi bên phải). Xe ngược chiều không gây `COLLISION`, không được chọn làm xe phía trước. Thiếu 1 điều kiện thì vẫn cảnh báo như cũ. Giới hạn: đường cong gắt, xe ngược chiều đi giữa đường hẹp, nước đi bên trái (đổi điều kiện nửa trái → nửa phải); biên 15 km/h chưa đo trên đường, cách đo ở `docs/xe-nguoc-chieu.md`.
6. **Gửi cảnh báo**: `COLLISION`/`DISTANCE` qua `POST /trips/{id}/warnings`, trường `details` xem `docs/ai-output-interface.md` mục 2.

Mọi ngưỡng ở trên (0.4, IoU 0.25, 3 lần thấy, 1 s, EMA 0.4, cửa sổ 1.5 s, 0.5 m/s, 2.0 s/3 s, 2 s, 10 km/h, vùng làn, biên xe ngược chiều 15 km/h) và bảng `H` là giá trị khởi đầu, chưa hiệu chỉnh trên dữ liệu có nhãn.

### File model

`app/src/main/assets/vehicle_yolo11n.tflite`: Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32, sha256 `5d5e7f57…bca066e8`. Xuất lại (Kaggle hoặc máy có Python):

```python
!pip install ultralytics
from ultralytics import YOLO
YOLO("yolo11n.pt").export(format="tflite", imgsz=640)
```

Ultralytics từ 8.4.83 lưu thẳng `yolo11n.tflite`; đổi tên thành `vehicle_yolo11n.tflite`, chép vào `app/src/main/assets/`, build lại app. Phải là bản float32.

### Hồ sơ xe, cách tính khoảng cách và hiệu chỉnh

**Hồ sơ xe** (`data/local/VehicleProfile.kt`, `screen/home/VehicleSection.kt`): ở **Trang chủ → Xe của tôi**, bấm **Thêm xe** để nhập tên xe và khoảng cách camera → mũi xe; lần sau chỉ cần bấm chọn xe. Màn lái xe dùng thông số của xe đang chọn. Khi chọn Đo từng vật, hộp thoại có thêm chiều cao camera so với mặt đường và chiều cao xe mẫu; sửa một trong hai thì đường chân trời đã hiệu chỉnh của xe đó bị xoá.

**Cách tính khoảng cách** (**Cài đặt → Cách tính khoảng cách**, lưu ở `AppSettings.distanceMethod`):

| Lựa chọn | `H` trong `d = f × H / h` | Hiệu chỉnh |
| --- | --- | --- |
| Theo loại vật (mặc định) | Chiều cao trung bình của lớp | Không cần |
| Đo từng vật | Đo riêng cho từng track, chỉ lấy mẫu ở 4–20 m, cần ≥ 5 mẫu | Bắt buộc, riêng từng xe |

Chọn Đo từng vật mà xe chưa hiệu chỉnh thì app mở màn Hiệu chỉnh; chưa hiệu chỉnh xong thì vẫn tính theo loại vật và màn lái xe ghi rõ "Xe chưa hiệu chỉnh, khoảng cách tính theo loại vật". Đổi về Theo loại vật không làm mất hiệu chỉnh đã có.

**Hiệu chỉnh** (`screen/calibration/`, mở từ Cài đặt hoặc nút "Hiệu chỉnh" trên thẻ xe, chỉ có khi chọn Đo từng vật): gắn điện thoại nằm ngang như khi lái, đỗ một ô tô phía trước trên đường bằng. App tự chọn xe phía trước (không có thì phương tiện có hộp cao nhất), lấy trung bình hộp của track đó trong tối đa 10 khung gần nhất (ít nhất 3 khung, không khung nào chạm mép trên/dưới), tính đường chân trời `= đáy hộp − h × h_cam / H_xe_mẫu` và lưu vào hồ sơ xe. Không cần biết khoảng cách tới xe mẫu. Chiều cao xe mẫu để trống thì dùng `H` của lớp. Ảnh camera đang dọc thì app từ chối. App **không** hiệu chỉnh tiêu cự: `f` tính từ thông số ống kính máy báo, máy không báo thì `f = 0.75 × cạnh dài ảnh camera`. Quy trình chi tiết: `.claude/workflow.md` mục B.

## Cấu trúc repository

```text
Doan/
├── app/                    # Ứng dụng Android (detection/, collision/, data/, network/, screen/)
├── backend/                # API FastAPI + PostgreSQL; sql/ chứa migration
├── docs/                   # Hợp đồng dữ liệu AI, kịch bản demo, checklist kiểm thử, ghi chú model, chính sách quyền riêng tư
├── gradle/                 # Gradle wrapper và phiên bản thư viện
├── run-public.ps1          # Bật PostgreSQL, backend và ngrok để thử ngoài đường
├── README.md
├── CLAUDE.md               # Hướng dẫn cho trợ lý lập trình
└── .claude/
    ├── project-context.md  # Quy ước số liệu và vị trí mã
    └── workflow.md         # Xuất model, hiệu chỉnh, đánh giá
```

Mở repository trong Android Studio để làm việc với app. Backend đọc cấu hình PostgreSQL và SMTP từ biến môi trường theo `backend/.env.example`; không commit file `.env` thật.

### Địa chỉ backend và chạy thử ngoài đường (ngrok)

App đọc địa chỉ backend từ `local.properties` (không commit), dòng `api.baseUrl=...`; không khai báo thì dùng `http://10.0.2.2:8000/` (máy ảo gọi về máy tính). Đổi địa chỉ xong phải build và cài lại APK. App chỉ cho HTTP không mã hoá khi địa chỉ bắt đầu bằng `http://`.

- Cùng Wi-Fi với máy tính: `api.baseUrl=http://<IP máy tính>:8000/`.
- Điện thoại dùng 4G: backend chạy trên máy tính và mở ra Internet qua ngrok.
  1. Cài ngrok (`winget install Ngrok.Ngrok`), lưu authtoken: `ngrok config add-authtoken <token>`.
  2. Lấy domain tĩnh ở dashboard ngrok, đặt `api.baseUrl=https://<domain>/`, build và cài APK.
  3. Mỗi lần thử chạy `.\run-public.ps1` ở thư mục repo: script bật PostgreSQL nếu đang tắt, bật backend ở cửa sổ riêng (cổng 8000) và mở ngrok tới domain trên. Kiểm tra bằng `https://<domain>/health`.

Máy chạy backend phải bật trong suốt lúc thử. Đăng nhập cần kết nối máy chủ; khi mất mạng, hành trình vẫn bắt đầu và kết thúc được, cảnh báo và hành trình lưu trên máy rồi tự gửi khi có mạng (`data/local/TripStore.kt`, `worker/TripSync.kt`, `worker/WarningSyncWorker.kt`).

## Phát hành lên Google Play

| Yêu cầu | Trong repo |
| --- | --- |
| Target API | `targetSdk = 37` (Play yêu cầu ≥ 36 từ 31/8/2026) |
| Package | `applicationId = "vn.edu.ptit.drivingassistant"`; `namespace` (package của mã) là `com.example.drivingassistant` |
| Xoá tài khoản trong app | Cài đặt → Tài khoản → **Xoá tài khoản** (nhập mật khẩu); backend `DELETE /auth/me` xoá tài khoản, hành trình, cảnh báo, token, mã khôi phục |
| Chính sách quyền riêng tư | Bản nháp `docs/privacy-policy.md`, kèm gợi ý điền form Data Safety; cần đăng ở URL công khai |
| Không sao lưu token | `res/xml/backup_rules.xml`, `data_extraction_rules.xml` loại `auth_session.xml` |
| Thu gọn mã bản release | R8 bật cho release; quy tắc giữ lớp Gson ở `src/main/keepRules/rules.keep` |

Ký bản release: tạo keystore (Android Studio → Build → Generate Signed App Bundle or APK), rồi tạo `keystore.properties` ở thư mục gốc (đã có trong `.gitignore`, **không commit**):

```properties
storeFile=D:/keys/driving-assistant.jks
storePassword=...
keyAlias=driving-assistant
keyPassword=...
```

Không có file này thì `gradlew :app:assembleRelease` vẫn build được nhưng APK chưa ký.

Việc làm trên Play Console: điền Data Safety, khai báo foreground service loại `location` (kèm video), kiểm tra hỗ trợ trang bộ nhớ 16 KB của thư viện native LiteRT (App bundle explorer).

## Nguồn tham khảo

- [Ultralytics YOLO11](https://docs.ultralytics.com/models/yolo11/): model phát hiện COCO pretrained dùng cho nhánh va chạm.

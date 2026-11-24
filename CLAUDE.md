# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Đọc hai tài liệu sau trước khi thực hiện công việc trong repository:

@.claude/project-context.md
@.claude/workflow.md

Trao đổi và viết tài liệu bằng tiếng Việt; giữ nguyên tên API, lớp, biến và đường dẫn kỹ thuật. Phân biệt rõ mã hiện có, kế hoạch và kết quả đã kiểm chứng.

Không thêm dòng `Co-Authored-By`, `Claude-Session` hay chữ ký "Generated with Claude Code" vào commit message và mô tả PR.

Chỉ sửa phần thuộc nhiệm vụ người dùng giao. Khi nhiệm vụ chỉ là viết tài liệu thì không sửa code app, Gradle, manifest, notebook, test hay repository mô hình tham chiếu. Khi người dùng đã giao rõ việc sửa code thì làm, không hỏi lại vì quy tắc này.

## Lệnh thường dùng

Chạy ở thư mục gốc repo (Windows; trong Git Bash dùng `./gradlew`).

| Việc | Lệnh |
| --- | --- |
| Unit test JVM (toàn bộ) | `.\gradlew :app:testDebugUnitTest` |
| Một lớp test | `.\gradlew :app:testDebugUnitTest --tests "com.example.drivingassistant.collision.DistanceHistoryTest"` |
| Một test | `--tests "com.example.drivingassistant.collision.DistanceHistoryTest.<tên hàm>"` |
| Build APK debug | `.\gradlew :app:assembleDebug` |
| Cài lên máy đang cắm | `.\gradlew :app:installDebug` |
| Backend (dev) | `cd backend; .\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000` |
| Migration backend | `cd backend; python -m app.migrate` (chạy mọi `sql/*.sql` theo thứ tự tên, viết kiểu `IF NOT EXISTS` nên chạy lại được) |
| Chạy thử ngoài đường | `.\run-public.ps1` (bật PostgreSQL, backend cổng 8000 trong cửa sổ riêng, ngrok) |

- Test nằm ở `app/src/test/` (JVM thuần). Logic `collision/` không phụ thuộc Android nên kiểm bằng unit test được; dữ liệu giả dùng chung ở `collision/CollisionTestData.kt`.
- Địa chỉ backend của app lấy từ `local.properties` (`api.baseUrl=...`, mặc định `http://10.0.2.2:8000/`). Đổi xong phải build và cài lại APK.
- Backend đọc biến môi trường theo `backend/.env.example`. `backend/requirements.txt` đang lưu UTF-16. Nếu `pip install -r` lỗi encoding thì báo người dùng, không tự chuyển encoding.
- Model `.tflite` trong `app/src/main/assets/` không bị nén (`noCompress += "tflite"`) và được commit. Xuất lại model thì làm theo `workflow.md` mục A.

## Kiến trúc tổng thể

Gồm app Android một module (`:app`, package mã `com.example.drivingassistant`, `applicationId` `vn.edu.ptit.drivingassistant`, Compose + CameraX, minSdk 26, targetSdk 37, KSP cho Room) và backend FastAPI trong `backend/`.

Luồng một khung hình khi lái xe (`screen/driving/DrivingScreen.kt` ghép các thành phần):

1. CameraX đưa khung hình cho `detection/SignLightAnalyzer.kt` (model biển báo/đèn `SignLightDetector` + `TrafficSceneTracker`); cùng bitmap được chuyển cho `detection/VehicleAnalyzer.kt` (model xe `VehicleDetector`, luồng riêng, đang bận thì bỏ khung). Cả hai chạy trên LiteRT và dùng chung tiền xử lý ở `YoloImage.kt` và `TfliteModels.kt`.
2. Kết quả phát hiện xe chuyển thành `collision/VehicleFrame` rồi đi qua `CollisionPipeline` (được tạo trong `VehicleAnalyzer`). Pipeline lần lượt gọi tracker, ước lượng khoảng cách (`DistanceEstimator`, `TrackHeightEstimator`, `CameraGeometry` từ `AppSettings`), `DistanceHistory`, `FrontZone` và `CollisionRiskEvaluator`. Đầu ra là `CollisionSceneState`, dùng để vẽ HUD (`widget/DetectionOverlay.kt`) và sinh cảnh báo (`CollisionWarnings.kt`).
3. Cảnh báo đi tới `service/WarningNotifier.kt` (giọng nói và rung) và `network/WarningSender.kt` (`POST /trips/{id}/warnings`). Gửi lỗi thì cảnh báo vào hàng đợi Room (`data/local/PendingWarning*`), sau đó `worker/WarningSyncWorker.kt` gửi lại.
4. Hành trình: `network/TripSession.kt` bắt đầu và kết thúc trip (`PATCH /trips/{id}/end`). Thống kê trip lấy từ `service/TripStatsTracker.kt`, GPS và tốc độ từ `service/LocationTracker.kt`.

Hồ sơ xe (`data/local/VehicleProfile.kt`, nhập ở `screen/home/VehicleSection.kt`) lưu chiều cao camera, khoảng cách camera → mũi xe và đường chân trời của từng xe trong `AppSettings` (SharedPreferences, JSON ở khóa `vehicles`). Hiệu chỉnh (`screen/calibration/`, `collision/CalibrationMeasurement.kt`) ghi `calibratedFocalPx` (chung cho điện thoại) và đường chân trời của xe đang chọn. Pipeline đọc `AppSettings.calibratedFocalPx`, `cameraGeometry`, `bumperOffsetMeters` (hai giá trị sau lấy từ xe đang chọn) khi chạy.

Backend gồm `main.py` (route), `models.py` (SQLAlchemy), `schemas.py` (Pydantic) và `auth.py`/`mailer.py` (đăng nhập email, đặt lại mật khẩu). Schema thay đổi bằng file SQL đánh số trong `backend/sql/`, không dùng Alembic. Hợp đồng dữ liệu giữa app và backend ở `docs/ai-output-interface.md`. Thêm trường thì sửa cả `network/*ApiModels.kt` lẫn `schemas.py`.

Các tài liệu khác trong `docs/`: `handoff-nhanh-va-cham.md` (bàn giao nhánh va chạm), `test-checklist.md`, `demo-scenarios.md`, `sign-model-retrain-notes.md` (model biển báo), `privacy-policy.md` (chính sách quyền riêng tư).

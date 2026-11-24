# Bối cảnh và quy ước dự án

## Mục tiêu và hiện trạng

Tên đề tài: **Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình**.

Luồng nhánh va chạm đã cài trong mã (2026-11-10): camera RGB phía trước → YOLO11n COCO (6 lớp) → tracking IoU → khoảng cách lỗ kim `d = f × H / h` (tiêu cự và vị trí camera hiệu chỉnh một lần; `H` đo theo từng track khi đã hiệu chỉnh vị trí camera) → cảnh báo khoảng cách theo quy tắc 2 giây → cảnh báo TTC → backend. Đếm và phân loại phương tiện (mục 4 đề cương) đã gỡ ngày 2026-11-24 theo quyết định của người dùng vì chỉ phục vụ thống kê; không thêm lại khi chưa được yêu cầu. Biển báo và đèn giao thông là nhánh song song. Lane/drivable-area là hướng mở rộng, không thuộc phạm vi.

Repository (GitHub `haei-20/Doan`, trên máy này ở `D:\DATN`) gồm app Android Kotlin/Compose/CameraX, backend `backend/` (FastAPI, SQLAlchemy, PostgreSQL; bảng `trips`, `warning_events`). App đã có GPS và tốc độ, cảnh báo giọng nói tiếng Việt và rung hai mức `ATTENTION`/`DANGER`, đồng bộ hành trình với backend và hàng đợi cảnh báo offline (Room + WorkManager).

Nhánh biển báo/đèn: model `sign_light_v3.tflite` (64 lớp, có `DP.127`/`DP.135`; lớp `sign_other` bị bỏ qua) chạy bằng LiteRT (`detection/SignLightDetector.kt`), hiển thị trên HUD và đọc tên biển mới bằng giọng nói. Cảnh báo vượt đèn đỏ (`RED_LIGHT`) và quá tốc độ (`OVER_SPEED`) đã bị gỡ khỏi app vì nằm ngoài phạm vi đồ án; không thêm lại khi chưa được yêu cầu.

Nhánh va chạm: mã nằm trong `app/src/main/java/com/example/drivingassistant/collision/` (logic thuần Kotlin) và `detection/VehicleDetector.kt`, `detection/VehicleAnalyzer.kt`. Hai mức cảnh báo thực dùng là `ATTENTION`/`DANGER`; kế hoạch bốn mức cũ **không được chọn**. Tình trạng kiểm chứng:

- Có: 88 unit test JVM, đã qua; file model `app/src/main/assets/vehicle_yolo11n.tflite` (Ultralytics 8.4.208, input `[1,3,640,640]`, output `[1,84,8400]` float32), APK debug build được kèm model.
- **Chưa**: chạy trên điện thoại; đo sai số khoảng cách thật; kiểm chứng chiều cao đo theo track trên ảnh thật.
- Mọi ngưỡng và bảng `H` dưới đây là giá trị khởi đầu, **chưa hiệu chỉnh**. Không mô tả chúng như kết quả đã kiểm chứng và không bịa số liệu đánh giá.

Camera preview hay cảnh báo giọng nói không đồng nghĩa đã có suy luận mô hình. Đọc mã thực tế trước khi mô tả một chức năng là đã hoàn thành.

**Phương án đã bỏ:** YOLO11-dist (fine-tune trên PHENIKAA, dự đoán `Z_camera`) bị thay hẳn theo quyết định của người dùng. Notebook `kaggle/` đã xóa khỏi repo ngày 2026-11-15 (còn trong lịch sử git, commit `d6cb345` trở về trước). Bản mã tham chiếu `D:\my_git\yolo11-distance-estimation` giữ trên đĩa làm lịch sử, không còn là kế hoạch; không sửa nó và không dùng số KITTI của tác giả (MAE 0.981 m, MRE 4.48%) cho đồ án này.

## Ranh giới đóng góp

- Model phát hiện là YOLO11n pretrained trên COCO của Ultralytics, **nhóm không huấn luyện hay fine-tune**. Không mô tả detection là đóng góp của nhóm.
- Nhóm xây dựng: tracking IoU, ước lượng khoảng cách lỗ kim và hiệu chỉnh tiêu cự, làm mượt/ước lượng tốc độ tiếp cận, TTC, logic nguy cơ (vùng làn, quy tắc 2 giây), backend và giao diện.
- Không mô tả khoảng cách là kết quả đã đo chính xác khi chưa có phép đo thật (xem `workflow.md` mục C).

## Các quy ước cố định

Theo mã trong `collision/`.

| Thành phần | Quy ước |
| --- | --- |
| Model | `vehicle_yolo11n.tflite`, YOLO11n COCO 80 lớp, float32, `imgsz=640` |
| Lớp giữ lại (COCO id) | `0 person`, `1 bicycle`, `2 car`, `3 motorcycle`, `5 bus`, `7 truck`; lớp khác bị bỏ |
| Chiều cao thực `H` (m) | ô tô 1.5; xe máy 1.6; xe tải 3.0; người 1.65; xe buýt 3.2 (nhóm chọn); xe đạp 1.6 tính cả người đạp (nhóm chọn). Chưa kiểm chứng. Là giá trị dự phòng khi chưa hiệu chỉnh vị trí camera hoặc track chưa đủ mẫu đo |
| Chiều cao đo theo track | Khi đã hiệu chỉnh vị trí camera: `H ≈ h_cam × (bottom − top) / (bottom − horizonY)` (mặt đường phẳng, `collision/TrackHeightEstimator.kt`). Nhận mẫu khi hộp không chạm mép trên/dưới, cao ≥ 8 px, đáy dưới chân trời và khoảng cách theo mặt đường `f × h_cam / (đáy − chân trời)` trong 4–20 m; lấy median tối đa 30 mẫu gần nhất, dùng khi có ≥ 5 mẫu trong khoảng hợp lý của lớp (`VehicleClass.minHeightMeters..maxHeightMeters`: người 0.7–2.1; xe đạp, xe máy 0.9–2.1; ô tô 1.2–2.1; xe buýt 2.4–4.2; xe tải 1.8–4.5), không thì dùng `H` của lớp. `H` của track đổi thì `DistanceHistory.rescale` nhân cả chuỗi khoảng cách cũ theo tỉ lệ `H` mới / `H` cũ, để bước nhảy không thành tốc độ tiếp cận giả. Các ngưỡng chưa kiểm chứng |
| Hộp | `NormBox(left, top, right, bottom)` chuẩn hóa 0..1 theo khung hình đã xoay đúng chiều, đã bỏ letterbox (cùng quy ước `Detection.box`) |
| Chiều cao hộp `h` | `(bottom - top) × frameHeight`, pixel của khung hình đưa vào model |
| Khoảng cách | `d = f × H / h` (mét); `f` tính theo pixel của khung hình đưa vào model |
| Khoảng cách không đo | Hộp chạm mép trên/dưới (margin 0.005), `h < 8` px, hoặc `d > 150` m |
| Tiêu cự mặc định | `f = 0.75 × cạnh dài ảnh camera` khi chưa hiệu chỉnh; hiệu chỉnh lưu `AppSettings.calibratedFocalPx` (`SharedPreferences` khóa `focal_length_px`); `f = d × h / H` với `H` là chiều cao xe mẫu người dùng đo, để trống thì `H` của lớp |
| Vị trí camera | `CameraGeometry` (`AppSettings.cameraGeometry`, khóa `camera_height_m`, `horizon_offset_px`, `horizon_landscape`): chiều cao camera so với mặt đường (người dùng đo) và đường chân trời, lưu theo pixel lệch khỏi tâm khung vì khung cắt giữa theo vùng xem trước (màn hiệu chỉnh và màn lái xe cắt khác nhau). Hiệu chỉnh cùng tiêu cự: `chân trời = đáy hộp − h × h_cam / H_xe`. Khung hình khác hướng (dọc/ngang) lúc hiệu chỉnh thì không dùng; màn hiệu chỉnh và màn lái xe cùng khoá ngang (`ui/Orientation.kt`). Hiệu chỉnh lại mà để trống chiều cao camera thì xoá vị trí camera cũ |
| Nhóm ghép track | {người}, {xe đạp, xe máy}, {ô tô, xe buýt, xe tải}; IoU ≥ 0.25, xác nhận sau 3 lần thấy, xoá khi mất > 1000 ms |
| Vùng làn trước mặt | Hình thang (`FrontZone`): đường chân trời `y = 0.40` khi chưa hiệu chỉnh vị trí camera, có thì dùng đường chân trời đã hiệu chỉnh (`FrontZone.withHorizon`); nửa bề rộng 0.30 ở đáy ảnh và 0.06 ở chân trời; đối tượng trong vùng khi đáy hộp dưới chân trời và tâm ngang hộp nằm trong bề rộng ở độ cao đáy hộp |
| Thời gian | Timestamp cảm biến camera (`ImageInfo.timestamp`), không dùng FPS danh nghĩa |
| Gốc đo khi cảnh báo | Mũi xe mình: `d_mũi = max(d − L, 0)`, `TTC = d_mũi / v_closing`; `L` = camera → cản trước (`AppSettings.bumperOffsetMeters`, khóa `bumper_offset_m`, mặc định 2.0 m). Lịch sử/làm mượt/tốc độ tiếp cận tính từ camera; màn hiệu chỉnh dùng `L = 0` |
| Mức cảnh báo | Hai mức `ATTENTION` (TTC < 3.0 s, hoặc gần hơn `v × 2 s`), `DANGER` (TTC < 2.0 s). Chưa kiểm chứng |

Giả định vùng làn: điện thoại gắn giữa kính lái, camera nhìn thẳng về trước; chưa hiệu chỉnh theo góc gắn.

## Các vị trí cần đọc trong mã

Tương đối với `app/src/main/java/com/example/drivingassistant/`:

| File | Nội dung cần đối chiếu |
| --- | --- |
| `collision/VehicleClass.kt` | 6 lớp, COCO id, `H`, khóa API, nhóm ghép track |
| `collision/VehicleFrame.kt` | `NormBox`, `VehicleDetection`, `VehicleFrame` (timestamp, kích thước khung, cạnh dài ảnh nguồn) |
| `collision/VehicleTracker.kt` | Ghép IoU, xác nhận, xoá track, lớp theo tổng confidence |
| `collision/DistanceEstimator.kt` | `d = f × H / h`, tiêu cự mặc định, `focalFromKnownDistance` |
| `collision/CameraGeometry.kt` | Chiều cao camera, đường chân trời, `fromCalibration` |
| `collision/TrackHeightEstimator.kt` | Chiều cao thật theo track, `HeightSource`, `ObjectHeight` |
| `collision/DistanceHistory.kt` | EMA, loại mẫu lệch, độ dốc bình phương tối thiểu, `MotionState`, `TtcStatus` |
| `collision/FrontZone.kt` | Vùng làn trước mặt |
| `collision/CollisionRiskEvaluator.kt` | Xe phía trước, quy tắc 2 giây, ngưỡng TTC |
| `collision/CollisionPipeline.kt`, `CollisionSceneState.kt` | Ghép các bước, trạng thái mỗi khung hình |
| `detection/VehicleDetector.kt`, `VehicleAnalyzer.kt` | Nạp model, hậu xử lý, chạy song song model biển báo |

Ưu tiên mã thực tế nếu tài liệu khác sai lệch. Cảnh báo `COLLISION`/`DISTANCE` gửi backend qua `POST /trips/{id}/warnings`; hợp đồng đầy đủ ở `docs/ai-output-interface.md`.

## Nguyên tắc làm việc

1. Đọc yêu cầu, `git status` và tài liệu liên quan. Giữ nguyên file đang sửa hoặc file chưa được theo dõi của người dùng.
2. Chỉ chỉnh phần thuộc nhiệm vụ được giao. Trong nhiệm vụ tài liệu, không refactor app hoặc sửa môi trường để làm tài liệu trông hoàn chỉnh.
3. Không ghi dataset, checkpoint huấn luyện (`.pt`), token, đường dẫn bí mật hay log lớn vào Git. Ngoại lệ: model `.tflite` app dùng trong `app/src/main/assets/` được commit (người dùng chọn 2026-11-10). Không chạy callback gửi telemetry khi chưa được yêu cầu.
4. Không chạy huấn luyện dài, tải toàn bộ dataset hoặc thay môi trường Python chỉ để kiểm tra tài liệu.
5. Kết thúc bằng danh sách file thay đổi, nội dung chính và kiểm tra đã thực hiện; nêu rõ phần chưa chạy/chưa xác minh.

# Bối cảnh và quy ước dự án

## Mục tiêu và hiện trạng

Tên đề tài: **Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình**.

Luồng chính dự kiến: camera RGB phía trước → YOLO11-dist → ByteTrack/DeepSORT → vận tốc tương đối → TTC → đánh giá nguy cơ → cảnh báo thích ứng → HUD/âm thanh. Biển báo và đèn giao thông là nhánh song song. Lane/drivable-area là hướng mở rộng.

Repository `D:\my_git\Doan` gồm app Android Kotlin/Compose/CameraX, backend `backend/` (FastAPI, SQLAlchemy, PostgreSQL; bảng `trips`, `warning_events`) và notebook biển báo/fine-tune. App đã có GPS và tốc độ, cảnh báo giọng nói tiếng Việt và rung hai mức `ATTENTION`/`DANGER`, đồng bộ hành trình với backend và hàng đợi cảnh báo offline (Room + WorkManager).

App đã chạy model biển báo/đèn `sign_light_v3.tflite` (64 lớp, có `DP.127`/`DP.135`; lớp `sign_other` bị bỏ qua) (LiteRT, `detection/SignLightDetector.kt`) trên camera, hiển thị trên HUD và đọc tên biển mới bằng giọng nói; nút thử cảnh báo trong Settings đã bỏ. Cảnh báo vượt đèn đỏ (`RED_LIGHT`) và quá tốc độ (`OVER_SPEED`) đã bị gỡ khỏi app vì nằm ngoài phạm vi đồ án; không thêm lại khi chưa được yêu cầu. Nhánh va chạm chưa có: không có detection phương tiện, độ sâu, tracking hay TTC. Camera preview hay cảnh báo giọng nói không đồng nghĩa đã có suy luận mô hình. Bốn mức cảnh báo trong `workflow.md` là thiết kế dự kiến, khác hai mức đang có trong app. Đọc mã thực tế trước khi mô tả một chức năng là đã hoàn thành. Model runtime Android và tracker cuối cùng chưa được chốt trong tài liệu này.

Mô hình tham chiếu tại `D:\my_git\yolo11-distance-estimation`, nguồn https://github.com/daflh/yolo11-distance-estimation. Checkpoint dự kiến: `yolo11n-dist_ep200 (1).pt` tại thư mục đó. Không thay checkpoint bằng `yolo11n.pt` tiêu chuẩn vì sẽ mất nhánh distance. Không sửa repo tham chiếu khi nhiệm vụ chỉ yêu cầu tài liệu trong Doan.

## Ranh giới đóng góp

- Kế thừa detection, bbox, head khoảng cách và loss từ tác giả; fine-tune trên PHENIKAA.
- Nhóm xây dựng converter dữ liệu, tích hợp tracker, ước lượng chuyển động, TTC, logic nguy cơ, cảnh báo, lưu trữ và giao diện.
- Không mô tả tracking, TTC hoặc cảnh báo là đóng góp đã có sẵn của YOLO11-dist. Fork chứa tiện ích tracker Ultralytics không có nghĩa hệ thống TTC đã tồn tại.
- Không mô tả mô hình ước lượng khoảng cách là do nhóm tự thiết kế từ đầu.

## Các quy ước cố định

| Thành phần | Quy ước |
| --- | --- |
| Camera huấn luyện | PHENIKAA `CAM_P_F` |
| ID mục tiêu | `0: Car`, `1: Rider`, `2: Pedestrian` |
| Nhãn | `class_id x_center y_center width height dx dy dz` |
| Bbox | YOLO xywh chuẩn hóa theo kích thước ảnh |
| Tọa độ | `dx, dy, dz = X_camera, Y_camera, Z_camera`, mét |
| Nhãn học khoảng cách | `dz = Z_camera`, không phải chuẩn Euclidean |
| Phạm vi | `0 < dz <= 100` m |
| Task / cấu hình | `dist`, `use_euclidean=False`, `max_dist=100.0` |
| Đầu ra khoảng cách | Một scalar cho mỗi detection, không phải vector XYZ |
| Chia dữ liệu | Theo sequence; không trộn frame cùng sequence giữa các tập |

Không lấy trực tiếp trục Z của annotation nguồn khi chưa biến đổi sang camera. Không mặc định tên trường, hướng extrinsic, quy ước quaternion hay điểm tham chiếu hộp 3D của PHENIKAA khi chưa xem annotation mẫu và devkit. Lưu quyết định về điểm tham chiếu để nhãn nhất quán và so sánh với KITTI có ý nghĩa.

Rider theo taxonomy PHENIKAA; kiểm tra annotation để biết chính xác hộp bao người, phương tiện hay tổ hợp. Không tự tách/gộp lớp hoặc bổ sung Truck/Bus vào Car.

## Các vị trí cần đọc trong fork

Các đường dẫn sau tương đối với `D:\my_git\yolo11-distance-estimation`:

| File | Nội dung cần đối chiếu |
| --- | --- |
| `README.md` | Ý tưởng, định dạng nhãn, checkpoint, số liệu KITTI |
| `ultralytics/nn/modules/head.py` | `Dist`, nhánh `cv4`, `geo_embed`, chiều cao và đường chéo bbox |
| `ultralytics/utils/loss.py` | `v8DistLoss`, chọn Z/Euclidean, chuẩn hóa theo `max_dist` |
| `ultralytics/models/yolo/distance/train.py` | `DistTrainer`, dựng mô hình với số lớp từ dataset |
| `ultralytics/models/yolo/distance/val.py` | Ghép dự đoán, nhãn khoảng cách và khôi phục đơn vị |
| `ultralytics/models/yolo/distance/predict.py` | `DistPredictor`, đầu ra khoảng cách về mét |
| `ultralytics/data/dataset.py` | Nhãn khoảng cách, collate và `close_dist_sensitive` |
| `ultralytics/cfg/default.yaml` | `max_dist`, `use_euclidean`, hệ số loss `dist` |
| `ultralytics/cfg/datasets/KITTI.yaml` | ID lớp KITTI tham chiếu |
| `test.py` | Ví dụ của tác giả; có đường dẫn máy tác giả và callback telemetry |

Ưu tiên mã thực tế nếu README gốc có sai khác: trong head `cv2` hồi quy bbox và `cv3` phân lớp, dù README gốc mô tả ngược hai nhánh này.

Tác giả gọi loss là WMSE ưu tiên vật thể gần. Bản local đang dùng `nn.MSELoss()` với reduction mặc định trước khi nhân trọng số `1 / (target_dist + 0.05)`. Không tự viết lại thành MSE từng phần tử, thay công thức hay tuyên bố đó là công thức từng mẫu đã xác minh. Ghi nhận khác biệt khi phân tích, và giữ nguyên implementation trong thí nghiệm kế thừa đã chốt.

Nhãn file giữ nguyên mét. Loss chia target cho `max_dist`; predictor/validator nhân dự đoán lại với `max_dist`. Không chuẩn hóa hai lần hoặc khôi phục đơn vị hai lần. Kiểm tra lại nếu dùng ONNX/NCNN hoặc backend khác vì đầu ra tensor thô có thể khác API Python.

## Nguyên tắc làm việc

1. Đọc yêu cầu, `git status` và tài liệu liên quan. Giữ nguyên file đang sửa hoặc file chưa được theo dõi của người dùng.
2. Chỉ chỉnh phần thuộc nhiệm vụ được giao. Trong nhiệm vụ tài liệu, không refactor app hoặc sửa môi trường để làm tài liệu trông hoàn chỉnh.
3. Không ghi dataset, weights, token, đường dẫn bí mật hay log lớn vào Git. Không chạy callback gửi telemetry khi chưa được yêu cầu.
4. Không chạy huấn luyện dài, tải toàn bộ dataset hoặc thay môi trường Python chỉ để kiểm tra tài liệu.
5. Kết thúc bằng danh sách file thay đổi, nội dung chính và kiểm tra đã thực hiện; nêu rõ phần chưa chạy/chưa xác minh.

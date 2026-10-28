# Ghi chú cho lần train lại model biển báo / đèn

Tài liệu này gom các lỗi đã quan sát khi chạy app thật và các điểm cần lưu ý cho lần train model biển báo tiếp theo. Viết để đưa cho người hoặc AI hướng dẫn train đọc trước khi lên kế hoạch.

Quy ước trong tài liệu:
- **[Đã thấy]**: người dùng quan sát được khi chạy app trên điện thoại.
- **[Đã kiểm tra]**: đọc trực tiếp từ code app / notebook.
- **[Nghi ngờ]**: suy luận hợp lý nhưng chưa có thí nghiệm xác nhận.

## 1. Hiện trạng

| Mục | Giá trị |
| --- | --- |
| Model trong app | `app/src/main/assets/sign_light_v1.tflite` (YOLO11n theo ghi chú trong `SignLightDetector.kt`) |
| Số lớp | 55 = 52 biển của VNTS + `light_green`, `light_red`, `light_yellow` |
| Bộ dữ liệu biển | VNTS — https://www.kaggle.com/datasets/maitam/vietnamese-traffic-signs (khoảng 3.200 ảnh, có sẵn ảnh thêm filter) |
| Notebook train (chuẩn) | https://www.kaggle.com/code/b22dccn518tngthmai/bien-bao-v-den |
| Notebook xuất TFLite (chuẩn) | https://www.kaggle.com/code/b22dccn518tngthmai/xuat-file |
| Notebook cũ trong repo | `yolo11n-vn-traffic-sign-detection (2).ipynb` — bản cũ: `yolo11m.pt`, 52 lớp, không có đèn |
| Notebook Kaggle | https://www.kaggle.com/code/b22dccn253ngthh/bi-n-b-o-n-giao-th-ng — có thêm đèn LISA, nhưng vẫn khởi tạo `yolo11m.pt` và đặt tên lớp đèn `traffic_light_*` |

**Mốc chuẩn là model trong app (`sign_light_v1`).** Mọi so sánh, hợp đồng xuất model và nhãn đều theo model này. Theo người dùng, notebook trong repo là bản cũ.

**[Đã kiểm tra]** Cả notebook cũ trong repo lẫn notebook Kaggle đều không khớp hoàn toàn với `sign_light_v1`: chúng khởi tạo `yolo11m` (app là YOLO11n), dùng `classes_vie.txt` làm tên lớp (app dùng mã như `P.127*50`), và notebook Kaggle đặt tên đèn `traffic_light_*` (app là `light_*`). `sign_light_v1` được train và xuất bằng hai notebook "chuẩn" ở bảng trên (đang để riêng tư, chưa đọc được nội dung). Vì vậy các vấn đề ở mục 3 tìm thấy trong hai notebook cũ là **rủi ro cần kiểm tra trong pipeline train lần tới**, chưa phải nguyên nhân đã xác nhận của `sign_light_v1`. Số validation P 0.936 / R 0.984 / mAP50 0.992 là của notebook cũ, không phải số của `sign_light_v1`.

## 2. Lỗi quan sát khi chạy thật

1. **[Đã thấy] Nhầm biển giới hạn tốc độ giữa các mức**: 50 thành 40, 40 thành 60, v.v. Đây là lỗi nặng nhất vì app dùng giới hạn này để cảnh báo quá tốc độ (`OVER_SPEED`).
2. **[Đã thấy] Nhiều biển nền xanh dương thường không nhận ra** (bỏ sót). Các lớp nền xanh trong model: `R.302a`, `R.303`, `R.301e`, `R.415a`, `I.407a`, `I.409`, `I.434a`, `S.505a*...`.
3. **[Đã thấy] Nhận diện "có cái đúng, nhiều cái sai"** khi chạy ngoài đường.
4. **[Đã kiểm tra] Thiếu lớp kết thúc hiệu lực**: không có DP.127 "Hết hạn chế tốc độ tối đa" và DP.135 "Hết tất cả lệnh cấm". App giữ giới hạn tốc độ mãi tới khi gặp biển giới hạn khác, nên qua hết đoạn 60 km/h vẫn hiện 60 và vẫn cảnh báo quá tốc độ.

## 3. Rủi ro tìm thấy trong các notebook — kiểm tra lại trong pipeline mới

### 3.1. Augmentation làm sai nhãn và tạo ảnh phi thực tế — ưu tiên kiểm tra

**[Đã kiểm tra]** Notebook cũ trong repo và notebook Kaggle đều có pipeline albumentations (offline, trước khi train):

```python
A.HorizontalFlip(p=0.5),
A.VerticalFlip(p=0.2),
A.RandomRotate90(p=0.3),
A.Rotate(limit=15, p=0.5),
```

- **Lật ngang không đổi nhãn**: biển có hướng bị lật nhưng giữ nhãn cũ. Ví dụ `P.123a` Cấm rẽ trái lật thành hình Cấm rẽ phải nhưng vẫn nhãn rẽ trái. Các cặp bị ảnh hưởng: `P.123a`/`P.123b`, `W.201a`/`W.201b`, `W.203b`/`W.203c`, `W.205b`/`W.205c`, `P.124c`/`P.124d`, `R.302a`, `R.301e`, `W.202b`, `W.246c`...
- **Lật ngang/dọc và xoay 90° làm hỏng chữ số**: số trên biển tốc độ bị soi gương hoặc lộn ngược (6 lộn ngược giống 9, 5 soi gương...). **[Nghi ngờ]** đây là một nguyên nhân chính khiến model nhầm 40/50/60/80.
- Biển thật không bao giờ lộn ngược hay xoay 90° trên camera hành trình.
- Ultralytics còn có `fliplr=0.5` mặc định khi train, cộng thêm lần lật nữa.

**Cần làm**: bỏ `HorizontalFlip`, `VerticalFlip`, `RandomRotate90`; đặt `fliplr=0.0`, `flipud=0.0` khi gọi `model.train(...)`. Giữ xoay nhỏ (khoảng ±10°), sáng/tối, mờ, nhiễu.

### 3.2. Chia tập theo ảnh ngẫu nhiên làm số đo quá đẹp — **[Đã kiểm tra]**

- Hai notebook trên chia train/valid/test bằng `random.shuffle` trên từng ảnh.
- VNTS đã có sẵn ảnh thêm filter (sáng/tối/mờ/nhiễu) của cùng ảnh gốc, nên bản gốc và bản filter có thể rơi vào hai tập khác nhau.
- **[Nghi ngờ]** nếu pipeline của `sign_light_v1` cũng chia như vậy, số validation sẽ cao hơn chất lượng ngoài đường.

**Cần làm**: nhóm các ảnh cùng nguồn (cùng ảnh gốc / cùng video) và chia theo nhóm; lưu danh sách split và seed. Thêm một **tập test riêng quay bằng chính điện thoại gắn trên xe**, không dùng để chỉnh tham số.

### 3.3. Ảnh bị kéo giãn thành 640×640 — **[Đã kiểm tra]**

- Hai notebook trên dùng `cv2.resize(image, (640, 640))` / `A.Resize(640, 640)`, kéo giãn ảnh, không giữ tỉ lệ.
- App dùng **letterbox giữ tỉ lệ** (nền xám 114) trên khung hình camera.
- Biển trong lúc train bị méo khác với lúc chạy thật.

**Cần làm**: không resize trước; để Ultralytics tự letterbox theo `imgsz`.

### 3.4. Biển nhỏ / ở xa — **[Nghi ngờ]**

Khung hình camera được thu về 640×640 nên biển ở xa chỉ còn vài chục pixel, chữ số khó đọc. Các hướng có thể thử, đo trên tập test thật:
- Thêm ảnh biển ở xa vào tập train.
- `imgsz` lớn hơn (ví dụ 800–960): chính xác hơn nhưng chậm hơn trên điện thoại; app phải sửa `INPUT_SIZE` (xem mục 5).
- Hai bước cho biển tốc độ: detector chỉ phát hiện "biển giới hạn tốc độ", sau đó một model phân loại nhỏ đọc số trên ảnh crop.

### 3.5. Biển xanh dương bị bỏ sót — **[Nghi ngờ]**

Có thể do ít mẫu, nền trời xanh, hoặc confidence dưới ngưỡng app (0.4). Cần:
- Đếm số mẫu từng lớp trong train; bổ sung lớp ít mẫu.
- Xem recall theo từng lớp và confusion matrix, không chỉ số tổng.
- `HueSaturationValue(hue_shift_limit=10)` không lớn, nhưng cần kiểm tra không làm lệch màu xanh/đỏ quá mức.

## 4. Dữ liệu cần bổ sung

1. **Video từ chính điện thoại gắn trên xe**, nhiều điều kiện (nắng, ngược sáng, chiều tối, mưa), trích khung hình chứa biển rồi gán nhãn. Đây là việc có tác dụng lớn nhất.
2. **Lớp mới**: `DP.127` (Hết hạn chế tốc độ tối đa), `DP.135` (Hết tất cả lệnh cấm).
3. **Thêm ảnh biển tốc độ 40/50/60/80**, cả ở xa, và các mức khác nếu có trên tuyến đường thường đi.
4. **Ảnh nền không có biển** (biển quảng cáo, đèn xe, biển hiệu cửa hàng) để giảm báo nhầm.
5. Giữ đủ ảnh đèn giao thông cho 3 lớp `light_*`.

## 5. Ràng buộc với app — bắt buộc giữ khi xuất model mới

App đọc model theo hợp đồng sau (`app/src/main/java/com/example/drivingassistant/detection/SignLightDetector.kt`):

| Mục | Yêu cầu |
| --- | --- |
| Định dạng | TFLite float32 |
| Input | `[1, 3, 640, 640]`, RGB 0..1, NCHW, letterbox nền xám 114 |
| Output | `[1, 4 + số lớp, 8400]`: `cx, cy, w, h` chuẩn hóa 0..1 + điểm từng lớp |
| Hậu xử lý trong app | Lọc điểm < 0.4, NMS IoU 0.5 |
| Nhãn | `app/src/main/assets/labels.txt`, **đúng thứ tự chỉ số lớp của model** |

- Đổi `imgsz` thì số box (8400) và `INPUT_SIZE` trong app phải đổi theo.
- **Giữ nguyên tên nhãn dạng mã** như `classes.txt` của VNTS (`P.127*50`, `S.505a*Xe máy`, `W.239b*`...), không dùng tên tiếng Việt làm nhãn model. Các notebook cũ dùng `classes_vie.txt` làm `names`; app tra theo mã, nên `labels.txt` phải là mã.
- Biển tốc độ phải có dạng `P.127*<số>` để app đọc được giới hạn.
- Đèn giữ tên `light_red`, `light_yellow`, `light_green` (không phải `traffic_light_*` như notebook Kaggle).
- Lớp mới (DP.127, DP.135...) phải thêm tên tiếng Việt vào `signNames` trong `TrafficSignCatalog.kt`; test `everyModelLabelHasName` sẽ báo nếu thiếu.
- Thứ tự ưu tiên đọc/hiển thị dựa vào chữ cái đầu mã (`P`, `W`, `R`, `I`, `S`); mã khác (như `B.8a`) xếp cuối.

## 6. Việc app phải sửa sau khi có model mới

- Khi thấy `DP.127` hoặc `DP.135`: xóa giới hạn tốc độ đang giữ (`TrafficSceneTracker.speedLimitKmh`).
- Cân nhắc thêm: tự hết hạn giới hạn sau một quãng đường không thấy lại biển (cần tham số được kiểm chứng), hoặc chạm để tắt.
- Có thể yêu cầu biển tốc độ khớp nhãn nhiều khung hình hơn trước khi đổi giới hạn, để giảm nhảy 50 ↔ 40.

## 7. Đánh giá và so sánh model

- So sánh `sign_light_v1` và model mới trên **cùng một tập test quay thật**, cùng `imgsz`, cùng ngưỡng confidence / NMS như app (0.4 / 0.5).
- Báo cáo Precision, Recall, mAP50, mAP50-95 tổng và **theo từng lớp**; xem riêng confusion matrix giữa `P.127*40/50/60/80` và recall các lớp nền xanh.
- Đo thời gian suy luận trên điện thoại (Logcat tag `SignLightAnalyzer` in thời gian trung bình và FPS mỗi 5 giây).
- Ghi lại cấu hình train, seed, danh sách split, phiên bản Ultralytics, hash checkpoint để lặp lại được.
- Không báo số validation của split ngẫu nhiên như kết quả ngoài đường thật.

## 8. Checklist ngắn

- [ ] Mở notebook train chuẩn và kiểm tra các rủi ro ở mục 3 (lật/xoay ảnh, cách chia tập, resize).
- [ ] Sau khi train lại: cập nhật link notebook train / xuất mới vào bảng mục 1.
- [ ] Bỏ lật ngang/dọc, xoay 90°; `fliplr=0`, `flipud=0`.
- [ ] Bỏ resize kéo giãn trước khi train.
- [ ] Chia tập theo nhóm ảnh gốc / video; tạo tập test quay thật.
- [ ] Thêm dữ liệu biển tốc độ, biển xanh dương, ảnh nền, DP.127, DP.135.
- [ ] Đếm mẫu theo lớp; xem confusion matrix và recall theo lớp.
- [ ] Xuất TFLite đúng hợp đồng mục 5; cập nhật `labels.txt` và `signNames`.
- [ ] Đo lại trên điện thoại và so với `sign_light_v1` trên cùng tập test.
- [ ] Sửa logic hết giới hạn tốc độ trong app (mục 6).

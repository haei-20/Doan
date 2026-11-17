# Ghi chú cho lần train lại model biển báo / đèn

Tài liệu này gom các lỗi đã quan sát khi chạy app thật và các điểm cần lưu ý cho lần train model biển báo tiếp theo. Viết để đưa cho người hoặc AI hướng dẫn train đọc trước khi lên kế hoạch.

Quy ước trong tài liệu:
- **[Đã thấy]**: người dùng quan sát được khi chạy app trên điện thoại.
- **[Đã kiểm tra]**: đọc trực tiếp từ code app / notebook.
- **[Nghi ngờ]**: suy luận hợp lý nhưng chưa có thí nghiệm xác nhận.

> **Cập nhật 2026-11-03:** app chuyển sang `sign_light_v3.tflite` (64 lớp). Id 0–62 giống v2; thêm id 63 `sign_other` cho khoảng 35 loại biển VNSign không thuộc danh sách, app bỏ qua lớp này. File ở `D:\trainAI3` (`README_model_v3.md`, `release_model_v3/`). Theo README v3, trên cùng tập TEST 792 ảnh, biển chưa học bị gán nhầm thành biển đã biết giảm từ 75% (v2) xuống 0%; đèn vàng LISA vẫn gần như không bắt (R 0.01).
>
> **Cập nhật 2026-11-01:** app đã chuyển sang `sign_light_v2.tflite` (63 lớp, có `DP.127`, `DP.135` và thêm các mức `P.127*30/70/90/100/110/120`). Notebook train v2: https://www.kaggle.com/code/b22dccn518tngthmai/train-v2. File gốc, điểm từng lớp và báo cáo dữ liệu nằm ở `D:\trainAI2` (`README_model_v2.md`, `release_model_v2/`). Theo README v2, trên tập TEST 792 ảnh (VNSign + S2TLD, không dùng chọn checkpoint): biển tốc độ R 0.91, đèn đỏ R 0.88, đèn xanh R 0.84, đèn vàng R 0.60; tập này vẫn chưa phải video quay trên xe. Mục 1–3 bên dưới mô tả v1 và giữ lại làm lịch sử.

## 1. Hiện trạng (v1)

| Mục | Giá trị |
| --- | --- |
| Model trong app | `app/src/main/assets/sign_light_v1.tflite` — YOLO11n, 55 lớp |
| Lớp | 52 biển của VNTS (tên dạng mã theo `classes.txt`) + `light_green`, `light_red`, `light_yellow` |
| Dữ liệu biển | VNTS — https://www.kaggle.com/datasets/maitam/vietnamese-traffic-signs (khoảng 3.200 ảnh, có sẵn ảnh thêm filter) |
| Dữ liệu đèn | LISA Traffic Lights trên Hugging Face (`dronefreak/LISA-Traffic-Lights`), ảnh đường phố Mỹ |
| Notebook train (chuẩn) | https://www.kaggle.com/code/b22dccn518tngthmai/bien-bao-v-den |
| Notebook xuất TFLite (chuẩn) | https://www.kaggle.com/code/b22dccn518tngthmai/xuat-file (chưa đọc được: Kaggle trả 401). Notebook train cũng có ô xuất TFLite (Ô 10). |

**Mốc chuẩn là model trong app (`sign_light_v1`) và notebook train chuẩn ở bảng trên.** Notebook `yolo11n-vn-traffic-sign-detection (2).ipynb` (đã xóa khỏi repo ngày 2026-11-15, còn trong lịch sử git) và notebook https://www.kaggle.com/code/b22dccn253ngthh/bi-n-b-o-n-giao-th-ng là bản cũ (train `yolo11m`, có lật/xoay ảnh, kéo giãn ảnh); **không dùng làm căn cứ**.

### Pipeline của notebook chuẩn — [Đã kiểm tra]

| Bước | Nội dung |
| --- | --- |
| Tên lớp biển | Đọc `classes.txt` (dạng mã), khớp với `labels.txt` của app |
| Chia tập biển | Dùng split có sẵn của VNTS: `split_dataset/train_files.txt` → train, `split_dataset/test_files.txt` → val |
| Đèn LISA | Tải train + val; đổi `go*` → `light_green`, `stop*` → `light_red`, `warning*` → `light_yellow`; chỉ giữ **1/3 ảnh đèn trong train** (val giữ đủ) |
| Gộp | Biển giữ id 0..51, đèn đánh tiếp 52..54; ảnh đặt tên `sign_*` / `light_*` |
| Che đèn trong ảnh biển | Dùng `yolo11n.pt` COCO (class 9) tìm đèn chưa gán nhãn trong ảnh biển rồi tô xám 114 |
| Gán nhãn biển cho ảnh đèn | Tùy chọn (Ô 6): dùng model biển cũ (`best.pt`, conf 0.6) tự thêm nhãn biển vào ảnh LISA. Chưa biết lần train v1 có chạy bước này không |
| Train | `YOLO("yolo11n.pt")`, `epochs=60`, `imgsz=640`, `batch=32`, `patience=20`, `fliplr=0.0`; các augment khác để mặc định Ultralytics (mosaic, scale, HSV...) |
| Resize | Không resize trước; Ultralytics tự letterbox |
| Đánh giá | `best.val(...)` trên **val** vì không có tập test (`has_test` = False) |
| Xuất | `best.export(format="tflite", imgsz=640)` + ONNX, `labels.txt`, `classes.json`, `model_info.json` |

Notebook public **không lưu output**, nên chưa có số mAP, mAP theo lớp hay confusion matrix của `sign_light_v1`. Nếu còn, lấy từ `model_info.json` hoặc thư mục `runs/` của lần chạy.

## 2. Lỗi quan sát khi chạy thật

1. **[Đã thấy] Nhầm biển giới hạn tốc độ giữa các mức**: 50 thành 40, 40 thành 60, v.v. Đây là lỗi nặng nhất vì app dùng giới hạn này để cảnh báo quá tốc độ (`OVER_SPEED`).
2. **[Đã thấy] Nhiều biển nền xanh dương thường không nhận ra** (bỏ sót). Các lớp nền xanh trong model: `R.302a`, `R.303`, `R.301e`, `R.415a`, `I.407a`, `I.409`, `I.434a`, `S.505a*...`.
3. **[Đã thấy] Nhận diện "có cái đúng, nhiều cái sai"** khi chạy ngoài đường.
4. **[Đã kiểm tra] Thiếu lớp kết thúc hiệu lực**: không có DP.127 "Hết hạn chế tốc độ tối đa" và DP.135 "Hết tất cả lệnh cấm". App giữ giới hạn tốc độ mãi tới khi gặp biển giới hạn khác, nên qua hết đoạn 60 km/h vẫn hiện 60 và vẫn cảnh báo quá tốc độ.

## 3. Điểm cần cải thiện trong notebook chuẩn

Những điểm notebook chuẩn **đã làm đúng**, giữ nguyên: YOLO11n, `fliplr=0.0`, không lật/xoay ảnh offline, không kéo giãn ảnh, nhãn dạng mã, tên đèn `light_*`.

### 3.1. Không có tập test riêng; val vừa chọn checkpoint vừa báo kết quả — [Đã kiểm tra]

- `best.pt` được chọn theo val, `patience=20` dừng sớm theo val, rồi số mAP cuối cũng tính trên chính val đó → số báo cáo lạc quan.
- **[Nghi ngờ]** split có sẵn của VNTS có thể để bản gốc và bản thêm filter của cùng một ảnh ở hai tập khác nhau; cần kiểm tra bằng cách so tên file / ảnh gần trùng giữa `train_files.txt` và `test_files.txt`.

**Cần làm**: thêm **tập test riêng quay bằng chính điện thoại gắn trên xe**, không dùng để chọn checkpoint hay chỉnh tham số; báo số trên tập này.

### 3.2. Biển tốc độ bị nhầm số — [Nghi ngờ]

Không phải do lật ảnh (notebook chuẩn đã tắt). Các nguyên nhân có thể:
- Ít mẫu cho từng mức 40/50/60/80 → cần đếm số box mỗi lớp `P.127*`.
- Biển ở xa chỉ còn vài chục pixel sau khi thu về 640, chữ số khó phân biệt; augment mặc định `scale=0.5` và mosaic còn làm biển nhỏ thêm.
- Bốn lớp chỉ khác nhau ở chữ số, các đặc trưng khác (vòng đỏ, nền trắng) giống hệt.

Hướng thử, đo trên tập test thật:
- Bổ sung ảnh biển tốc độ, cả ở xa.
- `imgsz` lớn hơn (800–960): chính xác hơn nhưng chậm hơn trên điện thoại; app phải sửa `INPUT_SIZE` (mục 5).
- Hai bước: detector chỉ phát hiện "biển giới hạn tốc độ", sau đó một model phân loại nhỏ đọc số trên ảnh crop.

### 3.3. Biển xanh dương bị bỏ sót — [Nghi ngờ]

- Có thể do ít mẫu, nền trời xanh, hoặc confidence dưới ngưỡng app (0.4).
- Đèn LISA chiếm phần lớn ảnh train (kể cả sau khi giữ 1/3), còn 52 lớp biển chia nhau khoảng 3.200 ảnh → lớp biển ít mẫu dễ bị học kém.
- Augment HSV mặc định của Ultralytics (`hsv_h=0.015`) nhỏ, ít khả năng làm lệch màu xanh.

**Cần làm**: đếm số mẫu từng lớp; xem recall và confusion matrix theo lớp; bổ sung ảnh lớp nền xanh.

### 3.4. Dữ liệu đèn là đèn Mỹ — [Nghi ngờ]

LISA chụp ở Mỹ, kiểu đèn khác. Đèn Việt Nam thường có đèn đếm ngược, đèn ngang, đèn mũi tên. Nên bổ sung ảnh đèn quay ở Việt Nam.

### 3.5. Gán nhãn tự động cho ảnh đèn — [Nghi ngờ]

Ô 6 dùng model biển cũ (conf 0.6) để thêm nhãn biển Việt Nam vào ảnh đường phố Mỹ. Nếu model cũ là bản bị lật ảnh, hoặc nhầm biển Mỹ thành biển Việt Nam, nhãn sai sẽ đi vào tập train. Nếu dùng bước này, kiểm tra bằng mắt một mẫu nhãn được thêm trước khi train.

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
- **Giữ nguyên tên nhãn dạng mã** như `classes.txt` của VNTS (`P.127*50`, `S.505a*Xe máy`, `W.239b*`...), không dùng tên tiếng Việt làm nhãn model. Notebook chuẩn đang làm đúng (đọc `classes.txt`); các notebook cũ dùng `classes_vie.txt` là sai với app.
- Biển tốc độ phải có dạng `P.127*<số>` để app đọc được giới hạn.
- Đèn giữ tên `light_red`, `light_yellow`, `light_green` (không phải `traffic_light_*` như notebook cũ).
- Lớp mới (DP.127, DP.135...) phải thêm tên tiếng Việt vào `signNames` trong `TrafficSignCatalog.kt`; test `everyModelLabelHasName` sẽ báo nếu thiếu.
- Thứ tự ưu tiên đọc/hiển thị dựa vào chữ cái đầu mã (`P`, `W`, `R`, `I`, `S`); mã khác (như `B.8a`) xếp cuối.

## 6. Việc app phải sửa sau khi có model mới

- [Đã làm với v2] Khi thấy `DP.127` hoặc `DP.135`: xóa giới hạn tốc độ đang giữ (`TrafficSceneTracker.speedLimitKmh`).
- [Đã làm với v2] Tự hết hạn giới hạn khi xe đi thêm quá 2 km (GPS) kể từ lúc thấy biển (`speedLimitMaxDistanceMeters`). 2 km là giá trị khởi đầu, **chưa kiểm chứng**. Chưa làm chạm để tắt.
- Có thể yêu cầu biển tốc độ khớp nhãn nhiều khung hình hơn trước khi đổi giới hạn, để giảm nhảy 50 ↔ 40.

## 7. Đánh giá và so sánh model

- So sánh `sign_light_v1` và model mới trên **cùng một tập test quay thật**, cùng `imgsz`, cùng ngưỡng confidence / NMS như app (0.4 / 0.5).
- Báo cáo Precision, Recall, mAP50, mAP50-95 tổng và **theo từng lớp**; xem riêng confusion matrix giữa `P.127*40/50/60/80` và recall các lớp nền xanh.
- Đo thời gian suy luận trên điện thoại (Logcat tag `SignLightAnalyzer` in thời gian trung bình và FPS mỗi 5 giây).
- Ghi lại cấu hình train, seed, danh sách split, phiên bản Ultralytics, hash checkpoint để lặp lại được.
- Không báo số trên val (đã dùng để chọn checkpoint) như kết quả ngoài đường thật.

## 8. Checklist ngắn

- [ ] Giữ các điểm đúng của notebook chuẩn: YOLO11n, `fliplr=0.0`, không lật/xoay offline, không kéo giãn, nhãn dạng mã, `light_*`.
- [ ] Lưu lại số mAP, mAP theo lớp, confusion matrix của lần train (notebook public hiện không có output).
- [ ] Kiểm tra split VNTS có để ảnh gốc và ảnh filter của cùng ảnh ở hai tập khác nhau không.
- [ ] Tạo tập test quay thật bằng điện thoại, không dùng để chọn checkpoint.
- [ ] Thêm dữ liệu: biển tốc độ (cả ở xa), biển nền xanh, ảnh nền không có biển, đèn Việt Nam, `DP.127`, `DP.135`.
- [ ] Đếm mẫu theo lớp; xem confusion matrix giữa `P.127*40/50/60/80` và recall các lớp nền xanh.
- [ ] Nếu dùng Ô 6 gán nhãn tự động, kiểm tra bằng mắt nhãn được thêm.
- [ ] Xuất TFLite đúng hợp đồng mục 5; cập nhật `labels.txt` và `signNames`.
- [ ] Đo lại trên điện thoại và so với `sign_light_v1` trên cùng tập test.
- [ ] Sửa logic hết giới hạn tốc độ trong app (mục 6).
- [ ] Cập nhật link notebook train / xuất mới vào bảng mục 1.

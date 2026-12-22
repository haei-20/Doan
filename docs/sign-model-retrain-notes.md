# Ghi chú model biển báo / đèn và lần train lại

Tài liệu mô tả model biển báo app đang dùng, hợp đồng app đọc model, và các điểm cần lưu ý khi train lại.

Quy ước:
- **[Đã thấy]**: quan sát được khi chạy app.
- **[Đã kiểm tra]**: đọc trực tiếp từ code app.
- **[Nghi ngờ]**: suy luận hợp lý nhưng chưa có thí nghiệm xác nhận.

## 1. Model hiện tại

| Mục | Giá trị |
| --- | --- |
| File | `app/src/main/assets/sign_light_v3.tflite` (YOLO11n), nhãn ở `app/src/main/assets/labels.txt` |
| Lớp | 64 lớp: id 0–51 biển báo, 52–54 `light_green`, `light_red`, `light_yellow`, 55–62 `DP.127`, `DP.135`, `P.127*30/70/90/100/110/120`, 63 `sign_other` |
| `sign_other` | Gom khoảng 35 loại biển VNSign không thuộc danh sách; app bỏ cả box khi lớp cao nhất là `sign_other` |
| Nguồn | Notebook `training/sign_light_v3/train-v3.ipynb` trong repo; thư mục `D:\trainAI3` (`README_model_v3.md`, `release_model_v3/`) nằm ngoài repo |
| Kết quả theo README v3 | Trên tập TEST 792 ảnh (VNSign + S2TLD, không dùng chọn checkpoint): biển chưa học bị gán nhầm thành biển đã biết 0%; đèn vàng LISA gần như không bắt (R 0.01). Tập này chưa phải video quay trên xe |

## 2. Hợp đồng với app — bắt buộc giữ khi xuất model mới [Đã kiểm tra]

App đọc model theo `detection/SignLightDetector.kt`:

| Mục | Yêu cầu |
| --- | --- |
| Định dạng | TFLite float32 |
| Input | `[1, 3, 640, 640]`, RGB 0..1, NCHW, letterbox nền xám 114 |
| Output | `[1, 4 + số lớp, 8400]`: `cx, cy, w, h` chuẩn hóa 0..1 + điểm từng lớp |
| Hậu xử lý trong app | Lọc điểm < 0.25, NMS IoU 0.5 theo lớp, tối đa 50 box |
| Nhãn | `labels.txt`, **đúng thứ tự chỉ số lớp của model** |

- Đổi `imgsz` thì số box (8400) và `INPUT_SIZE` trong `SignLightDetector.kt` phải đổi theo.
- Giữ tên nhãn dạng mã (`P.127*50`, `S.505a*Xe máy`, `W.239b*`...), không dùng tên tiếng Việt làm nhãn model.
- Biển tốc độ phải có dạng `P.127*<số>` để `TrafficSignCatalog.speedLimitKmh` đọc được; `DP.127`, `DP.135` làm app bỏ ngay thẻ giới hạn tốc độ đang giữ.
- Đèn giữ tên `light_red`, `light_yellow`, `light_green`.
- Lớp mới phải thêm tên tiếng Việt vào `signNames` trong `TrafficSignCatalog.kt`; test `everyModelLabelHasName` báo nếu thiếu.
- Thứ tự ưu tiên đọc/hiển thị: biển giới hạn tốc độ và `DP.127`/`DP.135` trước, rồi theo chữ cái đầu mã (`P`, `W`, `R`, `I`/`S`); mã khác xếp cuối.

## 3. Lỗi đã quan sát

1. **[Đã thấy]** Ảnh biển "50/60/80" vẽ bằng font máy tính bị nhận nhầm thành `P.127*40` hoặc `P.124a`; ảnh "40" tổng hợp nhận đúng (confidence ~0.97). Cần kiểm tra lại với ảnh/video biển thật.
2. **[Đã thấy]** Đèn vàng gần như không được nhận (README v3: R 0.01).

## 4. Khi train lại

### Nguyên nhân có thể của nhầm số biển tốc độ — [Nghi ngờ]

- Ít mẫu cho từng mức → cần đếm số box mỗi lớp `P.127*`.
- Biển ở xa chỉ còn vài chục pixel sau khi thu về 640; augment `scale` và mosaic làm biển nhỏ thêm.
- Các lớp chỉ khác nhau ở chữ số.

Hướng thử, đo trên tập test thật: bổ sung ảnh biển tốc độ (cả ở xa); `imgsz` lớn hơn (800–960, chậm hơn trên điện thoại, phải sửa `INPUT_SIZE`); hoặc hai bước: detector phát hiện "biển giới hạn tốc độ" rồi model phân loại nhỏ đọc số trên ảnh crop.

### Dữ liệu cần bổ sung

1. **Video từ chính điện thoại gắn trên xe**, nhiều điều kiện (nắng, ngược sáng, chiều tối, mưa), trích khung hình chứa biển rồi gán nhãn.
2. Ảnh biển tốc độ 40/50/60/80, cả ở xa.
3. Ảnh đèn giao thông Việt Nam (đèn đếm ngược, đèn ngang, đèn mũi tên), nhất là đèn vàng.
4. Ảnh nền không có biển (biển quảng cáo, đèn xe, biển hiệu cửa hàng) để giảm báo nhầm.

### Giữ khi train

YOLO11n, `fliplr=0.0` (biển có chiều), không lật/xoay ảnh offline, không kéo giãn ảnh, nhãn dạng mã, tên đèn `light_*`.

## 5. Đánh giá và so sánh model

- So sánh model hiện tại và model mới trên **cùng một tập test quay thật**, cùng `imgsz`, cùng ngưỡng confidence / NMS như app (0.25 / 0.5); tập này không dùng để chọn checkpoint.
- Báo Precision, Recall, mAP50, mAP50-95 tổng và **theo từng lớp**; xem riêng confusion matrix giữa `P.127*40/50/60/80` và recall đèn vàng.
- Đo thời gian suy luận trên điện thoại (Logcat tag `SignLightAnalyzer` in thời gian trung bình và FPS mỗi 5 giây).
- Ghi lại cấu hình train, seed, danh sách split, phiên bản Ultralytics, hash checkpoint để lặp lại được.

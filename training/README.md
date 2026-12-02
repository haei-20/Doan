# training: Huấn luyện model biển báo và đèn giao thông

## Tổng quan

Thư mục chứa notebook Kaggle dùng để huấn luyện lại model nhận diện biển báo và đèn giao thông (YOLO11n) mà ứng dụng đang dùng (`sign_light_v3.tflite`). Model phát hiện xe là YOLO11n pretrained trên COCO của Ultralytics, nhóm không huấn luyện lại; cách xuất lại model này ở mục cuối.

Đặc tả đầu vào, đầu ra của model và kết quả đánh giá được ghi ở [docs/sign-model-retrain-notes.md](../docs/sign-model-retrain-notes.md). Tài liệu này mô tả cách chạy lại notebook và đưa model mới vào ứng dụng.

| File | Nội dung |
| --- | --- |
| `sign_light_v3/train-v3.ipynb` | Phiên bản 3: gộp dữ liệu, huấn luyện, đánh giá và xuất model. So với phiên bản 2, có thêm lớp `sign_other` gom các biển ngoài danh sách |

## Chuẩn bị trên Kaggle

- **Môi trường:** Accelerator GPU T4 x2, bật Internet để cài thư viện.
- **Dữ liệu đầu vào** (Add Input):
  1. Output của notebook chuẩn bị dữ liệu phiên bản 2 (`v2data.zip`).
  2. Output của notebook A3 (`vnsign_v3.zip`, dữ liệu VNSign phiên bản 3).
  3. Notebook huấn luyện phiên bản 2, dùng để so sánh kết quả (không bắt buộc).
  4. Dataset ảnh tự chụp có tên bắt đầu bằng `anh-test`, để xem kết quả trực quan (không bắt buộc).
- **Cách chạy:** Save Version, chọn Save & Run All. Thời gian huấn luyện giới hạn 9 giờ, toàn bộ notebook khoảng 10 giờ, nằm trong giới hạn 12 giờ của Kaggle.

Thiếu một trong hai bộ dữ liệu bắt buộc thì notebook dừng ngay ở bước đầu.

## Quy trình

| Bước | Nội dung |
| --- | --- |
| 1. Chuẩn bị dữ liệu | Gộp dữ liệu phiên bản 2 với dữ liệu VNSign phiên bản 3, kiểm tra đủ 64 lớp và đúng vị trí các lớp đèn và lớp `sign_other` |
| 2. Huấn luyện | Khởi tạo từ trọng số YOLO11n pretrained, ưu tiên chạy trên 2 GPU, tự chuyển sang 1 GPU nếu lỗi |
| 3. Đánh giá | Chấm điểm với cùng ngưỡng ứng dụng đang dùng, theo nhóm lớp và từng lớp, trên tập kiểm tra VNSign và S2TLD; so sánh với model phiên bản 2; tính mAP50 và mAP50-95 |
| 4. Xuất model | Xuất ONNX và TFLite, kiểm tra kích thước đầu vào, đầu ra, so sánh kết quả giữa bản gốc và bản TFLite, tính sha256, đóng gói kết quả |

### Cấu hình huấn luyện

| Tham số | Giá trị | Lý do |
| --- | --- | --- |
| Kích thước ảnh | 640 | Khớp đầu vào model trong ứng dụng |
| Thời gian huấn luyện | Tối đa 9 giờ, số epoch tự tính theo thời gian; dừng sớm sau 30 epoch không cải thiện | Kaggle giới hạn mỗi phiên 12 giờ |
| Lật ngang | Tắt | Lật ảnh làm đổi nghĩa biển cấm rẽ trái, rẽ phải |
| Biến đổi màu (hue) | Rất nhỏ | Để màu đỏ, vàng, xanh của đèn không bị lẫn nhau |
| Batch | 64 trên 2 GPU, 32 trên 1 GPU | |
| Seed | 0 | Tái lập kết quả |

## Kết quả đầu ra

Notebook đóng gói kết quả vào `release_model_v3.zip` trong thư mục Output:

| File | Nội dung |
| --- | --- |
| `sign_light_v3.tflite` | Model dùng cho ứng dụng (float32) |
| `labels.txt` | Tên lớp, mỗi dòng một lớp, đúng thứ tự chỉ số lớp của model |
| `sign_light_v3.pt`, `sign_light_v3.onnx` | Trọng số tốt nhất và bản ONNX |
| `model_info.json`, `classes.json` | Thông tin model (tiền xử lý, hậu xử lý, tham số huấn luyện, sha256, kết quả đánh giá) và danh sách lớp |
| `metrics_v3.json` và các biểu đồ | Kết quả đánh giá, đồ thị huấn luyện, ma trận nhầm lẫn |

Nếu bước xuất model lỗi, trọng số đã huấn luyện vẫn còn trong Output và có thể xuất lại ở một notebook riêng.

## Đưa model mới vào ứng dụng

1. Giải nén `release_model_v3.zip`.
2. Chép `sign_light_v3.tflite` và `labels.txt` vào `app/src/main/assets/`, ghi đè bản cũ. Hai file phải lấy từ cùng một lần xuất để thứ tự lớp khớp nhau.
3. Nếu thêm hoặc đổi lớp, cập nhật tên tiếng Việt tương ứng của biển báo trong package `detection` của ứng dụng.
4. Cập nhật `docs/sign-model-retrain-notes.md` và bảng mô hình trong [README gốc, mục Tech Stack](../README.md#3-tech-stack), build lại ứng dụng và chạy instrumented test của model biển báo.

## Model phát hiện phương tiện

Model phát hiện xe (`vehicle_yolo11n.tflite`) là YOLO11n pretrained trên COCO, không huấn luyện lại. Bản đang dùng được xuất bằng Ultralytics 8.4.208: input `[1,3,640,640]`, output `[1,84,8400]`, float32, sha256 `5d5e7f57104133773e59d5e5197600d3847426f3260d349fd6c63e83bca066e8`.

Xuất lại trên Kaggle hoặc máy có Python:

```python
!pip install ultralytics
from ultralytics import YOLO
YOLO("yolo11n.pt").export(format="tflite", imgsz=640)
```

Ultralytics từ 8.4.83 lưu thẳng `yolo11n.tflite`. Đổi tên thành `vehicle_yolo11n.tflite`, chép vào `app/src/main/assets/`, build lại ứng dụng, rồi cập nhật phiên bản Ultralytics và sha256 ở đoạn trên. Model phải là bản float32.

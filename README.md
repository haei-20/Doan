# Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình

Đồ án xây dựng hệ thống hỗ trợ lái xe từ một camera RGB phía trước: nhận diện phương tiện/người đi bộ, ước lượng độ sâu tuyệt đối theo mét, theo dõi vật thể và tính Time-To-Collision (TTC) để đưa ra cảnh báo. Nhánh nhận diện biển báo Việt Nam và đèn giao thông hoạt động song song.

## Trạng thái và phạm vi

Repository hiện gồm:

- **Ứng dụng Android** (Kotlin, Jetpack Compose, CameraX): các màn hình home, driving, summary, history, trip detail và settings; camera preview; GPS và tốc độ thời gian thực trên HUD; cảnh báo bằng giọng nói tiếng Việt và rung với hai mức `ATTENTION`, `DANGER`; đồng bộ bắt đầu/kết thúc hành trình và lịch sử với backend; hàng đợi cảnh báo offline (Room + WorkManager).
- **Backend** `backend/` (FastAPI, SQLAlchemy, PostgreSQL): API `/health`, quản lý hành trình (`/trips`, `/trips/{trip_id}`, `/trips/{trip_id}/end`) và sự kiện cảnh báo (`/trips/{trip_id}/warnings`); hai bảng `trips`, `warning_events`.
- **Notebook** nghiên cứu nhận diện biển báo và notebook fine-tune trên Kaggle.

App **đã tích hợp nhánh biển báo/đèn giao thông**: model YOLO11n `sign_light_v1.tflite` (55 lớp: 52 biển báo + `light_green/red/yellow`) chạy bằng LiteRT trên khung hình CameraX, vẽ bbox, hiển thị biển đang thấy và trạng thái đèn trên HUD, đọc tên biển mới bằng giọng nói. App không cảnh báo vượt đèn đỏ hay quá tốc độ: hai chức năng này nằm ngoài phạm vi đồ án vì cần thêm nhiều yếu tố (hướng đi, vạch dừng/giao lộ, hiệu lực biển theo đoạn đường) mới xác định đúng. Mã nằm trong `app/src/main/java/.../detection/`.

App **chưa có** nhánh va chạm: chưa có detection phương tiện, độ sâu, tracking hay TTC. Pipeline PHENIKAA → fine-tune YOLO11-dist → tracking → TTC → cảnh báo dưới đây là **phương án phát triển đã thống nhất**, chưa phải xác nhận các chức năng này đã tích hợp hoặc được đánh giá trong app.

Phạm vi nhánh cảnh báo va chạm gồm ba lớp:

| ID mục tiêu | Lớp | Ý nghĩa |
| --- | --- | --- |
| 0 | Car | Ô tô |
| 1 | Rider | Người điều khiển xe máy/xe đạp, theo quy ước annotation PHENIKAA |
| 2 | Pedestrian | Người đi bộ |

Lane/drivable-area detection là hướng mở rộng, không thuộc luồng tính TTC chính. Đếm phương tiện có thể tận dụng track trong giai đoạn sau; không mở rộng số lớp của mô hình khoảng cách trong phạm vi hiện tại.

## Kiến trúc dự kiến

```text
Camera hành trình phía trước
        ├── YOLO11-dist: detection + độ sâu Z_camera
        │       ↓
        │   ByteTrack hoặc DeepSORT
        │       ↓
        │   Lịch sử Z(t) theo track và timestamp
        │       ↓
        │   Vận tốc tương đối → TTC → đánh giá nguy cơ
        │       ↓
        │   Cảnh báo thích ứng → HUD / âm thanh / log sự kiện
        │
        └── Nhận diện biển báo / đèn tín hiệu → cảnh báo liên quan

Ứng dụng: hiển thị video, bbox, ID, độ sâu, TTC (dự kiến).
Backend: lưu hành trình, sự kiện cảnh báo và thống kê (đã có API).
```

## Mô hình kế thừa và phần nhóm xây dựng

Nhóm sử dụng [YOLO11-distance-estimation của daflh](https://github.com/daflh/yolo11-distance-estimation), với bản mã tham chiếu tại `D:\my_git\yolo11-distance-estimation`. Trọng số khởi đầu dự kiến là `yolo11n-dist_ep200 (1).pt`, được tác giả huấn luyện trên KITTI và hiện có tại thư mục tham chiếu.

Mô hình bổ sung nhánh `cv4` vào detection head để dự đoán một giá trị khoảng cách cho mỗi detection. Nhánh này kết hợp đặc trưng ảnh với chiều cao và đường chéo bbox. Trong mã nguồn, `cv2` là nhánh bbox, `cv3` là nhánh phân lớp; cần theo mã thực tế khi đối chiếu mô tả trong README gốc.

Theo mô tả của tác giả, loss khoảng cách dùng Weighted MSE ưu tiên vật thể gần. Nhóm giữ nguyên kiến trúc và cách tính loss trong bản mã gốc khi fine-tune; thay dữ liệu, ánh xạ lớp và ghi nhận các tham số huấn luyện theo từng thí nghiệm. Mô hình dự đoán **một giá trị độ sâu**, không dự đoán đồng thời cả `dx, dy, dz`.

| Thành phần | Nguồn / trách nhiệm |
| --- | --- |
| Detection, bbox, khoảng cách tuyệt đối | YOLO11-dist của tác giả, fine-tune trên PHENIKAA |
| Chuyển đổi PHENIKAA, ánh xạ lớp, kiểm chứng nhãn | Nhóm xây dựng |
| Tracking, vận tốc tương đối, TTC | Nhóm xây dựng / tích hợp tracker |
| Đánh giá nguy cơ, cảnh báo thích ứng | Nhóm xây dựng |
| HUD, âm thanh, lưu trữ và thống kê | Nhóm xây dựng |
| Nhận diện biển báo và đèn giao thông | Nhánh riêng của nhóm |

## 1. Chuẩn hóa PHENIKAA

Sử dụng ảnh camera trước `CAM_P_F`, annotation 3D và calibration từ [PHENIKAA devkit](https://github.com/phenikaa-dataset/phenikaa-devkit/tree/main/). Tham khảo [các tutorial chiếu 3D lên ảnh](https://github.com/phenikaa-dataset/phenikaa-devkit/tree/main/tutorials) khi xây dựng bộ chuyển đổi.

1. Ghép đúng sequence, frame, timestamp, ảnh, annotation và calibration của camera.
2. Xác minh hệ tọa độ annotation, thứ tự kích thước hộp 3D, rotation và điểm tham chiếu vật thể. Không mặc định annotation đã nằm trong hệ camera hoặc luôn dùng tâm hình học.
3. Chuyển điểm tham chiếu và tám đỉnh hộp 3D sang camera bằng chuỗi biến đổi đúng chiều. Với vector cột: `p_camera = T_camera_from_source × p_source`. Nghịch đảo extrinsic nếu dữ liệu cung cấp chiều ngược lại.
4. Dùng intrinsic và mô hình distortion/rectification tương ứng với ảnh để chiếu các đỉnh lên ảnh. Xử lý các cạnh cắt mặt phẳng gần trước khi tính bbox; không chia trực tiếp cho độ sâu âm hoặc bằng 0.
5. Lấy bbox bao hình chiếu, cắt theo biên ảnh, loại hộp suy biến/không thấy được và ghi nhận quy tắc visibility, occlusion, truncation.
6. Giữ ba lớp mục tiêu với `0 < Z_camera <= 100 m`. Lưu bảng ánh xạ tên lớp thực tế của PHENIKAA; không tự gộp Truck, Bus hoặc lớp chưa xác minh vào Car.
7. Xuất nhãn 8 cột, kiểm tra hợp lệ và xem ảnh overlay trước khi huấn luyện.

```text
class_id x_center y_center width height dx dy dz
```

- Bốn giá trị bbox chuẩn hóa theo chiều rộng/cao ảnh, nằm trong `[0, 1]`; `width`, `height` phải dương.
- `dx = X_camera`, `dy = Y_camera`, `dz = Z_camera`, đơn vị mét; `dx`, `dy` có thể âm.
- `dz` là độ sâu theo trục trước camera, khác khoảng cách Euclidean `sqrt(dx² + dy² + dz²)` và khác khoảng hở từ cản xe tới bề mặt vật thể.
- Lưu nhãn khoảng cách theo mét; không chia sẵn cho 100 khi xuất file. Loss của fork có bước chuẩn hóa nội bộ.
- LiDAR/annotation/calibration được dùng để tạo ground truth; suy luận dự kiến chỉ nhận ảnh RGB.

Chia train/validation/test **theo sequence trước khi xuất dữ liệu**. Mọi frame và mẫu dẫn xuất từ cùng sequence phải ở cùng một tập. Lưu manifest split, seed và số ảnh/vật thể mỗi lớp; không dùng test để chọn checkpoint hoặc ngưỡng cảnh báo.

## 2. Fine-tune YOLO11-dist

- Dùng fork của tác giả với task `dist`; gói Ultralytics tiêu chuẩn không mặc nhiên hỗ trợ nhãn và head tùy biến này.
- Khởi tạo từ checkpoint KITTI, cấu hình ba lớp theo bảng ID mục tiêu. Kiểm tra log nạp trọng số vì nhánh phân lớp thay đổi kích thước; không giả định mọi tensor đều được chuyển nguyên vẹn.
- Cố định `use_euclidean=False`, `max_dist=100.0` xuyên suốt train, validation, test và inference.
- Giữ nguyên nhánh khoảng cách và loss. Ghi lại checkpoint, commit fork, cấu hình, seed, kích thước ảnh, batch, learning rate, số epoch, augmentation và chính sách freeze.
- Kiểm tra augmentation hình học có làm sai quan hệ kích thước ảnh–độ sâu không. Fork có cơ chế `close_dist_sensitive`; cần kiểm tra cấu hình và thời điểm kích hoạt thay vì mặc định mọi augmentation luôn an toàn.
- Chạy thử dữ liệu và một lượt huấn luyện ngắn trước khi chạy đầy đủ. Không tuyên bố fine-tune thành công khi chưa có checkpoint và log kiểm chứng.

Predictor của fork đã nhân đầu ra với `max_dist` để trả về mét. Khi tích hợp cần xác minh hợp đồng đầu ra của backend/export cụ thể và tránh nhân 100 lần thứ hai.

## 3. Tracking, chuyển động và TTC

ByteTrack hoặc DeepSORT gán ID cho detection và lưu lịch sử `(timestamp, Z_camera, confidence)` của từng track. Giữ liên kết đúng giữa bbox và khoảng cách qua NMS, lọc detection và tracker.

Ước lượng độ dốc `dZ/dt` từ lịch sử đã làm mượt, với timestamp thực và thời gian tính bằng giây:

```text
v_closing = -dZ/dt              # m/s; dương khi đang tiếp cận
TTC_proxy = Z_camera / v_closing # giây, khi v_closing > epsilon
```

Nếu chưa đủ lịch sử, mất track, nhảy ID hoặc không tiếp cận, trả trạng thái TTC không hợp lệ hoặc vô hạn theo hợp đồng dữ liệu; không gán TTC bằng 0. Reset lịch sử khi có dấu hiệu đổi ID hoặc độ sâu bất thường.

`TTC_proxy` là xấp xỉ theo độ sâu và giả thiết tốc độ tiếp cận ổn định. Đây chưa phải thời gian va chạm hình học chính xác: `Z_camera` đo tới điểm tham chiếu vật thể, chưa trừ vị trí camera/cản xe hoặc kích thước vật thể. Chỉ xét cảnh báo sau khi kết hợp vùng phía trước có nguy cơ giao cắt, độ ổn định track, khoảng cách, lớp và confidence. Không coi mọi vật thể có TTC nhỏ là chắc chắn va chạm.

## 4. Cảnh báo và nhánh biển báo/đèn

Cảnh báo dự kiến có bốn mức: an toàn, chú ý, cảnh báo, nguy hiểm cao. Ngưỡng theo TTC, khoảng cách và lớp cần được hiệu chỉnh trên validation, có hysteresis/cooldown để giảm cảnh báo nhấp nháy và lặp âm thanh. Ghi log timestamp, track ID, lớp, độ sâu, TTC và mức nguy cơ.

Nhánh biển báo/đèn có dữ liệu và mô hình riêng. Các nguồn nghiên cứu ban đầu trong README cũ gồm Vietnam Traffic Sign Detection (Kaggle) và dronefreak/LISA-Traffic-Lights (Hugging Face); đây chưa phải xác nhận đã chốt bộ dữ liệu cuối cùng hoặc đã có kết quả huấn luyện. Cần kiểm tra taxonomy và độ phù hợp với giao thông Việt Nam trước khi chọn dữ liệu.

Phát hiện đèn đỏ chỉ cho biết trạng thái đèn, không kết luận vi phạm. Phát hiện vượt đèn đỏ và cảnh báo quá tốc độ **nằm ngoài phạm vi đồ án**: vượt đèn đỏ cần liên kết đèn với hướng di chuyển, vạch dừng/giao lộ và diễn biến theo thời gian; quá tốc độ cần xác định đúng hiệu lực biển giới hạn theo đoạn đường và làn.

## 5. Đánh giá

So sánh checkpoint gốc và checkpoint fine-tune trên **cùng tập test PHENIKAA**, cùng tiền xử lý, phạm vi độ sâu và quy tắc ghép detection–ground truth.

| Nhóm | Chỉ số / quy tắc |
| --- | --- |
| Detection | Precision, Recall, mAP50, mAP50-95; báo cáo theo lớp |
| Khoảng cách | MAE (m), RMSE (m), MRE (%), đối chiếu `Z_camera` thật |
| Tracking | MOTA/IDF1 khi có GT ID theo thời gian; nếu không có, mô tả cách đo tỷ lệ giữ ID trên mẫu đã kiểm chứng |
| TTC/cảnh báo | Precision/Recall/F1 theo định nghĩa sự kiện nguy hiểm; độ trễ cảnh báo trên video có nhãn tham chiếu |
| Vận hành | FPS và độ trễ toàn pipeline trên thiết bị thực tế |

Khoảng cách được đánh giá trên các cặp dự đoán–GT ghép một-một, đúng lớp và đạt ngưỡng IoU công bố, ví dụ 0.5. Báo cáo số cặp hợp lệ, số GT bị bỏ sót và tỷ lệ ghép; không dùng sai số khoảng cách thấp để che giấu Recall thấp. Có thể phân tích theo dải `(0, 10]`, `(10, 30]`, `(30, 50]`, `(50, 100]` m.

Checkpoint KITTI dùng taxonomy khác: cấu hình tham chiếu có `Pedestrian=0`, `Car=1`, `Cyclist=5`; cần đọc thêm `model.names` của checkpoint thực tế. Baseline phải ánh xạ về ID mục tiêu trước khi tính metric. `Cyclist → Rider` chỉ là quy ước so sánh có giới hạn vì không bao phủ đầy đủ Rider của PHENIKAA; công bố giới hạn này và kết quả từng lớp. Không sửa head hoặc huấn luyện baseline rồi gọi đó là checkpoint gốc.

README tác giả báo cáo **MAE 0.981 m, MRE 4.48% trên KITTI**. Đây là số tham khảo do tác giả công bố, không phải kết quả của nhóm hay baseline đã đo trên PHENIKAA. Hiện chưa có số liệu PHENIKAA được xác nhận trong tài liệu này.

## Cấu trúc hiện có và hướng dẫn làm việc

```text
Doan/
├── app/                    # Ứng dụng Android hiện có
├── backend/                # API FastAPI + PostgreSQL cho hành trình và cảnh báo
├── docs/                   # Chuẩn đầu ra AI, kịch bản demo, checklist kiểm thử
├── gradle/                 # Gradle wrapper và cấu hình phiên bản
├── kaggle/                 # Notebook và script fine-tune YOLO11-dist trên Kaggle
├── *.ipynb                 # Notebook nghiên cứu
├── README.md               # Mô tả và kế hoạch dự án
├── CLAUDE.md               # Điểm vào hướng dẫn trợ lý
└── .claude/
    ├── project-context.md  # Phạm vi, quy ước và mã tham chiếu
    └── workflow.md         # Quy trình dữ liệu, thí nghiệm và đánh giá
```

Mở repository trong Android Studio để làm việc với app. Backend đọc cấu hình kết nối PostgreSQL từ biến môi trường theo `backend/.env.example` (`APP_ENV`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`); không commit file `.env` thật. Việc chuẩn bị PHENIKAA và huấn luyện thuộc môi trường Python của fork tham chiếu, tách khỏi quy trình build Android. Chưa chốt định dạng mô hình triển khai trên Android; cần kiểm chứng giữ đúng nhánh distance khi export và tích hợp.

### Địa chỉ backend và chạy thử ngoài đường (ngrok)

App đọc địa chỉ backend từ `local.properties` (không commit), dòng `api.baseUrl=...`; không khai báo thì dùng `http://10.0.2.2:8000/` (emulator). Đổi địa chỉ xong phải build và cài lại APK.

- Cùng Wi-Fi với máy tính: `api.baseUrl=http://<IP máy tính>:8000/`.
- Điện thoại dùng 4G ngoài đường: backend chạy trên máy tính ở nhà và được mở ra Internet qua ngrok.
  1. Cài ngrok (`winget install Ngrok.Ngrok`), lưu authtoken: `ngrok config add-authtoken <token>`.
  2. Lấy domain tĩnh miễn phí ở dashboard ngrok (mục Domains), đặt `api.baseUrl=https://<domain>/`, build và cài APK.
  3. Mỗi lần đi test chạy `.\run-public.ps1` ở thư mục repo: script bật PostgreSQL nếu đang tắt, bật backend ở cửa sổ riêng (cổng 8000) và mở ngrok tới domain trên. Kiểm tra bằng `https://<domain>/health`.

Máy tính phải bật (không ngủ) và giữ cả hai cửa sổ trong suốt lúc test. Mất kết nối thì cảnh báo vẫn được lưu offline và gửi lại sau, nhưng đăng nhập, bắt đầu và kết thúc hành trình sẽ lỗi.

## Fine-tune trên Kaggle

Notebook tự chứa: [phenikaa_yolo11_dist_finetune.ipynb](kaggle/phenikaa_yolo11_dist_finetune.ipynb).

Bản import có đánh số **22 ô code chạy lần lượt**: [phenikaa_kaggle_tung_o.ipynb](kaggle/phenikaa_kaggle_tung_o.ipynb). Chạy các ô 01 → 22; các ô định nghĩa hàm cũng phải chạy trước ô gọi hàm.

1. Import notebook vào Kaggle, bật GPU và Internet.
2. Add Input dữ liệu PHENIKAA gốc đã giải nén và `yolo11n-dist_ep200 (1).pt` của tác giả.
3. Phần 1 đã điền tên input theo giao diện Kaggle: dataset `phenika`, calibration `phnika2`, Models `yolo11n-doan`. Phần 2 tìm đường dẫn thật dưới `/kaggle/input`, hỗ trợ cả mount ngắn và mount có owner/version. Nếu có nhiều bản, đặt `RAW_ROOT_OVERRIDE`, `CALIB_ROOT_OVERRIDE` hoặc `WEIGHTS_OVERRIDE` cụ thể.
4. Chạy bước chuyển đổi và xem overlay trước khi tiếp tục smoke train 1 epoch và fine-tune.
5. Tải file `phenikaa_finetune_<run_id>.zip` từ output; chứa checkpoint, cấu hình, split manifest và thông tin môi trường.

Dữ liệu đầu vào cần theo schema devkit: `<sequence>/camera/CAM_P_F/<timestamp>.jpg` và `<sequence>/label/<timestamp>.txt`, với nhãn gốc `x y z l w h yaw class`. Cấu trúc đã được đối chiếu với `D:\my_git\Doan\Mini Dataset`. Chỉ chuyển các cặp ảnh–nhãn có timestamp khớp chính xác, không coi ảnh chưa có annotation là nền. Calibration gồm `Camera_Intrinsics.json` và `Sensor_Extrinsics.json`, cần Add Input riêng nếu chưa kèm dữ liệu. Cần ít nhất ba sequence để tách train/val/test; không chia frame cùng sequence sang nhiều tập.

Notebook giữ nguyên head và loss tác giả, thêm adapter validation để tránh fitness vô hạn khi chưa có cặp depth hợp lệ và giữ đúng cặp GT–prediction một-một khi tính sai số khoảng cách. Các tham số 50 epoch, batch 8, learning rate `1e-4` là cấu hình khởi đầu, chưa phải thiết lập đã tối ưu. Test mặc định tắt; notebook chưa triển khai so sánh tự động với baseline KITTI 7 lớp.

Notebook chia thành 12 phần: cấu hình → tìm input → cài fork → kiểm tra checkpoint/calibration → chuyển nhãn → kiểm tra dữ liệu → xem overlay → smoke train → fine-tune → xem validation → test → đóng gói. Hàm helper được tách thành cell Python theo chức năng, chạy trực tiếp từ trên xuống; không cần upload helper riêng.

Mã nguồn nằm trong [resolve_inputs.py](kaggle/resolve_inputs.py), [prepare_phenikaa.py](kaggle/prepare_phenikaa.py) và [train_distance.py](kaggle/train_distance.py). Sau khi chỉnh helper, chạy `python kaggle/build_notebook.py` để cập nhật notebook. Chạy `python -m unittest discover -s kaggle -p "test_*.py" -v` trong môi trường có NumPy/OpenCV để kiểm tra input, converter và tính nhất quán của các cell notebook.

## Nguồn tham khảo

- [YOLO11-distance-estimation](https://github.com/daflh/yolo11-distance-estimation): kiến trúc, pretrained KITTI và kết quả do tác giả công bố. Bản local được đối chiếu tại commit `e206b0db5fb2df49a0c3d35b6d0fbdc6afd93305`; các sửa đổi local có thể khác commit này.
- [PHENIKAA devkit](https://github.com/phenikaa-dataset/phenikaa-devkit/tree/main/): dữ liệu, calibration và quy trình trực quan hóa hình chiếu.

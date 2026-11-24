# Quy trình triển khai và tiêu chí kiểm chứng

Tài liệu này hướng dẫn các công việc tương lai khi được giao; không tự động cho phép sửa app hoặc triển khai toàn bộ pipeline trong một yêu cầu viết tài liệu. Phương án YOLO11-dist/PHENIKAA cũ (chuyển đổi dữ liệu, fine-tune, baseline KITTI) đã bị bỏ; notebook `kaggle/` của nó đã xóa khỏi repo ngày 2026-11-15, còn trong lịch sử git.

Trạng thái (2026-11-10): mã `collision/` đã có và qua unit test JVM; file model đã có trong repo; **chưa chạy trên điện thoại, chưa đo sai số khoảng cách thật**. Mọi ngưỡng là giá trị khởi đầu, chưa hiệu chỉnh.

## A. Xuất và đặt model

1. Trên Kaggle (hoặc máy có Python): `pip install ultralytics`, rồi `YOLO("yolo11n.pt").export(format="tflite", imgsz=640)`.
2. Ultralytics từ 8.4.83 xuất qua LiteRT và lưu thẳng `yolo11n.tflite` (đã thử với 8.4.208 trên Kaggle: input `(1, 3, 640, 640)`, output `(1, 84, 8400)`, 10.3 MB); bản cũ hơn lưu `yolo11n_saved_model/yolo11n_float32.tflite`. Đổi tên file đó thành `vehicle_yolo11n.tflite`, chép vào `app/src/main/assets/`. Phải là float32; detector tự nhận input NCHW `[1,3,S,S]` hoặc NHWC `[1,S,S,3]`, output `[1,84,N]` hoặc `[1,N,84]`.
3. File model `.tflite` của app được commit vào Git giống model biển báo (người dùng chọn 2026-11-10). Bản hiện tại: Ultralytics 8.4.208, sha256 `5d5e7f57104133773e59d5e5197600d3847426f3260d349fd6c63e83bca066e8`. Xuất lại thì cập nhật hai thông tin này.
4. Build lại app. Kiểm tra: không còn thông báo "Chưa có model phát hiện xe (vehicle_yolo11n.tflite), cảnh báo va chạm đang tắt", và hộp xe xuất hiện trên overlay. Thiếu model thì nhánh biển báo vẫn chạy.

## B. Hiệu chỉnh tiêu cự và vị trí camera

Mục đích: tìm `f` (pixel) cho `d = f × H / h`, và (tuỳ chọn) chiều cao camera cùng đường chân trời để app đo `H` riêng cho từng đối tượng thay `H` trung bình của lớp (trẻ em, xe cao). Chưa hiệu chỉnh thì `f = 0.75 × cạnh dài ảnh camera`, sai số theo từng máy; HUD ghi "chưa hiệu chỉnh" và cảnh báo gửi backend mang `focal_calibrated = false`.

1. Gắn điện thoại **nằm ngang** đúng vị trí sẽ dùng khi lái (giữa kính, nhìn thẳng). Màn hiệu chỉnh và màn lái xe cùng khoá hướng ngang (`ui/Orientation.kt`, từ 2026-11-24); trước đó màn hiệu chỉnh xoay theo máy, hiệu chỉnh lúc máy dọc thì vị trí camera không dùng được khi lái, cần hiệu chỉnh lại. Không đổi zoom/camera sau khi hiệu chỉnh; đổi máy hoặc camera thì hiệu chỉnh lại.
2. Đặt một xe đứng yên phía trước ở khoảng cách đã biết `d` trong 2–50 m, đo bằng thước dây hoặc thước laser từ điểm mà bạn định coi là camera tới xe. Ghi lại cách đo. Nên dùng khoảng cách trung bình (10–20 m) để sai số đo chiếm tỷ lệ nhỏ.
3. Mở **Cài đặt → Hiệu chỉnh khoảng cách**, nhập `d` rồi bấm **Hiệu chỉnh**. App tự chọn xe: xe phía trước trong vùng làn, không có thì phương tiện (không tính người) có hộp cao nhất (`collision/CalibrationMeasurement.kt`). App lấy trung bình `h` của track đó trong tối đa 10 khung gần nhất (cần ít nhất 3 khung), từ chối nếu khung nào trong số đó có hộp chạm mép trên/dưới, rồi tính `f = d × h / H` và lưu `AppSettings.calibratedFocalPx`. Đảm bảo chỉ có đúng xe cần đo trong vùng làn.
4. Đo chiều cao thật của xe mẫu (mặt đường tới nóc) bằng thước và nhập vào **Chiều cao xe mẫu**; để trống thì app dùng `H` của lớp (ô tô 1.5 m). Sai số `H` truyền thẳng vào `f` và vào mọi khoảng cách sau đó (ví dụ `H` lệch 10% → khoảng cách lệch ~10%), nên đo thật tốt hơn dùng giá trị trung bình.
5. Đo chiều cao camera so với mặt đường và nhập vào **Chiều cao camera**. App tính đường chân trời `= đáy hộp − h × h_cam / H_xe` từ cùng các khung hình, lưu `AppSettings.cameraGeometry`, từ đó đo `H` theo từng track (`project-context.md`, dòng "Chiều cao đo theo track") và đặt đường chân trời cho vùng làn. Để trống thì không đo `H` theo track và xoá vị trí camera cũ. Đổi góc gắn hoặc xoay máy dọc/ngang thì hiệu chỉnh lại.
6. Đo khoảng cách ngang từ điện thoại tới cản trước (mũi) xe mình và nhập vào mục **Đầu xe** của màn hiệu chỉnh (bấm **Lưu khoảng cách đầu xe**; mặc định 2.0 m). Khoảng cách xe mẫu ở bước 2 vẫn đo từ camera; giá trị đầu xe chỉ trừ khi lái để cảnh báo và TTC tính tới mũi xe.
7. Kiểm tra lại bằng mục C trước khi dùng `f` cho kết luận nào. Với `H` theo track, thử thêm người cao khác nhau (hoặc vật đứng có chiều cao đã đo) đứng yên ở khoảng cách đã biết; nhãn trên overlay ghi `cao … m` khi đang dùng `H` đo.

Giới hạn của `H` theo track: giả định mặt đường phẳng và camera không nghiêng ngang. Mỗi mẫu nhạy với góc nghiêng của xe (lệch 1° → sai khoảng `δθ × d / h_cam`, ~13% ở 10 m với `h_cam = 1.3 m`); median giảm nhiễu do xóc nhưng không sửa được đường chân trời hiệu chỉnh sai. Người đứng trên vỉa hè cao hơn mặt đường bị ước lượng cao hơn (vỉa 15 cm, `h_cam = 1.3 m` → ~13%), nên bị báo xa hơn. Đáy hộp bị nắp capo che ở gần thì mẫu sai; vì vậy chỉ nhận mẫu ở 4–20 m. TTC gần như không phụ thuộc `H` (`d` và tốc độ tiếp cận cùng nhân một tỉ lệ), nên `H` theo track chủ yếu sửa con số khoảng cách và cảnh báo khoảng cách.

## C. Đánh giá độ chính xác khoảng cách

Chỉ báo số sau khi có phép đo thật. Không điền số của YOLO11-dist/KITTI vào bảng kết quả.

1. Chọn tập khoảng cách đã biết (ví dụ 5, 10, 15, 20, 30, 40 m) bằng thước đo; ghi cách đo và sai số đo ước tính. Dùng xe đứng yên, nhiều loại (ô tô, xe máy, xe tải/buýt nếu có), nhiều xe cùng loại.
2. Với mỗi cặp (xe, khoảng cách), ghi `d_thật` và `d_đo` (giá trị làm mượt hiển thị ổn định, hoặc trung bình N khung; nêu rõ chọn cách nào và áp dụng nhất quán). Tách tập dùng hiệu chỉnh `f` khỏi tập đánh giá.
3. Chỉ tính các cặp ghép được một-một, đúng lớp, đo được (hộp không chạm mép, `h ≥ 8` px, `d ≤ 150` m). Báo số cặp hợp lệ và số mẫu bị bỏ (không đo được / không phát hiện); không dùng sai số thấp để che Recall thấp.
4. Chỉ số: `MAE = mean(|d_đo - d_thật|)`, `RMSE = sqrt(mean((d_đo - d_thật)²))`, `MRE(%) = 100 × mean(|d_đo - d_thật| / d_thật)`.
5. Báo cáo theo lớp và theo dải khoảng cách `(0, 10]`, `(10, 20]`, `(20, 30]`, `(30, 50]` m. Ô không có cặp nào ghi `N/A`, không thay bằng 0.
6. Ghi môi trường: máy, camera, `f` đã dùng (đã hiệu chỉnh hay mặc định), độ phân giải khung hình, ánh sáng.

## D. Tracking và hợp đồng đầu ra

Đã cài (`collision/VehicleTracker.kt`, `VehicleFrame.kt`, `CollisionSceneState.kt`); hợp đồng dữ liệu ở `docs/ai-output-interface.md` mục 3.

- Ghép tham lam theo IoU giảm dần, IoU ≥ 0.25, chỉ trong cùng nhóm lớp. Track ID tăng dần, không dùng lại; xác nhận sau 3 lần thấy; xoá khi mất > 1000 ms theo timestamp khung hình. Lớp của track là lớp có tổng confidence cao nhất.
- Không có đầu ra X/Y: khoảng cách là một scalar `d` từ chiều cao hộp. Giữ đúng liên kết hộp–khoảng cách qua NMS và tracker.
- Dùng timestamp thực của khung hình; không chia chênh lệch khoảng cách cho FPS danh nghĩa. Không dùng khung hình tương lai.
- Mẫu khoảng cách lệch > 50% so với giá trị mượt bị bỏ; lệch 3 lần liên tiếp thì bắt đầu lại chuỗi. Mất mẫu > 0.7 s thì xoá lịch sử, không kéo dài giá trị cũ để tính TTC.
- Giới hạn đã biết: xe mất dấu > 1 s rồi xuất hiện lại nhận ID mới, bị đếm thêm; model có thể nhảy nhãn ô tô/xe tải/xe buýt của cùng một xe.
- Chưa có GT ID nên không báo MOTA/IDF1; không bịa metric tracking từ ID tự sinh.

## E. TTC, nguy cơ và cảnh báo

Đã cài (`collision/DistanceHistory.kt`, `CollisionRiskEvaluator.kt`, `FrontZone.kt`).

- Tốc độ tiếp cận `v_closing` = −độ dốc bình phương tối thiểu của khoảng cách theo timestamp trong cửa sổ 1.5 s (cần ≥ 4 mẫu và ≥ 0.5 s). `TTC = d_mũi / v_closing` (giây), chỉ khi `v_closing > 0.5` m/s. Khoảng cách dùng cho cảnh báo và HUD tính **tới mũi xe mình**: `d_mũi = max(d − L, 0)`, `TTC = d_mũi / v_closing`, với `L` là khoảng cách ngang camera → cản trước (`AppSettings.bumperOffsetMeters`, khóa `bumper_offset_m`, mặc định 2.0 m, người dùng nhập ở màn hiệu chỉnh). Lịch sử khoảng cách, làm mượt và tốc độ tiếp cận vẫn tính từ camera (`MotionState.fromBumper` áp sau cùng); màn hiệu chỉnh hiển thị khoảng cách từ camera (`L = 0`). Bỏ qua `L` thì TTC dài hơn thật `L / v` (2 m ở 20 km/h ≈ 0.36 s), tức cảnh báo muộn.
- Trạng thái `TtcStatus`: `VALID`, `NOT_APPROACHING`, `INSUFFICIENT_HISTORY`, `NO_DISTANCE`. Không dùng 0 hay Infinity; `ttcSeconds` là `null` khi không `VALID`.
- Đây là TTC xấp xỉ theo khoảng cách lỗ kim tới hộp của đối tượng, giả thiết tốc độ tiếp cận ổn định; chưa trừ vị trí camera/cản xe. Không coi mọi TTC nhỏ là chắc chắn va chạm.
- Vùng làn trước mặt cố định (`FrontZone`), giả định điện thoại gắn giữa kính; chưa có lane detection. Ghi rõ giới hạn này khi trình bày.
- **Cảnh báo va chạm (TTC):** xét mọi lớp trong vùng (kể cả người), lấy TTC nhỏ nhất: < 2.0 s → `COLLISION` `DANGER` (cooldown 4 s); < 3 s → `COLLISION` `ATTENTION` (cooldown 6 s). Không phụ thuộc tốc độ GPS.
- **Cảnh báo khoảng cách:** xe phía trước = phương tiện (không tính người) gần nhất trong vùng có khoảng cách. `d_an_toàn = v × 2 s` (v từ GPS). Chỉ xét khi `v ≥ 10 km/h`; `d_mũi < d_an_toàn` → `DISTANCE` `ATTENTION`, cooldown 10 s, chỉ khi không có cảnh báo va chạm cùng lúc.
- Tối đa 1 cảnh báo nhánh va chạm mỗi khung hình; va chạm ưu tiên trước khoảng cách.
- **Hai mức** `ATTENTION`/`DANGER` là mức đang dùng. Kế hoạch bốn mức (an toàn, chú ý, cảnh báo, nguy hiểm cao) **không được chọn**; không đưa vào báo cáo như thiết kế đã cài.
- Các ngưỡng (2.0 s, 3 s, 2 s, 10 km/h, 0.5 m/s, cooldown, vùng làn, `L` mặc định 2.0 m) là giá trị khởi đầu, chưa hiệu chỉnh; không trình bày như đã kiểm chứng.
- Kiểm tra có ý nghĩa: vật đứng yên so với camera, tiến gần đều, đi xa, đổi ID, mất khung hình, nhiễu `h`, vật ngoài vùng làn; ghi độ trễ và cảnh báo sai/bỏ sót khi có dữ liệu tham chiếu. Trong nhà GPS đứng yên (0 km/h) nên cảnh báo khoảng cách không kích hoạt; TTC vẫn chạy.
- Biển báo/đèn là nhánh riêng, chỉ nhận diện và hiển thị/đọc tên biển. Phát hiện vượt đèn đỏ và cảnh báo quá tốc độ nằm ngoài phạm vi đồ án (`RED_LIGHT`/`OVER_SPEED` đã gỡ khỏi app). Phân biệt trạng thái đèn đỏ với sự kiện vượt đèn đỏ; sự kiện cần ngữ cảnh hướng đi, vạch dừng/giao lộ và thời gian.

## F. Hoàn tất công việc

Với thay đổi tài liệu: kiểm tra diff, link nội bộ, quy ước lớp/đơn vị, nội dung đã có so với dự kiến và file ngoài phạm vi. Không cần build Android hoặc train chỉ để kiểm tra Markdown.

Với triển khai được giao sau này: chạy kiểm tra liên quan tới phần thay đổi, ghi môi trường và giới hạn. Chỉ tuyên bố model được tích hợp khi có luồng suy luận thực tế; chỉ báo metric khi có dữ liệu, log và quy trình tái lập.

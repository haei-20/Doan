# Quy trình triển khai và tiêu chí kiểm chứng

Tài liệu này hướng dẫn các công việc tương lai khi được giao; không tự động cho phép sửa app hoặc triển khai toàn bộ pipeline trong một yêu cầu viết tài liệu.

## A. Chuẩn bị dữ liệu

Nguồn: https://github.com/phenikaa-dataset/phenikaa-devkit/tree/main/ và các script trong `tutorials/`, đặc biệt `07_project_on_single_image.py`.

1. Kiểm tra dữ liệu thực tế: sequence ID, timestamp, camera `CAM_P_F`, annotation 3D, intrinsic, extrinsic, distortion và trạng thái rectified của ảnh.
2. Lưu split theo sequence trước khi chuyển đổi. Cố định manifest và seed; kiểm tra giao sequence giữa train/val/test rỗng, tránh mẫu dẫn xuất bị rò rỉ.
3. Lập bảng ánh xạ từ taxonomy PHENIKAA thật sang `Car=0`, `Rider=1`, `Pedestrian=2`; lưu danh sách lớp bị loại và lý do.
4. Xác định vị trí tham chiếu hộp, thứ tự kích thước và rotation. Dựng đủ tám đỉnh và chuyển cả đỉnh lẫn điểm tham chiếu sang camera. Với vector cột, dùng `T_camera_from_source`; nếu đi qua ego/world, ghép chuỗi và pose theo đúng timestamp.
5. Kiểm tra phép biến đổi bằng overlay nhiều frame/sequence. Không chọn trục forward chỉ theo tên biến và không dùng intrinsic của camera khác.
6. Chiếu bằng mô hình camera đúng; cắt cạnh hộp với mặt phẳng gần có Z dương, rồi lấy bao hình chiếu và clip theo ảnh. Không chỉ bỏ đỉnh Z âm rồi coi hộp còn lại là bbox chính xác.
7. Giữ mẫu có điểm tham chiếu `0 < Z_camera <= 100 m`, bbox hữu hạn, diện tích dương và đủ điều kiện visibility đã công bố. Hộp chiếu là nhãn dẫn xuất từ 3D, không mặc nhiên là hộp 2D amodal/visible do người gán nhãn.
8. Xuất ảnh và label tương ứng: mỗi dòng đủ 8 số, class hợp lệ, bbox chuẩn hóa hợp lệ, XYZ theo mét. Không dùng khoảng cách dự đoán để tạo nhãn test.

Đầu ra cần có: manifest split, bảng lớp, thống kê mẫu giữ/loại, cấu hình chuyển đổi và ảnh overlay đại diện. Quy tắc lọc phải nhất quán giữa các tập; lựa chọn tham số dùng train/validation, không dùng kết quả test để chỉnh.

## B. Fine-tune và khả năng tái lập

1. Xác minh import `ultralytics` trỏ vào fork hỗ trợ `dist`; không ghi đè môi trường app hoặc tự nâng lên Ultralytics tiêu chuẩn.
2. Lưu hash checkpoint gốc, commit và thay đổi local của fork, phiên bản môi trường và cấu hình thí nghiệm.
3. Khởi tạo từ `yolo11n-dist_ep200 (1).pt`, đặt dataset ba lớp. Kiểm tra `model.names`, số lớp và log tensor được nạp; nhánh classification có thể cần khởi tạo lại do đổi số lớp, nhưng vẫn giữ thiết kế head/loss gốc.
4. Cố định `use_euclidean=False`, `max_dist=100.0`; ghi lại mọi tham số khác. Không tự chọn tỷ lệ split, epoch hoặc learning rate rồi mô tả thành quyết định đã chốt của nhóm.
5. Kiểm tra resize/letterbox, augmentation và cơ chế `close_dist_sensitive`. Thu nhỏ/phóng to hoặc ghép ảnh có thể làm sai quan hệ hình học–độ sâu; không bật thêm mà thiếu lý do thí nghiệm.
6. Khi triển khai được giao, kiểm tra loader và forward/loss trên batch nhỏ, sau đó smoke train ngắn. Chỉ chạy đầy đủ khi dữ liệu và đơn vị đã đúng.
7. Chọn best checkpoint theo validation với tiêu chí ghi rõ. Khóa checkpoint và cấu hình trước khi đánh giá test.

Không chạy nguyên `test.py` mà chưa đọc: file có đường dẫn trên máy tác giả và tiện ích telemetry. Không gửi dữ liệu/log ra dịch vụ ngoài chỉ vì có callback trong ví dụ.

## C. Baseline và đánh giá công bằng

- Baseline là checkpoint KITTI nguyên bản, không thay head rồi đánh giá với trọng số ngẫu nhiên; fine-tuned là checkpoint sau huấn luyện PHENIKAA.
- Dùng cùng test sequence, kích thước ảnh, confidence/NMS, đơn vị mét, phạm vi Z và quy tắc ghép. Ngưỡng được quyết định trước test, ghi rõ nếu có thiết lập riêng.
- Không đưa thẳng checkpoint 7 lớp vào evaluator 3 lớp rồi tính metric theo ID số. Đọc `model.names`; cấu hình KITTI local hiện có `Pedestrian=0`, `Car=1`, `Van=2`, `Truck=3`, `Person_sitting=4`, `Cyclist=5`, `Tram=6`.
- Bảng quy đổi baseline dự kiến: KITTI Car → mục tiêu 0; KITTI Cyclist → mục tiêu 1 với giới hạn taxonomy; KITTI Pedestrian → mục tiêu 2. Ghi chính sách cho lớp ngoài phạm vi và báo cáo Rider riêng vì Cyclist không tương đương đầy đủ Rider. Không âm thầm gộp Van/Truck vào Car.
- Metric detection: Precision, Recall, mAP50, mAP50-95, tổng và theo lớp.
- Metric depth trên cặp ghép một-một đúng lớp: `MAE = mean(abs(Z_pred - Z_gt))`, `RMSE = sqrt(mean((Z_pred - Z_gt)^2))`, `MRE(%) = 100 * mean(abs(Z_pred - Z_gt) / Z_gt)` với `Z_gt > 0`.
- Công bố IoU dùng ghép, ví dụ 0.5, số GT, số cặp hợp lệ và tỷ lệ ghép; không tính prediction không ghép như đã có depth GT.
- Kiểm tra cách validator fork chọn lại GT theo argmax IoU cho metric distance có giữ đúng cặp ghép một-một không; nếu cần evaluator riêng, áp dụng như nhau cho hai mô hình và ghi rõ, không sửa head/loss.
- Báo cáo theo lớp và dải Z, kết hợp Recall để thấy các vật thể bị bỏ sót. Dùng mẫu đủ điều kiện và báo cáo `N/A` nếu không có cặp; không thay bằng lỗi bằng 0.
- Số tác giả công bố trên KITTI: MAE 0.981 m, MRE 4.48%. Không điền vào bảng kết quả PHENIKAA của nhóm.

## D. Tracking và hợp đồng đầu ra dự kiến

Khi được giao tích hợp, định nghĩa bản ghi detection/track có frame ID, timestamp, class ID, confidence, bbox theo hệ tọa độ ảnh công bố, depth mét, track ID và trạng thái hợp lệ. Không giả định mô hình có đầu ra X/Y khi chỉ dự đoán Z.

Giữ đúng liên kết bbox–depth qua NMS và tracker. Dùng timestamp thực; không chia chênh lệch Z cho FPS danh nghĩa nếu frame bị rớt hoặc video có tốc độ thay đổi. Làm mượt và ước lượng độ dốc trên cửa sổ thời gian đủ ổn định; không dùng frame tương lai trong pipeline thời gian thực.

Reset hoặc đánh dấu không hợp lệ khi nhảy ID, mất detection lâu, bbox nhảy hoặc depth bất thường. Không kéo dài một giá trị cũ vô hạn để tiếp tục tính TTC. MOTA/IDF1 cần GT ID; khi chưa có GT, không bịa metric từ ID tracker tự sinh.

## E. TTC, nguy cơ và cảnh báo

- `v_closing = -dZ/dt`, đơn vị m/s; `TTC_proxy = Z / v_closing`, đơn vị giây, chỉ khi `v_closing > epsilon` và track đủ tin cậy.
- Không tiếp cận: TTC vô hạn hoặc trạng thái tương đương; không đủ dữ liệu: unknown. Nếu ghi JSON, dùng `null` và trường trạng thái thay cho số Infinity không hợp lệ.
- Đây là TTC xấp xỉ theo độ sâu tới điểm tham chiếu. Muốn chuyển sang khoảng hở vật lý cần thông tin vị trí camera, kích thước vật thể và quy ước hình học được kiểm chứng.
- Kết hợp vùng nguy cơ phía trước, diễn biến track, class, confidence và khoảng cách. Lane detection không phải điều kiện bắt buộc trong phạm vi đã chốt; nếu dùng ROI, phải công bố giới hạn của ROI.
- Bốn mức cảnh báo: an toàn, chú ý, cảnh báo, nguy hiểm cao. Ngưỡng cấu hình theo validation, có hysteresis/cooldown và xử lý mất track. Không tự đưa ngưỡng tùy ý vào báo cáo như đã được kiểm chứng.
- Kiểm tra có ý nghĩa: vật thể đứng yên so với camera, tiến gần đều, đi xa, đổi ID, mất frame, nhiễu Z, vật thể nằm ngoài vùng nguy cơ; ghi độ trễ và cảnh báo sai/bỏ sót trên dữ liệu có nhãn tham chiếu.
- Biển báo/đèn là nhánh riêng, chỉ nhận diện và hiển thị/đọc. Phát hiện vượt đèn đỏ và cảnh báo quá tốc độ nằm ngoài phạm vi đồ án. Phân biệt trạng thái đèn đỏ với sự kiện vượt đèn đỏ; sự kiện cần ngữ cảnh hướng đi, vạch dừng/giao lộ và thời gian.

## F. Hoàn tất công việc

Với thay đổi tài liệu: kiểm tra diff, link nội bộ, quy ước lớp/đơn vị, nội dung đã có so với dự kiến và file ngoài phạm vi. Không cần build Android hoặc train chỉ để kiểm tra Markdown.

Với triển khai được giao sau này: chạy kiểm tra liên quan tới phần thay đổi, ghi môi trường và giới hạn. Chỉ tuyên bố model được tích hợp khi có luồng suy luận thực tế; chỉ báo metric khi có dữ liệu, log và quy trình tái lập.

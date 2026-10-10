
**Thông tin đồ án / khoá luận**

Tên đề tài: **Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô**

 **Nội dung chính:** Xây dựng hệ thống hỗ trợ lái xe an toàn dựa trên xử lý ảnh từ một camera gắn phía trước xe, gồm các nội dung chính:

1. **Nghiên cứu và huấn luyện mô hình nhận diện đối tượng** (dựa trên YOLOv11) cho hai nhóm:
   * Xe, người đi bộ, vật cản trên đường.
   * Biển báo giao thông và đèn tín hiệu giao thông.
2. **Xây dựng chức năng cảnh báo va chạm** : theo dõi đối tượng qua nhiều khung hình liên tiếp, tính tốc độ tiếp cận và thời gian còn lại trước khi có thể xảy ra va chạm, phát cảnh báo khi thời gian đó dưới ngưỡng an toàn.
3. **Xây dựng chức năng cảnh báo khoảng cách** : ước lượng khoảng cách tới phương tiện/vật cản phía trước dựa trên kích thước của đối tượng trong ảnh, so sánh với khoảng cách an toàn.
4. **Xây dựng chức năng đếm và phân loại phương tiện** lưu thông (xe máy, ô tô, xe tải), tận dụng lại kết quả theo dõi đối tượng ở chức năng cảnh báo va chạm.
5. **Xây dựng chức năng nhận diện biển báo và đèn giao thông** , cảnh báo khi phát hiện vượt đèn đỏ.
6. **Xây dựng hệ thống backend và giao diện web/ứng dụng** để tiếp nhận dữ liệu, lưu trữ và hiển thị các cảnh báo, số liệu thống kê theo thời gian thực cho người dùng.

 **Cơ sở dữ liệu ban đầu:**

| Mục đích                                  | Bộ dữ liệu                  | Nguồn   |
| -------------------------------------------- | ------------------------------ | -------- |
| Nhận diện xe, người đi bộ, vật cản   | dashcam_VietNam computer vision dataset      | roboflow   |
| Nhận diện biển báo giao thông Việt Nam | Vietnam Traffic Sign Detection | Kaggle |
| Nhận diện đèn giao thông      | dronefreak/LISA-Traffic-Lights          | huggingface |

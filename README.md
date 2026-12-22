# Trợ lý lái xe

> Hệ thống cảnh báo va chạm và nhận diện biển báo cho ô tô dựa trên camera hành trình. Ứng dụng Android dùng camera sau của điện thoại gắn trên kính lái để nhận diện biển báo, đèn tín hiệu và các đối tượng phía trước, ước lượng khoảng cách bằng một camera đơn và cảnh báo người lái khi có nguy cơ va chạm. Máy chủ lưu tài khoản, hành trình và cảnh báo để người lái xem lại.

## 1. Overview

### Bài toán

Phần lớn ô tô cá nhân đang lưu hành chưa có hệ thống hỗ trợ người lái (ADAS) như cảnh báo va chạm phía trước hay nhận diện biển báo. Lắp thêm các hệ thống này đòi hỏi thiết bị chuyên dụng như camera, radar và chi phí đáng kể. Trong khi đó, điện thoại thông minh đã có sẵn camera, GPS, loa và đủ năng lực tính toán để chạy mô hình học sâu cỡ nhỏ ngay trên thiết bị.

Đề tài nghiên cứu khả năng dùng một điện thoại Android làm camera hành trình có cảnh báo, với ba ràng buộc: chỉ dùng một camera đơn (monocular), không dùng radar hay camera kép; xử lý hoàn toàn trên thiết bị; đáp ứng theo thời gian thực khi xe đang chạy.

### Đối tượng sử dụng

Người lái ô tô tại Việt Nam có điện thoại Android, trên xe chưa có hệ thống hỗ trợ người lái.

### Mục tiêu

1. Nhận diện biển báo giao thông theo QCVN 41 và trạng thái đèn tín hiệu, thông báo cho người lái bằng hình ảnh và giọng nói.
2. Phát hiện, theo dõi phương tiện và người đi bộ phía trước; ước lượng khoảng cách và thời gian tới va chạm (Time-To-Collision, TTC) từ một camera đơn.
3. Cảnh báo theo hai mức khi bám xe phía trước quá gần hoặc khi có nguy cơ va chạm.
4. Ghi lại hành trình và cảnh báo, đồng bộ lên máy chủ kể cả khi kết nối mạng không ổn định.

### Phạm vi

Ngoài phạm vi đề tài: phát hiện làn đường và vùng lái được, phát hiện hành vi vượt đèn đỏ, cảnh báo quá tốc độ, đếm và phân loại lưu lượng phương tiện.

### Đóng góp của nhóm

- **Mô hình phát hiện phương tiện** là YOLO11n huấn luyện sẵn trên COCO của Ultralytics. Nhóm không huấn luyện lại mô hình này.
- **Mô hình nhận diện biển báo và đèn** là YOLO11n do nhóm huấn luyện lại.
- **Nhóm xây dựng:** theo dõi đối tượng, ước lượng khoảng cách theo mô hình camera lỗ kim, đo chiều cao từng đối tượng và hiệu chỉnh đường chân trời, ước lượng tốc độ tiếp cận và TTC, logic cảnh báo, ứng dụng Android và máy chủ.

### Tình trạng kiểm chứng

| Hạng mục | Trạng thái |
| --- | --- |
| Logic xử lý va chạm, theo dõi biển báo, hồ sơ xe, GPS, thống kê hành trình | Có kiểm thử đơn vị trên dữ liệu giả lập |
| Mô hình biển báo | Có kết quả trên tập ảnh tĩnh; chưa đánh giá trên video quay từ xe |
| Kiểm thử mô hình biển báo trên thiết bị | Có một ca kiểm thử trên ảnh mẫu; cần cập nhật số lớp (64) trước khi chạy lại |
| Cài đặt và chạy trên máy ảo Android (Pixel 8, API 37) | Đã chạy, kết nối được máy chủ |
| Chạy với camera thật trên điện thoại khi lái xe | **Chưa thực hiện** |
| Sai số khoảng cách so với đo thực tế | **Chưa đo** |
| Các ngưỡng và chiều cao trung bình theo loại đối tượng | Giá trị khởi đầu, **chưa hiệu chỉnh** trên dữ liệu có nhãn |

Các con số trong tài liệu này là tham số thiết kế, không phải kết quả đo.

## 2. Features

### Các màn hình

| Màn hình | Chức năng |
| --- | --- |
| Đăng nhập, Đăng ký, Quên mật khẩu | Tài khoản theo email; đặt lại mật khẩu bằng mã gửi qua email |
| Trang chủ | Bắt đầu hành trình, quản lý hồ sơ xe, xem các hành trình gần đây |
| Lái xe | Camera toàn màn hình nằm ngang, khung nhận diện, biển báo và đèn đang có hiệu lực, banner cảnh báo, giọng nói và rung |
| Tổng kết | Quãng đường, thời lượng, tốc độ trung bình và cao nhất, số cảnh báo của chuyến vừa đi |
| Lịch sử, Chi tiết hành trình | Danh sách hành trình lọc theo xe; thống kê và danh sách cảnh báo của từng chuyến |
| Cài đặt | Tài khoản, giao diện sáng hoặc tối, bật tắt giọng nói và khung nhận diện, cách tính khoảng cách |
| Hướng dẫn, Hiệu chỉnh | Hướng dẫn sử dụng; hiệu chỉnh vị trí camera cho xe đang chọn |

Bảng màu theo hệ màu biển báo QCVN 41: đỏ chỉ dùng cho mức Nguy hiểm, vàng chỉ dùng cho mức Chú ý, xanh cho thao tác chính.

### 2.1. Nhận diện biển báo và đèn tín hiệu

- **Mô hình:** YOLO11n do nhóm huấn luyện lại trên dữ liệu biển báo Việt Nam (VNSign) kết hợp dữ liệu đèn giao thông, gồm 64 lớp: biển báo theo QCVN 41, biển hết hạn chế DP.127 và DP.135, ba trạng thái đèn xanh, đỏ, vàng, và một lớp gom các biển ngoài danh sách. Kết quả thuộc lớp gom này bị bỏ qua.
- **Suy luận:** chạy trên thiết bị bằng LiteRT, ảnh đầu vào 640 × 640, ngưỡng độ tin cậy 0,25 (mặc định của Ultralytics), loại trùng (NMS) với IoU 0,5.
- **Lọc theo thời gian:** một biển chỉ được xác nhận khi xuất hiện ở 2 khung hình liên tiếp, và được giữ thêm 3 s sau khi khuất khỏi khung hình (đèn: 1,5 s). Biển giới hạn tốc độ mới hoặc biển hết hạn chế thay thế ngay biển cũ.
- **Thông báo:** mỗi biển mới được đọc tên tiếng Việt một lần; đèn được đọc khi xuất hiện hoặc đổi màu.

### 2.2. Cảnh báo va chạm phía trước

Mỗi khung hình đi qua các bước: phát hiện đối tượng, theo dõi qua nhiều khung hình, ước lượng khoảng cách, làm mượt và ước lượng tốc độ tiếp cận, tính TTC, xét vùng làn phía trước, rồi quyết định cảnh báo. Nhánh này chạy trên một luồng riêng; khung hình đến khi luồng đang bận bị bỏ qua để độ trễ không cộng dồn.

**Ký hiệu**

| Ký hiệu | Ý nghĩa | Đơn vị |
| --- | --- | --- |
| $f$ | Tiêu cự, tính theo pixel của khung hình đưa vào mô hình | px |
| $H$ | Chiều cao thực của đối tượng | m |
| $h$ | Chiều cao hộp bao đối tượng trên ảnh | px |
| $y_t$, $y_b$, $y_h$ | Tung độ đỉnh hộp, đáy hộp và đường chân trời trên ảnh | px |
| $h_{cam}$ | Chiều cao camera so với mặt đường | m |
| $d$ | Khoảng cách từ camera tới đối tượng | m |
| $L$ | Khoảng cách từ camera tới mũi xe | m |
| $D$ | Khoảng cách từ mũi xe tới đối tượng | m |
| $v_c$ | Tốc độ tiếp cận giữa xe và đối tượng | m/s |
| $v$ | Tốc độ xe, lấy từ GPS | m/s |

**a) Phát hiện đối tượng.** Mô hình YOLO11n huấn luyện sẵn trên COCO, giữ 6 lớp: người, xe đạp, ô tô, xe máy, xe buýt, xe tải. Ngưỡng độ tin cậy 0,25 (mặc định của Ultralytics); NMS theo từng lớp với IoU 0,5; các hộp cùng nhóm phương tiện chồng lấn nhau (IoU > 0,7) được gộp lại. Mọi đại lượng theo thời gian dùng thời điểm chụp do cảm biến camera ghi lại, không dùng tốc độ khung hình danh nghĩa.

**b) Theo dõi đối tượng.** Hộp ở khung hình mới được ghép tham lam với track hiện có theo IoU giảm dần, với IoU ≥ 0,25 và chỉ trong cùng nhóm {người}, {xe đạp, xe máy}, {ô tô, xe buýt, xe tải}. Track được xác nhận sau 3 lần xuất hiện và bị xoá khi mất quá 1 s. Loại của track là loại có tổng độ tin cậy lớn nhất qua các khung hình.

**c) Ước lượng khoảng cách.** Theo mô hình camera lỗ kim:

$$d = \frac{f \cdot H}{h}$$

Khoảng cách không được tính khi hộp chạm mép trên hoặc dưới ảnh, khi $h < 8$ px, hoặc khi $d > 150$ m.

Tiêu cự $f$ được xác định theo thứ tự ưu tiên:

1. Từ thông số ống kính và cảm biến do điện thoại cung cấp. Giá trị nằm ngoài khoảng 0,4 đến 1,6 lần cạnh dài ảnh bị loại.
2. Từ hiệu chỉnh với một xe đặt ở khoảng cách đã biết, $f = d \cdot h / H$. Chỉ dùng khi điện thoại không cung cấp thông số và khi người dùng chọn phương pháp Đường chân trời.
3. Ước lượng $f = 0{,}75 \times$ cạnh dài ảnh. Sai số của cách này khác nhau tuỳ thiết bị.

Chiều cao thực $H$ được xác định theo một trong hai phương pháp, người dùng chọn trong Cài đặt:

- **Chiều cao trung bình theo loại** (mặc định, không cần hiệu chỉnh):

  | Loại | Người | Xe đạp (kể cả người đạp) | Xe máy | Ô tô | Xe tải | Xe buýt |
  | --- | --- | --- | --- | --- | --- | --- |
  | $H$ (m) | 1,65 | 1,6 | 1,6 | 1,5 | 3,0 | 3,2 |

- **Đường chân trời** (cần hiệu chỉnh cho từng xe): giả định đối tượng đứng trên mặt đường phẳng. Khi đó đáy hộp nằm dưới đường chân trời một đoạn $f \cdot h_{cam} / d$ pixel, còn hộp cao $f \cdot H / d$ pixel. Chia hai biểu thức cho nhau được chiều cao thực, không phụ thuộc $f$ và $d$:

  $$H \approx h_{cam} \cdot \frac{y_b - y_t}{y_b - y_h}$$

  Mỗi khung hình cho một mẫu $H$, chỉ được nhận khi khoảng cách theo mặt đường $f \cdot h_{cam} / (y_b - y_h)$ nằm trong khoảng 4 đến 20 m và hộp không chạm mép ảnh. Giá trị dùng là trung vị của tối đa 30 mẫu gần nhất, khi có ít nhất 5 mẫu nằm trong khoảng chiều cao hợp lý của loại đối tượng; chưa đủ mẫu thì dùng chiều cao trung bình theo loại. Khi $H$ của một track thay đổi, toàn bộ chuỗi khoảng cách cũ được nhân cùng tỉ lệ để bước nhảy không bị hiểu nhầm thành chuyển động.

**Hiệu chỉnh đường chân trời.** Gắn điện thoại nằm ngang đúng vị trí khi lái, đỗ một ô tô có chiều cao $H_{ref}$ đứng yên phía trước trên mặt đường phẳng. Ứng dụng lấy trung bình hộp của xe này trong tối đa 10 khung hình (ít nhất 3 khung, không khung nào chạm mép) và tính:

$$y_h = y_b - h \cdot \frac{h_{cam}}{H_{ref}}$$

Kết quả được lưu riêng cho từng xe. Không nhập $H_{ref}$ thì dùng chiều cao trung bình theo loại của xe mẫu mà ứng dụng chọn (ô tô là 1,5 m). Khi điện thoại không báo thông số ống kính, màn hiệu chỉnh có thêm ô "Khoảng cách đã đo (m)" (2 đến 50 m, từ điện thoại tới đuôi xe mẫu) để tính tiêu cự $f = d \cdot h / H_{ref}$; điện thoại có báo thông số thì không cần nhập. Xe đang chọn chưa hiệu chỉnh thì khi lái vẫn tính theo chiều cao trung bình theo loại.

**d) Làm mượt và tốc độ tiếp cận.** Khoảng cách của mỗi track được làm mượt bằng trung bình động hàm mũ với $\alpha = 0{,}4$:

$$\tilde{d}_k = \alpha \, d_k + (1 - \alpha) \, \tilde{d}_{k-1}$$

Mẫu lệch quá 50% so với giá trị đã làm mượt bị loại; lệch 3 lần liên tiếp thì coi như khoảng cách đã thực sự thay đổi và bắt đầu lại chuỗi. Mất mẫu quá 0,7 s thì xoá lịch sử. Tốc độ tiếp cận là số đối của hệ số góc hồi quy tuyến tính bình phương tối thiểu của khoảng cách theo thời gian, tính trên cửa sổ 1,5 s gần nhất (cần ít nhất 4 mẫu trải trên ít nhất 0,5 s):

$$v_c = -\frac{\sum_i (t_i - \bar{t})(d_i - \bar{d})}{\sum_i (t_i - \bar{t})^2}$$

**e) Thời gian tới va chạm.** Khoảng cách dùng cho cảnh báo tính tới mũi xe, $D = \max(\tilde{d} - L, 0)$, với $L$ lấy từ hồ sơ xe (mặc định 2,0 m). TTC chỉ được tính khi đối tượng đang tiến lại gần với $v_c > 0{,}5$ m/s:

$$\mathrm{TTC} = \frac{D}{v_c}$$

TTC ít phụ thuộc sai số của $H$: khoảng cách và tốc độ tiếp cận cùng tỉ lệ với $H$ nên tỉ số giữa chúng gần như không đổi.

**f) Vùng làn phía trước.** Một hình thang cố định trên ảnh, giả định điện thoại gắn giữa kính lái và nhìn thẳng về trước. Cạnh trên nằm ở đường chân trời ($y = 0{,}40$ chiều cao ảnh, hoặc theo kết quả hiệu chỉnh); nửa bề rộng bằng 0,30 chiều rộng ảnh ở đáy ảnh và 0,06 ở đường chân trời. Đối tượng thuộc vùng khi đáy hộp nằm dưới đường chân trời và tâm ngang của hộp nằm trong bề rộng hình thang tại độ cao đáy hộp.

**g) Lọc xe ngược chiều.** Phương tiện có tâm hộp ở nửa trái ảnh và tốc độ tiếp cận lớn hơn tốc độ xe mình quá 15 km/h được coi là xe ngược chiều, khi tín hiệu GPS đủ tin cậy và xe chạy từ 10 km/h. Xe ngược chiều không gây cảnh báo va chạm và không được chọn làm xe phía trước. Người đi bộ không bị lọc.

**h) Quy tắc cảnh báo.**

| Loại cảnh báo | Mức | Điều kiện | Thời gian chờ giữa hai lần |
| --- | --- | --- | --- |
| Va chạm | Nguy hiểm (`DANGER`) | TTC < 2,0 s | 4 s |
| Va chạm | Chú ý (`ATTENTION`) | TTC < 3,0 s | 6 s |
| Khoảng cách | Chú ý (`ATTENTION`) | $D < v \times 4$ s (quy tắc 4 giây), khi $v \ge 10$ km/h | 10 s |

- Cảnh báo va chạm xét mọi đối tượng trong vùng làn, kể cả người, lấy TTC nhỏ nhất, và không phụ thuộc GPS: xe đứng yên mà có vật lao tới vẫn báo.
- Cảnh báo khoảng cách chỉ xét xe phía trước, tức phương tiện cùng chiều gần nhất trong vùng làn (không tính người).
- Mỗi khung hình phát tối đa một cảnh báo; cảnh báo va chạm được ưu tiên.
- Hình thức: banner ở giữa phía trên màn hình (vàng cho Chú ý, đỏ cho Nguy hiểm) ghi nội dung cảnh báo, tự ẩn sau 4 giây; giọng nói tiếng Việt; rung ở mức Nguy hiểm. Cùng một loại cảnh báo không được đọc lặp lại trong 5 s.

### 2.3. Hồ sơ xe

Mỗi xe có hồ sơ riêng gồm tên, chiều cao camera so với mặt đường (0,5 đến 3 m), khoảng cách camera tới mũi xe (0 đến 5 m), chiều cao xe mẫu dùng khi hiệu chỉnh (0,8 đến 4,5 m) đường chân trời và tiêu cự đã hiệu chỉnh. Xe thuộc tài khoản và được đồng bộ qua máy chủ, nên đăng nhập trên điện thoại khác vẫn thấy; thêm, sửa xe được cả khi mất mạng. Một người không đặt hai xe trùng tên.

Kết quả hiệu chỉnh chỉ đúng với camera của điện thoại đã hiệu chỉnh. Mở trên điện thoại khác thì ứng dụng báo cần hiệu chỉnh lại và tạm dùng chiều cao trung bình. Ứng dụng không tự nhận ra khi góc gắn điện thoại thay đổi; người dùng phải tự hiệu chỉnh lại.

Mỗi hành trình thuộc một xe, nên phải có xe mới bắt đầu được hành trình. Xoá xe sẽ xoá luôn toàn bộ hành trình và cảnh báo của xe đó, không khôi phục được, và cần có mạng.

### 2.4. Hành trình, lịch sử và thống kê

- GPS ở chế độ độ chính xác cao, cập nhật mỗi giây. Quãng đường bỏ các điểm có sai số trên 30 m, không cộng khi tốc độ dưới 3 km/h (tránh vị trí trôi khi xe đứng yên) và bỏ các đoạn có tốc độ suy ra trên 200 km/h.
- Hành trình được ghi trong một dịch vụ chạy nền có thông báo thường trực, nên vẫn nhận GPS khi người dùng tạm chuyển sang ứng dụng khác. Quay lại trong 1 phút thì chuyến chạy tiếp; quá 1 phút thì hành trình tự kết thúc tại thời điểm rời ứng dụng. Tắt hẳn ứng dụng thì hành trình kết thúc ngay.
- Sau mỗi chuyến, ứng dụng hiển thị tổng kết; màn Lịch sử thống kê cảnh báo theo từng chuyến và theo xe.

### 2.5. Hoạt động khi mất mạng

- Hành trình luôn được lưu trên máy trước, rồi tự gửi lên máy chủ khi có kết nối.
- Cảnh báo được gửi ngay khi phát sinh; gửi lỗi thì được đưa vào hàng đợi trên máy và gửi lại theo đúng thứ tự.
- Hành trình bắt đầu lúc mất mạng chưa có mã trên máy chủ, nên các cảnh báo của chuyến đó không được lưu. Đăng nhập cần kết nối tới máy chủ.

### 2.6. Tài khoản và bảo mật

- Đăng ký, đăng nhập bằng email; đổi mật khẩu; xoá tài khoản cùng toàn bộ xe, hành trình và cảnh báo.
- Khôi phục mật khẩu bằng mã 6 chữ số gửi qua email, hiệu lực 15 phút, tối đa 5 lần nhập sai.
- Mật khẩu được băm bằng PBKDF2-SHA256 với 200 000 vòng lặp và salt riêng. Token đăng nhập có hiệu lực 30 ngày; máy chủ chỉ lưu giá trị băm SHA-256 của token.
- Sai mật khẩu 5 lần trong 15 phút thì tạm khoá đăng nhập của email đó 15 phút.
- Phiên đăng nhập không được đưa vào bản sao lưu tự động của Android.

### 2.7. Giả định và giới hạn

- **Vùng làn cố định:** giả định điện thoại gắn giữa kính lái và nhìn thẳng; chưa có phát hiện làn đường.
- **Khoảng cách phụ thuộc $f$ và $H$:** sai số của tiêu cự truyền trực tiếp vào khoảng cách ở cả hai phương pháp. Chiều cao trung bình theo loại sai với trẻ em, xe cao hoặc thấp bất thường.
- **Phương pháp đường chân trời** giả định mặt đường phẳng và camera không nghiêng ngang. Người đứng trên vỉa hè bị ước lượng cao hơn thực tế nên bị báo xa hơn.
- **Theo dõi:** đối tượng mất dấu quá 1 s rồi xuất hiện lại được coi là đối tượng mới; mô hình có thể đổi nhãn ô tô, xe tải, xe buýt của cùng một xe (đã gộp theo nhóm để giảm ảnh hưởng).
- **Lọc xe ngược chiều** chỉ dựa vào tốc độ tiếp cận và vị trí trên ảnh: ở đường cong gắt, xe có thể nằm nhầm nửa ảnh; xe ngược chiều ở nửa phải ảnh không bị lọc (thà báo nhầm hơn bỏ sót); mất GPS thì không lọc.
- **TTC là giá trị xấp xỉ**, giả định tốc độ tiếp cận ổn định trong cửa sổ 1,5 s. TTC nhỏ không đồng nghĩa chắc chắn va chạm.
- **Đèn vàng** gần như không được nhận diện trên tập kiểm tra của mô hình biển báo.
- Khi thử trong nhà, GPS báo tốc độ 0 nên cảnh báo khoảng cách không kích hoạt; cảnh báo TTC vẫn hoạt động.

## 3. Tech Stack

- **Programming Language:** Kotlin 2.2.10 (ứng dụng Android); Python 3.11 (máy chủ, huấn luyện mô hình).
- **Framework:**
  - Ứng dụng: kiến trúc MVVM (Lifecycle ViewModel 2.11.1, `StateFlow`), Jetpack Compose với Material 3 và Navigation Compose, CameraX 1.6.2, LiteRT 1.4.0, Room 2.8.5, WorkManager 2.12.0, Retrofit 3.0.0, OkHttp 5.5.0, Play Services Location 21.4.0.
  - Máy chủ: FastAPI 0.143.0, SQLAlchemy 2.1.4, Uvicorn 0.54.0.
  - Huấn luyện: Ultralytics YOLO11.
- **Database:** PostgreSQL trên máy chủ (driver psycopg 3.3.6); Room và SharedPreferences trên điện thoại.
- **Tools:** Android Studio, Gradle 9.6.0, Android Gradle Plugin 9.4.1, KSP 2.3.10, Kaggle (GPU T4 × 2), ngrok.
- **Models:**

  | Mô hình | Kiến trúc | Dữ liệu huấn luyện | Số lớp sử dụng | Đầu vào | Định dạng |
  | --- | --- | --- | --- | --- | --- |
  | Phát hiện phương tiện | YOLO11n, xuất bằng Ultralytics 8.4.208 | COCO (huấn luyện sẵn) | 6 trên 80 | 640 × 640 | TFLite float32 |
  | Biển báo và đèn | YOLO11n | VNSign và dữ liệu đèn giao thông (nhóm huấn luyện lại) | 64 | 640 × 640 | TFLite float32 |

## 4. Project Structure

```text
Doan/
├── app/                  # Ứng dụng Android
│   └── src/
│       ├── main/         # Mã nguồn Kotlin, tài nguyên giao diện, hai mô hình TFLite
│       ├── test/         # Kiểm thử đơn vị
│       └── androidTest/  # Kiểm thử trên thiết bị
├── backend/              # Máy chủ API
│   ├── app/              # Mã nguồn máy chủ
│   ├── sql/              # Các bước cập nhật cấu trúc cơ sở dữ liệu
│   └── .env.example      # Mẫu cấu hình
├── training/             # Notebook huấn luyện mô hình biển báo và đèn
├── docs/                 # Tài liệu kỹ thuật
├── gradle/               # Gradle wrapper và danh mục phiên bản thư viện
├── run-public.ps1        # Script chạy thử ngoài đường
└── README.md
```

| Thư mục | Vai trò |
| --- | --- |
| `app/` | Ứng dụng Android: thu hình, chạy hai mô hình, ước lượng khoảng cách, cảnh báo, ghi hành trình, giao diện |
| `backend/` | Máy chủ API: tài khoản, hành trình, cảnh báo, thống kê |
| `training/` | Quy trình huấn luyện, đánh giá và xuất mô hình biển báo và đèn trên Kaggle |
| `docs/` | Hợp đồng dữ liệu giữa ứng dụng và máy chủ, ghi chú mô hình biển báo, lọc xe ngược chiều, kịch bản kiểm thử và demo, chính sách quyền riêng tư |

Các thư mục `app/`, `backend/` và `training/` có README riêng mô tả chi tiết.

## 5. Requirements

- **Phát triển ứng dụng:** Android Studio hỗ trợ Android Gradle Plugin 9.4; Android SDK API 37; JDK 25 cho Gradle (Gradle tự tải khi cần).
- **Máy chủ:** Python 3.11, PostgreSQL.
- **Thiết bị chạy:** điện thoại Android 8.0 (API 26) trở lên có camera sau và GPS, hoặc máy ảo Android. Khi chạy thực tế cần giá gắn điện thoại trên kính lái.
- **Chạy thử ngoài đường:** tài khoản ngrok có domain tĩnh.
- **Thư viện:** ứng dụng do Gradle quản lý; máy chủ dùng `requirements.txt` với phiên bản cố định.

## 6. Installation

Các lệnh dưới đây chạy trong PowerShell; trong Git Bash dùng `./gradlew` thay cho `.\gradlew`.

### Tải mã nguồn

```powershell
git clone https://github.com/haei-20/Doan.git
cd Doan
```

### Máy chủ

1. Tạo môi trường Python và cài thư viện:

   ```powershell
   cd backend
   python -m venv .venv
   .\.venv\Scripts\python.exe -m pip install -r requirements.txt
   Copy-Item .env.example .env
   ```

2. Điền cấu hình PostgreSQL và tài khoản gửi email vào `.env`. Mật khẩu email là App password 16 ký tự của Gmail, không phải mật khẩu đăng nhập. File `.env` không được commit.

3. Tạo người dùng và cơ sở dữ liệu PostgreSQL khớp với `.env`:

   ```sql
   CREATE ROLE driving_app LOGIN PASSWORD 'mật khẩu';
   CREATE DATABASE driving_assistant OWNER driving_app;
   ```

4. Tạo bảng và áp dụng các bước cập nhật cấu trúc. Lệnh dùng được cho cả cơ sở dữ liệu trống lẫn đã có dữ liệu; đã có dữ liệu thì sao lưu trước, vì `005_account_vehicles.sql` bỏ các cột không dùng:

   ```powershell
   .\.venv\Scripts\python.exe -m app.migrate
   ```

### Ứng dụng Android

Địa chỉ máy chủ được khai báo ở dòng `api.baseUrl` trong `local.properties` (không commit), mặc định `http://10.0.2.2:8000/`. Địa chỉ được đóng vào bản build, nên đổi địa chỉ phải build và cài lại.

| Thiết bị chạy ứng dụng | `api.baseUrl` | Ghi chú |
| --- | --- | --- |
| Máy ảo API 37 | `http://127.0.0.1:8000/` | Chạy `adb reverse tcp:8000 tcp:8000` mỗi lần bật máy ảo. Android 17 chặn ứng dụng truy cập mạng nội bộ nên không dùng được `10.0.2.2` |
| Điện thoại cắm USB | `http://127.0.0.1:8000/` | Cũng dùng `adb reverse tcp:8000 tcp:8000` |
| Điện thoại cùng Wi-Fi | `http://<IP máy tính>:8000/` | Máy chủ chạy với `--host 0.0.0.0`; trên Android 17 có thể bị chặn (chưa thử) |
| Điện thoại dùng 4G | `https://<domain ngrok>/` | Xem mục Chạy thử ngoài đường |

Build và cài lên thiết bị đang kết nối:

```powershell
.\gradlew :app:assembleDebug
.\gradlew :app:installDebug
```

Hai mô hình TFLite đã có sẵn trong mã nguồn, không cần tải thêm.

## 7. Usage

### Chạy máy chủ

```powershell
cd backend
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Kiểm tra máy chủ tại `http://127.0.0.1:8000/health`; tài liệu API tự sinh tại `http://127.0.0.1:8000/docs`.

### Sử dụng ứng dụng

1. Đăng ký tài khoản bằng email, rồi đăng nhập.
2. Ở Trang chủ, thêm xe: nhập tên xe và khoảng cách camera tới mũi xe. Chạm vào thẻ xe để chọn.
3. Chọn cách tính khoảng cách trong Cài đặt. Nếu chọn Đường chân trời, thực hiện hiệu chỉnh cho xe đang chọn theo mục 2.2.
4. Gắn điện thoại nằm ngang giữa kính lái, camera nhìn thẳng về trước, rồi bấm bắt đầu hành trình.
5. Trong khi lái, ứng dụng hiển thị biển báo, đèn và khung nhận diện, phát cảnh báo bằng banner, giọng nói và rung.
6. Bấm Kết thúc để xem tổng kết chuyến đi. Các chuyến trước xem ở màn Lịch sử.

### Chạy thử ngoài đường

Máy chủ vẫn chạy trên máy tính và được mở ra Internet qua ngrok; máy tính phải bật suốt thời gian thử.

1. Cài ngrok và lưu authtoken: `ngrok config add-authtoken <token>`.
2. Đặt `api.baseUrl=https://<domain>/` trong `local.properties` với domain tĩnh của ngrok, rồi build và cài lại ứng dụng.
3. Mỗi lần thử, chạy `.\run-public.ps1`. Script bật PostgreSQL nếu đang tắt, chạy máy chủ ở cửa sổ riêng và mở ngrok tới domain đã đặt. Kiểm tra tại `https://<domain>/health`.

### Kiểm thử

| Mục đích | Lệnh |
| --- | --- |
| Kiểm thử đơn vị | `.\gradlew :app:testDebugUnitTest` |
| Kiểm thử trên thiết bị (cần máy ảo hoặc điện thoại) | `.\gradlew :app:connectedDebugAndroidTest` |

Khi chạy, ứng dụng ghi vào Logcat mỗi 5 giây thời gian xử lý trung bình của từng bước (chuẩn bị ảnh, chạy mô hình, lọc kết quả) và tốc độ khung hình của từng mô hình; lệnh xem có trong README của thư mục `app/`.

### Build bản phát hành

Tạo keystore bằng Android Studio (Build, Generate Signed App Bundle or APK), rồi tạo `keystore.properties` ở thư mục gốc. File này và file keystore không được commit.

```properties
storeFile=D:/keys/driving-assistant.jks
storePassword=...
keyAlias=driving-assistant
keyPassword=...
```

Chạy `.\gradlew :app:assembleRelease`. Khi chưa có `keystore.properties`, bản release được ký tạm bằng khoá debug để cài thử; bản này không dùng để phát hành.

Trước khi đưa lên Google Play cần: công bố chính sách quyền riêng tư tại một địa chỉ công khai, điền mục Data Safety, khai báo dịch vụ chạy nền loại vị trí, và kiểm tra thư viện LiteRT hỗ trợ trang bộ nhớ 16 KB.

## 8. Screenshots

Repository chưa có ảnh chụp màn hình. Các ảnh cần bổ sung:

| Màn hình | Nội dung cần thể hiện |
| --- | --- |
| Lái xe | Khung nhận diện, biển báo đang có hiệu lực, banner cảnh báo |
| Hiệu chỉnh | Xe mẫu được chọn và đường chân trời tính được |
| Trang chủ | Hồ sơ xe và các hành trình gần đây |
| Tổng kết, Lịch sử | Số liệu chuyến đi và thống kê cảnh báo |

## 9. Author

Đồ án tốt nghiệp, Học viện Công nghệ Bưu chính Viễn thông.

- Name: *(cần bổ sung)*
- Email: *(cần bổ sung)*

## 10. License

Repository chưa có tệp giấy phép, nên theo mặc định mọi quyền đối với mã nguồn thuộc về nhóm tác giả.

Thành phần của bên thứ ba:

| Thành phần | Giấy phép | Ghi chú |
| --- | --- | --- |
| Ultralytics YOLO11 | AGPL-3.0 | Cả hai mô hình đều dựa trên YOLO11. Phân phối ứng dụng có kèm mô hình cần tuân thủ AGPL-3.0 hoặc dùng giấy phép Enterprise của Ultralytics |

Danh sách biển báo dựa trên QCVN 41, Quy chuẩn kỹ thuật quốc gia về báo hiệu đường bộ.

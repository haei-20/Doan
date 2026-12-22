# app: Ứng dụng Android

## Tổng quan

Module `:app` là ứng dụng Android **Trợ lý lái xe**. Ứng dụng thu hình từ camera sau, chạy hai model nhận diện trên thiết bị, ước lượng khoảng cách tới phương tiện phía trước, phát cảnh báo và ghi lại hành trình. Giao diện xây dựng bằng Jetpack Compose theo mô hình một Activity.

Tính năng, kiến trúc tổng thể và cách cài đặt được trình bày ở [README gốc](../README.md). Tài liệu này mô tả cấu hình build và cách tổ chức mã nguồn của module.

## Cấu hình build

Các thiết lập chính trong `build.gradle.kts`:

| Thiết lập | Giá trị và ý nghĩa |
| --- | --- |
| Định danh | Package của mã là `com.example.drivingassistant`; `applicationId` là `vn.edu.ptit.drivingassistant`, vì Google Play không nhận package `com.example.*` |
| Phiên bản Android | `minSdk 26`, `targetSdk 37`, `compileSdk 37`; biên dịch Java 11 |
| Địa chỉ backend | Đọc từ dòng `api.baseUrl` trong `local.properties` (không commit); không khai báo thì dùng `http://10.0.2.2:8000/`. Giá trị được đóng vào bản build, đổi địa chỉ phải build lại |
| HTTP không mã hoá | Chỉ cho phép khi địa chỉ backend bắt đầu bằng `http://` |
| Ký bản release | Dùng khoá trong `keystore.properties` (không commit); thiếu file thì ký tạm bằng khoá debug, bản này không dùng để phát hành |
| Thu gọn mã | R8 bật cho bản release, kèm quy tắc giữ các lớp dữ liệu JSON |
| Model | File `.tflite` không bị nén trong APK để LiteRT đọc trực tiếp từ assets |
| Unit test | Các lớp Android trả giá trị mặc định thay vì báo lỗi, để logic thuần chạy được trên JVM |

Cách đặt địa chỉ backend theo từng loại thiết bị: [README gốc, mục Ứng dụng Android](../README.md#ứng-dụng-android). Tạo khoá ký release: [mục Build bản phát hành](../README.md#build-bản-phát-hành).

## Bố cục thư mục

| Thư mục | Nội dung |
| --- | --- |
| `src/main/java/` | Mã nguồn Kotlin (mục dưới) |
| `src/main/assets/` | Hai model `sign_light_v3.tflite`, `vehicle_yolo11n.tflite`; danh sách lớp `labels.txt`; giấy phép font |
| `src/main/res/` | Quy tắc sao lưu dữ liệu, icon, chuỗi và theme |
| `src/main/keepRules/` | Quy tắc R8 cho bản release |
| `src/test/` | Unit test chạy trên JVM |
| `src/androidTest/` | Instrumented test cho model biển báo, kèm ảnh mẫu |

## Cấu trúc mã nguồn

Mã nguồn nằm trong `src/main/java/com/example/drivingassistant/`, chia theo trách nhiệm:

| Package | Trách nhiệm |
| --- | --- |
| `collision` | Logic cảnh báo va chạm: theo dõi đối tượng, ước lượng khoảng cách, TTC, vùng làn, quyết định cảnh báo. Kotlin thuần, không phụ thuộc Android |
| `detection` | Chạy hai model LiteRT, tiền xử lý và hậu xử lý, theo dõi biển báo và đèn qua nhiều khung hình, đo thời gian xử lý |
| `di` | Khởi tạo phụ thuộc thủ công (không dùng Hilt): `AppContainer` giữ repository dùng chung, `DrivingModule`/`CalibrationModule` tạo phụ thuộc riêng của màn |
| `data` | Tầng dữ liệu: `local` (cài đặt, hồ sơ xe, phiên đăng nhập, hành trình chờ gửi, hàng đợi cảnh báo Room), `remote` (client HTTP, mô hình dữ liệu API, phiên hành trình, gửi cảnh báo), `repository` (các repository ViewModel dùng), `model` (trạng thái GPS, mức cảnh báo) |
| `worker` | Tác vụ nền gửi lại hành trình và cảnh báo khi có mạng |
| `service` | GPS, thống kê hành trình, dịch vụ chạy nền, cảnh báo bằng giọng nói và rung |
| `ui` | View và ViewModel theo từng màn (`auth`, `home`, `driving`, `calibration`, `history`, `settings`, `summary`, `guide`), điều hướng (`navigation`), theme, thành phần dùng chung (`components`), xem trước camera và lớp vẽ khung nhận diện (`widget`) |
| `utils` | Định dạng số và ngày, thông tin app, xử lý hướng màn hình |

### Xử lý khung hình

- Mỗi khung hình được cắt theo vùng đang hiển thị, xoay đúng chiều, rồi chuyển đồng thời cho hai nhánh nhận diện.
- Nhánh biển báo và nhánh phát hiện xe chạy trên hai luồng riêng, tách khỏi luồng nhận ảnh camera, nên không phải chờ nhau: nhánh nào xong thì nhận ngay khung mới nhất.
- Khung đến khi một nhánh đang bận thì nhánh đó bỏ qua, không xếp hàng, để độ trễ không cộng dồn. Cả hai cùng bận thì khung không được chuyển sang ảnh để đỡ tốn CPU.
- Model được nạp ở khung hình đầu tiên. Một model lỗi chỉ dừng nhánh của nó, nhánh còn lại vẫn chạy.
- Ảnh đầu vào được letterbox về 640 × 640 với nền xám; hộp kết quả được chuẩn hoá 0..1 theo khung hình gốc. Kết quả được trả về luồng giao diện.
- Màn hiệu chỉnh dùng riêng nhánh phát hiện xe, không chạy nhánh biển báo.

Thuật toán của nhánh va chạm và các tham số: [README gốc, mục 2.2](../README.md#22-cảnh-báo-va-chạm-phía-trước).

### Dữ liệu trên máy

| Dữ liệu | Nơi lưu |
| --- | --- |
| Cài đặt | SharedPreferences |
| Hồ sơ xe | Máy chủ giữ bản chính; SharedPreferences giữ bản sao riêng cho từng tài khoản (JSON) và danh sách xe chờ gửi |
| Mã điện thoại (app tự tạo) | SharedPreferences riêng, loại khỏi sao lưu tự động |
| Phiên đăng nhập | SharedPreferences riêng, loại khỏi sao lưu tự động |
| Hành trình đang chạy và hành trình chờ gửi | SharedPreferences |
| Cảnh báo chưa gửi được | Cơ sở dữ liệu Room |

Hồ sơ xe gồm tên (tối đa 40 ký tự), chiều cao camera (0,5–3 m), khoảng cách camera tới mũi xe (0–5 m), chiều cao xe mẫu khi hiệu chỉnh (0,8–4,5 m) đường chân trời, tiêu cự đã hiệu chỉnh và mã điện thoại đã hiệu chỉnh. `VehicleSync` gửi xe đã sửa rồi tải danh sách xe của tài khoản; hành trình chỉ được gửi sau khi xe của nó đã có trên máy chủ. Hiệu chỉnh làm trên điện thoại khác được giữ nguyên nhưng không dùng (`VehicleProfile.calibratedElsewhere`).

Cách tính khoảng cách chọn trong Cài đặt (`DistanceMethod`, lưu trong cài đặt): "Chiều cao trung bình theo loại xe" (`CLASS_AVERAGE`, mặc định, không cần hiệu chỉnh) hoặc "Đường chân trời (cần hiệu chỉnh)" (`HORIZON`, đo chiều cao riêng từng đối tượng, cần hiệu chỉnh từng xe). Màn Hiệu chỉnh chỉ dùng được với cách thứ hai; xe đang chọn chưa hiệu chỉnh thì vẫn tính theo loại xe. Khi máy không báo tiêu cự ống kính, màn Hiệu chỉnh yêu cầu nhập "Khoảng cách đã đo (m)" (2–50 m) để tính tiêu cự; máy có báo tiêu cự thì dùng tiêu cự của máy và bỏ tiêu cự hiệu chỉnh cũ. Cài đặt từ phiên bản cũ, khi cả app chỉ có một bộ thông số camera, được tự chuyển thành một xe tên "Xe của tôi". Xe của phiên bản cũ (lưu chung cho máy) thuộc về tài khoản đăng nhập đầu tiên sau khi cập nhật.

### Đồng bộ với backend

- **Xác thực:** mọi yêu cầu gắn token đăng nhập. Khi máy chủ báo phiên hết hạn, app xoá phiên và quay về màn Đăng nhập. Thời gian chờ kết nối, đọc và ghi là 10 giây.
- **Hành trình:** luôn được ghi trên máy trước. Khi kết thúc, app thử gửi ngay trong tối đa 5 giây; chưa xong thì giao cho WorkManager gửi khi có mạng, và lên lịch lại mỗi lần mở app nếu còn hành trình chờ. Hành trình chưa có trên máy chủ được tạo trước, mã của nó được lưu ngay để không tạo trùng. Lỗi dữ liệu (400, 404, 422) thì bỏ hành trình đó; lỗi khác thì thử lại sau.
- **Cảnh báo:** gửi thẳng lên máy chủ. Gửi lỗi thì cảnh báo vào hàng đợi Room và được gửi lại theo thứ tự cũ trước, chỉ xoá khỏi hàng đợi sau khi máy chủ xác nhận. Lỗi 404 hoặc 422 thì bỏ cảnh báo đó.
- **Giới hạn:** hành trình bắt đầu khi mất mạng chưa có mã trên máy chủ, nên các cảnh báo của chuyến đó không được lưu.

### GPS và hành trình

- GPS chạy ở chế độ độ chính xác cao, cập nhật mỗi giây. Tín hiệu được coi là tốt khi sai số không quá 30 m; tốc độ chỉ được dùng để lọc xe ngược chiều khi tín hiệu tốt và bản đo không cũ quá 3 giây.
- Thống kê quãng đường bỏ các điểm sai số trên 30 m, không cộng khi tốc độ dưới 3 km/h (tránh vị trí trôi lúc dừng đèn) và bỏ các đoạn có tốc độ suy ra trên 200 km/h. Số liệu tạm được lưu mỗi 5 giây.
- Hành trình ghi trong một foreground service loại `location`, có thông báo thường trực. App xuống nền (kể cả tắt màn hình) thì `TripTracking` giữ số liệu lúc rời (`BackgroundExit`) và chờ 1 phút: quay lại kịp thì chạy tiếp, không thì kết thúc tại thời điểm rời. Vuốt tắt app khi đang lái thì hành trình kết thúc ngay; mở lại app mà còn hành trình dang dở thì hành trình được kết thúc bằng số liệu đã lưu gần nhất.
- Cảnh báo được đọc bằng giọng tiếng Việt (thiếu dữ liệu giọng thì dùng ngôn ngữ của máy). Mức `DANGER` ngắt câu đang đọc và kèm rung; mức `ATTENTION` chỉ đọc. Cùng một loại cảnh báo không lặp lại trong 5 giây.

### Giao diện

- Mở app khi đã đăng nhập thì vào Trang chủ, chưa đăng nhập thì vào màn Đăng nhập.
- App theo MVVM. Mỗi màn có `XxxScreen` (Compose, chỉ vẽ), `XxxViewModel` và `XxxUiState`. ViewModel nhận repository ở `data/repository/` qua constructor, công bố `StateFlow<XxxUiState>` và được tạo bằng `XxxViewModel.Factory`; Screen thu state bằng `collectAsStateWithLifecycle()` và không gọi trực tiếp client API hay kho dữ liệu cục bộ. Quyền, CameraX và khoá hướng màn hình nằm ở Screen. Unit test ViewModel ở `src/test/.../ui/<màn>/`.
- Màn lái xe khoá hướng ngang, giữ màn hình sáng và ẩn thanh hệ thống. Banner cảnh báo tự ẩn sau 4 giây.
- Màn hình rộng từ 600 dp và nằm ngang thì bố cục chia hai cột.

## Kiểm thử

| Lệnh | Mục đích |
| --- | --- |
| `.\gradlew :app:testDebugUnitTest` | Unit test JVM: va chạm, nhận diện biển báo, hồ sơ xe, GPS, thống kê hành trình, thống kê cảnh báo, lọc lịch sử |
| `.\gradlew :app:connectedDebugAndroidTest` | Instrumented test model biển báo, cần máy ảo hoặc điện thoại |
| `.\gradlew :app:assembleDebug` | Build APK debug vào `build/outputs/apk/debug/` |
| `.\gradlew :app:installDebug` | Cài lên thiết bị đang kết nối |
| `adb logcat -s SignLightAnalyzer VehicleAnalyzer` | Xem thời gian xử lý từng bước và tốc độ khung hình của hai model, ghi mỗi 5 giây |

Chạy các lệnh ở thư mục gốc repo; trong Git Bash dùng `./gradlew`. Các màn Compose, GPS, dịch vụ nền và giọng nói chưa có test tự động và chưa được kiểm chứng trên điện thoại thật ngoài đường.

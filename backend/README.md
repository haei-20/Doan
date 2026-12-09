# backend: Máy chủ API

## Tổng quan

Máy chủ API của Trợ lý lái xe, xây dựng bằng FastAPI và PostgreSQL. Máy chủ quản lý tài khoản người dùng, lưu hành trình và cảnh báo do ứng dụng gửi lên, đồng thời cung cấp dữ liệu cho màn Lịch sử và thống kê.

Cách cài đặt và chạy: [README gốc, mục Installation](../README.md#6-installation).

## Cấu trúc thư mục

| Đường dẫn | Vai trò |
| --- | --- |
| `app/main.py` | Khởi tạo ứng dụng và khai báo các endpoint; kiểm tra kết nối cơ sở dữ liệu khi khởi động |
| `app/models.py` | Mô hình dữ liệu SQLAlchemy |
| `app/schemas.py` | Kiểm tra và định dạng dữ liệu vào, ra (Pydantic) |
| `app/auth.py` | Mật khẩu, token đăng nhập, mã khôi phục mật khẩu |
| `app/login_limiter.py` | Giới hạn số lần đăng nhập sai |
| `app/mailer.py` | Gửi email qua SMTP |
| `app/config.py`, `app/database.py` | Đọc cấu hình từ `.env`; kết nối PostgreSQL |
| `app/migrate.py` | Áp dụng các file migration trong `sql/` |
| `sql/` | Migration SQL đánh số |
| `requirements.txt` | Thư viện Python với phiên bản cố định |
| `.env.example` | Mẫu cấu hình; file `.env` thật không commit |

## Dữ liệu

| Bảng | Nội dung |
| --- | --- |
| `users` | Tài khoản người dùng, đăng nhập bằng email |
| `auth_tokens` | Token đăng nhập đang hiệu lực |
| `password_reset_codes` | Mã khôi phục mật khẩu |
| `trips` | Hành trình: thời gian, quãng đường, tốc độ, xe và điện thoại đã ghi |
| `warning_events` | Cảnh báo trong từng hành trình: loại, mức, vị trí, thông tin chi tiết |

Mức cảnh báo chỉ nhận `ATTENTION` hoặc `DANGER`. Hành trình và cảnh báo thuộc về tài khoản tạo ra chúng; xoá tài khoản sẽ xoá toàn bộ dữ liệu liên quan.

## API

| Nhóm | Endpoint |
| --- | --- |
| Kiểm tra | `GET /health` |
| Tài khoản | `POST /auth/register`, `POST /auth/login`, `POST /auth/logout`, `GET`/`PATCH`/`DELETE /auth/me`, `POST /auth/change-password`, `POST /auth/forgot-password`, `POST /auth/reset-password` |
| Hành trình | `POST /trips`, `GET /trips`, `GET /trips/{trip_id}`, `PATCH /trips/{trip_id}/end` |
| Cảnh báo | `POST /trips/{trip_id}/warnings`, `GET /trips/{trip_id}/warnings` |
| Thống kê | `GET /stats/warnings` (thêm `?vehicle_id=` để lọc theo xe) |

Tài liệu API tự sinh có ở `/docs` khi máy chủ đang chạy. Hợp đồng dữ liệu giữa ứng dụng và máy chủ ở `docs/ai-output-interface.md`.

## Bảo mật

| Cơ chế | Cách làm |
| --- | --- |
| Mật khẩu | Băm bằng PBKDF2-SHA256, 200 000 vòng lặp, salt riêng cho từng người dùng |
| Token đăng nhập | Chuỗi ngẫu nhiên, hiệu lực 30 ngày. Cơ sở dữ liệu chỉ lưu giá trị băm SHA-256, nên lộ dữ liệu cũng không dùng lại được token. Đăng xuất thu hồi token |
| Khôi phục mật khẩu | Mã 6 chữ số gửi qua email, hiệu lực 15 phút, chỉ xin lại sau 60 giây, nhập sai tối đa 5 lần; cơ sở dữ liệu chỉ lưu giá trị băm |
| Chống dò mật khẩu | Sai 5 lần trong 15 phút thì tạm khoá đăng nhập của email đó 15 phút |

Ứng dụng gửi token trong header `Authorization: Bearer <token>`.

Bộ đếm đăng nhập sai nằm trong bộ nhớ của tiến trình: khởi động lại máy chủ thì đếm lại từ đầu, chạy nhiều worker thì mỗi worker đếm riêng. Cách làm này đủ cho quy mô đồ án, chưa phù hợp khi triển khai nhiều máy chủ.

Mã lỗi chính: `401` sai thông tin đăng nhập hoặc token không hợp lệ, `403` tài khoản bị khoá, `409` email đã được đăng ký, `429` đăng nhập sai quá nhiều lần hoặc xin mã khôi phục quá sớm.

## Email

Mã khôi phục mật khẩu được gửi qua SMTP, mặc định là Gmail với App password. Khi chưa cấu hình SMTP (thiếu `SMTP_HOST`, `SMTP_USER` hoặc `SMTP_PASSWORD`) và `APP_ENV=development` (giá trị mặc định), nội dung email được ghi ra log của máy chủ để vẫn thử được luồng quên mật khẩu; ở môi trường khác, gửi email báo lỗi chưa cấu hình SMTP.

## Migration

| File | Thay đổi |
| --- | --- |
| `001_users_auth.sql` | Thêm tài khoản người dùng và token đăng nhập; gắn hành trình với người dùng |
| `002_email_login_password_reset.sql` | Chuyển sang đăng nhập bằng email; thêm mã khôi phục mật khẩu |
| `003_trip_vehicle.sql` | Ghi lại xe của từng hành trình |
| `004_trip_device.sql` | Ghi lại điện thoại đã ghi hành trình |

Các file viết theo kiểu `IF NOT EXISTS` nên chạy lại nhiều lần không lỗi. Thư mục `sql/` không chứa lệnh tạo bảng `trips` và `warning_events`: với cơ sở dữ liệu mới, cần tạo bảng từ mô hình SQLAlchemy trước rồi mới chạy migration. Lệnh đầy đủ ở [README gốc, mục Máy chủ](../README.md#máy-chủ).

## Quy trình thêm trường dữ liệu

1. Cập nhật mô hình trong `app/models.py` và thêm file migration kế tiếp trong `sql/`, viết theo kiểu `IF NOT EXISTS`.
2. Cập nhật `app/schemas.py` và endpoint trong `app/main.py`.
3. Cập nhật mô hình dữ liệu API phía ứng dụng trong package `data/remote` (`TripApiModels.kt`, `WarningApiModels.kt`, `StatsApiModels.kt`, `AuthApiModels.kt`).
4. Cập nhật hợp đồng dữ liệu `docs/ai-output-interface.md` và bảng API ở trên.

Schema được quản lý bằng các file SQL đánh số, không dùng Alembic.

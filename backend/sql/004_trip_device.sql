-- Hành trình ghi từ điện thoại nào. Xe chỉ lưu trên từng điện thoại, nên 1 tài khoản dùng
-- 2 máy sẽ có xe khác nhau; Lịch sử dùng mã máy (app tạo 1 lần khi cài) để biết xe của máy
-- khác hay xe đã xoá trên máy này, và tên máy (người dùng sửa được) để hiện kèm tên xe.
-- Hành trình cũ để NULL. Chạy được nhiều lần.

ALTER TABLE trips ADD COLUMN IF NOT EXISTS device_id VARCHAR(64);
ALTER TABLE trips ADD COLUMN IF NOT EXISTS device_name VARCHAR(40);

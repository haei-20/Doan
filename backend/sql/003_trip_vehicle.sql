-- Hành trình ghi lại của xe nào. Xe chỉ lưu trên điện thoại nên máy chủ giữ mã xe
-- (do app tạo) và tên xe lúc bắt đầu, để xe đã xoá hoặc đổi tên vẫn hiện được.
-- Hành trình cũ để NULL ("Chưa gán xe"). Chạy được nhiều lần.

ALTER TABLE trips ADD COLUMN IF NOT EXISTS vehicle_id VARCHAR(64);
ALTER TABLE trips ADD COLUMN IF NOT EXISTS vehicle_name VARCHAR(40);

CREATE INDEX IF NOT EXISTS ix_trips_user_vehicle ON trips(user_id, vehicle_id);

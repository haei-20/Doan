-- Lưu lại toạ độ điểm đầu, điểm cuối của hành trình và nơi xảy ra cảnh báo
-- (bản đầu của 005 đã bỏ các cột này). Trống khi chưa có GPS.

ALTER TABLE trips
    ADD COLUMN IF NOT EXISTS start_latitude  DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS start_longitude DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS end_latitude    DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS end_longitude   DOUBLE PRECISION;

ALTER TABLE warning_events
    ADD COLUMN IF NOT EXISTS latitude  DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION;

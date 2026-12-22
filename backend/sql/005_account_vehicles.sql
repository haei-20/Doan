-- Xe thuộc tài khoản, hành trình thuộc xe:
--   users 1-n vehicles 1-n trips 1-n warning_events
-- Xoá xe là xoá luôn hành trình và cảnh báo của xe. Bỏ các cột không chỗ nào đọc.
--
-- CÓ XOÁ DỮ LIỆU: các cột bị bỏ, và hành trình không rõ của tài khoản nào (user_id NULL,
-- tạo trước khi có đăng nhập, app không hiện). Sao lưu trước khi chạy trên dữ liệu thật.
-- Chạy cùng các file trước bằng `python -m app.migrate`; chạy lại nhiều lần không mất gì thêm.

CREATE TABLE IF NOT EXISTS vehicles (
    id                  VARCHAR(64)      PRIMARY KEY,
    user_id             BIGINT           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name                VARCHAR(40)      NOT NULL,
    bumper_offset_m     DOUBLE PRECISION NOT NULL,
    camera_height_m     DOUBLE PRECISION,
    reference_height_m  DOUBLE PRECISION,
    horizon_offset_px   DOUBLE PRECISION,
    horizon_landscape   BOOLEAN,
    calibrated_focal_px DOUBLE PRECISION,
    created_at          TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

-- Điện thoại đã hiệu chỉnh: đường chân trời và tiêu cự chỉ đúng với camera của máy đó
ALTER TABLE vehicles ADD COLUMN IF NOT EXISTS calibrated_device_id VARCHAR(64);

-- ---------------- Tạo xe từ các hành trình đã có ----------------
-- Trước đây xe chỉ lưu trên điện thoại nên 2 tài khoản dùng chung máy có thể ghi cùng mã xe:
-- xe thuộc tài khoản có id nhỏ hơn, tài khoản kia được một xe mới cùng tên.
-- Hành trình chưa gán xe được gom vào "Xe cũ" của tài khoản đó.

DROP TABLE IF EXISTS trip_vehicle_map;

CREATE TEMP TABLE trip_vehicle_map AS
SELECT
    s.user_id,
    s.old_id,
    CASE
        WHEN s.old_id IS NULL THEN 'old-' || s.user_id
        WHEN s.user_id = s.owner_id THEN s.old_id
        ELSE md5(s.user_id || ':' || s.old_id)
    END AS new_id
FROM (
    SELECT DISTINCT
        t.user_id,
        t.vehicle_id AS old_id,
        COALESCE(
            (SELECT v.user_id FROM vehicles v WHERE v.id = t.vehicle_id),
            (SELECT MIN(o.user_id) FROM trips o WHERE o.vehicle_id = t.vehicle_id)
        ) AS owner_id
    FROM trips t
    WHERE t.user_id IS NOT NULL
) s;

INSERT INTO vehicles (id, user_id, name, bumper_offset_m, created_at)
SELECT DISTINCT ON (m.new_id)
    m.new_id,
    m.user_id,
    CASE WHEN m.old_id IS NULL THEN 'Xe cũ' ELSE COALESCE(t.vehicle_name, 'Xe') END,
    2.0,
    t.started_at
FROM trip_vehicle_map m
JOIN trips t
    ON t.user_id = m.user_id
    AND t.vehicle_id IS NOT DISTINCT FROM m.old_id
-- Tên xe lấy ở hành trình gần nhất
ORDER BY m.new_id, t.started_at DESC
ON CONFLICT (id) DO NOTHING;

UPDATE trips t
SET vehicle_id = m.new_id
FROM trip_vehicle_map m
WHERE t.user_id = m.user_id
  AND t.vehicle_id IS NOT DISTINCT FROM m.old_id;

DROP TABLE trip_vehicle_map;

DELETE FROM trips t
WHERE NOT EXISTS (SELECT 1 FROM vehicles v WHERE v.id = t.vehicle_id);

-- ---------------- Ràng buộc ----------------

-- 1 người không có 2 xe trùng tên; khác người thì được
UPDATE vehicles v
SET name = left(v.name, 30) || ' ' || left(md5(v.id), 6)
FROM (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY user_id, name ORDER BY created_at, id) AS position
    FROM vehicles
) d
WHERE d.id = v.id AND d.position > 1;

ALTER TABLE vehicles DROP CONSTRAINT IF EXISTS vehicles_user_id_name_key;
ALTER TABLE vehicles ADD CONSTRAINT vehicles_user_id_name_key UNIQUE (user_id, name);

ALTER TABLE trips ALTER COLUMN vehicle_id SET NOT NULL;
ALTER TABLE trips DROP CONSTRAINT IF EXISTS trips_vehicle_id_fkey;
ALTER TABLE trips ADD CONSTRAINT trips_vehicle_id_fkey
    FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE;

-- ---------------- Bỏ cột không dùng ----------------
-- Bỏ trips.user_id kéo theo ix_trips_user_id và ix_trips_user_vehicle

ALTER TABLE trips
    DROP COLUMN IF EXISTS user_id,
    DROP COLUMN IF EXISTS vehicle_name,
    DROP COLUMN IF EXISTS device_id,
    DROP COLUMN IF EXISTS device_name,
    DROP COLUMN IF EXISTS start_latitude,
    DROP COLUMN IF EXISTS start_longitude,
    DROP COLUMN IF EXISTS end_latitude,
    DROP COLUMN IF EXISTS end_longitude,
    DROP COLUMN IF EXISTS created_at;

ALTER TABLE warning_events
    DROP COLUMN IF EXISTS latitude,
    DROP COLUMN IF EXISTS longitude,
    DROP COLUMN IF EXISTS confidence;

ALTER TABLE users
    DROP COLUMN IF EXISTS is_active,
    DROP COLUMN IF EXISTS created_at;

ALTER TABLE auth_tokens DROP COLUMN IF EXISTS created_at;

-- ---------------- Index ----------------

CREATE INDEX IF NOT EXISTS ix_trips_vehicle_started ON trips(vehicle_id, started_at);
CREATE INDEX IF NOT EXISTS ix_warning_events_trip_id ON warning_events(trip_id);

-- UNIQUE (user_id, name) đã phục vụ tìm theo user_id
DROP INDEX IF EXISTS ix_vehicles_user_id;

-- Email luôn lưu chữ thường nên 1 ràng buộc UNIQUE là đủ
DROP INDEX IF EXISTS ux_users_email;
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_email_key;
ALTER TABLE users ADD CONSTRAINT users_email_key UNIQUE (email);

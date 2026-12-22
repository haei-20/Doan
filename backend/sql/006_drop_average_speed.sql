-- Tốc độ trung bình là số dẫn xuất: distance_km / (ended_at - started_at).
-- Máy chủ tính khi trả hành trình (Trip.average_speed_kmh trong app/models.py), không lưu nữa.

ALTER TABLE trips DROP COLUMN IF EXISTS average_speed_kmh;

-- Số phương tiện đếm được trong mỗi hành trình, theo 5 loại.
-- Chạy được nhiều lần. NULL nghĩa là "không đếm" (hành trình cũ, hoặc model nhận diện
-- phương tiện không chạy); khác với 0 là "có đếm nhưng không thấy chiếc nào".

ALTER TABLE trips ADD COLUMN IF NOT EXISTS motorcycle_count INTEGER;
ALTER TABLE trips ADD COLUMN IF NOT EXISTS car_count INTEGER;
ALTER TABLE trips ADD COLUMN IF NOT EXISTS truck_count INTEGER;
ALTER TABLE trips ADD COLUMN IF NOT EXISTS bus_count INTEGER;
ALTER TABLE trips ADD COLUMN IF NOT EXISTS bicycle_count INTEGER;

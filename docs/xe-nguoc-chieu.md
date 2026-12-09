# Lọc xe ngược chiều: cách đo biên 15 km/h

Bộ lọc ở `collision/CollisionRiskEvaluator.kt` (`isOncoming`) coi phương tiện là xe ngược chiều khi:

- tốc độ GPS tin được (`GpsData.trustedSpeedKmh`) và `≥ 10` km/h,
- tốc độ tiếp cận `v_closing > v_mình + 15 km/h`,
- tâm hộp ở nửa trái khung hình (`center_x < 0.5`).

Lý do: với xe cùng chiều phía trước thì `v_closing = v_mình − v_xe_trước ≤ v_mình`. Với xe ngược chiều thì `v_closing = v_mình + v_xe_kia`. Biên 15 km/h chừa cho nhiễu của `v_closing` (ước lượng từ chiều cao hộp) và độ trễ GPS. Đây là **giá trị khởi đầu, chưa đo**.

## Cần đo gì

Sai số `e = v_closing_đo − v_closing_thật` của xe **cùng chiều**. Biên phải lớn hơn hẳn `e` (ví dụ lớn hơn phân vị 95% của `e`), để xe cùng chiều phanh gấp không bị nhận nhầm là xe ngược chiều.

## Đo khi không có ô tô

Phép đo chỉ cần **camera và xe kia chuyển động tương đối**, không cần xe của mình:

1. **Ngồi ghế trước xe khách, taxi hoặc xe công nghệ**: giữ hoặc kẹp điện thoại sát kính lái, chạy app như khi lái. Đây là cách gần với thực tế nhất (có cả GPS lẫn xe cùng chiều, ngược chiều).
2. **Xe máy có giá kẹp điện thoại**: camera thấp hơn ô tô; tạo 1 hồ sơ xe riêng ở Trang chủ, và nếu chọn cách tính khoảng cách Đường chân trời thì phải hiệu chỉnh lại cho xe máy. Tốc độ tiếp cận vẫn đo được bình thường.
3. **Đứng yên bên đường** (không cần GPS), cho 1 xe máy chạy thẳng tới camera với tốc độ giữ đều, đọc trên đồng hồ, ví dụ 20 rồi 30 km/h. So `closing_speed_mps × 3.6` trong `details` với tốc độ đồng hồ, ta được trực tiếp sai số `e`. Khi xe mình đứng yên thì bộ lọc không chạy nên cảnh báo vẫn được ghi lại. Lưu ý giữ khoảng cách an toàn, xe đi lệch sang bên camera chứ không lao thẳng vào người.

Cách 3 dễ làm nhất và đủ để chọn biên: `e` gần như không phụ thuộc xe mình có chạy hay không, vì `v_closing` chỉ tính từ khung hình.

## Lấy số liệu từ cơ sở dữ liệu

Mỗi cảnh báo `COLLISION` lưu `speed_kmh` (tốc độ GPS lúc đó), `details.closing_speed_mps` và `details.center_x`. Lệnh sau liệt kê các cảnh báo va chạm của 1 hành trình (thay `:trip_id`):

```sql
SELECT
    w.occurred_at,
    w.details->>'class'                                   AS lop,
    (w.details->>'distance_m')::float                     AS khoang_cach_m,
    w.speed_kmh                                           AS v_minh_kmh,
    round(((w.details->>'closing_speed_mps')::float * 3.6)::numeric, 1)
                                                          AS v_closing_kmh,
    round(((w.details->>'closing_speed_mps')::float * 3.6 - w.speed_kmh)::numeric, 1)
                                                          AS vuot_v_minh_kmh,
    (w.details->>'center_x')::float                       AS center_x
FROM warning_events w
WHERE w.trip_id = :trip_id
  AND w.warning_type = 'COLLISION'
ORDER BY w.occurred_at;
```

Với cách 3: ghi lại giờ và tốc độ đồng hồ của từng lượt chạy, rồi ghép với `occurred_at` để tính `e = v_closing_kmh − tốc độ đồng hồ`. Đưa phân bố `e` vào báo cáo và chọn biên lớn hơn phân vị 95%. Nếu kết quả khác 15 km/h thì đổi `oncomingMarginKmh` trong `CollisionRiskEvaluator`.

## Giới hạn đã biết

- Không có nhận diện làn đường: đường cong gắt có thể đẩy xe cùng chiều sang nửa trái, hoặc xe ngược chiều sang nửa phải.
- Xe ngược chiều đi giữa đường hẹp (tâm hộp ở nửa phải) không bị lọc, nên vẫn cảnh báo. Đây là lựa chọn có chủ đích: thà báo nhầm còn hơn bỏ sót.
- Nước đi bên trái phải đổi điều kiện nửa trái thành nửa phải (`oncomingSideMaxCenterX`).
- Mất GPS hoặc GPS yếu thì không lọc, xe ngược chiều có thể gây cảnh báo nhầm như trước.

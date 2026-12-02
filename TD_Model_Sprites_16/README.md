# Thủ Thành · Tháp, kíp vận hành và hiệu ứng

Mở [index.html](index.html) để xem model trên map, đổi góc quay và bắn thử. Khi chia sẻ bản xem thử, giải nén cả gói để trình duyệt đọc đủ PNG và dữ liệu.

Bộ này có 12 model và 4 lớp lắp ghép. Riêng trại lính dùng một PNG 256 × 256 ở góc xiên trong ảnh bạn khoanh. Các model xoay nằm trong `models/` và có atlas PNG nền trong suốt gồm 4 cột, 4 hàng, 256 × 256 px mỗi ô.

Ba file `models-3d/*.glb` chứa model radar, cối 82 và pháo 105 dựng cho bộ sprite. Mỗi file có một node gốc với thiết bị, từng người và điểm phát đạn. Xoay node gốc để kíp vận hành giữ nguyên vị trí trên tháp. `art/` chứa các mẫu hình ảnh dùng để lấy kiểu dáng, màu và texture.

`art/tower-materials.png` chứa sáu mẫu vật liệu dùng chung cho ba tháp. Hàng trên gồm thép sơn olive, đồng và vải khaki. Hàng dưới gồm da thuộc, màu da và cao su. Trình render lấy mẫu theo tọa độ trên model để vết sơn và vân vải đi cùng các bộ phận qua 16 góc.

## Thông số ghép vào Java2D

- `manifest.json` ánh xạ `TowerType` và `EnemyType` của dự án tới tên sprite. `friendlySoldier` là lính chiến hào.
- Ô số 0 hướng sang phải. Chỉ số tăng theo chiều kim đồng hồ, mỗi ô 22,5°. Với góc từ `atan2(dy, dx)` dùng `Math.floorMod((int) Math.round(heading * 16 / (2 * Math.PI)), 16)`.
- Góc trái trên của ô nguồn là `(index % 4 * 256, index / 4 * 256)`. Với `frameCount: 1` luôn lấy ô 0. Điểm neo trong mỗi ô là `(128, 174)`. Dùng hệ số `scale` của từng atlas để quy đổi sang kích thước xem thử trên map.
- Vẽ `tank-hull` và `jeep-crewed` theo hướng di chuyển. Jeep chứa tài xế, xạ thủ đứng phía sau và trụ súng giữa hai ghế trước. Lấy `mounts[index]` từ lớp thân xe, nhân với `scale` rồi cộng vào tọa độ xe.
- Vẽ `tank-turret` hoặc `jeep-gun` từ điểm lắp, dùng chỉ số theo hướng ngắm. Lớp xoay của Jeep chỉ chứa súng. Mỗi `muzzles[index]` là độ lệch pixel so với điểm neo của lớp xoay. Nhân với `scale` của lớp trước khi đặt đạn.
- Radar, cối 82 và pháo 105 có `muzzles` theo góc và `crew` ghi vị trí từng người trong hệ tọa độ tháp. `crew[].head` là điểm đánh dấu khi xem sprite. Demo có nút đánh dấu để theo dõi từng người qua 16 góc.

## Đạn và va chạm

`effects/` có 5 sprite đạn và 5 atlas va chạm. Các mẫu màu và silhouette lấy từ ảnh gốc trong `art/`. Tia súng máy có atlas riêng. Bốn vụ nổ có 18 khung từ lóe sáng tới khói tan, với điểm va chạm giữa không trung cho radar và sát mặt đất cho các loại còn lại.

- Sprite đạn quay mặt sang phải, kích thước 192 × 96. Canh `round.nose` vào vị trí đầu đạn rồi xoay theo tiếp tuyến đường bay.
- Atlas va chạm có 6 cột, 3 hàng và ô 192 × 192. Canh `impact.anchor` vào vị trí va chạm.
- Thông tin tên file, số khung và điểm neo nằm trong `manifest.json`.

## Dựng lại

Chạy `node tools/rebuild.mjs` với Node.js và JDK 17 trở lên để xuất lại các sprite đã sửa và hiệu ứng. Sau đó chạy `node tools/sync-game.mjs` để cập nhật tài nguyên của game Java.

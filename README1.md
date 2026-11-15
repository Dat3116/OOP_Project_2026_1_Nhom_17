# TD-OOP

Game thủ thành viết bằng Java Swing. README này dùng cho bản V33. Mở thư mục `TowerDefense` trong VS Code, dùng JDK 17 trở lên và chạy `src/main/Main.java`.

## Các lớp có sẵn

| Lớp | Object lấy từ đâu | Dùng để làm gì |
| --- | --- | --- |
| `Game` | `game` được tạo trong `Main.java` | Quản lý trận, tạm dừng và gọi các module. |
| `GameMap` | `map` được truyền vào `onMapStarted(map)` | Giữ đường đi, bệ tháp và chiến hào. |
| `Path` | `route` lấy từ `map.getPaths()` | Tính tọa độ enemy theo quãng đường. |
| `TowerSlot` | `slot` được truyền vào `onSlotSelected(slot)` | Đại diện cho một bệ đặt tháp cụ thể. |
| `SquadController` | `controller = game.getSquads()` sau khi vào trận | Triển khai, điều chuyển và thu hồi lính. |
| `AudioSettings` | `settings = game.getAudioSettings()` | Giữ giá trị của hai thanh âm lượng. |

Ví dụ, `TowerSlot` là class, còn `slot` là biến trỏ tới một object bệ có sẵn trên map. Khi xây tháp, giữ lại chính `slot` nhận từ game để lấy ID và tọa độ.

## Nối vào game loop

Mỗi phần có thể có một lớp triển khai `GameModule`. Đăng ký object của lớp đó bằng `game.addModule(module)` trong `Main.java`, bên trong `SwingUtilities.invokeLater` và trước `game.showWindow()`. Engine sẽ tự gọi các phương thức sau.

| Phương thức | Dùng khi nào |
| --- | --- |
| `onMapStarted(GameMap map)` | Vào trận. Lấy map, độ khó qua `game.getDifficulty()` và controller của trận. |
| `update(double deltaSeconds)` | Cập nhật trận đang chơi. `deltaSeconds` tính bằng giây. |
| `renderWorld(Graphics2D g)` | Vẽ enemy, tháp, đạn và lính. |
| `renderOverlay(Graphics2D g)` | Vẽ HUD và menu mua tháp do thành viên 3 làm. |
| `onSlotSelected(TowerSlot slot)` | Nhận bệ vừa bấm. Bấm nền trống thì nhận `null` nếu click tới được engine. |
| `onPointerPressed(Point2D.Double point,int button)` | Xử lý click trong menu tự vẽ. Trả `true` để giữ click, hoặc `false` để engine xử lý tiếp. |
| `onSessionEnded()` | Dọn dữ liệu khi rời trận hoặc bắt đầu trận mới. |

Tọa độ vẽ và tọa độ chuột trong các phương thức trên đều theo hệ **1280×720**. Khi ráp phần chơi thật, để **F3 tắt** để tránh click vào chức năng thử của `DebugTools`.

## Thành viên 2 — Enemy, tháp và trại lính

**Enemy.** Mỗi `Enemy` giữ một `Path` lấy từ `map.getPaths()`, tốc độ và quãng đường đã đi. Mỗi lần cập nhật, tăng quãng đường rồi hỏi `Path` vị trí mới.

```java
distance+=speed*deltaSeconds;
Point2D.Double position=route.getPointAtDistance(distance);
boolean reachedBase=distance>=route.getLength();
```

`distance` là thuộc tính của từng enemy, khởi đầu bằng 0. `speed` tính theo đơn vị tọa độ game mỗi giây. Có thể lấy góc xoay sprite bằng `route.getDirectionAtDistance(distance)` (radian). Khi enemy chết hoặc tới đích, loại khỏi danh sách và báo kết quả đúng một lần cho thành viên 3.

**Tháp.** Nhận bệ từ `onSlotSelected(slot)`. Lưu tháp theo `slot.getId()` và vẽ chân tháp tại `slot.getPosition()`. Tầm bắn và sát thương là thuộc tính của `Tower` do thành viên 2 viết. Với tháp thường, `slot.occupy()` trả `true` nếu giữ bệ thành công và `slot.release()` trả lại bệ khi tháo.

**Trại lính.** `slot.canBuildBarracks()` trả `true` ở A, B, C và D. Các bệ này cũng đặt được tháp thường. Lưu Barracks vào cùng danh sách tháp để chặn xây trùng. Riêng Barracks, để `slot.isOccupied()` là `false` vì V33 dùng cờ này để chặn đường triển khai lính.

| Việc cần làm | Phương thức có sẵn |
| --- | --- |
| Chọn chỗ xuống hào | `controller.availableDestinations(slot,4)` trả các đích còn trống cho toán 4 lính. |
| Đưa lính xuống hào | `controller.deploy(id,slot,destination,4)` trả object `Squad`, hoặc `null` nếu chưa triển khai được. |
| Chuyển hào | Lấy toán bằng `controller.squadAt(slot)`, lấy đích bằng `controller.relocationDestinations(squad)`, rồi gọi `controller.relocate(squad,destination)`. |
| Thu hồi | Gọi `controller.recall(squad.getId())`. Nếu có đặt lệnh chờ bằng `order(...)`, dùng `cancelOrder(slot)` khi tháo trại. |
| Vẽ lính | Duyệt `controller.getSquads()`. Với từng lính, lấy `squad.pose(i).point()`. Bỏ qua pose ở pha `WAITING` hoặc có `squad.isCovered(pose)` là `true`. |

Engine cập nhật các toán lính mỗi tick. Phần của thành viên 2 gọi lệnh và vẽ sprite từ `Squad`.

## Thành viên 3 — HUD, wave, tiền và âm thanh

- **HUD và wave** — Giữ máu căn cứ, tiền và wave trong lớp quản lý trận. Cập nhật qua `update(...)` và vẽ qua `renderOverlay(...)`. `GameState` đang dùng cho các màn hình và tạm dừng. Có thể dùng `game.getEnemyCount()` để hiển thị tổng enemy nếu module combat triển khai `getEnemyCount()`. Số tổng có tính enemy thử khi Debug đang tạo enemy.
- **Mua và nâng cấp** — Nhận `TowerSlot` qua `onSlotSelected(slot)`, kiểm tra tiền, gọi phần chiến đấu rồi trừ tiền khi thao tác thành công. Thống nhất với thành viên 2 các lệnh sinh enemy, mua/nâng cấp tháp và cách báo quái chết hoặc lọt căn cứ. `CombatSystem`, `WaveManager`, `EconomyManager` và `GameUI` là tên lớp đề xuất trong phân công.
- **Âm thanh** — Truyền cùng object `game.getAudioSettings()` vào lớp phát âm thanh. Dùng `settings.getMusicVolume()` cho nhạc nền và `settings.getEffectsVolume()` cho tiếng hiệu ứng. Cả hai trả 0–100, mặc định 70. Để nhạc đổi âm lượng ngay trong Cài đặt, phần âm thanh cần đọc giá trị ở menu, chẳng hạn qua Swing Timer riêng. `GameModule.update(...)` chỉ chạy khi trận đang chơi.

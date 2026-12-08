# Kiến trúc dự án

Ứng dụng Java Swing/Java2D, không dùng thư viện đồ họa ngoài. Điểm vào là `main.Main`.

| Thành phần | Trách nhiệm |
| --- | --- |
| `game.Game`, `GamePanel`, `Viewport` | Trạng thái màn hình, vòng lặp Swing, chuyển đổi tọa độ 1280×720 và input. |
| `GameModule` | Giao diện vòng đời cho các module; `Main` đăng ký combat và hiệu ứng bản đồ. |
| `CombatModule`, `CombatBalance`, `ProjectileFlight` | Xây dựng, kinh tế, các đợt địch, chiến đấu và quỹ đạo hiển thị. |
| `EnemyCombat` | Nhắm và xoay vũ khí Tank/Jeep, đạn phản kích, lượt bay, bom đang rơi, sát thương công trình và hiệu ứng va chạm. |
| `entities` | Trạng thái tháp, địch, máy bay và đạn; chỉ số theo loại và cấp. |
| `map` | Bốn bản đồ, đường đi, bệ xây tháp và phép chiếu tầm bắn. |
| `render` | Nạp và lưu cache sprite chiến trường, hiệu chỉnh phối cảnh, vẽ mô hình, ánh sáng và hiệu ứng va chạm. |
| `ui` | Menu, HUD, bảng tháp, hướng dẫn và hiệu ứng tương tác. |
| `audio` | Cài đặt âm thanh, chuẩn bị và phát nhạc/hiệu ứng. |
| `input`, `main` | Sự kiện chuột/phím và điểm vào ứng dụng. |

Bốn tháp dùng chung vòng đời giữ bệ khi bắt đầu xây và nhả bệ khi hủy, bán hoặc bị phá. Máy bay tính làn tuần tra và điểm ném bom trong `EnemyCombat`, độc lập với tuyến đường bộ. Chiến hào và cầu là một phần của tranh nền.

Mọi thay đổi trạng thái game chạy trên Swing EDT. `SwingWorker` chuẩn bị tài nguyên chiến trường ngoài EDT; các sprite, hoạt ảnh và hiệu ứng được tái sử dụng khi chơi lại. Việc nạp dùng classpath nên bản JAR không phụ thuộc thư mục `src`.

Thông tin atlas nằm trong `src/resources/config/`. `SpriteAssets` đọc `assets.properties` và `approved-overrides.properties` để chuẩn bị sprite theo tọa độ tâm quay, đầu nòng và điểm chạm đất. Các đường dẫn trong cấu hình tính từ `/resources/` trên classpath.

| Nhóm | Thư mục trong `src/resources/` |
| --- | --- |
| Sprite chiến trường | `models/towers/`, `models/enemies/` |
| Đạn, va chạm và hiệu ứng nền | `effects/projectiles/`, `effects/impacts/`, `effects/ambient/` |
| Bản đồ | `maps/` |
| Giao diện | `ui/backgrounds/`, `ui/components/`, `ui/icons/`, `ui/towers/` |
| Âm thanh và font | `audio/`, `fonts/` |

Popup của cả năm tháp dùng khung sprite từ mô hình trên bản đồ. Tài liệu nguồn của 32 khung Radar trinh sát nằm trong `docs/graphics/scout-radar/`. Các PNG runtime nằm trong `models/towers/scout-radar/`.

`CombatModule` và các lớp chiến đấu ở trong `game` để dùng cơ chế chọn bệ, hướng dẫn và vòng đời trận đấu qua quyền truy cập cùng package. `ExplosionProfile` nằm cùng `TowerType` và `Projectile` trong `entities`. Hiệu ứng phụ thuộc hình học và bệ xây ở trong `map`.

`projectionStrength` trong khoảng 0–1 nội suy giữa hình học đã vẽ và phép hiệu chỉnh đầy đủ. Chỉ hiệu chỉnh hình ảnh; tầm bắn và logic dùng `map.GroundRange` riêng. Không sửa chỉ số để bù cho thay đổi hình ảnh.

Kiểm thử trong `tests` là các chương trình assertion độc lập, chạy bằng `build.ps1`. `DebugTools` là công cụ F3 có chủ đích và vẫn thuộc ứng dụng.

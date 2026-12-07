# Kiến trúc dự án

Ứng dụng Java Swing/Java2D, không dùng thư viện đồ họa ngoài. Điểm vào là `main.Main`.

| Thành phần | Trách nhiệm |
| --- | --- |
| `game.Game`, `GamePanel`, `Viewport` | Trạng thái màn hình, vòng lặp Swing, chuyển đổi tọa độ 1280×720 và input. |
| `GameModule` | Giao diện vòng đời cho các module; `Main` đăng ký combat và hiệu ứng bản đồ. |
| `CombatModule`, `CombatBalance`, `ProjectileFlight` | Xây dựng, kinh tế, các đợt địch, chiến đấu và quỹ đạo hiển thị. |
| `EnemyCombat` | Nhắm và xoay vũ khí Tank/Jeep, đạn phản kích, lượt bay, bom đang rơi, sát thương công trình và hiệu ứng va chạm. |
| `entities` | Trạng thái tháp, địch, máy bay và đạn; chỉ số theo loại và cấp. |
| `map` | Bản đồ, đường đi, 13 bệ xây tháp đồng nhất và phép chiếu tầm bắn. |
| `ReviewedArt`, `TowerGroundArt`, `SpriteScale`, `SpriteMotion` | Nạp atlas, hiệu chỉnh phối cảnh và chuẩn bị các khung hình cache. |
| `PaintedModels`, `BattlefieldArt`, `GroundShadows` | Vẽ mô hình, đầu nòng, bóng và các lớp hình ảnh chiến trường. |
| Các lớp UI còn lại | Menu, HUD, bảng tháp và hiệu ứng tương tác. |
| `audio` | Tổng hợp và phát nhạc/hiệu ứng trên luồng riêng. |

Bốn tháp dùng chung vòng đời giữ bệ khi bắt đầu xây và nhả bệ khi hủy, bán hoặc bị phá. Máy bay tính làn tuần tra và điểm ném bom trong `EnemyCombat`, độc lập với tuyến đường bộ. Chiến hào và cầu là một phần của tranh nền.

Mọi thay đổi trạng thái game chạy trên Swing EDT. `SwingWorker` chuẩn bị tài nguyên chiến trường ngoài EDT; các sprite, hoạt ảnh và hiệu ứng được tái sử dụng khi chơi lại. Việc nạp dùng classpath nên bản JAR không phụ thuộc thư mục `src`.

Thông tin atlas cơ sở nằm trong `src/resources/models/reviewed/assets.properties`; `approved-overrides.properties` ghi đè bằng bộ ảnh đã duyệt và tọa độ pivot/đầu nòng/điểm chạm đất. Các file `src/resources/models/{artillery,mortar,radar_anti_air}.png` là hình cho bảng thông tin tháp, vẫn cần giữ.

`projectionStrength` trong khoảng 0–1 nội suy giữa hình học đã vẽ và phép hiệu chỉnh đầy đủ. Chỉ hiệu chỉnh hình ảnh; tầm bắn và logic dùng `map.GroundRange` riêng. Không sửa chỉ số để bù cho thay đổi hình ảnh.

Kiểm thử trong `tests` là các chương trình assertion độc lập, chạy bằng `build.ps1`. `DebugTools` là công cụ F3 có chủ đích và vẫn thuộc ứng dụng.

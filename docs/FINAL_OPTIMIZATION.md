# Tối ưu đồ họa và bản nộp cuối

Kết quả dưới đây lưu lại phép đo tối ưu đồ họa từ mốc `99c676c`. Phép đo dành cho bản bốn tháp dùng cảnh tải riêng và nằm ở cuối báo cáo.

## Đồ họa

| Mẫu | `projectionStrength` | Dịch đầu nòng Y do pipeline, trước → sau | Thay đổi |
| --- | ---: | --- | --- |
| Pháo 105 mm | 0.20 | −4…+25 → −1…+5 px | Giảm đồng thời biến dạng phối cảnh, hạ nòng và chỉnh bánh xe. |
| Cối 82 mm | 0.30 | +1…+7 → 0…+2 px | Giữ chiều cao nòng và dáng hai lính. |
| Radar | 0.30 | +1…+11 → +1…+4 px | Giảm ép chiều cao cụm radar và bệ. |
| Trung liên | 1.00 | 0…+1 → 0…+1 px | Hình render giữ nguyên. |

Các mức 0, 0.20, 0.30, 0.50 và 1.00 đã được đối chiếu trên ảnh cache thực của game. Không chuẩn hóa kích thước mọi hướng: giữ foreshortening và tỷ lệ do họa sĩ vẽ. Pháo chính diện có silhouette nguồn cao 63 px; pipeline cũ còn 49 px, bản cuối 59 px. Hai lính và texture không bị thay thế.

Đầu nòng lấy từ cùng lưới đơn điệu dùng dựng sprite. Bóng và điểm tiếp xúc bánh xe dùng cùng mức hiệu chỉnh; pivot không đổi. Flash và điểm xuất phát đạn tiếp tục dùng tọa độ đầu nòng này. Không thêm chuyển động giật cho toàn bộ kíp pháo; giữ quy tắc recoil hiện hành.

Các sheet trung liên, bộ binh địch, Jeep, Tank và máy bay trùng byte với bản tham chiếu. Không phát hiện thêm biến dạng cần sửa ở các mẫu này. Góc quay vẫn là 16 hướng hoặc 24 hướng đã có; khác biệt nhỏ vốn có trong tranh gốc được giữ lại.

| So sánh 16 hướng | Ảnh |
| --- | --- |
| Pháo | [Trước / sau](graphics/perspective-artillery-before-after.png) |
| Cối | [Trước / sau](graphics/perspective-mortar-before-after.png) |
| Radar | [Trước / sau](graphics/perspective-radar-before-after.png) |

## Cache và số đo của đợt tối ưu đồ họa

`SpriteScale.Frame` ghi lại vùng có pixel và offset. Lề trong suốt của sprite tĩnh, toàn bộ khung chuyển động và bóng được thu gọn một lần khi chuẩn bị cache, có đệm trong suốt 2 px để giữ nội suy. Pivot, tỷ lệ và pixel có alpha không đổi. Việc này giảm diện tích Java2D phải biến đổi mỗi frame, đặc biệt khi màn hình có scaling.

Toàn bộ sheet trước/sau riêng bước thu gọn cache trùng byte. Kiểm thử riêng đối chiếu pixel ở các tỷ lệ 1×, 1.25×, 1.5× và 2× cũng qua. Không scan alpha, tạo ảnh hay biến đổi sprite mới trong vòng lặp vẽ.

Cache rig jeep/tank được tái sử dụng. Trong warmup, các hiệu ứng dùng chung ảnh nguồn được decode một lần rồi bỏ cache nguồn tạm; chỉ giữ frame cần chạy. `SwingWorker` và cơ chế tái sử dụng tài nguyên khi chơi lại vẫn được giữ.

Đo trên cùng máy Windows, JVM 25.0.4.1, cửa sổ game thật 1280×720, có nhạc/hiệu ứng và ambient mặc định. Cảnh kiểm soát có 36 địch thuộc mọi loại và 5 tháp; 25 mẫu mỗi giây, bỏ 5 mẫu đầu. Trong phần đo ổn định, cảnh được nạp lại mỗi giây để tránh số địch/tháp giảm dần. Đây là cảnh tải kiểm soát, không phải benchmark toàn chiến dịch. Đồng hồ game vẫn dùng mục tiêu 60 FPS như checkpoint.

| Phép đo cửa sổ thật | Checkpoint | Bản cuối |
| --- | ---: | ---: |
| FPS trung bình sau warmup | 36.00 | 56.75 |
| FPS trung vị | 36 | 57 |
| Khoảng FPS sau warmup | 35–38 | 53–59 |
| Thời gian vẽ trung bình | 27.138 ms | 17.459 ms |
| Thời gian vẽ p95 | 29.251 ms | 19.262 ms |
| Tạo Game + module | 1537.539 ms | 1335.985 ms |
| Lệnh chọn độ khó trả về | 0.054 ms | 0.054 ms |
| Từ đầu chương trình đo tới sẵn sàng chơi | 3775.316 ms | 3681.360 ms |
| Khoảng heartbeat EDT lớn nhất khi nạp | 93.813 ms | 71.636 ms |

Thời gian vẽ trung bình giảm khoảng 35.7%. Các lần nạp riêng cho thấy ready time dao động khoảng 3.7–4.9 giây; không coi chênh lệch startup nhỏ trong một lần đo là bằng chứng tăng tốc chắc chắn.

Phép đo riêng trên `BufferedImage`, 80 frame warmup + 400 frame update/vẽ: trung bình 6.869 → 4.455 ms, p95 13.671 → 10.117 ms. Đây là thời gian xử lý phần mềm, không quy đổi thành FPS cửa sổ. Ở lần đo headless cuối, chọn độ khó trả về sau 3.688 ms; heartbeat EDT tối đa 14.320 ms, thời gian ready 3926.377 ms, trong đó khoảng 2459 ms sau khi tạo Game dành cho nạp bất đồng bộ và chuyển sang màn chơi. Số liệu cửa sổ nằm trong [PERFORMANCE.csv](PERFORMANCE.csv).

## Dọn dự án

| Nhóm tệp gốc đã xóa / thay thế | Số tệp | Lý do |
| --- | ---: | --- |
| `backups/` | 23 | Archive lịch sử không dùng khi build/chạy; đã giữ bản phục hồi ngoài dự án. |
| `target/cannon-refinement/` | 58 | Model thử nghiệm, GLB, bộ `TD_Model_Sprites_16` phục hồi, preview, công cụ dựng ảnh và class cũ. |
| `target/td-system-review/` | 228 | Bản sao source/config, ảnh review, báo cáo và class phục vụ lần audit trước. |
| 5 ZIP/JAR cũ trực tiếp dưới `target/` | 5 | Gói pháo, refinement, review, JAR và bản nộp cũ đã được thay thế. |
| `README1.md`, `docs/GOI_Y_CAC_LOAI_THAP.md` | 2 | Hướng dẫn ghép nhóm và đề xuất tháp đã lỗi thời; đã có README và ARCHITECTURE hiện hành. |
| `target/classes/` cũ | 154 | Class/resource copy được thay bởi clean build; đầu ra build được xóa sau kiểm chứng. |
| **Tổng các đường dẫn gốc** | **470** | **367,594,678 byte** được loại khỏi bản làm việc hoặc thay thế rồi dọn. |

Danh sách chính xác từng đường dẫn, dung lượng gốc và lý do: [CLEANUP_MANIFEST.csv](CLEANUP_MANIFEST.csv). Các helper Java, ảnh trung gian, profiler, log và bản chạy cô lập tạo cho lần kiểm chứng cuối cũng được xóa; chỉ giữ số liệu và ảnh so sánh cần xem xét.

Trước khi xóa 316 tệp nội dung cũ, từng tệp đã được so SHA-256 với bản phục hồi ngoài dự án tại `C:\Users\admin\AppData\Local\Temp\TowerDefense-recovery-20261206.zip`. Các bản build cũ cũng có trong archive này. Đây là đường dẫn phục hồi trên máy hiện tại, không nằm trong ZIP nộp; cần giữ archive nếu muốn phục hồi các nguồn thử nghiệm cũ.

23 archive lịch sử và 58 tệp của bộ thử nghiệm pháo còn được giữ riêng trong [TowerDefense-Legacy-Recovery.zip](https://chatgpt.com/library?file_id=libfile_151fc97155808191bfc85192b31dc281&account_id=personal), để phục hồi lâu dài mà không phụ thuộc thư mục Temp. Bản này chỉ chứa dữ liệu TowerDefense, không chứa dữ liệu dự án ngoài phạm vi.

Manifest dọn dẹp ở trên là hồ sơ lịch sử. [RUNTIME_RESOURCES.csv](RUNTIME_RESOURCES.csv) liệt kê tệp runtime của bản hiện tại theo SHA-256.

## Bản bốn tháp

`TrenchDefense` được thay bằng `EnemyCombat` cho phản kích của Tank/Jeep, xoay vũ khí, đầu nòng, đạn đang bay, sát thương công trình, hiệu ứng va chạm, máy bay và bom đang rơi. Các lượt bay tiếp tục dùng làn độc lập với hai tuyến địch mặt đất. Điểm mù Tank, tầm và nhịp bắn của xe, thuật toán chọn điểm ném bom và suy giảm sát thương theo vùng nổ giữ giá trị cũ. Jeep dùng bộ chỉ số hiện hành để nhắm tháp.

- Xóa `Squad`, `SquadController`, `Trench`, `TrenchEntryPoint`, `DefenseSlot` và các lớp con quản lý đội, lính và tư thế trong `TrenchDefense`. `DebugTools` chuyển sang gói `game`, giữ lệnh F3 và chạy thử tuyến địch với E.
- Dọn các phương thức thêm, nâng cấp và xóa trại, `order`, `recall`, `choices`, `roster`, `defender`, `selectGuardHeading`, `rifleMuzzle`, `barracksMenu`, `trenchOrder`, cùng các constructor mặc định tạo tháp/đạn trại. Bỏ cấu hình đội lính, điểm tiếp cận hào, mặt nạ che lính dưới cầu, hiệu ứng riêng và cue `IMPACT_POST`.
- Xóa `models/reviewed/models/{barracks,defender,defender-guard}.png` và `ui/tower/{barracks,barracks-roster}.png`. Xóa năm khóa trong `assets.properties` và `approved-overrides.properties` gồm ánh xạ loại tháp, ba atlas và tọa độ đầu nòng lính gác.
- Menu xây dùng bốn ô đối xứng với phím **1** Trung liên, **2** Cối 82 mm, **3** Pháo 105 mm và **4** Radar. Cả 13 bệ cùng giữ chỗ khi xây và nhả khi hủy, bán hoặc bị phá.
- SHA-256 xác nhận tất cả ảnh và tài nguyên dùng chung trùng byte với checkpoint. Hình cầu và chiến hào vẫn nằm trong ảnh nền gốc. Kiểm thử giữ mức hiệu chỉnh Pháo **0.20**, Cối **0.30** và Radar **0.30**, cùng hình Trung liên, tọa độ đầu nòng, bóng, cache hướng và nạp bất đồng bộ.


### Dung lượng và hiệu năng

| Phép đo | Trước | Sau |
| --- | ---: | ---: |
| Tệp Java runtime | 54 | 49 |
| Tệp kiểm thử Java | 4 | 4 |
| Tài nguyên runtime | 47 | 42 |
| Dung lượng tài nguyên | 34,29 MB | 32,23 MB |
| Dung lượng dự án nguồn, tính cả tài liệu | 35,88 MB | 33,50 MB |
| JAR độc lập | 33,70 MB | 31,60 MB |

Dung lượng dùng MB thập phân, tính source riêng với gói nộp và bỏ qua lịch sử Git, file sinh khi build và checkpoint.

Phép đo dùng Windows và JVM 25.0.4.1. Mỗi bản chạy ba JVM mới với cửa sổ Swing 1280×720, bốn tháp, 26 địch và hiệu ứng môi trường. Giữ nguyên bố trí tác nhân để so thời gian vẽ. Số liệu Swing lấy sau 2 giây làm nóng, trên 4,5 giây lấy mẫu mỗi lượt. Số liệu offscreen lấy trên 240 frame sau 80 frame làm nóng. Bảng ghi trung vị của ba lượt đo.

| Phép đo | Trước | Sau |
| --- | ---: | ---: |
| Tạo Game và chuẩn bị map | 1.956 ms | 2.038 ms |
| Từ lúc chương trình bắt đầu đến khi cửa sổ hiển thị | 2.175 ms | 2.297 ms |
| Thao tác chọn độ khó trả về | 0,111 ms | 0,114 ms |
| Nạp tài nguyên và vào trận sau khi cửa sổ mở | 3.683 ms | 2.744 ms |
| FPS Swing | 53,06 | 53,96 |
| Thời gian paint Swing trung bình | 18,75 ms | 18,44 ms |
| Thời gian paint Swing p95 | 22,46 ms | 21,76 ms |
| Thời gian vẽ foreground offscreen trung bình | 2,19 ms | 2,19 ms |
| Thời gian vẽ foreground offscreen p95 | 2,61 ms | 2,66 ms |

### Build và kiểm thử

- Clean build với `javac --release 17` và JAR gồm 103 lớp bytecode major 61. Bốn bộ kiểm thử dùng chính JAR đóng gói và đều qua. Script dùng thư mục build mới mỗi lượt để tránh lặp tài nguyên.
- Kiểm tra xây bằng cả phím lẫn chuột, hủy, nâng đến cấp 3, sửa, bán và phá hủy cho bốn loại tháp trên cả 13 bệ ở cả ba độ khó. Kiểm tra phản kích Tank/Jeep, điểm mù và hiệu ứng, thứ tự bom rơi và gây sát thương, tên lửa radar đuổi máy bay đang bay. Cả sáu loại địch, tám đợt, thắng, thua, tạm dừng, cài đặt, xác nhận, chơi lại và về sảnh đều được kiểm tra.
- Mở `java -jar ThuThanh.jar` từ thư mục chỉ chứa JAR. Cửa sổ xuất hiện sau khoảng 2,5 giây và tiếp tục hoạt động với stderr trống. Máy kiểm thử dùng JVM 25. Chạy trực tiếp trên JVM 17 và chơi thủ công đủ tám đợt vẫn chưa được xác nhận.
- Mô phỏng với vàng thật của trận thắng cả ba độ khó. Trong năm lượt thử lại cùng chiến thuật, kết quả là Dễ 5/5, Thường 5/5 và Khó 4/5. Mức Khó còn 2/8 HP căn cứ ở các lượt thắng, cho thấy biên sai sót nhỏ. Chỉ số và kinh tế giữ nguyên. Xem [COMBAT_BALANCE.md](COMBAT_BALANCE.md).

Checkpoint trước khi sửa gồm toàn bộ source, tài liệu và hai gói phát hành tại `C:\Users\admin\AppData\Local\Temp\TowerDefense-before-barracks-removal-20261207.zip`. SHA-256 của checkpoint là `783EC637460C7DF8AD00EA926C26EA025440FE1744108E64B4783ED00346205F`.


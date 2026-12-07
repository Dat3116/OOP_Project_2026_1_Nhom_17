# Thủ Thành

Game Tower Defense chủ đề Điện Biên Phủ, viết bằng Java Swing và Java2D cho đồ án OOP.

## Yêu cầu và chạy

Cần JDK 17 trở lên để build; cần Java 17 trở lên để chạy JAR. Không cần thư viện ngoài.

```powershell
.\build.ps1
.\run.bat
```

Script build sạch, tạo `dist/ThuThanh.jar` và chạy các kiểm thử với assertions. Có thể chạy trực tiếp:

```powershell
java -jar dist/ThuThanh.jar
```

Nếu dùng Maven, `mvn clean package` tạo `target/oop-project-2026-1-1.0.0.jar`. Các kiểm thử độc lập hiện được chạy qua `build.ps1`.

## Điều khiển

- Bấm bệ trống để mở menu xây. Cả 13 bệ, gồm A–D, nhận đủ bốn loại tháp.
- Chọn bằng chuột hoặc phím `1` Trung liên, `2` Cối 82 mm, `3` Pháo 105 mm, `4` Radar phòng không.
- Bấm tháp đã xây để nâng cấp, sửa hoặc bán. Phím `U` nâng cấp. Phím `X` hoặc chuột phải bán tháp hay hủy xây.
- Radar đánh mục tiêu trên không. Máy bay xuất hiện từ đợt 3.
- `Esc` hoặc nút góc phải mở/tắt tạm dừng. Menu có cài đặt âm thanh và xác nhận về sảnh/thoát.
- `H` mở hướng dẫn nhanh. Bảng hướng dẫn tạm dừng diễn biến trận đấu trong khi đọc.
- `F3` bật công cụ kiểm tra bố trí bản đồ và FPS.

Mỗi trận có 8 đợt. Đợt lẻ diễn ra ban ngày và đợt chẵn diễn ra ban đêm. Tiêu diệt địch đợt cuối để thắng. Căn cứ hết HP thì thua. Có thể chơi lại hoặc về sảnh từ màn kết quả. Kỷ lục điểm, đợt xa nhất và kết quả thắng được lưu theo độ khó trong `td-oop-records.properties` tại thư mục người dùng.

Sửa tháp hồi đầy độ bền. Giá sửa bằng 32% tổng đầu tư nhân tỷ lệ HP thiếu, làm tròn lên. Bán hoàn 50% giá xây và 35% chi phí nâng cấp, làm tròn từng phần xuống.

## Tài liệu

- [Kiến trúc và tài nguyên](docs/ARCHITECTURE.md)
- [Cân bằng chiến đấu](docs/COMBAT_BALANCE.md)
- [Kết quả tối ưu và kiểm thử cuối](docs/FINAL_OPTIMIZATION.md)
- [Nguồn gốc nhạc nền](docs/AUDIO_PROVENANCE.md)

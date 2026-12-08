# Thủ Thành

Game tower defense viết bằng Java Swing cho đồ án OOP.

## Yêu cầu

- JDK 17
- Maven

## Chạy

```powershell
mvn clean package
java -jar target/oop-project-2026-1-1.0.0.jar
```

Mỗi trận có 8 đợt. Hạ hết địch trong đợt cuối để thắng. Khi căn cứ hết máu, trận kết thúc với kết quả thất bại. Bạn có thể chơi lại hoặc về sảnh từ màn hình kết quả.

Độ khó được mở khóa theo tiến trình: cần thắng ở mức **Dễ** để mở **Thường**, và thắng **Thường** để mở **Khó**. Tiến trình mở khóa được lưu giữa các lần chơi.

## Điều khiển

- Bấm vào bệ trống để mở danh sách tháp, rồi bấm tháp muốn xây hoặc nhấn phím `1`–`5`.
- Trại lính chỉ xây được tại A, B, C và D. Sau khi xây xong, bốn lính tự xuống hào còn chỗ. Dùng **Chọn hào** rồi bấm đích trên bản đồ, hoặc dùng **Thu quân** để đưa lính về trại. Lính bị hạ lần lượt hồi sau mỗi 8 giây.
- Xe gắn súng máy xuất hiện từ đợt 2. Xây **Radar phòng không** để chặn máy bay từ đợt 3.
- Máy bay tuần tra qua nhiều lượt, giữ lượng máu còn lại khi quay trở lại và tấn công tháp hoặc lính. Bấm **Sửa tháp** trong bảng công trình để hồi đầy độ bền với giá 1 vàng cho mỗi 4 HP thiếu, làm tròn lên.
- Bấm tháp đã xây để xem thông số. Dùng nút Nâng cấp hoặc phím `U`.
- Dùng nút Bán, phím `X` hoặc chuột phải để bán tháp. Bấm bệ đang thi công để mở nút Hủy xây.
- Tạm dừng: `Esc` hoặc nút góc trên bên phải.
- Bật/tắt công cụ thử nghiệm: `F3`.

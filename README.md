# Thủ Thành

Game tower defense viết bằng Java Swing cho đồ án OOP.

## Yêu cầu

Để build, dùng JDK 17 trở lên và đặt `JAVA_HOME` trỏ tới JDK hoặc thêm thư mục `bin` của JDK vào `PATH`. Để chạy JAR chỉ cần Java 17 trở lên.

## Chạy

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
java -jar dist/ThuThanh.jar
```

Script biên dịch từ nguồn với `--release 17`, đóng gói tài nguyên và chạy các lớp `*Check` với assertions bật. Có thể chạy bằng `.\run.bat` hoặc chuyển riêng JAR sang máy khác.

Với Maven 3.9, chạy `mvn clean package` để tạo `target/maven/oop-project-2026-1-1.0.0.jar`. Maven biên dịch các lớp kiểm thử. Dùng `build.ps1` để thực thi các kiểm thử dạng `main`.

Nếu dùng VS Code, mở riêng thư mục chứa `pom.xml` của mỗi worktree để Java Language Server import từng bản độc lập. Chọn **Thủ Thành** trong **Run and Debug** để chạy `main.Main`.

Dễ, Thường và Tùy chỉnh mở sẵn theo cấu hình hiện tại. Chiến dịch **Mùa Đông** mở ở lựa chọn **Khó** sau khi nhận đủ hai đá quý từ vòng quay. Dễ, Thường và Mùa Đông có 8 đợt. Tùy chỉnh có 12 đợt.

Hạ hết địch trong đợt cuối để thắng. Trận kết thúc khi căn cứ hết máu. Bạn có thể chơi lại hoặc về sảnh từ màn hình kết quả.

## Điều khiển

- Bấm vào bệ trống để mở danh sách tháp, rồi bấm tháp muốn xây hoặc nhấn phím `1`–`5`.
- Trại lính chỉ xây được tại A, B, C và D. Sau khi xây xong, bốn lính tự xuống hào còn chỗ. Dùng **Chọn hào** rồi bấm đích trên bản đồ, hoặc dùng **Thu quân** để đưa lính về trại. Lính bị hạ lần lượt hồi sau mỗi 8 giây.
- Xe gắn súng máy xuất hiện từ đợt 2. Xây **Radar phòng không** để chặn máy bay từ đợt 3.
- Máy bay tuần tra qua nhiều lượt, giữ lượng máu còn lại khi quay trở lại và tấn công tháp hoặc lính. Bấm **Sửa tháp** trong bảng công trình để hồi đầy độ bền với giá 1 vàng cho mỗi 4 HP thiếu, làm tròn lên.
- Bấm tháp đã xây để xem thông số. Dùng nút Nâng cấp hoặc phím `U`.
- Dùng nút Bán, phím `X` hoặc chuột phải để bán tháp. Bấm bệ đang thi công để mở nút Hủy xây.
- Tạm dừng: `Esc` hoặc nút góc trên bên phải.
- Bật/tắt công cụ thử nghiệm: `F3`.

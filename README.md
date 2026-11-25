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

Mỗi trận có 5 đợt, mỗi đợt 8 quái. Hạ hết quái trong đợt cuối để thắng; để căn cứ mất hết mạng sẽ thua. Màn hình kết quả cho phép chơi lại hoặc về sảnh.

## Điều khiển

- Chọn tháp: `1`–`4`, rồi bấm vào bệ trống.
- Nâng cấp tháp đã chọn: `U`.
- Bán tháp đã chọn: `X` hoặc bấm chuột phải lên tháp.
- Tạm dừng: `Esc` hoặc nút góc trên bên phải.
- Bật/tắt công cụ thử nghiệm: `F3`.

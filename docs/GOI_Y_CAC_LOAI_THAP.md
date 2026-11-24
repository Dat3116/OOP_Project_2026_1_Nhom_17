# Gợi ý các loại tháp

## Định hướng

Thiết kế lấy cảm hứng từ cuộc kháng chiến chống Pháp và chiến dịch Điện Biên Phủ: hỏa điểm trong chiến hào, hỏa lực bộ binh, pháo binh và mạng lưới thông tin - tiếp tế. Các chỉ số bên dưới là **đề xuất cân bằng cho gameplay**, không phải thông số lịch sử.

Hiện tháp trong game có giá 60 vàng, 25 sát thương, tầm bắn 175 và bắn mỗi 0,8 giây. Quái có các mức máu 60–300. Có thể giữ tháp này làm loại cơ bản để người chơi dễ làm quen.

## Các loại tháp đã có trong game

Chọn tháp bằng phím **1-4**, sau đó bấm vào bệ trống để xây. Bấm vào tháp đã xây để chọn; nhấn **U** để nâng cấp hoặc **X** để bán. Mức giá và chỉ số là cân bằng gameplay đề xuất.

| Phím | Tháp | Giá | Sát thương | Tầm bắn | Chu kỳ bắn | Hiệu ứng |
|---:|---|---:|---:|---:|---:|---|
| 1 | **Hỏa điểm chiến hào** | 60 | 25 | 175 | 0,8 giây | Bắn đơn mục tiêu |
| 2 | **Trung liên** | 85 | 12 | 210 | 0,26 giây | Bắn nhanh, sát thương mỗi viên thấp |
| 3 | **Cối 82 mm** | 130 | 72 | 320 | 2,1 giây | Nổ lan bán kính 52 |
| 4 | **Pháo 105 mm** | 200 | 140 | 430 | 3,4 giây | Nổ lan bán kính 76 |

Tháp tối đa cấp 3. Nâng cấp tốn 45 vàng từ cấp 1 và 70 vàng từ cấp 2; mỗi cấp tăng sát thương, tầm bắn và tốc độ bắn. Tháp cối/pháo được tăng thêm bán kính nổ.

## Các loại có thể bổ sung tiếp

| Tháp | Giá gợi ý | Vai trò và cơ chế | Điểm mạnh / hạn chế |
|---|---:|---|---|
| **Bãi chông tre** | 55 | Công trình khống chế đặt gần đường; làm chậm quái đi qua trong thời gian ngắn, không hoặc ít gây sát thương. | Giúp các tháp khác có thêm thời gian bắn; cần giới hạn thời gian hiệu lực hoặc hồi lại để tránh quá mạnh. |
| **Trạm thông tin hữu tuyến** | 110 | Tháp hỗ trợ; tăng nhẹ tốc độ bắn hoặc tầm bắn cho các tháp trong vùng ảnh hưởng. | Tạo lựa chọn bố trí theo cụm; bản thân không gây sát thương và cần bảo vệ. |
| **Kho tiếp tế tiền phương** | 150 | Công trình hỗ trợ kinh tế; tăng nhẹ vàng theo thời gian hoặc thưởng thêm theo từng đợt. | Tạo lựa chọn đầu tư dài hạn; cần giới hạn số lượng hoặc giảm hiệu quả cộng dồn. |

## Gợi ý nâng cấp theo loại

- **Trung liên:** tăng tốc độ bắn ở cấp 2, thêm khả năng xuyên giáp nhẹ ở cấp 3.
- **Cối 82 mm:** tăng bán kính nổ ở cấp 2, gây hiệu ứng làm chậm ngắn ở cấp 3.
- **Pháo 105 mm:** tăng sát thương đơn mục tiêu ở cấp 2, tăng bán kính nổ ở cấp 3.
- **Bãi chông tre:** tăng thời gian làm chậm; tránh cộng dồn hiệu ứng làm quái đứng yên.
- **Trạm thông tin:** tăng phạm vi hỗ trợ; không nên để nhiều trạm cộng dồn vô hạn.
- **Kho tiếp tế:** tăng tiền thưởng theo đợt nhưng không tăng đồng thời cả tiền tiêu diệt và tiền thụ động quá nhiều.

## Hướng phát triển tiếp theo

1. Thêm lựa chọn mục tiêu, chẳng hạn ưu tiên quái khỏe cho Pháo 105 mm.
2. Thêm hiệu ứng làm chậm cho Bãi chông tre.
3. Thêm hiệu ứng hỗ trợ vùng cho Trạm thông tin.
4. Thêm cơ chế thưởng vàng và giới hạn số lượng cho Kho tiếp tế.

## Gợi ý tổ chức mã

Các loại bắn hiện dùng `TowerType` để cấu hình giá, sát thương, tầm bắn, tốc độ bắn và kiểu đạn; `Tower` giữ loại đã chọn và cấp hiện tại. Các hiệu ứng đặc biệt như nổ lan, làm chậm và hỗ trợ nên được tách thành cơ chế riêng, tránh điều kiện rẽ nhánh theo tên tháp trong `CombatModule`.


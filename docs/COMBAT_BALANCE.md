# Cân bằng chiến đấu Thủ Thành

## Chỉ số công trình trước và sau

Các dãy ba số lần lượt là cấp 1, 2 và 3. DPS là sát thương danh nghĩa mỗi giây trên mục tiêu có hệ số 100%, khi tháp có mục tiêu liên tục. DPS cối chỉ tính mục tiêu chính.

| Công trình | Sát thương mỗi phát | Giây giữa hai phát | DPS danh nghĩa |
|---|---|---|---|
| Trung liên | 12/18/24 → 15/21/28 | 0,26/0,229/0,201 → 0,28/0,26/0,24 | 46,2/78,7/119,2 → 53,6/80,8/116,7 |
| Cối 82 mm | 72/94/116 → 45/58/73 | 2,10/1,848/1,626 → 1,82/1,72/1,62 | 34,3/50,9/71,3 → 24,7/33,7/45,1 |
| Pháo 105 mm | 140/175/210 → 119/154/194 | 3,40/2,992/2,633 → 2,90/2,75/2,56 | 41,2/58,5/79,8 → 41,0/56,0/75,8 |
| Radar | 58/76/94 → 56/76/101 | 0,95/0,836/0,736 → 1,08/1,00/0,92 | 61,1/90,9/127,8 → 51,9/76,0/109,8 |

| Công trình | Tầm tối đa | Điểm mù | Bán kính lan | HP công trình |
|---|---|---|---|---|
| Trung liên | 210/230/250 → 226/244/262 | 0 → 0 | 0 → 0 | 100/100/100 → 95/113/133 |
| Cối 82 mm | 320/340/360 → 311/328/345 | 74 → 68 | 52/60/68 → 72/80/88 | 100/100/100 → 112/133/155 |
| Pháo 105 mm | 430/450/470 → 386/404/421 | 104 → 98 | 76/84/92 → 0/0/0 | 100/100/100 → 148/174/203 |
| Radar | 390/410/430 → 425/449/473 | 0 → 0 | 0 → 0 | 100/100/100 → 105/127/150 |

Tầm trung liên, cối, pháo và radar được xét trên elip có bán trục dọc bằng 56% bán trục ngang, cùng hình với vùng tầm bắn trên map. Bán kính nổ của cối dùng cùng tỷ lệ elip.

| Công trình | Giá xây | Thời gian xây (giây) | Giá nâng cấp 1→2 / 2→3 | Giá bán cấp 1/2/3 |
|---|---|---|---|---|
| Trung liên | 85 → 80 | 7 → 5 | 45/70 → 52/74 | 42/42/42 → 40/58/84 |
| Cối 82 mm | 130 → 115 | 10 → 7 | 45/70 → 60/84 | 65/65/65 → 57/78/107 |
| Pháo 105 mm | 200 → 160 | 15 → 9 | 45/70 → 76/101 | 100/100/100 → 80/106/141 |
| Radar | 105 → 105 | 5 → 5 | 45/70 → 53/73 | 52/52/52 → 52/70/96 |

Trước đây, 4 HP thiếu tương ứng khoảng 1 vàng sửa. Giá mới là 32% tổng vàng đã đầu tư nhân tỷ lệ HP thiếu, làm tròn lên. Ví dụ, trung liên cấp 1 thiếu 47/95 HP sửa hết 13 vàng. Nâng cấp cộng phần HP tối đa tăng thêm vào HP hiện tại để vết hư hại vẫn phản ánh đúng số HP còn thiếu. Khi bán, game hoàn 50% giá xây và 35% số vàng đã trả cho các lần nâng cấp, với mỗi phần làm tròn xuống.

## Hệ số sát thương

Game nhân sát thương với hệ số của loại mục tiêu rồi làm tròn đến số nguyên gần nhất. Cối gây 80% sát thương của phát bắn lên mục tiêu phụ sát tâm và 48% ở mép, trước khi áp dụng hệ số của mục tiêu phụ.

| Công trình | Bộ binh thường | Trinh sát | Tinh nhuệ | Jeep | Tank | Máy bay |
|---|---:|---:|---:|---:|---:|---:|
| Trung liên | 100% | 100% | 88% | 32% | 0% | 0% |
| Cối 82 mm | 118% | 128% | 114% | 74% | 32% | 0% |
| Pháo 105 mm | 94% | 100% | 108% | 118% | 142% | 0% |
| Radar | 0% | 0% | 0% | 0% | 0% | 100% |

Tank và Jeep bắn công trình trong tầm với sát thương đã điều chỉnh theo đợt và độ khó. Tank giữ điểm mù 38 và tầm bắn elip. Jeep dùng tầm 140 và chu kỳ 0,99 giây. Bộ binh địch tiến đến căn cứ. Bom gây sát thương công trình theo elip, từ 100% trong nửa bán kính đầu đến 50% ở mép.

- Trung liên bỏ qua Tank và ưu tiên xử lý địch mặt đất trong tầm. Ví dụ, cấp 1 bắn được 15 sát thương lên lính thường và 5 lên Jeep.
- Cối ưu tiên Jeep trong tầm rồi xét cụm địch có tổng sát thương dự kiến cao. Quả cối vẫn nổ tại vị trí mục tiêu cuối khi mục tiêu bị hạ giữa đường. Với ba bộ binh thường còn đủ HP, hai mục tiêu phụ ở gần tâm nâng DPS của cối cấp 1 lên khoảng 67–75.
- Pháo 105 ưu tiên Tank rồi đến Jeep. Pháo cấp 1 gây 169 sát thương mỗi phát lên Tank và 112 lên bộ binh thường. Vụ nổ vẫn hiển thị tại điểm chạm của phát bắn.
- Radar chỉ nhắm máy bay. Đợt 3 là lần đầu gặp máy bay, thường cần hai tên lửa radar cấp 1 ở mức Thường.

## Kẻ địch và độ khó

Số liệu dưới đây là mức cơ sở trước khi áp hệ số đợt và độ khó. Tốc độ di chuyển tính bằng đơn vị bản đồ mỗi giây.

| Kẻ địch | HP | Tốc độ di chuyển | Vàng hạ gục | Sát thương cơ sở | Giây giữa hai phát | Tầm bắn |
|---|---|---|---|---|---|---|
| Bộ binh thường | 100 → 77 | 120 → 103,2 | 10 → 7 | 6 → 5 | 1,45 → 1,55 | 75 → 73 |
| Trinh sát | 60 → 51 | 240 → 177 | 15 → 8 | 6 → 4 | 1,45 → 1,38 | 75 → 64 |
| Tinh nhuệ | 180 → 144 | 120 → 94,8 | 20 → 11 | 6 → 8 | 1,45 → 1,68 | 75 → 82 |
| Jeep | 135 → 123 | 162 → 142,8 | 22 → 13 | 9 → 11 | 0,80 → 0,99 | 95 → 140 |
| Tank | 300 → 318 | 60 → 56,4 | 30 → 23 | 11 → 18 | 1,45 → 2,05 | 165/195/230 theo độ khó |
| Máy bay | 105 → 106 | 174 → 174 | 26 → 18 | 13 → 21 trên giáp công trình trước suy giảm | Một lần thả mỗi lượt bay | Vùng nổ ngang 64 |

| Mức | Vàng ban đầu | Máu căn cứ | Chuẩn bị đợt 1 | Nghỉ giữa đợt | Nhịp xuất quân mới | Hệ số địch mới (HP / tốc độ / sát thương) |
|---|---|---|---|---|---|---|
| Dễ | 280 | 15 | 7 giây | 9 giây | 1,03x | 0,84 / 0,94 / 0,75 |
| Thường | 235 | 10 | 6 giây | 7 giây | 1,00x | 1 / 1 / 1 |
| Khó | 315 | 14 | 8 giây | 8 giây | 0,96x | 1 → 1,06 / 1,04 / 1 → 1,11 |
| Tùy chỉnh Risk 0 | 330 | 14 | 8 giây | 8 giây | 1,00x | 1 / 1 / 1 |

Ở mức Khó, phần HP và sát thương do độ khó tăng dần từ đợt 1 đến đợt 5. Tầm Tank và điểm mù 38 dùng cùng dữ liệu với vùng tầm hiển thị. Khó có giới hạn 10 công trình tổng cộng, gồm tối đa 3 Radar trinh sát.

Máy bay xuất hiện ở Thường, Khó và Tùy chỉnh, với tối đa 3 lượt bay. Máy bay bị bắn rơi cho vàng và tính vào số hạ gục. Máy bay tự rời trận kết thúc áp lực đường không của đợt và không trừ HP căn cứ.

## Thành phần từng đợt và thu nhập ở mức Thường

Thứ tự số trong cột thành phần là bộ binh thường, trinh sát, tinh nhuệ, Jeep, Tank và máy bay. Vàng hạ gục là giá trị tối đa nếu tiêu diệt toàn bộ địch. Vàng hoàn thành đợt được cộng một lần khi đợt kết thúc. Bản cũ chỉ trả vàng khi hạ địch.

| Đợt | Số địch trước → sau | Thành phần trước | Thành phần sau | Hệ số mới HP / sát thương | Vàng hạ gục trước → sau | Vàng hoàn thành mới |
|---:|---:|---|---|---|---:|---:|
| 1 | 8 → 10 | 2/2/2/0/2/0 | 7/3/0/0/0/0 | 0,91 / 0,90 | 150 → 73 | 40 |
| 2 | 8 → 12 | 1/2/2/1/2/0 | 6/3/1/2/0/0 | 0,95 / 0,95 | 162 → 103 | 49 |
| 3 | 8 → 15 | 1/2/1/1/2/1 | 7/3/2/1/1/1 | 1 / 1 | 168 → 149 | 48 |
| 4 | 18 → 18 | 3/5/2/3/4/1 | 8/5/2/1/1/1 | 1,05 / 1,03 | 357 → 172 | 53 |
| 5 | 18 → 21 | 2/4/2/3/5/2 | 7/4/4/2/2/2 | 1,10 / 1,06 | 388 → 233 | 57 |
| 6 | 18 → 24 | 2/5/2/3/4/2 | 8/5/4/2/3/2 | 1,15 / 1,10 | 373 → 271 | 62 |
| 7 | 18 → 27 | 2/4/2/3/5/2 | 8/6/4/3/4/2 | 1,20 / 1,14 | 388 → 315 | 67 |
| 8 | 30 → 30 | 4/8/4/5/6/3 | 9/5/5/3/5/3 | 1,26 / 1,20 | 608 → 366 | 0 |

Tổng nguồn vàng trong trận khi hạ toàn bộ địch giảm từ 2.594 xuống 2.058, chưa tính vốn ban đầu. Địch đi thành cụm để cối có cơ hội tận dụng sát thương lan. Khoảng giữa hai địch trong cụm giảm từ 0,70 xuống 0,51 giây qua tám đợt. Khoảng nghỉ giữa các cụm giảm từ 1,92 xuống 1,42 giây. Bản cũ xuất từng địch sau 1,70/1,35/1,00 giây theo Dễ/Thường/Khó.

## Kiểm thử cân bằng bốn tháp

Mô phỏng vòng cập nhật của game ở 45 bước mỗi giây. Bộ điều khiển thử mua, nâng cấp và sửa tháp với vàng trong trận, giữ cơ chế chọn điểm ném bom ngẫu nhiên. Một đội hình đã thắng được thử thêm năm lần ở mỗi độ khó.

| Độ khó | Thắng trong 5 lượt kiểm chứng | HP căn cứ khi thắng |
| --- | ---: | ---: |
| Dễ | 5 | 10–11 / 12 |
| Thường | 5 | 7 / 10 |
| Khó | 4 | 2 / 8 |

Dễ và Thường mở bằng Trung liên T06 và T09, sau đó lần lượt xây Pháo T03, Radar T05, Cối T07, Trung liên B, Cối D và Radar T04 khi đến đợt tương ứng và đủ vàng. Khó mở bằng Trung liên T06 và T07, sau đó dùng Pháo T04, Radar T05, Cối B, Trung liên T03, Cối T09 và Radar T02. Lượt thắng Khó đầu tiên cần 65 lần sửa tháp. Mức Khó nhạy với vị trí mở đầu, thời điểm sửa và điểm rơi của bom. Các chỉ số, giới hạn, giá và vàng giữ theo cấu hình hiện hành. Kết quả mô phỏng chưa được đối chiếu bằng lượt chơi thủ công trọn tám đợt.

## File chỉnh sửa

- `src/entities/TowerType.java` và `src/entities/Tower.java` quản lý chỉ số từng cấp, hệ số theo mục tiêu và kinh tế công trình.
- `src/entities/EnemyType.java`, `src/entities/Enemy.java` và `src/entities/PatrolAircraft.java` quản lý chỉ số địch, hệ số khi xuất quân và số lượt bay.
- `src/entities/Projectile.java` quản lý sát thương trúng đích và lan của cối.
- `src/game/CombatBalance.java`, `src/game/CombatModule.java` và `src/game/EnemyCombat.java` quản lý đợt, độ khó, vàng, phản kích của xe và ném bom.
- `src/game/ProjectileFlight.java` và `src/ui/PaintedModels.java` gọi lại hiệu ứng pháo sẵn có theo loại đạn khi pháo 105 chuyển sang sát thương đơn.
- `src/ui/BattleHud.java` và `src/ui/ReferenceTowerPopup.java` đọc giá bán, trạng thái cấp tối đa và độ bền trực tiếp từ dữ liệu trận.
- `tests/game/CombatBalanceCheck.java` chứa các kiểm tra hồi quy cho luật cân bằng.

# Asset riêng V24

Không dùng ảnh mẫu hoặc bảng duyệt làm sprite atlas. Chữ/nút và vùng click do Java quản lý.
Các file menu-background.jpg, logo.png, button-painted.png, header.png được tạo riêng
bằng công cụ tạo ảnh tích hợp sau khi duyệt hướng thiết kế. Background và tranh thẻ
được xuất JPEG chất lượng 95% để gói nhẹ hơn; logo, nút, khung giữ PNG có alpha.
Asset gốc khổ lớn được dùng giảm xuống kích thước giao diện, không phóng crop nhỏ từ board.
settings-clean.png là khung trống tạo riêng ở lần trước, dùng lại cùng phong cách đã duyệt.
difficulty-art.jpg là tranh toàn cảnh tạo riêng cho thẻ, không lấy từ ảnh map hoặc bảng duyệt.
Ảnh src/assets/map.png không bị thay đổi.

Prompt thiết kế:

- Menu background: wide 16:9 premium hand-painted Vietnamese mountain valley, ink
  contours, two 1950s observers on rocky ridge at left (binoculars and paper map),
  calm lower-detail mountains/sky at right for dynamic logo/buttons. No UI/text.
- Logo: standalone transparent carved walnut/brass plaque, exact text THỦ THÀNH,
  no subtitle/date/location. Raised ivory letters, subtle red ribbon ends.
- Button: standalone blank olive enamel face, painterly grain, worn brass bevel,
  cut corners, dark outline, empty center for dynamic Java label and icon.
- Header: standalone blank dark walnut horizontal title plaque, brass bevel,
  small corner screws, red ribbon tails, no text/stars/laurel/icons.
- Panel: standalone blank parchment Settings frame, olive header, wood/brass
  corners and faded infantry/artillery silhouettes at bottom; no text/sliders.
- Difficulty art: original continuous painted mountain panorama with infantry
  at left, infantry with flag at center, vintage tank at right; no UI/text.

Trong Java, trim chỉ bỏ lề alpha và chia 9 vùng chỉ nhằm giữ góc asset khi đổi kích thước.
Icon/sao/chữ hiển thị được vẽ bằng Java2D, độc lập với các ảnh nền.

## Bổ sung V25

- popup.png: asset popup trống mới, gỗ walnut + giấy ivory, góc đồng, không gắn
  header/nút/chữ, mờ núi ở đáy. Tạo riêng bằng công cụ tạo ảnh tích hợp.
- card-frame.png: viền thẻ portrait parchment và góc đồng, cửa sổ giữa có alpha,
  không có ảnh/chữ; dùng như lớp khung trên tranh.
- slider-knob.png: một núm đồng tròn riêng có viền/ánh sáng/bóng, không có track/chữ.
- Font ui-bold.ttf đi cùng LICENSE.txt, dùng cho chữ hiển thị thay font serif cũ.
- Xóa settings-clean.png không còn dùng để tránh vô tình dùng lại header xanh cũ.

Prompt: blank hand-painted walnut/parchment popup frame with bronze corner plates,
no attached header or controls; portrait parchment card border with transparent
center; one standalone convex bronze slider thumb with painted edge light.
Không crop bảng duyệt hoặc ảnh mẫu để tạo ba asset này.

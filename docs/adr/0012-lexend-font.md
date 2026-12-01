# Dùng Lexend làm font chính, số glance-critical dùng Roboto Mono

Sau khi xem trực tiếp trên IHU689G, chọn Lexend Variable làm font toàn app — vượt khuyến nghị của `docs/research/typography-font-candidates.md` (đã đề Open Sans/Roboto) vì cảm nhận thực tế trên màn hình xe: Lexend ấm và dễ đọc hơn ở khoảng cách glance. Đây là deliberate deviation có ràng buộc: Lexend không có feature `tnum` và digits proportional (0.50–0.62em), nên MỌI số glance-critical (đồng hồ, nhiệt độ, thời lượng, pin, quãng đường) phải render bằng `font-num` — Roboto Mono Variable, digits tabular vốn có, metric khớp Lexend (xh 0.53/cap 0.71 so với 0.53/0.70).

## Considered Options

- Open Sans (khuyến nghị research): tabular mặc định, an toàn nhất, nhưng nhạt trên thiết bị thật
- Inter: phải bật `tnum` thủ công ở mọi TextStyle số
- Roboto: Android-native, tương tự Open Sans về cá tính

## Consequences

- Trong prototype: `--font-sans` = Lexend, `--font-num` = Roboto Mono (`style.css` @theme); khi dựng app Compose sẽ tương ứng 2 FontFamily
- Review UI: số hiển thị bằng font-sans là lỗi — đồng hồ sẽ giật khi cập nhật (đã đo và ghi trong research)
- Đừng "sửa" về font đơn: việc tách font số là có chủ đích

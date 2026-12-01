# Sự kiện mặt trời + vòng fetch/snapshot thời tiết

Status: ready-for-human

## Quyết định đã chốt

- Thẻ ambient trên Home hiển thị sự kiện mặt trời kế tiếp: giờ mặt trời lặn nếu mặt trời đang lên (giờ hiện tại trong khoảng sunrise → sunset), ngược lại giờ mặt trời mọc.
- Nguồn phút sunrise/sunset từ `WeatherSnapshot` (OpenMeteo daily) trong `core/weather`, dùng chung cho Home và status bar.
- Không có dữ liệu thời tiết: hiện icon generic (sunrise trước 12:00, sunset từ 12:00) không kèm giờ, không đoán số phút.
- Icon/label qua resource (`ic_sunrise`, `ic_sunset`, string ambient_*); logic tách thành hàm thuần `nextSunEvent` trong `feature/home/domain/SunEvent.kt` để test JVM.
- Không lưu bền, không tự tính tọa độ mặt trời; giờ format in-app theo quy tắc locale zh-CN.

## Vòng fetch và Snapshot thời tiết (ADR-0027)

- Module thời tiết trong `core/weather` sở hữu một vòng foreground: onStart đọc Snapshot từ đĩa hiển thị ngay + đặt trigger; onStop gỡ vị trí + hủy fetch đang bay + hủy timer. Home và status bar là consumer, không tự lo lifecycle.
- Trigger fetch: (a) Wi-Fi chuyển CONNECTED, (b) vào foreground khi Wi-Fi đã CONNECTED, (c) nhịp 15 phút tính giữa các lần bắt đầu fetch. Không trigger thủ công. Tối đa một fetch đang bay; trigger dư trong lúc fetch chạy bị bỏ.
- Mỗi fetch lấy vị trí mới: đăng ký GPS + NETWORK, fix đầu tiên sinh sau lúc mở chu kỳ thắng (ai nhanh hơn, độ chính xác tương đối chấp nhận được), gỡ đăng ký ngay khi có fix; timeout 60 giây → hủy chu kỳ. Không còn listener PASSIVE thường trực, không còn `warmUp()` trên interface, không fallback tọa độ mặc định.
- Chu kỳ chết (không fix / mất Wi-Fi / HTTP lỗi): chờ edge hoặc tick kế, không retry ladder. Vị trí bị tắt trên hệ thống → thời tiết đóng băng ở Snapshot, không cảnh báo riêng.
- Fetch thành công ghi file atomic (tmp + rename) trong `filesDir`: snapshot + `fetchedAt` + observation time từ Open-Meteo (`current.time`) + tọa độ dùng để fetch. Một bản duy nhất, không history, không ghi khi lỗi, không expiry.
- UI: hiển thị Snapshot cuối cho tới khi có dữ liệu mới (kể cả sau xe tắt máy / HU restart, nhiều ngày cũ vẫn hiện). Ambient status thêm dòng giờ-cập-nhật ở góc card, Home only, font nhỏ nhất của card + màu dim. Tạm thời dùng token ~16sp (dưới sàn 20sp hiện hành của coon-ui-design) — ngoại lệ có chủ đích, chờ luật UI được cập nhật; chữ format in-app theo quy tắc giờ hiện hành của app.
- Parser đọc thêm `current.time`; bỏ fallback tọa độ Đà Nẵng trong datasource cũ; chuyển toàn bộ remote về `core/weather`.
- Nghiệm thu: test JVM qua interface module (start/stop khép kín một vòng, đổi Rail không nhân listener, edge Wi-Fi chỉ một fetch bay, lỗi giữ snapshot, codec đĩa round-trip + hỏng file → null); đối chiếu HU thật: cold start không block I/O trên main, GNSS chỉ bật trong cửa sổ fetch.

# Tile chiếu đọc trạng thái và mở phiên chiếu qua stack NJDA của Flyme Auto

Chuẩn chiếu trên IHU689G không phải Google gearhead mà là stack vendor NJDA "Dadao" (`com.njda.aauto`, `com.njda.carplay`, `com.njda.adapter`) — chính hai widget Android Auto/CarPlay trên home Flyme Auto cũng đọc trạng thái và mở phiên chiếu từ adapter này. Tile Android Auto/CarPlay của Coon làm y hệt: nghe broadcast `com.njda.{aauto,carplay}.widget.broadcast` (extra `notification` = `connected`/`disconnected`) để bắt biến đổi, đối chiếu bằng AIDL `IConnectionManager.isAndroidAutoConnected/isCarplayConnected` qua service `androidauto.connection.service`/`carplay.connection.service` của `com.njda.adapter` để có trạng thái hiện tại, và mở phiên chiếu bằng activity `com.njda.adapter/.view.AutoMainActivity`/`CarplayMainActivity` — đã quan sát đúng hành vi này trên HU thật (2026-11-11).

## Considered Options

- AAOS `CarProjectionManager.getProjectionStatus()`: `CarProjectionService` trên máy này trống, NJDA không đăng ký projection → không có dữ liệu.
- Tự phát hiện USB accessory: chỉ thấy "đã cắm điện thoại", không thấy handshake AA/CP → tile sai trạng thái (đúng lỗi của bản demo hiện tại).
- Tự dựng UI chiếu: trùng lặp năng lực hệ thống, trái nguyên tắc "Panel gốc".

## Consequences

- Gắn với firmware NJDA 1.4.8; nếu Geely thay stack chiếu phải revise ADR này.
- Broadcast chỉ bắn khi có biến đổi — cần poll lần đầu khi start và poll định kỳ làm lưới an toàn.
- Shell mở activity hệ thống qua event queue như các "Panel gốc" khác (WiFi settings).
- Mã binder transaction của interface vendor là **theo thứ tự khai báo gốc trong .aidl của NJDA** (`isAndroidAutoConnected`/`isCarplayConnected` = `FIRST_CALL_TRANSACTION + 2` = code 3, sau 2 method `register*Listener`). Stub AIDL của Coon phải giữ đúng thứ tự và đủ số method vendor; các method không dùng khai báo với kiểu tham thay thế (primitive/IBinder) vì Coon không bao giờ gọi chúng — đã xác minh bằng static `TRANSACTION_*` fields trong dex của `ConnAdaptor.apk`.

# Nghiệm thu integration theme trên IHU689G

Bản sửa sau migration framework native, theo ADR-0019 đã mở lại. Research `research/flyme-auto-theme-integration.md` là snapshot điều tra lịch sử, không phải trạng thái implementation hiện tại.

## Build và cài đặt

- `./gradlew check assembleDebug assembleRelease` đạt: unit tests, ktlint, detekt, Android lint và cả hai APK.
- Cài cập nhật APK debug mới từ working tree lên HU thật thành công, giữ nguyên dữ liệu. Release build được tạo nhưng chữ ký release không khớp bản đang cài trên xe, vì vậy không gỡ app để ép cài release.
- `CAR_EXTERIOR_ENVIRONMENT` được granted qua manifest; không `pm grant`, root, shared UID hay chữ ký platform.

## Kiểm tra tự động trên HU

Lệnh hồi quy, serial lấy từ môi trường, không lưu địa chỉ xe trong repo:

```sh
python3 scripts/theme-integration-test.py --serial "$ANDROID_SERIAL"
```

Kịch bản đã chạy đỏ trước sửa: panel chọn AUTO nhưng Coon hiển thị Sáng. Sau sửa và sau bản build cuối, toàn bộ kịch bản đạt:

- AUTO hiển thị Tự động, không suy ra lựa chọn từ effective theme.
- Hai vòng AUTO → Sáng → Tối → AUTO: tile, property lưu selected, raw VHAL `NIGHT_MODE` và Android effective mode thống nhất.
- Palette Coon đo từ ảnh màn hình: độ sáng grayscale vùng nền Sáng khoảng 231, Tối khoảng 30. AUTO tại thời điểm thử có effective sáng và nền khoảng 231.
- Đổi đủ ba mode từ panel gốc rồi trở lại foreground Coon cập nhật đúng.
- Ba lần nhấn liên tiếp được serialize, kết thúc đúng AUTO.
- Force-stop/mở lại Coon đọc đúng AUTO do hệ thống lưu.
- Callback external khi Coon vẫn foreground: APK probe riêng chỉ có BroadcastReceiver ghi public Car API lần lượt Tối, Sáng, AUTO; tile Coon cập nhật cả ba mà không mở lại Activity. Probe đã được gỡ sau thử nghiệm.
- Không thấy lỗi `Night mode locked` hay crash Coon trong đoạn log gần nhất sau thử; quyền normal đã được kiểm tra granted.

Kết thúc trả lựa chọn AUTO ban đầu và mở Coon. Không thay lịch, giờ hệ thống hoặc độ sáng màn hình.

## Phạm vi kiểm thử lỗi

Unit tests dùng chính `ThemePolicy`, fake transport và timer xác định để kiểm tra timeout, lỗi đọc/ghi/callback, enum sai, kết quả đến muộn, serialize, reconnect idle và hủy foreground. Có hồi quy raw property ID của error callback vendor và hủy trong lúc read đang bị chặn trước khi phát queued write tiếp theo.

Chưa chủ động làm crash/restart CarService trên xe, chưa reboot HU và chưa chờ qua mốc lịch 07:00/18:00. Không suy ra các trường hợp này đã được nghiệm thu từ unit test hoặc từ việc AUTO đang có effective sáng. Bản debug đã được nghiệm thu trên xe; chưa nghiệm thu runtime APK release có R8 vì giới hạn chữ ký cài cập nhật nêu trên.

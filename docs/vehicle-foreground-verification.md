# Kiểm chứng ownership nguồn xe foreground

## Phạm vi đã chốt

Theme và Trạng thái xe (Home và nhiệt độ status bar) giữ identity datasource theo process. `VehicleSessionOwner` nhận gate từ shell, tạo runtime/link khi có consumer cần, giữ qua đổi Rail và đóng tài nguyên khi stop. Phím vô lăng tiếp tục dùng link/worker riêng theo process, không thuộc cleanup này.

Sau stop/start, Trạng thái xe hiển thị `--` đến GET/callback hợp lệ thuộc vòng mới; selected theme chưa xác nhận, tile bị khóa và không giữ icon mode cũ. Palette vẫn theo cấu hình Android. Không replay/rollback thao tác theme dở dang, không áp TTL chung cho property ON_CHANGE. Foreground mới đợi cleanup cũ hoàn tất bất đồng bộ, không chặn main.

## Kiểm chứng tự động

- `./gradlew check --max-workers=1`: ktlint, detekt, lint và 235 JUnit tests đạt, không lỗi. Chạy gate tuần tự tránh daemon bị GC thrashing khi chạy các nhóm phân tích song song; không thay cấu hình Gradle của repo.
- `sh scripts/build.sh release`: R8 và ký platform; artifact `build/outputs/apk/platform/release/Coon.apk`.
- `./gradlew dependencies --configuration releaseRuntimeClasspath`: không thêm dependency runtime; chỉ Kotlin stdlib và annotations.
- `VehicleSessionOwnerTest`: start/stop/start, đợi cleanup, không eager-init, Rail detach, stop khi restart đang chờ, cleanup thất bại không mở vòng mới.
- `SessionRuntimeTest` và `AndroidCarGatewayTest`: cleanup đã nhận vẫn chạy sau deactivate; ordinary work bị bỏ; completion sau cleanup/shutdown; late service callback và in-flight creation không hồi sinh nguồn cũ.
- `VehicleForegroundSourcesTest`: production owner/datasource qua adapter giả; snapshot vòng mới, nhiều observer, callback cũ, timestamp ON_CHANGE cũ và hàng đợi theme.
- Kiểm thử Home/holder: mode chưa xác nhận thành `--`, không cycle, giữ connectivity/projection; đăng ký nguồn trước UI replay để không render một frame dữ liệu vòng cũ.

## Nghiệm thu trên HU còn chờ

Build/JVM không chứng minh binder vendor, visual hoặc hiệu năng thật. `adb devices -l` không có thiết bị kết nối trong lần kiểm chứng này. Chưa cài artifact của thay đổi này lên HU; không tuyên bố đạt cold-start, heap hoặc lifecycle trên thiết bị.

1. Cài APK đã ký platform bằng `install -r -g`, không gỡ app hoặc wipe dữ liệu; mở Coon ở Home rồi rời app và quay lại cùng process nhiều lần. Xác minh số xe và selected theme cập nhật sau mỗi lần quay lại.
2. Mở trực tiếp Hub hoặc Cài đặt rồi quay lại foreground: nhiệt độ status bar phải đọc mới, không phụ thuộc Home từng được mở.
3. Đổi Rail nhiều lần trong cùng foreground: không reconnect/khởi tạo worker lại, snapshot hợp lệ không nhấp nháy về `--`.
4. Rời app trong lúc connect hoặc confirmation polling đang chạy rồi mở ngay: không có callback cũ, không replay thao tác, không chồng hai vòng nguồn xe. Đọc mode cuối từ hệ thống, không suy từ tap trước đó.
5. Đổi mode ở panel gốc khi Coon vắng mặt; quay lại phải nhận lựa chọn thật. Day/night palette đổi theo Android ngay cả khi selected mode đang chờ readback.
6. Đối chiếu lốp, ODO, quãng đường và nhiệt độ với nguồn đã xác minh; giá trị không đổi vẫn có thể được nhận qua GET mới với timestamp cũ.
7. Kiểm tra Phím vô lăng khi Coon không foreground, bảo đảm cleanup nguồn foreground không ngắt ngoại lệ này.
8. Đo cold start bản release theo architecture, median <=350 ms; quan sát thread, binder registration và heap qua các vòng stop/start. Ghi raw samples và log đã loại dữ liệu nhạy cảm khi nghiệm thu.

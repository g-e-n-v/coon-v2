# Triển khai card chế độ xe

## Phạm vi

- Card native hai hàng thay placeholder A1, theo prototype, có day/night và radio selection chỉ theo snapshot xác nhận.
- StateHolder Kotlin thuần quản lý chờ xác nhận 3 giây, khóa cả hai nhóm, bỏ tap lặp, đọc lại khi timeout/lỗi và không retry hoặc rollback.
- Datasource framework android.car theo dõi ba property Flyme Auto, I/O trên worker, chuyển snapshot về main và giải phóng khi stop.
- Vô lăng thủ công tách khỏi liên kết; chỉ gửi mức trợ lực sau khi đọc lại liên kết false. Thích ứng chỉ bật liên kết.
- HomeSession nối callbacks và lifecycle, AppContainer khởi tạo datasource lazy. Không thêm dependency runtime, lưu trữ lựa chọn hay đặc quyền.

## Giới hạn nghiệm thu

- Đã deploy bản đầu lên HU theo yêu cầu người dùng. Kiểm tra thực tế sau phản hồi lỗi cho thấy driving property `570491136` trả `status=3`, bốn ô lái disabled và không có lựa chọn; steering đọc được Tiêu chuẩn. Bản đầu chưa đạt nghiệm thu integration.
- Tái hiện thêm crash `Theme observer already active` khi mở thêm Activity; dumpsys cho thấy hai MainActivity cùng task/process. Chưa gửi lệnh đổi chế độ thực.
- Kiểm thử fake/JVM không chứng minh quyền getter/setter/callback dưới UID Coon, khả năng đổi chế độ khi xe chạy hoặc persistence qua ignition.
- Phải xin phép người dùng trước mỗi lần thử đổi trên xe thật. Không tự thực hiện lệnh khôi phục sau test.
- Đã sửa geometry/icon-label theo prototype và chụp lại HU: `hu-debug/after-ui-card2.png` xác nhận chữ/icon hiển thị và lựa chọn vô lăng Tiêu chuẩn rõ ở theme sáng. Theme tối và selected driving chưa nghiệm thu sau fix.
- Đã thay singleton datasource bằng factory theo owner HomeSession. Hai lần launch nhiều task (`am start -W -f 0x18000000`) trên HU `192.168.1.113:5555` cùng PID `29653` không tái hiện crash `Theme observer already active`.

## Kiểm tra

- `./gradlew check assembleDebug assembleRelease`: BUILD SUCCESSFUL, gồm ktlint, detekt, Android lint, JVM tests và build debug/release.
- Kiểm thử bao phủ mapping mode, liên kết/thủ công, xác nhận trễ, lỗi từng phần, deadline, stop/start và callback cũ.

## Kết luận điều tra HU sau deploy

- Probe chỉ đọc trong UID Coon: function `570491136` và raw request `557850837` đều trả status `3` (unsupported), payload `570491201`. Không dùng payload khi status không hợp lệ để giả là Thích ứng.
- Native Settings thực tế (`hu-debug/native-settings.jpg`) chỉ hiển thị Steering Assist với Standard được chọn, không có bộ chọn chế độ lái. Binding OEM cũng ẩn nhóm lái khi function không được hỗ trợ.
- Chưa tìm được API chế độ lái được hỗ trợ; đây là giới hạn integration thật, không phải đã sửa xong bằng mapping khác. `IP_DRIVER_MODE_THEME` không được chứng minh là mode vận hành nên không dùng làm fallback.
- UI cuối đã được chụp trên HU tại `hu-debug/final-card.png`: icon/chữ rõ, vô lăng Tiêu chuẩn được xác nhận/enabled; lái vẫn unknown/disabled đúng response unsupported. Không có setter hoặc tap đổi mode nào trong phiên điều tra.
- `./gradlew testDebugUnitTest assembleDebug assembleRelease` thành công sau các sửa cuối. Gate `check` còn lỗi format thuộc các file VehicleStatus đang được thay đổi độc lập, không thuộc sửa mode này.
- Để tiếp tục phần lái cần xác định nơi người dùng thực sự đổi/xem chế độ vận hành (nút vật lý hoặc panel OEM khác). Không kết luận xe không có phần cứng chế độ lái chỉ vì function này unsupported.

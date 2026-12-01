# Coon

Ngôn ngữ thống nhất dùng trong tài liệu, tên file, tên class, issue và ADR của repo này: app đồng hành chạy trên head unit xe Geely Coolray 2026.

## Language

**Coon**:
App đồng hành cài trên head unit của Geely Coolray 2026.
_Avoid_: app xe, companion app

**HU**:
Head Unit IHU689G của xe, target duy nhất của Coon.
_Avoid_: máy hình, máy đầu xe, đầu android, car stereo

**Feature**:
Một đơn vị chức năng của Coon có màn hình riêng, sống trong package `app.coon.feature.*`.
_Avoid_: module, screen

**Rail**:
Thanh điều hướng dọc cố định ở cạnh trái của Coon, icon-only, dẫn tới 5 đích chính của app.
_Avoid_: sidebar, drawer, menu trái

**Building block**:
Khối chuẩn mà một feature tổ hợp: Screen, ViewModel, Repository, Datasource, UseCase, Route, Module. Định nghĩa tại `docs/architecture.md`.
_Avoid_: layer, template feature

**Ghế phụ**:
Ghế phía phụ lái, cạnh ghế tài.
_Avoid_: ghế hành khách, ghế cạnh tài

**Ghế tài**:
Ghế phía người lái (tài xế).
_Avoid_: ghế lái (khi đặt tên nút điều khiển trong UI)

**Điều khiển xe**:
Nhóm tile bật/tắt trạng thái xe trên Home, đặt trong zone A3: Hỗ trợ đổ đèo, Giữ phanh tự động, Tắt cân bằng điện tử, Đèn nội thất, Sạc không dây. Nguồn chuẩn là xe, không persist trong app.
_Avoid_: quick settings, công tắc xe, switch xe

**Hỗ trợ đổ đèo**:
Chế độ xe tự hãm tốc khi xuống dốc (HDC). Tile bật/tắt trên Home.
_Avoid_: hỗ trợ đỗ đèo, đổ dốc, hill descent (trong UI tiếng Việt)

**Giữ phanh tự động**:
Chế độ giữ phanh khi xe dừng hẳn (Auto Hold). Tile bật/tắt trên Home.
_Avoid_: auto hold (trong UI tiếng Việt), phanh tay điện tử

**Tắt cân bằng điện tử**:
Tile tắt hệ thống cân bằng điện tử (ESC). Dùng tone cảnh báo trong UI vì ảnh hưởng an toàn.
_Avoid_: ESC off (trong UI tiếng Việt), tắt ESP

**Đèn nội thất**:
Tile điều khiển đèn viền (atmosphere lamps) của xe; dome light bị gate config trên xe này. Tile bật/tắt trên Home.
_Avoid_: đèn cabin, dome light (khi nói tile này)

**Sạc không dây**:
Sạc điện thoại trên đế sạc không dây của xe. Tile bật/tắt trên Home.
_Avoid_: wireless charging pad, đế sạc

**Hub**:
Feature tải app từ nguồn remote về rồi cài lên xe.
_Avoid_: store, marketplace, app center

**Tag của Hub**:
Nhãn tự do gắn cho một app trong Hub để nhóm và tìm app; một app có thể mang nhiều nhãn.
_Avoid_: category, danh mục cố định

**Bản gốc (factory)**:
Phiên bản ứng dụng hệ thống đi kèm firmware hiện có trên HU, phân biệt với bản cập nhật cài thêm.
_Avoid_: bản mới cài, bản mặc định của Hub

**Baseline factory**:
Một phiên bản firmware gốc mà bản vá hệ thống trong Hub đã kiểm thử; catalogue liệt kê nhiều baseline để ghi nhận và backup, không phải điều kiện để cài.
_Avoid_: factory check, bản gốc duy nhất

**Gỡ cập nhật**:
Loại bỏ bản cập nhật của ứng dụng hệ thống để đưa ứng dụng về bản gốc; không phải gỡ ứng dụng hệ thống khỏi HU.
_Avoid_: gỡ cài đặt (khi chỉ loại bỏ bản cập nhật), xoá app hệ thống

**Ứng dụng**:
Đích Rail quản lý mọi app đã cài trên HU: xem trạng thái, mở, force stop, disable/enable, Gỡ cập nhật app hệ thống, gỡ app người dùng, clear data/cache và quản lý quyền từng app. Coon nhận cả intent mở file APK thay Stagelight.
_Avoid_: trình quản lý ứng dụng (khi nói về đích Rail), app manager, Stagelight (khi nói về màn hình của Coon)

**Nhóm sống còn**:
App hệ thống mà Ứng dụng chỉ cho xem, không cho thao tác phá hủy: SystemUI, Car service, HVAC, launcher Flyme, dialer/Telecom, Flyme core, Stagelight và Coon. Khoá tuyệt đối trong UI; can thiệp sâu chỉ qua adb.
_Avoid_: blocklist, app được bảo vệ, danh sách trắng

**Stagelight**:
Trình quản lý ứng dụng gốc của firmware (`com.dmkcv.stagelight`, tên "App Manager"): installer mặc định, quản lý app và quản lý quyền. Coon thay cả ba vai; Stagelight giữ nguyên enabled (thuộc Nhóm sống còn chỉ-đọc, không có đường disable trong UI), khi cùng bật thì resolver hệ thống chọn app nhận intent APK.
_Avoid_: App Manager (khi nói về app firmware), stage light

**Panel gốc**:
Màn hình hệ thống Flyme Auto mà Coon mở hộ người dùng thay vì dựng lại (ví dụ panel WiFi).
_Avoid_: settings gốc, màn hệ thống

**Status bar**:
Thanh trạng thái rút gọn của Coon trên các màn ≠ Home: icon thời tiết + nhiệt độ, icon WiFi + tên WiFi, icon Bluetooth + tên thiết bị, xếp trên một dòng bên phải. Giờ hiển thị trên Rail nên không có trong status bar; không có ngày tháng, không có IP, không có từ mô tả thời tiết.
_Avoid_: top bar

**Cài đặt**:
Feature trên Rail nơi cấu hình Coon và các thiết lập hệ thống, gồm bốn mục con: Hệ thống, Hiển thị, Phím vô lăng, Chế độ nhà phát triển.
_Avoid_: settings

**Hệ thống**:
Mục con của Cài đặt chứa thiết lập vận hành của Coon trên HU, gồm Ngôn ngữ hệ thống và khởi động Coon cùng hệ thống.
_Avoid_: system

**Ngôn ngữ hệ thống**:
Ngôn ngữ của hệ điều hành trên HU, cấu hình từ mục Hệ thống của Cài đặt. Phân biệt với ngôn ngữ riêng của Coon, vốn luôn là tiếng Việt.
_Avoid_: locale, language

**Khởi động Coon cùng hệ thống**:
Thiết lập để Coon tự mở khi HU khởi động, bật/tắt từ mục Hệ thống của Cài đặt.
_Avoid_: autostart, tự khởi động

**Phím vô lăng**:
Mục con của Cài đặt để gán hành động cho các thao tác nhấn một lần, nhấn hai lần và nhấn giữ của hai phím GELLY và MODE. Phân biệt với Chế độ vô lăng là thiết lập trợ lực.
_Avoid_: chế độ vô lăng (khi nói về phím), nút lái

**GELLY**:
Tên phím vô lăng được dùng nguyên văn trong Coon, phân biệt với phím MODE.
_Avoid_: GEELY (khi gọi tên phím)

**Không làm gì**:
Hành động không thực hiện tác vụ nào khi thao tác phím vô lăng tương ứng được kích hoạt.
_Avoid_: chưa gán, tắt phím

**Chế độ nhà phát triển**:
Mục con của Cài đặt chứa công cụ dành cho người phát triển; luôn hiển thị, không yêu cầu thao tác mở khoá.
_Avoid_: developer options, tuỳ chọn cho nhà phát triển

**Ambient status**:
Khối giờ + ngày + thời tiết ở đỉnh cột giữa của Home, đặt trực tiếp trên nền stage, không có bệ card. Gồm giờ mặt trời mọc, giờ mặt trời lặng trong ngày và giờ cập nhật của Snapshot thời tiết.
_Avoid_: status strip, status bar (khi nói về Home)

**Snapshot thời tiết**:
Bản ghi thời tiết fetch thành công gần nhất kèm metadata (giờ fetch, giờ quan trắc, tọa độ đã dùng), lưu bền qua tắt máy và restart HU; UI hiển thị nó cho tới khi có dữ liệu mới.
_Avoid_: cache thời tiết, dữ liệu cũ

**Chế độ lái**:
Thiết lập vận hành của xe, gồm Thích ứng, Tiết kiệm, Thoải mái và Thể thao.
_Avoid_: driving profile, chế độ vô lăng (khi nói về vận hành xe)

**Chế độ vô lăng**:
Thiết lập trợ lực vô lăng, gồm Thích ứng, Thoải mái, Tiêu chuẩn và Thể thao. Thích ứng là liên kết với chế độ lái, không phải một mức trợ lực độc lập.
_Avoid_: chế độ lái (khi nói về trợ lực vô lăng)

**Liên kết vô lăng với chế độ lái**:
Thiết lập để trợ lực vô lăng đi theo chế độ lái của xe, được gọi là Thích ứng trong nhóm chế độ vô lăng. Các lựa chọn Thoải mái, Tiêu chuẩn và Thể thao là mức trợ lực thủ công, không liên kết.
_Avoid_: tự lái, tự đánh lái

**Trạng thái xe**:
Khối thông tin tổng quan trên Home gồm áp suất bốn lốp, quãng đường còn lại, mức nhiên liệu, ODO và tiêu thụ nhiên liệu trung bình tích lũy.
_Avoid_: thông số mẫu, bảng điều khiển xe

**Tiêu thụ nhiên liệu trung bình tích lũy**:
Mức tiêu thụ nhiên liệu trung bình của bộ đếm hành trình tích lũy trên xe, phân biệt với mức trung bình của chuyến hiện tại.
_Avoid_: tiêu thụ chuyến hiện tại, tiêu thụ tức thời

**Tile chiếu**:
Khối trên Home hiển thị trạng thái kết nối điện thoại của một chuẩn chiếu; khi chạm, mở phiên chiếu nếu đã kết nối, không thì hiện nhắc cắm cáp USB. Hai tile chiếu mang nhãn Android Auto và Apple CarPlay.
_Avoid_: widget chiếu, nút chiếu

**Android Auto**:
Chuẩn chiếu điện thoại Android của Google lên màn hình xe, một trong hai tile chiếu trên Home.
_Avoid_: AA, Google Auto

**CarPlay**:
Chuẩn chiếu iPhone của Apple lên màn hình xe, một trong hai tile chiếu trên Home. Viết đúng chính tả Apple: CarPlay với P hoa.
_Avoid_: Carpla, Carplay (p thường)

**Điều hòa**:
Card trên Home điều khiển khí hậu trong xe qua bốn nút cấp bậc: Gió chân, Gió mặt, Làm mát ghế tài, Làm mát ghế phụ.
_Avoid_: HVAC, climate, aircon

**Điều hòa của xe**:
Bộ điều khiển khí hậu nguyên bản của hệ thống trên HU (app và panel Flyme) sống song song với Coon, cùng quản lý trạng thái với card Điều hòa qua chung nguồn dữ liệu xe.
_Avoid_: app mặc định, app điều hòa Flyme, HVAC app

**Làm mát ghế**:
Quạt thông gió trong ghế với các mức tắt/cao/vừa/thấp, điều khiển riêng cho ghế tài và ghế phụ; khác với sưởi ghế vốn không có trong Coon.
_Avoid_: sưởi ghế, ventilation

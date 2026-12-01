# DataStore trước, Room chỉ khi relational thật

Status: partially superseded by [ADR-0020](0020-native-framework-runtime.md).

Bỏ lựa chọn DataStore/Room vì runtime mục tiêu không dùng AndroidX. Giữ nguyên không tạo database khi chưa cần và persistence nằm sau datasource; API framework được chọn theo nhu cầu thực tế, migration không thêm lưu trữ mới. Nội dung dưới giữ lựa chọn lịch sử.

Settings nhỏ lưu DataStore Preferences; trạng thái danh sách app và Hub đọc live từ PackageManager nên gần như không cần database. Room chỉ thêm khi một feature thật sự cần relational hoặc query phức tạp — không tạo DB "phòng khi cần".

**Consequences**: khi thêm Room, datasource của nó đặt trong `data/datasource/local/` của feature và vẫn bọc sau repository — các block khác không đổi.

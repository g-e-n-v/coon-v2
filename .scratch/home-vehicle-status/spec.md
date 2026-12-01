# Thẻ trạng thái xe trên Home

## Phạm vi đã xác nhận

Triển khai thẻ C2 trên Android native theo hình người dùng cung cấp và prototype `/coon/home`, không dùng số liệu mẫu của prototype. Thiết bị mục tiêu duy nhất là IHU689G đang kết nối ADB.

## Quyết định người dùng, 2026-11-09

- Tiêu thụ nhiên liệu trung bình dùng bộ đếm tích lũy, không dùng chuyến hiện tại.
- Áp suất hiển thị kPa nguyên, làm tròn xuống, không làm tròn gần nhất.
- Dữ liệu lỗi, chưa có, cũ hoặc chưa xác minh nguồn/đơn vị hiển thị `--`. Không thay bằng 0, số mẫu hoặc số cũ trông như còn hợp lệ.
- Không tự reset bộ đếm, thay đơn vị hoặc ghi property xe.

## Nguồn và giới hạn

Bằng chứng firmware và API ứng viên ở [vehicle-status-api.md](../../docs/research/vehicle-status-api.md). Kiểm tra config/cache bằng shell không chứng minh app Coon có thể đọc hoặc nhận callback. Cần xác minh dưới UID Coon bằng API đọc hợp lệ; không vượt kiểm tra quyền.

Áp suất có bốn area bánh; adapter vendor đã đổi raw thành float nên không nhân hệ số lần nữa. Fuel percentage có công thức cố định 60 L chưa được xác minh; không sử dụng công thức đó làm nguồn thật nếu chưa có bằng chứng phù hợp. Mức tiêu thụ tích lũy và đơn vị phải được kiểm chứng, không suy ra từ nhãn prototype.

## Điều kiện nghiệm thu

- C2 thay placeholder, giữ bố cục shell và day/night, dùng artwork top-down tương ứng.
- Giá trị động lấy từ datasource xe, không hardcode trong string resources.
- Tách mapping/validation khỏi View; test floor, sentinel, unavailable và vòng đời callback.
- Chỉ quan sát khi Home foreground; stop/release hủy callback và kết quả muộn không render.
- Kiểm chứng GET/callback dưới UID app, đối chiếu panel hoặc contract firmware cho đơn vị trước khi hiển thị.
- `./gradlew check` và build đạt; cài và kiểm tra trên thiết bị. Mọi chỉ số còn thiếu bằng chứng được ghi rõ và hiển thị `--`, không tuyên bố đã tích hợp đầy đủ.

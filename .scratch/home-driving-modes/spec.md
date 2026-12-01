# Card chế độ lái và chế độ vô lăng

Status: Đã chốt Q1–Q6, cho phép triển khai; chưa cho phép thử đổi chế độ trên xe thật.

## Phạm vi đã thống nhất

- Implement card native tại Home theo prototype `prototype/src/routes/coon/_shell/home.tsx`, tham chiếu trực quan `http://localhost:5200/coon/home` và ảnh người dùng cung cấp.
- Điều khiển chế độ thực trên xe, đồng bộ hai chiều với cài đặt Flyme Auto. Không lưu lựa chọn giả để thay cho trạng thái xe.
- Chế độ lái: Thích ứng, Tiết kiệm, Thoải mái, Thể thao.
- Chế độ vô lăng: Thích ứng, Thoải mái, Tiêu chuẩn, Thể thao.
- Vô lăng Thích ứng bật liên kết với chế độ lái, không phải mức trợ lực thứ tư. Khi liên kết bật, chọn ô Thích ứng bất kể mức trợ lực hiện thời.
- Chọn mức vô lăng thủ công tắt liên kết và đặt mức trợ lực tương ứng.

## Tương tác và xác nhận

- Người dùng bấm trong Coon gửi yêu cầu ngay, không có hộp xác nhận trong app.
- Chỉ chuyển ô đang chọn khi trạng thái xe xác nhận. Kết quả trả về của setter không tự chứng minh xe đã đổi.
- Trong khi chờ xác nhận, khóa tạm cả hai nhóm, không xếp hàng thao tác bấm tiếp.
- Thời gian chờ xác nhận tối đa 3 giây. Khi từ chối, lỗi hoặc hết thời gian chờ: giữ/đọc lại trạng thái thực, báo ngắn, không tự thử lại.
- Chưa đọc được trạng thái thì khóa nhóm tương ứng, không hiển thị giá trị mặc định giả.
- Nếu tắt liên kết vô lăng thành công nhưng đặt mức trợ lực thất bại: đọc lại và hiển thị trạng thái thực, báo lỗi. Không tự gửi lệnh khôi phục.

## An toàn trong quá trình phát triển

- Phải xin phép người dùng trước mỗi lần thử đổi chế độ trên xe thật, kể cả qua ADB, app, script hoặc công cụ khác. Chưa được phép thì chỉ điều tra chỉ đọc và kiểm thử bằng fake/emulator.
- Lý do: người dùng có thể đang lái xe. ADB kết nối không đồng nghĩa được phép thay đổi chế độ.
- Không tự đổi chế độ để kiểm tra đồng bộ hoặc khôi phục trạng thái sau kiểm thử.

## Integration đã đối chiếu chỉ đọc

- Dùng framework `android.car.Car` / `CarPropertyManager` như integration theme hiện có, không thêm SDK runtime hay helper đặc quyền.
- Driving property Integer `570491136`: Thích ứng `570491201`, Tiết kiệm `570491137`, Thoải mái `570491138`, Thể thao `570491139`. Không dùng enum adaptive generic `570491158`: panel ICE của Flyme gửi `570491201`, wrapper trên firmware này giữ nguyên giá trị.
- Liên kết vô lăng Boolean `570688256`; trợ lực Integer `537331712`: Thoải mái `537331715`, Tiêu chuẩn `537331714`, Thể thao `537331713`.
- Bật Thích ứng chỉ bật liên kết. Chọn mức thủ công khi đang liên kết: tắt liên kết, chờ đọc lại false, rồi đặt trợ lực. Không tự đảo ngược bước đã thành công.
- Theo dõi cả ba property trong foreground; refresh khi trở lại và sau reconnect, unregister/disconnect khi stop. I/O ngoài main thread, guard callback trả muộn.
- Source OEM tham chiếu tại `../coolray-lab/dumps/apk-pull/geely-jadx/sources/com/flyme/auto/`: `api/AutoFuncId.java:340–375`, `settings/fragment/driving/DrivingViewModel.java:66–79,169–205`, `settings/databinding/FragmentDrivingBindingImpl.java:4864–4889,5045,5063–5067`.
- SHA256 live `AdapterAPIImpl.jar`: `f8c04cf192d0e3bed28a76bdde3ff513a44b89f9b09deb177b7340311ea5bc8e`, trùng binary local đã đối chiếu identity wrapper. SHA256 live `CarService.apk`: `28741f93a979ae80d8e1c3a663c58a84f4358afe4658df2183a7271fecce45d3`, trùng binary local đã đối chiếu kiểm tra quyền firmware.
- Chưa đo getters/callback của các property này dưới UID app.coon; không suy ra quyền điều khiển từ permission theme. Không thêm quyền đặc biệt, platform signing hoặc pm grant.

## Gate nghiệm thu còn lại

- Đọc config/area/status và đăng ký callback bằng app trên HU thật.
- Xác minh ghi/đồng bộ hai chiều, timeout và lỗi một phần trên HU chỉ sau khi xin phép riêng. Chưa xác nhận hạn chế tốc độ/số/ignition, thời gian chuyển hay persistence qua ignition.
- Xác nhận triển khai không cấp phép đổi chế độ thực, kể cả ghi lại giá trị hiện có hoặc khôi phục sau test.

## Xác nhận của người dùng

- Q1: Đổi chế độ thực và đồng bộ với Flyme Auto.
- Q2: Trong app đổi trực tiếp; trong quá trình phát triển phải hỏi trước khi thử đổi trên xe.
- Q3: Đồng ý trạng thái xe là chuẩn, khóa khi chưa đọc được, báo lỗi và không tự thử lại.
- Q4: Đồng ý Thích ứng của vô lăng là liên kết với chế độ lái.
- Q5: Đồng ý khóa cả hai nhóm khi chờ và không tự khôi phục khi lỗi một phần.
- Q6: Đồng ý triển khai theo Q1–Q5, thời gian chờ tối đa 3 giây. Không cấp phép thử đổi chế độ trên xe thật.

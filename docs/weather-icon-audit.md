# Kiểm tra tài nguyên biểu tượng thời tiết amCharts

## Nguồn và giấy phép

Bộ SVG weather icons của [amCharts](https://www.amcharts.com/free-animated-svg-weather-icons/) được cấp phép [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Thông tin tác giả, giấy phép và thay đổi khi chuyển sang Android nằm trong `prototype/src/assets/weather-icons/LICENSE`.

Prototype dùng trực tiếp các tệp trong thư mục `static/` của ZIP chính thức, không dùng `animated/`. Không có CSS keyframes hoặc hoạt ảnh lặp vô hạn. Các chú thích tác giả có sẵn của SVG gốc được giữ nguyên.

## Phạm vi giữ lại

Hai nền tảng giữ cùng 18 tên: `day`, `night`, `cloudy`, `cloudy-day-1`, `cloudy-day-2`, `cloudy-night-1`, `cloudy-night-2`, `rainy-2`, `rainy-3`, `rainy-4`, `rainy-5`, `rainy-6`, `snowy-2`, `snowy-3`, `snowy-4`, `snowy-5`, `snowy-6`, `thunder`.

Đã xóa `rainy-1`, `rainy-7`, `snowy-1` ở cả SVG và VectorDrawable vì không còn ánh xạ sử dụng. Không nhập các biến thể khác hoặc sprite tổng hợp từ ZIP.

## Đối chiếu hình học và hình ảnh

- Biểu tượng Android giữ nguyên hình mặt trời, trăng, sao, mây, bông tuyết, tia chớp, màu, nét viền và phép biến đổi của SVG tĩnh.
- Sửa các nét mưa Android trước đây dài 8 đơn vị liên tục: SVG gốc có đường dài 8 nhưng `stroke-dasharray="4,7"` hoặc `"4,4"`, do đó chỉ đoạn từ 0 đến 4 được vẽ. VectorDrawable dùng `M0,0L0,4`, đầu nét tròn, độ dày 2 và vị trí/độ nghiêng gốc. Đã kiểm tra bằng Chromium: mẫu `4,4` không thêm chấm tròn tại điểm kết thúc 8.
- Đã xem contact sheet gồm cả 18 biểu tượng, đặt SVG gốc và hình dựng lại từ XML Android cạnh nhau trên nền sáng và tối. Hình dạng, số lượng giọt mưa/bông tuyết, vị trí và màu khớp về thị giác.
- Khác biệt có chủ ý: Android không có bóng mờ nhẹ bên dưới do VectorDrawable không hỗ trợ SVG filter. SVG prototype giữ filter gốc. Không thay bóng bằng bitmap hoặc thêm lớp vẽ riêng.
- Contact sheet dùng cách chuyển XML trở lại SVG để kiểm tra hình học, không thay thế xác nhận hiển thị VectorDrawable trên HU thật.
- Khung gốc 64×64 có nhiều khoảng trống quanh hình. Cắt `viewBox` SVG và viewport VectorDrawable theo vùng hình thực tế của từng icon, chừa mép an toàn cho nét viền; không phóng to ô bố cục để bù khoảng trống.
- Home giữ ô icon 48×48 và status bar 32×32. Đã tái hiện lỗi phóng to ô Home lên 96 khiến khoảng từ cuối dòng nhiệt độ tới đầu dòng mặt trời tăng thành 112px; trả ô về 48 phục hồi khoảng này còn 64px, trong khi hình icon lớn hơn nhờ bỏ viền trống.

## Giới hạn ánh xạ WMO

- `rainy-7` vẽ hạt tròn như mưa đá, không dùng cho mưa rào dữ dội (82). Mã 82 dùng `rainy-6`, biểu tượng mưa dày nhất, cả ngày và đêm.
- Mưa rào nhẹ/vừa ban ngày dùng `rainy-2`/`rainy-3`; tuyết rào nhẹ/mạnh dùng `snowy-2`/`snowy-3`. Biến thể ban đêm không có mặt trời.
- Bộ này không có sương mù, sương mù kết băng hoặc mưa đóng băng chuyên biệt. Mã 45/48 dùng mây; 56/57/66/67 dùng mưa gần nghĩa nhất. Nhãn chữ vẫn phân biệt đúng hiện tượng.
- Bộ này không có biểu tượng kết hợp dông và mưa đá. Mã 95/96/97/99 dùng `thunder`, giữ tia chớp thay vì dùng riêng hạt mưa đá và làm mất nghĩa dông. Mã 97 và toàn bộ nhãn ngắn lấy đúng bảng người dùng cung cấp.

## Kiểm thử

Sau khi cập nhật tài nguyên:

- `bun test src/utils/weather.test.ts` trong `prototype/`: 30 kiểm thử đạt.
- `./gradlew testDebugUnitTest --tests '*WeatherLookTest'`: thành công, bao gồm xử lý tài nguyên Android.

Không thay đổi mã Kotlin hoặc TypeScript trong bước kiểm tra tài nguyên này.

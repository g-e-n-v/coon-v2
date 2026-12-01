# Runtime framework native, ưu tiên hiệu năng trên IHU689G

Status: accepted

Coon chuyển từ Compose/AndroidX sang `android.app.Activity`, XML Views và View dựng bằng code khi phù hợp, DI thủ công với dependency khởi tạo theo nhu cầu. Người dùng đã xác nhận giữ sản phẩm hiện tại, package `app.coon` và mô hình quyền; Coon lab chỉ là tham khảo kỹ thuật, không phải nguồn thay thế giao diện hay tính năng.

## Bằng chứng và giới hạn

Đo release trên cùng HU: bảy cold start xen kẽ sau force-stop cho trung bình Coon hiện tại 627 ms, lab 275 ms; trung vị 616/279 ms. Hai APK đều không debuggable và có trạng thái `speed-profile`, HU tắt JIT. Hai Home khác nhau, vì vậy phép đo không cô lập chi phí Compose và không hứa hẹn tự động đạt tốc độ lab. Chi tiết và protocol nghiệm thu ở [spec migration](../../.scratch/native-framework-migration/spec.md).

## Quyết định

- Runtime sau migration không chứa AndroidX trực tiếp hoặc bắc cầu, Compose, Material3, Navigation Compose, Hilt, Coil hay kotlinx-coroutines/Flow. Kotlin standard library được giữ. Công cụ build và test chạy trên máy phát triển không thuộc lệnh cấm runtime; kiểm tra cả dependency graph và APK cuối.
- Screen dùng framework Views như lab; XML cho bố cục, View dựng bằng code hoặc custom drawing khi cần parity hoặc có lợi ích đo được. Không chuyển toàn bộ UI sang Canvas để né widget semantics.
- State holder thuần giữ immutable state, listener và event một lần; lifecycle được điều phối tường minh. Observer chỉ tồn tại khi màn hình cần quan sát đang STARTED, đọc mới lúc foreground, cleanup khi stop/destroy. Kết quả đến muộn không được chạm View đã hủy; event lỗi không mất hoặc phát lặp do thay collector bằng callback.
- Dependency truyền qua constructor và AppContainer thủ công, khởi tạo lười theo nhu cầu. Handler/executor chỉ dùng khi công việc cần chúng; không tạo thread hoặc hàng đợi cho mỗi abstraction.
- Bỏ coroutines/Flow vì scope đã triển khai chỉ cần bọc observer native, ưu tiên giảm tầng runtime. Chưa có benchmark cô lập chứng minh tốc độ tăng khi bỏ chúng; quyết định này chuyển trách nhiệm cancellation, cleanup và event delivery sang code cùng test của app.
- Lưu trữ tương lai dùng API framework sau datasource khi có nhu cầu thật; không dùng DataStore/Room và không tạo preference theme hay màu xe mới trong migration. Không chọn database hoặc transport network thay thế khi chưa có feature cần.
- Một đợt chuyển đổi: thu thập baseline và viết/chạy test characterization trên stack cũ trước, rồi loại bỏ hoàn toàn stack cũ và migrate toàn bộ phạm vi hiện có. Không phát hành bản mixed-stack. Bước lập tài liệu không tự thực hiện việc xóa code.

## Quan hệ với quyết định cũ

- Thay toàn bộ [ADR-0002](0002-compose-only-ui.md) và [ADR-0004](0004-hilt-di.md).
- Thay phần ViewModel/StateFlow/Channel của [ADR-0006](0006-mvvm-pragmatic.md); giữ state bất biến, tách UI khỏi logic và tránh ceremony MVI không cần thiết.
- Điều chỉnh danh mục block của [ADR-0007](0007-building-block-feature-anatomy.md): StateHolder, Navigation và AppContainer thay ViewModel AndroidX, route Compose và Hilt Module; giữ feature là tổ hợp block, không áp khuôn cố định.
- Thay lựa chọn DataStore/Room của [ADR-0009](0009-datastore-first.md); giữ nguyên tắc chỉ thêm persistence khi có nhu cầu.
- Thay implementation Navigation Compose của [ADR-0011](0011-coon-deeplink-scheme.md); giữ hợp đồng `coon://`.
- Giữ ADR về thiết bị, foreground-only, UI, typography, rail và Home. Giữ [ADR-0019](0019-system-theme-source-of-truth.md): hệ thống sở hữu theme, xác nhận trước cập nhật, không giả lập khi bị từ chối. Đổi API theme theo nghiên cứu Flyme Auto là việc riêng, không lồng vào migration stack.

## Hệ quả

Đánh đổi tiện ích lifecycle, DI và rendering của Jetpack lấy runtime nhỏ và đường thực thi trực tiếp hơn. Phải tự kiểm chứng state restoration, Back/deep link, accessibility, observer ownership và callback race. Đúng chức năng và an toàn thao tác là ràng buộc, không được bỏ để đạt số đo hiệu năng.

Chuẩn kiến trúc mục tiêu ở [architecture](../architecture.md). Source hiện tại còn stack cũ cho tới khi spec migration được triển khai và nghiệm thu; trạng thái accepted của ADR không có nghĩa migration đã hoàn tất.

# Báo cáo triển khai nguồn xe

## Phạm vi

Triển khai theo [spec Q1–Q5](spec.md), baseline `283378f1952757395aee3a07dbe57d9f8f03eca5`.

- Core, gateway, policy, callback và Car I/O dùng worker sở hữu link; chỉ snapshot/lỗi UI về main.
- Owner vô hiệu hóa foreground ngay, nhận cleanup của consumer trước finalizer release và shutdown; restart chờ cleanup.
- Tile Giao diện khóa ngay khi nhận lệnh, giữ mode đã xác nhận, không xếp hàng lần chạm. Confirmation dùng deadline monotonic 3 giây sau SET trả về, kiểm tra trước/sau GET.
- Phím vô lăng giữ runtime process riêng và executor action hiện có; toàn chuỗi thao tác xe vào worker của link, action không cần xe không mở link.

## Bằng chứng đã chạy

- Red/green cho release của owner: test thất bại khi release còn chạy ngay, thành công sau khi đưa vào finalizer worker.
- Nhóm hồi quy core vehicle, theme/status, Home UI, HomeSession và keymap đã chạy thành công trong quá trình triển khai.
- Composition ghép owner, runtime, AndroidVehicleLink, gateway và datasource/session/policy thật; chỉ fake platform và queue/clock. Bao phủ cold ready, admission nhanh, idle snapshot cũ, lỗi SET gốc, deadline, stop trước command/trong GET và restart barrier.
- `sh scripts/build.sh release` đã build R8 và ký platform thành công sau các sửa review. Artifact: `build/outputs/apk/platform/release/Coon.apk`, 1.852.744 byte (1,77 MiB), SHA-256 `bc6f4980f935863df3abd99b25273b15e2138447250dd9d21410e703dc9a8901`.
- `releaseRuntimeClasspath` chỉ có Kotlin stdlib/annotations. Kiểm tra dex APK không có AndroidX, coroutines runtime hoặc GMS; không có thư viện native mới.
- Full gate `./gradlew '-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8' --max-workers=2 check` thành công: ktlint, detekt, Android lint và 338 JVM tests, không failure/error. `check` mặc định trước đó phát hiện formatting/complexity và JVM 2 GiB bị GC thrashing; không sửa cấu hình repo, bỏ hoặc suppress gate. Heap override chỉ thuộc lệnh build trên máy phát triển.

## Review Standards

Review độc lập phát hiện đường lỗi telemetry mới dùng synthetic reading `Long.MAX_VALUE`, khiến một wheel GET lỗi làm các wheel khác mất dữ liệu và không nhận lại callback thành công. Đã sửa bằng callback invalidation đúng property/area, bỏ reading lỗi khỏi policy; dữ liệu thành công sau đó phục hồi được. Giữ semantics VHAL unavailable thông thường. Composition kiểm ba wheel còn lại và callback phục hồi wheel lỗi đã xanh. Reviewer Standards đối chiếu bản sửa: **0 hard finding còn lại**, không có heuristic smell cần thay đổi thêm.

## Review Spec

Review độc lập phát hiện: setup cause mất sau reconnect; connected attach lỗi trước khi có detach handle; SET chưa-ready trả thành công dù không thực thi. Đã giữ cause trong lỗi reconnect cuối, detach ngay khi observe trả về nếu connection đã đóng reentrant, và SET chưa-ready ném lỗi tường minh. Review runtime bổ sung lỗi replacement registration thoát khỏi worker và delivery sau detach reentrant: core route lỗi tới consumer, chỉ commit union thành công và kiểm membership trước delivery. Các hồi quy platform/core và composition đã xanh. Camera fallback sau SET lỗi giữ baseline Q4, dù lỗi SET thật vẫn tới diagnostic; không tự đổi quyết định lần bấm tiếp theo. Reviewer Spec đối chiếu bản sửa: **3 phát hiện ban đầu đã sửa, 0 phát hiện bổ sung được xác minh**.

Tổng kết riêng từng trục: Standards 1 phát hiện đã sửa, còn 0; Spec 3 phát hiện đã sửa, còn 0. Review runtime bổ sung 2 phát hiện đã sửa. Không gộp kết quả hai trục để che một trục chưa đạt. Không có thay đổi dependency, executor hoặc shared SessionRuntime.

## Giới hạn nghiệm thu

`adb devices -l` không có thiết bị kết nối. Chưa cài, chạy hay đo trên HU; chưa nghiệm thu day/night, Panel gốc, Phím vô lăng khi app không foreground, trace Car I/O, frame/latency hoặc cold start. Build và JVM test không thay thế các gate HU của spec mục 10. Không push remote.

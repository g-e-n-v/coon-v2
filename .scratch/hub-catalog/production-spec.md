# Hub production

## Trạng thái

Các quyết định Q1–Q10 đã được người dùng trả lời và xác nhận triển khai. Tài liệu này đặc tả production, không thay lịch sử thử nghiệm trong `spec.md`. Quyết định transport và vòng đời được ghi tại ADR-0024.

## Chuẩn giao diện

- Source hiện tại `prototype/src/routes/coon/_shell/hub.tsx` và modal dùng chung là chuẩn, không dùng kích thước hay dữ liệu mẫu trong spec prototype cũ.
- Giữ lưới ba cột, tìm kiếm không dấu theo tên/package/mô tả/tag, tag động kèm số lượng, icon, metadata, Status bar, loading/error/retry/empty và ngày/đêm.
- Hỗ trợ `coon://hub?package=...`, lọc chính xác package khi từ khóa vẫn bằng package nhận từ deep link.
- Giữ hình thức modal prototype; bổ sung lỗi và thay đổi hành vi cần thiết cho thao tác thật. Xác minh SHA-256 phải hoàn thành trước khi giao APK cho Android. Không hiển thị tiến trình giả hoặc báo thành công khi chưa có bằng chứng.
- System app có bản cập nhật dùng nhãn Gỡ cập nhật và xác nhận phù hợp, không dùng lời hứa xoá toàn bộ ứng dụng khỏi xe.

## Catalog và lựa chọn phiên bản

- Nguồn mặc định như prototype: https://raw.githubusercontent.com/g-e-n-v/coon-hub/refs/heads/main/hub.json.
- App hiển thị release có versionCode cao nhất, kể cả beta. Không tự hạ phiên bản đã cài.
- `requires` thiếu thì cảnh báo; không tự cài thêm và không chặn chỉ vì thiếu dependency.
- Catalog phải được kiểm tra trước khi sử dụng; không bê parser `category` cũ của lab sang contract `tags` hiện tại.

## Cài và gỡ

- Cài/cập nhật/gỡ app người dùng trong catalog.
- Cho phép cài bản vá app hệ thống khi đã xác minh bản gốc tương thích; không cho xoá app hệ thống khỏi HU.
- Cho phép Gỡ cập nhật để quay về bản gốc thực tế đi kèm firmware hiện tại, kể cả khi bản gốc không khớp catalog. Không tải APK factory để ghi đè.
- Chặn cài bản vá nếu không xác minh được tính tương thích. Không chỉ suy ra tương thích từ versionCode.
- Chặn tự cập nhật/gỡ chính Coon trong đợt này, theo đề xuất Q4 được chấp thuận.
- Trạng thái cài đặt dựa trên PackageManager thực tế; không dùng seed trạng thái của prototype.

## Vòng đời và huỷ

- Q5/Q8 thay lựa chọn giữ file và resume ở Q2: không resume download, không lưu dấu tác vụ bền vững.
- Cho huỷ khi tải hoặc xác minh trước cài; huỷ hoặc Coon rời foreground thì dừng phần việc này và xoá file tạm.
- Tắt nguồn không bảo đảm chạy cleanup; khi mở lại Hub, dọn file tải dở/mồ côi để giải phóng dung lượng.
- Sau khi giao cài/gỡ cho Android thì không cho huỷ; không hứa rollback thao tác đã commit.
- Khi mở lại, đọc trạng thái package thực tế; không tự tiếp tục cài và không tự chạy bù hook.
- Không thêm Foreground Service để giữ Coon chạy nền.

## Hook và giới hạn đã chấp nhận

- Hỗ trợ khởi động dịch vụ đã khai trong catalog sau cài/gỡ cập nhật thành công.
- Hook reboot luôn cần xác nhận riêng; không tự reboot.
- Cài/gỡ cập nhật app cùng UID có thể giết Coon. Không lưu dấu nên không bảo đảm hook được thực hiện nếu process chết; người dùng chấp nhận giới hạn Q9.
- Không xem việc đọc lại package sau restart là bằng chứng hook đã chạy.

## Tận dụng lab

- Tham khảo HTTP streaming, file tạm/cache, SHA-256, nhận diện factory/release, PackageInstaller session và các test quy tắc thuần.
- Không sao chép UI cũ, coroutines/Flow, parser category, reboot không xác nhận hay callback installer chưa được bảo vệ.
- Runtime Coon giữ framework Views, executor/listener, manual DI và không AndroidX theo ADR-0020.
- Transport/catalog cache và cơ chế tải là quyết định kỹ thuật cần kiểm chứng, ghi ADR khi chốt theo `docs/architecture.md` mục 10; không tự xem lựa chọn của lab là quyết định được duyệt.

## Ownership icon Hub

Các quyết định Q1–Q7 dưới đây đã được người dùng chốt khi đào sâu mục 3 của báo cáo kiến trúc; Q8 xác nhận hiểu thống nhất và cho phép triển khai thay đổi source.

- Phạm vi chỉ là module icon của Hub; giữ giao diện hiện tại, không xây module tải ảnh dùng chung toàn app.
- Module sở hữu tải, decode, cache và tính hợp lệ của target; Screen không tự duy trì các invariant này ở nhiều nơi.
- Rời Hub kết thúc lượt tải icon: huỷ tải và decode còn chờ; kết quả trả muộn không cập nhật target hoặc cache. Bitmap đã cache trước stop được giữ lại trong giới hạn bộ nhớ.
- Khi quay lại Hub, tự yêu cầu lại icon còn thiếu cho các target hiện hành, kể cả card được giữ lại.
- Đóng modal bỏ target của modal; không huỷ lượt tải khi card vẫn cần cùng icon.
- Khi không còn target nào cần ảnh, huỷ tải và decode còn chờ; kết quả trả muộn không vào cache. Bitmap đã cache vẫn giữ theo LRU 2 MiB, không xoá chỉ vì card bị lọc.
- Card và modal cần cùng ảnh dùng chung một lượt tải/decode, mỗi target có đăng ký riêng. Bỏ một target không ảnh hưởng target khác. Mở lại modal cho phép một lần thử mới nếu lượt trước lỗi, nhưng không tạo lượt song song nếu ảnh đang được tải.
- Đổi theme thay target modal cũ bằng target mới nhưng giữ lượt tải hoặc trạng thái lỗi hiện tại; không tính là đóng rồi mở modal về mặt tải icon. Không tải lại, không retry, không cập nhật modal đã tháo.
- Cùng package nhưng catalog đổi URL icon phải lấy icon mới. Cùng URL được coi là cùng nội dung; chưa thêm TTL hoặc kiểm tra lại qua mạng. Nguồn catalog phải đổi URL khi thay ảnh.
- Tải lỗi giữ placeholder, không tự lặp retry khi Hub vẫn mở. Mở lại Hub hoặc mở lại modal cần icon cho phép thử lại; cập nhật progress hoặc đổi theme không kích hoạt retry.

## Kiểm chứng ownership icon

- Đã triển khai module `HubIcons` với core JVM `HubIconOwner`, nối lifecycle qua `HubSession` và đăng ký target qua `HubScreen`; repository nhận danh tính package + URL chụp tại thời điểm bind.
- Bảy test `HubIconOwnerTest` kiểm tra chia sẻ lượt tải, bỏ target modal, lọc rồi thêm lại, thay target khi đổi theme, kết quả trả muộn, stop/start, URL đổi, retry và LRU giới hạn.
- Test `refreshUpdatesOpenModalIconWithoutChangingOperation` kiểm tra modal đang mở nhận URL mới sau refresh, giữ nguyên progress/phase; package biến mất khỏi catalog thì dùng placeholder.
- `./gradlew testDebugUnitTest --tests '*Hub*'` và `./gradlew check --max-workers=2` đạt. Chạy check mặc định từng gặp Gradle daemon GC thrashing ở lint với heap 2 GiB; không đổi cấu hình build.
- Chưa xác minh Android View/decode thực, visual ngày/đêm, lifecycle và hiệu năng trên HU; JVM tests và compile/lint không thay thế nghiệm thu thiết bị.

## Kiểm chứng triển khai

- Test parser/schema, release selection gồm beta, không downgrade, dependency warning và trạng thái app/system patch.
- Test huỷ/rời foreground, cleanup file mồ côi, kết quả trả muộn, lỗi mạng/hash/install/uninstall, không chạy hook khi thất bại.
- Kiểm tra UI ngày/đêm theo prototype và deep link package; chạy `./gradlew check`.
- Cài/gỡ cập nhật thật, khả năng bị kill cùng UID, visual/lifecycle và hiệu năng phải nghiệm thu trên HU; build/emulator không chứng minh các gate này.

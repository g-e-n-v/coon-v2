# Migration Coon sang runtime framework native

Status: ready-for-agent

Tiến độ: source đã cutover framework native; quality gate, 38 unit tests, 31 behavioral/provenance assertions và 7 lifecycle assertions đã pass trên emulator. Nghiệm thu visual/hiệu năng HU còn chờ kết nối thiết bị; chưa đánh dấu hoàn tất hoặc chấp thuận phát hành. Bằng chứng và phần còn thiếu: [báo cáo triển khai](implementation-report.md).

Quyết định đã được người dùng xác nhận qua Q1–Q10. Quyết định kiến trúc: [ADR-0020](../../docs/adr/0020-native-framework-runtime.md). Chuẩn mục tiêu: [architecture](../../docs/architecture.md).

## Problem Statement

Coon mở từ tiến trình mới chậm trên IHU689G, nơi JIT bị tắt và process death thường xuyên. Release hiện tại nhanh hơn debug đáng kể nhưng vẫn chậm hơn Coon lab. Người dùng muốn giảm chi phí runtime và ưu tiên hiệu năng, đồng thời giữ toàn bộ giao diện, tính năng và hợp đồng đã triển khai của Coon hiện tại.

Coon lab là tham khảo cách dùng framework Views và dependency thủ công, không phải sản phẩm để copy. Không đổi Home thành Home lab, không nhập các tính năng hoặc đặc quyền lab.

## Solution

Thu thập baseline có thể kiểm chứng của Coon hiện tại, viết và chạy test trước trên stack cũ, sau đó thay toàn bộ runtime trong một đợt bằng framework Activity/Views, state holder và callbacks native. Giữ package, cập nhật không mất dữ liệu, bảo toàn UI/hành vi và đạt gate hiệu năng trên HU thật. Chỉ làm tài liệu trong phiên chốt spec; implementation là công việc tiếp theo.

## User Stories

1. Là người dùng Coon, tôi muốn mở app nhanh từ tiến trình mới để không chờ màn trống trên HU.
2. Là người dùng Coon, tôi muốn giữ Home bento ba cột, rail và bố cục hiện tại để không phải học lại giao diện.
3. Là người dùng Coon, tôi muốn giữ cả day/night, font, icon, màu sắc và touch target để migration không làm giảm khả năng nhìn và thao tác.
4. Là người dùng Coon, tôi muốn giữ năm đích Home, Apps, Hub, Settings, Vehicle info và thứ tự rail để điều hướng không thay đổi.
5. Là người dùng Coon, tôi muốn Back và các deep link hiện có tiếp tục hoạt động để launcher và thao tác cũ không bị phá.
6. Là người dùng Coon, tôi muốn chọn một trong năm màu ảnh xe như trước để giữ tính năng trang trí hiện có.
7. Là người dùng Coon, tôi muốn state tạm được khôi phục đúng như bản cũ khi đổi tab hoặc Activity được tái tạo để không mất lựa chọn ngoài dự kiến.
8. Là người dùng Coon, tôi muốn lần mở mới thực sự giữ semantics mặc định hiện tại để lựa chọn trang trí không bị biến thành preference vĩnh viễn.
9. Là người dùng Coon, tôi muốn palette theo theme hệ thống và được cập nhật khi quay lại app để không gặp giao diện sai thời điểm.
10. Là người dùng Coon, tôi muốn thao tác theme thất bại được báo đúng một lần và không tạo thành công giả để biết trạng thái thiết bị thực tế.
11. Là người dùng Coon, tôi muốn app cập nhật với cùng package và dữ liệu được giữ để migration không buộc gỡ cài đặt.
12. Là người dùng Coon, tôi muốn không có thread/observer thừa khi app ở nền để tránh tiêu hao tài nguyên HU.
13. Là người triển khai, tôi muốn baseline, test và số đo release có bằng chứng để phân biệt cải thiện thực với thay đổi hành vi hoặc màn hình giả.
14. Là người bảo trì, tôi muốn source và tài liệu cùng một stack sau cutover để không duy trì hai hệ UI.

## Implementation Decisions

### Phạm vi sản phẩm

- Giữ application ID `app.coon`, SDK/ABI và mô hình quyền hiện tại. Không lấy shared system UID, platform signing, boot/background work hoặc feature của lab.
- Migration thuần thay stack. Home giữ ba cột bento, các vùng placeholder, artwork năm màu, tile Giao diện, rail và các màn stub hiện có. Placeholder không trở thành tích hợp thật trong đợt này.
- Giữ hợp đồng deep link `coon://home`, `coon://apps`, `coon://hub`, `coon://settings`, `coon://vehicle-info`, cả khởi động lạnh và nhận intent khi Activity đang sống. Unknown/malformed link và Back được characterization trước, không phát minh hành vi mới trong rewrite.
- Giữ semantics state hiện có theo từng tình huống đã chụp/kiểm thử: đổi tab, Back, tái tạo Activity, saved-state process restoration, force-stop và lần mở mới. Saved state không phải preference durable. Màu artwork không đại diện điều khiển màu sơn xe.

### Runtime mục tiêu

- Framework `android.app.Activity`, Views/XML và View dựng bằng code/custom khi phù hợp như lab; giữ accessibility, selected/disabled state và vùng chạm. Không dùng Canvas cho toàn bộ UI chỉ để giảm số widget.
- Không có AndroidX trực tiếp/bắc cầu trong release runtime; loại Compose, Material3, Navigation Compose, Hilt, Coil, kotlinx-coroutines và Flow. Kotlin standard library được giữ. Build/test-only dependency không thuộc lệnh cấm đóng gói runtime.
- DI thủ công, constructor dependencies và AppContainer lazy; state holder thuần với state bất biến và listeners. Không tạo hàng loạt state holder, repository hay màn chưa được sử dụng chỉ vì đã đăng ký destination.
- Không dùng AndroidX lifecycle/ViewModel; ownership thể hiện bằng start/stop/destroy. Chỉ theo dõi nguồn khi màn hình đang cần nó ở trạng thái STARTED, reread khi foreground, unregister đúng chủ sở hữu. Không giữ Activity/View trong singleton.
- Handler/executor chỉ cho công việc cần scheduling hoặc blocking I/O. Kết quả cũ được loại theo lifetime/request ownership; stop/destroy không để callback đụng View cũ. Nếu có tác vụ hủy được, hủy cùng owner; hủy không thay thế kiểm tra kết quả muộn.
- Event lỗi giữ hợp đồng one-shot đã có, bao gồm nhận muộn; callback không được làm mất event giữa hai lần gắn UI hoặc phát lại khi đã tiêu thụ. Không biến event thành state lỗi vĩnh viễn.
- Ảnh resource local dùng framework resource/image APIs, giữ sizing, crop, selection và ownership bộ nhớ. Không preload cả năm bitmap hoặc thêm image pipeline/cache khi chưa cần.
- Không phát sinh persistence mới. API framework sau datasource là hướng cho settings do app sở hữu trong tương lai; không thêm DataStore/Room, preference theme hay preference màu xe.

### Theme và lỗi tồn tại trước migration

- Giữ ADR-0019 về system ownership, palette theo effective configuration, đọc lại khi foreground, không optimistic theme và không vượt quyền khi bị từ chối.
- Có nghiên cứu riêng về Flyme Auto: selected mode và effective theme khác nhau; đường `UiModeManager` hiện có vấn đề. Migration không tự chuyển sang vendor Car property hoặc sửa hợp đồng firmware. Characterization ghi lại cả intended contract và sai lệch đã biết, không biến lỗi hiện tại thành yêu cầu phải bảo tồn.
- Ba test datasource theme đã thất bại trong lần build/test trước phải được chạy lại và phân loại từ source/test/bằng chứng HU: lỗi môi trường/test hay sai lệch sản phẩm. Giữ báo cáo; không xóa test, sửa expected cho xanh hoặc tuyên bố toàn bộ suite pass khi chưa xử lý đúng phạm vi. Sửa harness/test để kiểm chứng đúng cùng contract thuộc bước test migration; thay integration sản phẩm thì không. Nếu một lỗi sản phẩm có sẵn chỉ được xử lý bằng integration ngoài scope, ghi nó là prerequisite riêng chặn gate phát hành và giải quyết qua quyết định/spec riêng; không âm thầm kéo fix vào migration hoặc miễn gate. Kiểm thử parity có thể ghi rõ lỗi tồn tại trước và không quy nó thành regression mới, nhưng không đồng nghĩa `check` đã xanh.

### Một lần cutover, test trước

1. Chốt revision/snapshot working tree dùng làm baseline, ghi nhận thay đổi có sẵn của người dùng. Lưu APK release tham chiếu, hash, thông tin build/signing không chứa bí mật và kết quả dependency/runtime. Không tự commit.
2. Chụp baseline day/night trên HU cùng density/insets: Home mặc định, năm màu và selected semantics, rail từng đích, placeholder/stub, tile theme known/unknown/rejected. Ghi screenshot, hierarchy/observable actions, startup window và các scenario navigation/restoration. Không dùng prototype hoặc Home lab thay baseline hiện tại.
3. Viết characterization test hành vi và chạy trên stack cũ trước khi xóa nó; lưu kết quả pass và danh sách fail đã phân loại. Test chạm behavior bên ngoài hoặc state-holder boundary, không assert tên Compose/AndroidX hay cấu trúc widget nội bộ. Nếu scenario chưa có seam, bổ sung harness native/ADB phù hợp trước cutover.
4. Sau khi baseline/test tồn tại, loại bỏ stack cũ và migrate toàn bộ shell, Home, màn stub, theme wiring, state/restoration, navigation, DI, ảnh và build dependency trong một đợt. Không phát hành mixed-stack hay để adapter Jetpack làm implementation cuối.
5. Chạy lại cùng scenario/test trên stack mới, bổ sung lifecycle race tests và kiểm tra dependency/APK, quality gate, parity UI và benchmark. Chỉ nghiệm thu khi tất cả tiêu chí đạt; nếu không, báo rõ phần còn fail thay vì giảm yêu cầu.

## Testing Decisions

### Seams và nguyên tắc

- Ưu tiên test hành vi ở biên state holder với fake system datasource/listener/scheduler khi cần; chuyển các test state/event/theme hiện có thay vì viết lại expectation. Mapping theme vẫn có test thuần riêng khi đó là seam nhỏ nhất đúng.
- UI/navigation/restoration và startup cần biên app thực tế trên HU, dùng harness native/ADB không kéo AndroidX vào APK release. Test không assert số class hay tên method như proxy cho đúng chức năng.
- Test trước cutover phải chứng minh có thể bắt mất selection, route sai, event lặp/mất hoặc observer leak bằng case cụ thể; test chỉ compile hoặc mở app không đủ.
- Lifecycle tests: subscribe/start lặp không nhân đôi observer; stop unregister; foreground reread; destroy bỏ callback muộn; result stale không ghi đè state mới; event lỗi nhận muộn đúng một lần; unknown mode không enable thao tác sai.
- Theme tests tách fake-confirmed/rejected contract khỏi limitation trên HU. Day/night screenshots cùng UI baseline; giữ từ chối quyền thật, không che bằng theme local.
- Test Back/deep link cả process mới và Activity đang sống; từng đích rail; tái tạo Activity/process có saved state; force-stop/lần mở mới; năm màu artwork và touch/accessibility semantics.

### Gate nghiệm thu

- `./gradlew check` xanh, gồm unit tests, ktlint, detekt và lint theo cấu hình project. Không coi ba test lỗi trước đó là được miễn vĩnh viễn; không lồng sửa firmware/theme không liên quan để ép gate.
- Kiểm tra release runtime dependency graph không có nhóm AndroidX, Compose, Hilt, Coil, coroutines và kiểm tra APK đã shrink không đóng gói implementation cũ. Có mapping/minification và resource shrink; APK đang đo khớp hash artifact release và không debuggable.
- Cài cập nhật không gỡ app, cùng package/chữ ký tương thích, không mất dữ liệu. Kiểm tra quyền không tăng thành system/root. Nếu khóa release khác khóa bản đã cài, giữ artifact chuẩn và ký artifact đo bằng khóa tương thích, ghi rõ, không đổi debuggable flag.
- Trên cùng HU, release mới có cold-start median **≤350 ms**; ít nhất **10 lần hợp lệ cho mỗi bản**, xen kẽ baseline release và release mới, kiểm tra process không còn trước mỗi launch và Activity thực sự được hiển thị. Ghi toàn bộ mẫu, median, p95, min/max; tách lần mở đầu sau cài khỏi mẫu lặp. Không xóa dữ liệu để benchmark.
- Cùng điều kiện foreground/theme/nhiệt/nguồn, không profiler trong mẫu thời gian; ghi compilation mode, JIT, cache/warmup và APK identity. Không đánh đồng force-stop cold process với cold filesystem hoặc reboot.
- Baseline là release Coon hiện tại đã lưu, không phải lab có Home khác. Khi cần đổi hai build cùng package, đổi theo cặp A/B xen kẽ bằng update giữ dữ liệu và cùng chính sách cài/compilation; ghi overhead cài riêng, không tính vào startup. Không đổi package chỉ để làm phép so sánh thuận tiện.
- TTID từ `am start -W`/Displayed là chỉ số đầu, kèm kiểm tra screenshot/hierarchy và thao tác ngay sau first display để xác nhận UI chính đã sẵn sàng. Frame rỗng/skeleton thay Home chỉ để dừng timer là fail. Báo riêng độ trễ dùng được nếu resource/tác vụ còn hội tụ sau frame đầu.
- So sánh responsiveness, jank, PSS và allocation/GC khi công cụ cho phép, ghi hạn chế đo; không chấp nhận hang/leak/observer thừa hay regression hành vi để đổi lấy startup. Chưa có ngưỡng số học riêng cho memory/APK, không tự ghi thành cam kết đã chốt.

## Out of Scope

- Implement migration ngay trong phiên lập tài liệu; tạo ticket triển khai chi tiết khi chưa được yêu cầu.
- Thiết kế lại Home/rail, đổi font/palette, thu nhỏ touch target, bỏ accessibility hoặc thay placeholder bằng tính năng thật.
- Nhập tính năng Apps/Hub/Keys/Wi-Fi/boot của lab; đổi app identity, system UID, platform privileges, foreground-only hoặc SDK policy.
- Fix riêng integration theme Flyme Auto bằng Car API, persistence mới, network/download/database architecture chưa có nhu cầu.
- Hứa startup bằng lab, hoặc tuyên bố toàn bộ chênh lệch do Compose/coroutines khi chưa có phép đo cô lập.

## Further Notes

### Bằng chứng trước migration

Các số sau được ghi lại từ phiên đo HU trước khi lập spec, không chạy lại trong bước viết tài liệu:

| Build | Mẫu cold start ms | Trung bình / trung vị |
|---|---|---|
| Coon hiện tại debug | 3199, 3182, 3193, 3165, 3181 | 3184 / 3182 |
| Lab debug | 766, 763, 743, 767, 733 | 754,4 / 763 |
| Coon hiện tại release | 708, 632, 617, 600, 616, 603, 612 | 626,9 / 616 |
| Lab release | 284, 275, 281, 282, 279, 263, 261 | 275 / 279 |

Release current/lab lần đầu sau cập nhật: 722/425 ms. Cả hai release không debuggable, `speed-profile` reason install, `dalvik.vm.usejit=false`. So sánh debug/release có thay đổi cả shrinking và compilation state; không cô lập riêng R8.

APK release đo current khoảng 2,37 MB, DEX 1.801.856 byte; lab khoảng 0,89 MB, DEX 357.928 byte. Current được ký bằng khóa tương thích bản debug đang cài để update giữ dữ liệu, không biến thành build debuggable.

Trace debug từng cho thấy mở DEX khoảng 1069/86 ms và traversal khoảng 1803/176 ms current/lab; composition đầu current khoảng 859 ms nằm trong traversal, không cộng các thời lượng inclusive. Không lấy debug trace làm attribution cho release. Hai sản phẩm khác UI, DI và chức năng; không cô lập coroutines, vì cả hai bản trước migration đều dùng chúng.

### Tham chiếu

- [ADR-0020](../../docs/adr/0020-native-framework-runtime.md): quyết định target runtime và quan hệ supersession.
- [ADR-0019](../../docs/adr/0019-system-theme-source-of-truth.md): hợp đồng hệ thống sở hữu theme.
- [Nghiên cứu theme Flyme Auto](../../docs/research/flyme-auto-theme-integration.md): giới hạn integration hiện tại, không phải fix nằm trong migration.
- [Issue tracker](../../docs/agents/issue-tracker.md): spec và ticket là local markdown. Không có ticket triển khai tự sinh trong bước này.

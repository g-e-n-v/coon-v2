# Cài đặt Coon

Status: ready-for-human

## Contract Wi-Fi theo phiên, thay thế phần boot-only bên dưới

Người dùng chốt ngày 2026-11-15: phục hồi Wi-Fi hữu hạn khi bắt đầu phiên, không ép radio luôn bật. `BOOT_COMPLETED` hoặc protected IPO `ACTION_BOOT_HU` thực nhận mở lượt; `ACTION_SHUTDOWN_HU` hủy lượt và đánh dấu nghỉ. Receiver IPO theo process vì firmware đặt `REGISTERED_ONLY`; không thêm manifest giả, `SCREEN_ON`, mở app, giám sát Wi-Fi vô hạn hoặc giữ process sống. Process chết không có boot broadcast là giới hạn không phủ.

Ledger ghi atomic/fsync trên worker trước hiệu ứng, gồm kernel boot count, active/completed, mốc monotonic và số/thời điểm request. Lỗi ghi chặn radio; start chưa schedule được chỉ thử lại cùng budget khi nhận thêm tín hiệu hợp lệ. Authorization và invalidation dùng chung khóa worker; Binder đã bay không thu hồi được. Gộp start trùng trong 5 phút dù lượt đã xong, không reset budget; shutdown cho phép lượt mới ngay. Start sau hạn cũ mở lượt mới khi missed-shutdown, là coalescing hữu hạn vì chưa xác minh epoch phiên vật lý bền vững. Delay JobScheduler yêu cầu 2 giây, tối đa 5 request, backoff 2/4,5/9/18 giây; xác nhận enabled ổn định 10 giây qua mẫu 500 ms, request cuối có grace 15 giây, không vượt 5 phút từ tín hiệu đầu. Opt-out/shutdown/token cũ chặn các lần thử tiếp; stop không reschedule. Không cần Internet, không tự bật lại sau khi lượt hoàn tất. Có thể ghi đè tắt thủ công trong cửa sổ còn phục hồi vì không phân biệt nguồn tắt.

ADR-0008 và báo cáo `docs/wifi-boot-verification.md` là contract/bằng chứng mới. Các mục sau giữ lịch sử quyết định boot-only và nghiệm thu artifact cũ, không áp dụng ngược PASS cũ cho bản theo phiên.

## Quyết định đã chốt

Feature native mới `feature/settings` thay thế sandbox prototype; bốn tab: Hệ thống, Hiển thị (placeholder), Phím vô lăng, Nhà phát triển.

- Ngôn ngữ hệ thống: ba lựa chọn vi/en/zh, optimistic update rồi hội tụ về readback thật qua `LocalePicker.updateLocales` (hidden API); lỗi integration chỉ log, không crash (ADR-0019 vẫn giữ: không lưu theme/paint riêng).
- Tự khởi động sau boot: mặc định bật, lưu bền trong `coon_settings` prefs.
- Wi-Fi sau boot: mặc định **tắt** (opt-in). Lý do: checklist §4 cấm tự điều khiển radio theo nguồn xe; chỉ bật lại Wi-Fi khi người dùng chọn. Khi bật: ladder tối đa 5 lần thử mỗi run trong cửa sổ 5 phút từ lúc nhận `BOOT_COMPLETED`, thoát sớm khi Wi-Fi lên hoặc người dùng tắt tùy chọn “Wi-Fi sau boot”. Không đồng nhất broadcast với lần nổ xe hay kernel boot.
- ADB Wi-Fi/USB: bật/tắt qua system properties (`persist.adb.tcp.port`, `persist.sys.adb_enabled`), luôn readback giá trị thật trước khi publish.
- Phím vô lăng: chỉ **đọc** trạng thái vá của `com.flyme.auto.keyserver` (quét dex tìm marker `app.coon`, versionCode ≥ 10 chữ số là bản vá); không ghi dữ liệu keyserver, không patch. Mapping 6 phím (GELLY/MODE × nhấn/gấp đôi/giữ) lưu từng phím trong prefs và sống qua process death (checklist §3); khôi phục mặc định hỏi xác nhận; panel khóa khi keyserver chưa vá, CTA mở Hub đúng package.
- Boot receiver (`BOOT_COMPLETED`, exported): giao ladder Wi-Fi cho framework `JobScheduler` qua `WifiBootJobService`, độc lập với tùy chọn tự mở Coon. Lưu `elapsedRealtime` khi nhận broadcast trong `JobInfo` extras `boot_received_elapsed_ms`; trước start và mỗi lần thử kiểm tra tuổi broadcast trong 0–300.000 ms, không lấy uptime tuyệt đối của kernel hoặc thời điểm job start làm mốc. Minimum latency và override deadline cùng 2 giây nhằm tránh đợt reset radio vendor ngay sau broadcast, không phải cam kết chạy đúng 2 giây. Job không lưu qua reboot, không yêu cầu mạng (vì chính nó bật Wi-Fi), giữ tối đa 5 lần thử mỗi run và backoff 2 / 4,5 / 9 / 18 giây. Worker và retry thuộc job, dừng/hủy callback khi job bị stop; không tự reschedule sau stop hoặc khi đã kết thúc, không periodic, tránh khởi động lại ladder và ghi đè thao tác người dùng. Receiver chỉ giữ `goAsync` cho nhánh mở app sau 4s nếu auto-start bật; đọc pref qua executor, không I/O prefs trên main thread (checklist §2 P0). Đây là ngoại lệ sau broadcast có giới hạn, không phải background thường trực.
- Phạm vi là xử lý `BOOT_COMPLETED` thực nhận, gồm broadcast firmware phát lại sau suspend/resume đã quan sát trên HU, không đồng nhất với mọi lần bật xe. Không thêm `SCREEN_ON`, trigger từ Activity hay tín hiệu nguồn xe để đoán xe vừa khởi động.
- Mọi trạng thái prefs đọc/ghi qua executor trong repository, UI nhận snapshot qua callback; không thêm dependency, không xin quyền runtime mới (ADR-0022).

## Điều chỉnh giả định Wi-Fi boot — 2026-11-15

**Conflict với ADR-0008 cũ và spec cũ:** “5 phút đầu Android cold boot”/“từ lần nổ xe” không đúng với firmware HU. Bằng chứng agent chính trực tiếp thu qua ADB (không phải do người dùng cung cấp): `/proc/uptime=147551` giây (>41 giờ), `boot_count=76`; `BOOT_COMPLETED` phát lại sau suspend/resume lúc 15:02:02 và 17:00:09, không reset kernel. Pref `wifi_boot_enabled=true`, nhưng job Coon `1129271118` kết thúc sau 5–7 ms, phù hợp với guard uptime cũ loại bỏ mọi lần thử sau phút thứ 5 của kernel boot. `WifiService` ghi `com.android.car setWifiEnabled false` lúc 15:02:03.090 và 17:00:10.116 (khoảng 0,4 giây sau broadcast theo trace); người dùng bật thủ công sau đó.

Sửa ngay [ADR-0008](../../docs/adr/0008-foreground-only.md), không cần ADR mới: đổi mốc sang lúc nhận broadcast và lùi yêu cầu chạy job 2 giây; không đổi retry budget hay mở rộng thành dịch vụ phục hồi radio thường trực. [Báo cáo nghiệm thu](../../docs/wifi-boot-verification.md) tách bằng chứng lỗi cũ khỏi kết quả bản sửa. **Bản release đã cài trên HU PASS 2/2 lần replay broadcast ở uptime dài**, log xác nhận Coon bật radio trước recovery. Cold boot và tắt/mở xe vật lý chưa chạy.

## Đảo quyết định so với prototype

Quyết định prototype-only của `.scratch/steering-wheel/spec.md` ("Chỉ prototype UI; không Android, không kết nối phần cứng, không lưu bền") bị đảo bởi spec này: phần vô lăng triển khai native trong Settings, đọc trạng thái vá thật và lưu mapping bền. Chi tiết đảo được ghi lại cuối `.scratch/steering-wheel/spec.md`.

## Điều kiện nghiệm thu

- `./gradlew check` xanh; cài platform-signed trên HU/emulator `coon-ihu689g`.
- Flip night↔day khi modal Settings đang mở: modal đúng palette mới, state không mất (theme-refresh spec).
- Đổi phím vô lăng → kill app → mở lại: mapping giữ nguyên; khôi phục mặc định trả về bộ mặc định factory.
- Wi-Fi sau boot: **bản release hiện tại PASS 2/2 replay trên HU; các gate vật lý còn pending**, theo [checklist](../../docs/wifi-boot-verification.md). Cần kiểm tra opt-in bật với auto-start tắt trên cold boot và suspend/resume có broadcast phát lại; kiểm tra opt-out, hết hạn, stop/cancel và không có trigger từ Activity/`SCREEN_ON`. Tắt “Wi-Fi sau boot” → reboot/resume: Coon không tự bật radio; không gán thao tác của vendor hoặc người dùng cho Coon.

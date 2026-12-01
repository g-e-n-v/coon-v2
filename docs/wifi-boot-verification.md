# Nghiệm thu Wi-Fi sau boot trên IHU689G

Ngày: 2026-11-15. Báo cáo gồm hai artifact riêng. Các mục lịch sử bên dưới thuộc bản boot-only đã cài và replay trên HU; không phải nghiệm thu bản phục hồi theo phiên mới.

## Bản phục hồi theo phiên, chưa nghiệm thu HU

### Bằng chứng bổ sung

- Log HU lúc 19:25:50 ghi Coon bật Wi-Fi, sau đó radio kết nối; lúc 19:30:55 `com.android.car` tắt radio. Lần `LowPowerStopIPO` lúc 19:35:44 không có job Coon mới trong lịch sử thu được; người dùng bật lại bằng Panel gốc lúc 19:37:17. Không kết luận mọi wake đều gửi boot broadcast, cũng chưa xác minh broadcast IPO cụ thể của vòng 19:35.
- APK đang cài khi điều tra có SHA-256 `130fb30da67be87918b0972575e091ea6fd01a63ec6538cde9565a46b0b307ad`, `wifi_boot_enabled=true`; không phải cài nhầm bản hoặc thiếu quyền.
- Firmware `IpoManagerService.sendBroadcastAndWait` trong `services.jar` phát `ACTION_BOOT_HU` / `ACTION_SHUTDOWN_HU` với `0x50000000`: `REGISTERED_ONLY | FOREGROUND`. Dump broadcast thật có `0x50000010`. Hai action được bảo vệ trong `framework-res.apk`. Manifest receiver không nhận được tín hiệu IPO thật và không thể dùng chúng đánh thức process chết.
- Nguồn đối chiếu: `/tmp/coon-hu-ui-diagnosis/services.jar`; `../coolray-lab/extracts/apks/framework-res.apk`; `../coolray-lab/dumps/10-98-197-218-5555-20261024-101137/dumpsys-activity.txt`. Nhánh foreground `lowPowerHuBoot(flag=1)` còn replay boot broadcasts; chưa có epoch IPO bền vững được xác minh.

### Contract triển khai

- Manifest giữ `BOOT_COMPLETED`; Application đăng ký thụ động cặp IPO protected broadcast theo process. Không `SCREEN_ON`, trigger mở Activity, giám sát Wi-Fi suốt ngày hoặc giữ app sống. IPO wake không tự mở Activity; tùy chọn tự mở Coon giữ đường BOOT riêng.
- Ledger atomic/fsync giữ kernel `boot_count`, mốc nhận tín hiệu monotonic, active/completed và số/thời điểm request qua process death. Chỉ cập nhật cache sau ghi thành công; lỗi ghi chặn radio. Lỗi schedule có thể được tín hiệu hợp lệ tiếp theo thử lại cùng identity, không cấp lại budget. Start trùng trong 5 phút giữ nguyên identity; shutdown hủy và cho phép phiên mới. Tín hiệu start thực nhận sau hạn cũ có thể mở lượt mới: đây là gộp hữu hạn, không phải exactly-once cho phiên vật lý.
- Job đợi tối thiểu 2 giây, tối đa 5 request, backoff 2 / 4,5 / 9 / 18 giây. Radio phải enabled qua các mẫu 500 ms trong 10 giây; Boolean chấp nhận SET không phải thành công. Request cuối có grace tối đa 15 giây, không vượt hạn 5 phút từ tín hiệu. Khoảng mất mẫu >1 giây phải xác nhận lại đủ 10 giây; không đợi Internet.
- Opt-out/shutdown/token hết hiệu lực chặn request tiếp. Authorization và invalidation dùng chung khóa worker, không thu hồi được Binder đã được cho phép trước invalidation. Job stop đánh dấu token bị chặn ngay trong bộ nhớ rồi ghi completed trên worker, tránh tín hiệu trùng đang xếp hàng mở lại lượt đã dừng; token cũ không hoàn tất thay phiên mới. Không reschedule tự động/periodic/FGS. Khi còn phục hồi có thể bật lại radio người dùng vừa tắt; sau khi hoàn tất không can thiệp thêm cho tới tín hiệu start được chấp nhận mới.

### Artifact mới và kiểm thử local

- `./gradlew check --no-daemon --max-workers=2 -Dorg.gradle.jvmargs='-Xmx2g -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8' --console=plain`: PASS, gồm ktlint, detekt, Android lint và 425 JVM tests, 0 failures/errors. Trong đó 95 tests `WifiBoot*` / `WifiRecovery*`.
- Regression bao phủ reset radio sau enabled thoáng qua, ổn định đủ 10 giây, mất mẫu/suspend, deadline ngay trước hiệu ứng, hủy/token thay thế, ghi lỗi không làm cache nhận state chưa bền, schedule rejected/exception, process chết giữa ghi và schedule, budget/backoff qua tái tạo, stop fence và completed không mở lại từ tín hiệu trùng. Android adapter/broadcast thực vẫn cần HU, JVM không chứng minh toàn bộ framework lifecycle.
- `sh scripts/build.sh release`: PASS, R8 bật và platform-signed. APK: `build/outputs/apk/platform/release/Coon.apk`, 1.865.032 byte (1,78 MiB), SHA-256 `6c7172972cb152496e9c43b684c620d361a6d75998f83f4d49f14be79520d259`.
- Release runtime graph chỉ Kotlin stdlib + annotations; kiểm tra `classes.dex` không có reference AndroidX, kotlinx.coroutines hoặc GMS. Không thêm dependency/permission. Artifact build từ working tree còn có thay đổi kết nối đang làm riêng; không khẳng định APK chỉ chứa diff Wi-Fi.
- Review độc lập đã chỉ ra race shutdown/effect, cache SharedPreferences sau commit lỗi, khoảng hở ghi/schedule và duplicate sau stop; đã sửa và thêm regression. Không commit hoặc cài bản mới lên HU trong lượt này.

### Gate HU còn chờ

ADB tới HU `192.168.1.62:5555` tiếp tục timeout sau nhiều lần thử có giới hạn 8 giây; lần kiểm tra cuối không có thiết bị online. Chưa cài bản theo phiên, chưa reboot hoặc bật/tắt xe để nghiệm thu. Không dùng kết quả 2/2 lịch sử phía dưới làm PASS cho artifact mới.

1. Cài APK platform-signed bằng `adb install -r -g`, xác minh hash và preference, giữ dữ liệu.
2. Capture `CoonSettings`, `WifiService`, IPO và jobscheduler trước/sau cold boot và foreground IPO wake thật; chứng minh action thật đến receiver và Coon bật sau reset vendor. Quan sát enabled đủ thời gian, không suy từ broadcast result.
3. Kiểm tra BOOT/IPO trùng không reset budget; process recreation không tạo trigger; job bị dừng/tái tạo không vượt 5 request; shutdown/opt-out chặn request tiếp; completed session không bật ngược radio tắt thủ công.
4. Kiểm tra process chết có BOOT fallback; ghi rõ process chết không BOOT là ngoài phạm vi hỗ trợ. Không tắt radio qua đường ADB Wi-Fi duy nhất nếu chưa có đường phục hồi độc lập.
5. Vòng nguồn thật, cold-start và lifecycle HU vẫn là gate phát hành, không thay bằng JVM tests, emulator hoặc broadcast replay.

## Lịch sử: bản boot-only đã nghiệm thu replay

Agent trực tiếp kiểm tra HU qua ADB, chạy Gradle, cài APK và replay broadcast; không reboot hoặc tắt/mở xe vật lý.

### Nguyên nhân bản boot-only

- HU có `/proc/uptime=147551` giây, `boot_count=76`, nhưng firmware phát lại `BOOT_COMPLETED` sau suspend/resume lúc 15:02:02 và 17:00:09. Broadcast không đồng nghĩa kernel vừa boot.
- `wifi_boot_enabled=true`; job Coon `1129271118` kết thúc trong 5–7 ms. Guard cũ kiểm tra uptime tuyệt đối không quá 300.000 ms nên bỏ qua mọi lần thử sau phút thứ 5 của kernel boot.
- `WifiService` ghi `com.android.car` yêu cầu tắt Wi-Fi lúc 15:02:03.090 và 17:00:10.116, khoảng 0,4 giây sau broadcast theo trace. Các yêu cầu bật sau đó thuộc Panel gốc, không phải Coon.

### Bản sửa boot-only

- Lưu mốc nhận broadcast bằng `elapsedRealtime` trong `JobInfo` extras `boot_received_elapsed_ms`. Cửa sổ 5 phút tính từ broadcast, không từ kernel boot hoặc lúc job được dispatch.
- Đặt minimum latency và override deadline cùng 2 giây để tránh đợt reset radio vendor đã quan sát. JobScheduler không bảo đảm dispatch chính xác sau 2 giây.
- Giữ tối đa 5 lần thử, backoff 2 / 4,5 / 9 / 18 giây, opt-in và guard stop/cancel/hết hạn. Không thêm trigger Activity/`SCREEN_ON`, reschedule, job periodic hoặc dịch vụ thường trực.
- [ADR-0008](adr/0008-foreground-only.md) điều chỉnh giả định cold boot. [Nghiên cứu trước đây](research/wifi-boot-retry-lifecycle.md) giữ làm lịch sử; cutoff uptime tuyệt đối và deadline 0 trong đó không còn là contract hiện tại.

### Vòng tái hiện trên HU của bản boot-only

Harness tạm chạy độc lập kết nối ADB, tắt radio, đợi disabled, replay broadcast rồi kiểm tra radio thực qua dòng đầu `dumpsys wifi`. Chỉ PASS khi Wi-Fi enabled liên tục 3 giây. Trap luôn bật Wi-Fi phục hồi sau khi ghi verdict để tránh mất kết nối lâu dài.

```sh
am broadcast --user 0 \
  -a android.intent.action.BOOT_COMPLETED \
  -n app.coon/.feature.settings.data.datasource.system.BootCompleteReceiver </dev/null
```

Redirect stdin tránh lỗi Binder khi `am` nhận socket FD từ harness. `Broadcast completed: result=0` chỉ xác nhận broadcast hoàn tất, không chứng minh Wi-Fi bật.

**Bản cũ: FAIL** với broadcast hợp lệ `result=0`; Wi-Fi vẫn disabled đến khi recovery bật lại. **Bản sửa: PASS 2/2 lần** với cùng kịch bản trên HU uptime dài.

| Lần | Shell tắt radio | `app.coon`, UID1000, bật radio | Trap recovery sau PASS |
|---|---|---|---|
| 1 | 17:50:31.012 | 17:50:35.803 | 17:50:43.492 |
| 2 | 17:51:27.368 | 17:51:32.229 | 17:51:40.073 |

Log `WifiService` xác nhận chính Coon bật radio trước recovery. Sau lần 2, uptime là 148701,87 giây. Cả hai verdict: `PASS: boot broadcast enabled Wi-Fi after long uptime`.

### Artifact và kiểm thử bản boot-only

- Release R8, platform-signed: `build/outputs/apk/platform/release/Coon.apk`, 1.852.744 byte (1,77 MiB).
- Version `0.1.0`, versionCode `1`; SHA-256: `130fb30da67be87918b0972575e091ea6fd01a63ec6538cde9565a46b0b307ad`.
- Cài bằng `adb install -r -g`, giữ dữ liệu; `pm compile -m speed -f app.coon` thành công.
- `./gradlew check` xanh. `WifiBoot*`: 25 tests, 0 failures. Regression đầu tiên đỏ trước sửa (`expected 1, actual 0` lần bật), xanh sau sửa; bao phủ broadcast ở uptime dài, dispatch muộn và retry hết hạn.
- Release runtime graph chỉ Kotlin stdlib + annotations; quét DEX không có AndroidX, coroutines hoặc GMS. Review độc lập không có blocking finding.
- Đã xóa harness local và các file tạm trên HU. Kết thúc: Wi-Fi enabled, Coon foreground; không thêm log debug.

### Giới hạn nghiệm thu bản boot-only

Replay kiểm chứng đường receiver → JobScheduler → bật radio trên HU thật, không thay thế một vòng nguồn xe vật lý. Cold boot, suspend/resume mới và thứ tự reset vendor trong vòng đó chưa kiểm tra; không khẳng định mọi lần thức dậy đều phát broadcast hoặc độ trễ 2 giây tránh được mọi race. Opt-out/stop/hết hạn có unit test, chưa nghiệm thu riêng trên HU. Không thay đổi hoặc mở rộng xử lý pending-job dedup trong bản sửa này.

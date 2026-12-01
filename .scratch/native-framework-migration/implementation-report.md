# Báo cáo triển khai framework native

Ngày kiểm tra: 2026-11-08. Trạng thái: source đã cutover, chưa nghiệm thu phát hành trên HU.

## Phạm vi

- Framework Activity/Views, AppContainer lazy và constructor DI, StateHolder/listener/event queue thuần Kotlin.
- Đã loại runtime Compose, AndroidX, Material3, Navigation Compose, Hilt, Coil, coroutines/Flow. Bốn destination stub vẫn trống; không nhập feature hoặc đặc quyền lab.
- Giữ application ID `app.coon`, minSdk/targetSdk 28, compileSdk 37 và cấu hình arm64. Không thêm permission, provider, service hoặc storage bền vững.
- Giữ nguồn theme framework hiện có. Flyme selected-mode vendor integration không thuộc thay đổi này.

## Baseline trước cutover

Source, dirty diff, APK và dependency graph được giữ tại `baseline/`. APK `baseline/coon-before-release.apk` có SHA-256 `11e8ca0a5198aaa85a09ffba580b3f1635c64c19375d0bd2b68dd9842bc067f0`.

`baseline/emulator-verified/` là baseline hành vi có 30/30 assertions pass trước khi tháo runtime cũ. `baseline/emulator/` là lần chạy harness chưa hoàn thiện (18 pass/12 fail), không phải kết quả nghiệm thu.

Các test theme cũ dùng vendor enum không khớp source UiModeManager framework. Đã replay lỗi và lưu tại `baseline/theme-replay/`, phân loại test-contract drift, giữ framework mapping AUTO=0/LIGHT=1/DARK=2 và kiểm thử từ chối enum vendor. Không lấy việc sửa kỳ vọng test làm bằng chứng fix firmware.

## Kiểm tra cục bộ

```sh
./gradlew check assembleDebug assembleRelease --console=plain
./gradlew dependencies --configuration releaseRuntimeClasspath --console=plain
python3 scripts/native-parity-test.py
```

- `./gradlew check assembleDebug assembleRelease --console=plain` đã xanh sau review. JUnit debug có 38 tests, 0 failures; project chỉ cung cấp task unit-test debug, không suy diễn đã chạy release unit tests. Harness Python: 5 tests parity và 3 tests benchmark đều pass.
- Runtime graph chỉ còn Kotlin stdlib 2.4.21 và JetBrains annotations 13.0.
- Release manifest không có debuggable=true; không có AndroidX initializer/provider hay permission mới.
- Kiểm tra DEX không tìm thấy descriptor AndroidX, dagger, Coil hoặc kotlinx.coroutines. APK không chứa native library (giữ ABI filter build, không phát sinh mã native).
- Artifact sau review UI/state/navigation: APK 343,673 byte, DEX 50,548 byte, 93 classes; SHA-256 `42f9ad174c7215dfe05a9f9474ed6bd052c68de778bf7689aeaf6d4cad07ea30`. Metadata nằm tại `after/release-artifact.json`; mọi sửa source tiếp phải build và ghi lại trước benchmark. Baseline APK 2,365,799 byte/DEX 1,801,856 byte; việc giảm kích thước không thay thế số đo cold start.
- Release chuẩn dùng chứng thư hiện có SHA-256 `6b8617cbf01a22e5541243eefa733848b1622e068da379bb631dc77e90cd623e`. Đã tạo `after/coon-native-hu-release.apk` ký lại bằng chứng thư tương thích baseline HU `ffd88db1c06ab1dbdbc345f9ac3ef48c06ed4d4d066c2daeb2d029c1a1bcb104`; SHA-256 APK đo `4ba4525a4f5dd7139b529038057e9dffeda65336dc9fb76a5b3e30d4cb225141`, manifest debuggable=false. Không đổi build optimization/package, không uninstall/xóa dữ liệu và không dùng platform key.

## Hồi quy emulator

Lệnh đã chạy trên API 28 arm64, 1920×1080:

```sh
adb -s emulator-5554 install -r build/outputs/apk/debug/coon-debug.apk
python3 scripts/native-parity.py --serial emulator-5554 \
  --output .scratch/native-framework-migration/after/emulator-final --emulator-themes
```

30/30 assertions pass: năm màu và exclusivity, rail/stub/Back giữ màu, force-stop về mặc định, cold/live deep link, unknown/malformed fallback và day/night. Log có UiTestAutomationBridge null-root retry; harness vẫn hoàn tất assertions.

**Đính chính provenance:** `after/emulator/` chứa ComposeView do capture cũ, không chứng minh native parity. Chỉ dùng `after/emulator-final/` và các capture native có kiểm tra provenance tiếp theo. Bộ 30 assertions ban đầu chưa chứng minh PID thật sự chết hoặc Activity recreation; các bằng chứng bổ sung được ghi riêng sau khi chạy.

Bằng chứng cuối: `after/emulator-accepted/results.json` có 31/31 PASS (30 hành vi + renderer native); `after/lifecycle-accepted/results.json` có 7/7 PASS khi so với `baseline/emulator-lifecycle-final/`. PID 16631 biến mất, process mới 16740 khôi phục màu Bạc; density change sinh framework am_relaunch trong cùng PID và giữ màu sau Activity recreation. Density được khôi phục. Cả 20 checkpoint external-link/Back khớp baseline, bao gồm repeated-live Home link rồi Back. Lỗi trước đó tại `after/lifecycle-reviewed/` đã được sửa bằng task normalization NEW_TASK/CLEAR_TASK; evidence lỗi được giữ lại, không ghi đè.

Visual review đã xác nhận và sửa rail icon 36 thay vì 40px, selected tile ngoài baseline, rounding cột toggle và tint theme. Artwork được đổi sang destination integer rounding theo BitmapPainter baseline. Capture `after/emulator-reviewed/` có trước sửa artwork (22:07–22:08, source sửa 22:08:20), nên không dùng nó để kết luận sửa không có hiệu lực. Đối chiếu pixel bộ `after/emulator-accepted/` (22:12–22:13) xác nhận toàn bộ artwork 664×340 giống từng pixel cả hai theme. Day còn 33 pixel khác (31 cạnh raster rail, 2 cạnh text), MAE 0.00008568/255, max 13; night còn 14,312 pixel khác (0.690201%), MAE 0.00680620/255, max 16. Trong đó 14,279 pixel vùng theme-tile/shadow `[555,455,792,646)` chỉ lệch tối đa 5 đơn vị màu, chưa thấy lệch geometry. Ngoài các vùng này đều pixel-identical. Ghi nhận residual raster/shadow thay vì tuyên bố pixel-perfect; HU visual gate vẫn chưa nghiệm thu.

Harness benchmark `scripts/native-parity-benchmark.py` chuẩn bị update A/B xen kẽ, tối thiểu 10 cặp, giữ dữ liệu, kiểm tra package/nondebuggable/chứng thư, loại first-post-install khỏi mẫu, ghi raw samples và medians. Harness unit tests chạy riêng bằng `python3 scripts/native-parity-benchmark-test.py`. Kiểm tra Home sau am start chỉ là sanity check, không chứng minh first meaningful frame/usability; HU trace/video và tương tác thật vẫn bắt buộc.

## Gate HU chưa thực hiện

`adb devices` hiện chỉ có emulator. `adb reconnect offline` và kết nối lại `10.171.213.218:5555` đã thử, lần gần nhất báo `Operation timed out`. Chưa có native measurement trên HU, không dùng số emulator thay thế.

Baseline lịch sử HU release: current median 616ms (7 mẫu), lab median 279ms (7 mẫu). Những số này không đáp ứng protocol mới ≥10 mẫu A/B xen kẽ và không chứng minh candidate native đạt ≤350ms.

Cần HU online qua ADB để thực hiện update A/B cùng package/chữ ký tương thích, ≥10 cold launches hợp lệ mỗi bản, ghi first-post-install riêng, kiểm chứng first meaningful UI, touch responsiveness/jank và visual day/night trên màn thật. Không phát hành hoặc đánh dấu migration accepted trước khi các gate này đạt.

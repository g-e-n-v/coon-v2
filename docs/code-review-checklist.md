# IHU689G — review checklist

Dùng để rà lại code vừa sửa trước khi commit, với mọi feature chạy trên head unit IHU689G (Coolray 2026, Flyme Auto, Android 9). Thông số thiết bị đầy đủ: [IHU689G.md](./IHU689G.md).

## 1. Nền tảng & đóng gói

- [ ] **[P0]** `minSdk 28`, `targetSdk 28`, chỉ `arm64-v8a` — platform là Android 9 (API 28), zygote 64/32.
- [ ] **[P0]** APK release build thành công và chạy được với R8 bật (`minifyEnabled true`) — không chỉ test debug.
- [ ] **[P0]** Diff không thêm dependency Google (FCM, Firebase, Play Services, Google Maps); grep build output không thấy `com.google.android.gms` — unit không có GMS.
- [ ] Code không gọi `su`, không ghi `/system`, không phụ thuộc SELinux permissive — firmware thị trường có thể là user-keys.
- [ ] Mọi endpoint `http://` có entry trong `network_security_config` — Android 9 chặn cleartext mặc định khi targetSdk 28.
- [ ] Keystore riêng cho release; secret không nằm trong repo hay manifest.

## 2. Main thread & render

- [ ] **[P0]** Diff không có I/O, DB, parse JSON lớn, decode bitmap trên main thread — input dispatch ANR 5 s.
- [ ] Màn hình vừa sửa đạt 60 Hz: `dumpsys gfxinfo` jank < 1% — GPU Mali bị launcher 3D Unity của Flyme chia sẻ, frame budget ~16,6 ms.
- [ ] Ảnh decode theo đúng kích thước view (Coil/Glide với size tường minh) — một bitmap 1080p ARGB_8888 ≈ 8 MB.

## 3. Bộ nhớ & process death

- [ ] **[P0]** State UI khôi phục được sau process death qua `SavedStateHandle`/DataStore — hệ thống ăn gần hết 6 GB RAM, LMK kill app bất kỳ lúc nào.
- [ ] `adb shell am kill <pkg>` → mở lại → app trở về đúng chỗ cũ.
- [ ] `dumpsys meminfo` không tăng dần qua các vòng dùng lặp lại (không leak).
- [ ] `largeHeap` chỉ bật khi thật sự cần heap > 384 MB, có lý do ghi tại nơi khai báo.

## 4. Vòng đời nguồn xe

- [ ] **[P0]** State quan trọng được ghi ngay khi thay đổi, không đợi `onPause`/`onDestroy` — xe có thể cắt điện tức thời (SHUTDOWN_IMMEDIATELY), không callback nào đến được app.
- [ ] **[P0]** Ghi file quan trọng theo kiểu atomic: ghi temp → `fsync` → rename — mất điện giữa chừng không được hỏng dữ liệu.
- [ ] Resume đúng cả 2 kịch bản: suspend-resume (process sống nhưng đồng hồ/token/data cũ — cần re-sync) và cold boot (như first launch).
- [ ] Mất mạng được coi là tạm thời: retry với backoff, queue request offline — Wi-Fi/BT do `com.android.car` tắt khi xe nghỉ và chỉ bật lại sau ~4–5 s.
- [ ] Không giữ `WifiLock`, không tự điều khiển radio theo nguồn xe.
- [ ] Việc nền chạy qua JobScheduler/WorkManager với constraint — không foreground service chạy vô hạn, không job không giới hạn.

## 5. UI màn hình xe (1920×1080 @ 160 dpi, landscape cố định)

- [ ] Ảnh full-screen đặt `drawable-nodpi` ở đúng 1920×1080 px, icon dùng vector — ở đây 1 dp = 1 px nên asset phone sẽ bị scale sai.
- [ ] Mọi activity khoá `landscape` — màn không tự xoay.
- [ ] Có theme sáng + tối và chuyển được — xe đảo theme theo đèn headlights.
- [ ] Touch target ≥ 64 dp, cách nhau và cách viền ≥ 24 dp, font ≥ 24 sp — ngưỡng đọc/chạm khi đang lái.
- [ ] Phím cứng xử lý đúng `KeyEvent` (Back, Vol±, Play, Home/Menu/AppSelect qua MCU).
- [ ] Feature có nhập liệu hoặc video tự khóa khi xe đang chạy — qua `CarUxRestrictionsManager` nếu unit expose, hoặc tự đọc tốc độ.
- [ ] Giờ/ngày format từ chính app — locale hệ thống mặc định `zh-CN`, timezone `Asia/Shanghai`; đồng hồ do xe/GPS nuôi, có thể lệch.

## 6. Audio

- [ ] **[P0]** `requestAudioFocus` trước khi phát, nhả khi dừng, phản ứng đúng từng loại loss — app cạnh tranh với mediacenter, BT A2DP sink và voice assistant của xe.
- [ ] Nhận transient loss thì duck/giảm âm, không phát đè — stream `navi`/`tts`/`radar` của xe luôn thắng mọi app.
- [ ] Không autoplay khi app start hay resume — user phải chủ động bấm phát.
- [ ] Có `MediaSession` đầy đủ (play/pause/metadata) — mediacenter và điều khiển vô lăng thao tác qua nó.

## 7. Mạng & dữ liệu

- [ ] Màn hình chính dùng được khi không mạng — Wi-Fi chỉ có khi xe bật và có hotspot phone.
- [ ] Vị trí lấy qua `LocationManager` (`GPS_PROVIDER`) — không có FusedLocationProviderClient của GMS; xử lý no-fix trong nhà.
- [ ] WebView chỉ dùng tối thiểu và đã test trên WebView Android 9 (bản cũ) — nội dung web không làm UI chính.

## 8. Dữ liệu xe — chỉ khi diff đụng tới

- [ ] Mọi lời gọi `Car.createCar`/CarManager có guard: fail/null → app vẫn dùng được, không crash.
- [ ] Permission `android.car.permission.*` khai báo đầy đủ; bị từ chối thì UI degrade nhẹ nhàng.
- [ ] Không mở Camera2 cho camera xe — camera chạy stack EVS riêng, thuộc `com.ecarx.parking`.

## 9. Lưu trữ

- [ ] Dữ liệu app trong internal storage; cache có giới hạn — sdcardfs chỉ reserve 600 MB, `/data` dùng chung 30,9 GB.
- [ ] Ghi nền gộp batch + log rotation, không ghi mỗi giây; SQLite bật WAL nếu ghi dày — bảo vệ tuổi thọ eMMC của xe.

## 10. Đo trên xe thật

```bash
adb connect <ip>:5555
adb install -r app-release.apk
adb shell pm compile -m speed -f <pkg>          # JIT tắt trên unit — bắt buộc sau khi cài mới
adb shell am start -W -n <pkg>/.MainActivity   # cold start: mục tiêu < 2 s, ngưỡng ≤ 10 s
adb shell dumpsys gfxinfo <pkg> framestats     # jank < 1% ở màn hình vừa sửa
adb shell dumpsys meminfo <pkg>                # heap ổn định, không leak
adb shell am kill <pkg>                        # process death → mở lại đúng chỗ
# Suspend test: tắt xe, chờ 60 s, mở lại → app phục hồi đúng trạng thái
# Torture: tắt/bật xe 20 lần liên tục; cắt ACC giữa lúc app đang ghi file
# Đua tài nguyên: mở HVAC + Settings + Media center cùng app → không bị kill hoặc kill vẫn restore
```

## 11. Chốt

Commit đi tiếp khi đủ cả 3:

1. Mọi mục **[P0]** đều đạt, hoặc không đạt nhưng có lí do.
2. Mỗi lệnh ở mục 10 liên quan đến diff đã chạy ít nhất 1 lần trên xe thật.
3. Không còn mục nào "để sau".

## Nguồn chính

Thiết bị: `IHU689G.md` (repo). Quy tắc: [Android 9 behavior changes](https://developer.android.com/about/versions/pie/android-9.0-changes-all) · [AOSP Automotive power](https://source.android.com/docs/automotive/power/power) · [UX restrictions](https://source.android.com/docs/automotive/driver_distraction/consume) · [Car app quality](https://developer.android.com/docs/quality-guidelines/car-app-quality) · [Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles).

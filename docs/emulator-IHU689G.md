# Emulator IHU689G (Mac Apple Silicon)

Emulator chạy **firmware thật** của head unit — Android 9 / Flyme Auto dump từ xe — dưới QEMU + HVF. Repo emulator là repo anh em của coon, mặc định `~/code/IHU689G-emulator` (override bằng `COON_EMULATOR_HOME`); coon chỉ giữ script tích hợp `scripts/run.sh`. Đây là môi trường test khi không có HU thật. Đối chiếu: [IHU689G.md](IHU689G.md), [ADR-0001](adr/0001-pin-build-to-ihu689g.md).

Vì là firmware thật nên màn 1920×1080 @ 160 dpi, CarService + property Flyme, `sharedUserId` UID 1000 và phân quyền hệ thống hoạt động như trên xe; locale/timezone mặc định của firmware là `zh-CN` / `Asia/Shanghai` nhưng disk guest lưu bền nên có thể đã bị đổi từ lần chạy trước (Coon tự format thời gian/ngày trong app, không phụ thuộc locale hệ thống). Khác HU thật: không audio thật, camera/EVS, Widevine/OMX đầy đủ, MCU, phím vô lăng; GPU là SwiftShader thay Mali; adb guest đã root, không mật khẩu.

## Khởi động / dừng

Chạy từ repo emulator:

```sh
cd ~/code/IHU689G-emulator
./run.sh                # boot + VNC 127.0.0.1:5901 (mật khẩu ihuemu) + adb; mở cửa sổ VNC
./run.sh --no-open      # không mở cửa sổ VNC
./run.sh --cocoa        # cửa sổ QEMU thay VNC
./run.sh --stop         # tắt an toàn (sync guest trước)
./run.sh --status       # trạng thái guest
./run.sh --sync-time    # đặt đồng hồ guest theo host
```

- Boot ~60–120 s; `run.sh` tự chờ `sys.boot_completed`, bơm baseline xe đỗ qua VHAL (số P, ban ngày, pin 80%) và bật timesync sau khi host ngủ.
- adb: `adb connect 127.0.0.1:5555` (root, không mật khẩu).
- Click/kéo trong cửa sổ VNC/QEMU chính là màn cảm ứng xe.
- Disk guest là raw (`work/qemu/ihu.img`): app/data cài vào giữ nguyên qua reboot; dựng lại từ đầu chỉ khi chủ động chạy lại pipeline. Chỉ chạy 1 guest tại một thời điểm.
- Dialog "Cấu hình chức năng xe không bình thường" lúc mở là hành vi đúng khi chưa có cấu hình xe; bấm OK để dùng.

## Giả lập trạng thái xe (VHAL)

```sh
python3 tools/qemu/vhalctl.py park               # baseline xe đỗ (chạy tự động khi boot)
python3 tools/qemu/vhalctl.py setf 0x11600207 50 # tốc độ 50 km/h
python3 tools/qemu/vhalctl.py set 0x2140800f 4   # số: 1=P 2=R 3=N 4=D
python3 tools/qemu/vhalctl.py get|all            # đọc trạng thái
```

Debug không cần adb: `tools/qemu/shell.sh "<lệnh>"` — root shell qua virtconsole. Logcat live ở `/tmp/ihu-logcat-live.log`, kernel/init ở `/tmp/ihu-run-serial.log`.

## Cài và chạy Coon

Một lệnh từ repo coon — build release, ký platform, cài, mở app; tự boot emulator nếu chưa online (`COON_BOOT_TIMEOUT` giới hạn thời gian chờ boot, mặc định 300 s):

```sh
sh scripts/run.sh
```

Từng bước:

```sh
sh scripts/build.sh release
adb connect 127.0.0.1:5555
adb -s 127.0.0.1:5555 install -r -g build/outputs/apk/platform/release/Coon.apk
adb -s 127.0.0.1:5555 shell am start -n app.coon/.MainActivity
```

APK ký bằng platform key khớp firmware thật nên `install -r -g` như trên xe. APK luôn dùng datasource thật của HU, không có nhánh nhận diện emulator để thay nguồn dữ liệu hay bỏ qua lifecycle.

## Xác minh sau boot

```sh
adb -s 127.0.0.1:5555 shell getprop ro.build.version.sdk   # 28
adb -s 127.0.0.1:5555 shell getprop ro.product.cpu.abi     # arm64-v8a
adb -s 127.0.0.1:5555 shell wm size                        # 1920x1080
adb -s 127.0.0.1:5555 shell wm density                     # 160
adb -s 127.0.0.1:5555 shell getprop persist.sys.locale     # mặc định firmware: zh-CN
adb -s 127.0.0.1:5555 shell getprop persist.sys.timezone   # mặc định firmware: Asia/Shanghai
```

Locale/timezone lấy giá trị hiện tại trên disk guest (có thể khác mặc định firmware nếu từng đổi qua Cài đặt). Nghiệm thu visual và lifecycle: mở cửa sổ VNC/QEMU, thao tác touch/Back như màn xe; app cài vào disk guest nên tồn tại qua reboot, `am kill` + `am start -W` để đo lại cold start cục bộ (không dùng làm gate phát hành).

## Giới hạn — vẫn phải thử trên xe thật

Thiếu thật: audio bus, camera/EVS, Widevine/DRM, OMX đầy đủ, BT và MCU thật, phím vô lăng, chính sách Wi-Fi/BT theo nguồn ACC, GPU Mali, cảm biến và nguồn điện xe. Kết luận hiệu năng (JIT off, heap 384 MB, cold start ≤350 ms, jank), power-cycle và sideload **vẫn phải nghiệm thu trên IHU689G** theo [checklist trên xe](code-review-checklist.md#10-do-tren-xe-that); emulator không thay thế gate phát hành.

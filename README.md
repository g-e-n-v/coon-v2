# Coon

App đồng hành cài trên head unit của Geely Coolray 2026.

Coon chạy trên một thiết bị duy nhất: head unit IHU689G (Android 9, API 28, `arm64-v8a`, màn 1920×1080 landscape, Flyme Auto). Stack là framework Android native thuần — Activity + XML Views, không AndroidX, không Compose. Chi tiết nền tảng ở [`docs/IHU689G.md`](docs/IHU689G.md), kiến trúc ở [`docs/architecture.md`](docs/architecture.md).

Các feature hiện có: Home (trạng thái xe, chế độ lái, kết nối WiFi/Bluetooth, giao diện theo theme hệ thống), Apps, Hub, Vehicle Info, Settings.

## Yêu cầu

- JDK 17, Android SDK (Command-line Tools, Platform-Tools).
- HU thật: đã sideload qua ADB.
- Emulator (khi không có HU thật): Mac Apple Silicon + repo `~/code/IHU689G-emulator` (QEMU chạy firmware thật của head unit).

## Build và cài lên HU

APK cài lên xe phải ký bằng platform key khớp firmware, vì Coon dùng shared UID `android.uid.system` ([ADR-0021](docs/adr/0021-platform-system-uid.md)). Giữ package `app.coon`, không thay bằng `vn.coon.app`.

```sh
sh scripts/build.sh release
adb -s "$ANDROID_SERIAL" install -r build/outputs/apk/platform/release/Coon.apk
adb -s "$ANDROID_SERIAL" shell am start -n app.coon/.MainActivity
```

`scripts/build.sh [release|debug]` chạy Gradle rồi gọi `scripts/sign.sh`. Output Gradle để unsigned như lab (không dùng keystore cá nhân `COON_STORE_*`); script ký dùng `ANDROID_HOME` hoặc `ANDROID_SDK_ROOT`, zipalign rồi ký v2 bằng apksigner và kiểm tra fingerprint chứng thư. Thư mục key lấy từ `COON_PLATFORM_KEYS_DIR` (mặc định `../coolray-lab/projects/usb-upgrade/keys` tính từ repo), cần chứa `platform.pk8` và `aosp_platform.x509.pem`; không chép private key vào repo.

Lưu ý cài đặt:

- Lệnh cài ở trên chỉ dành cho cài mới hoặc cập nhật bản đã có cùng shared UID/chữ ký. Bản cũ dùng UID riêng và chữ ký cá nhân cần sao lưu rồi gỡ/cài lại sau khi chủ xe xác nhận; script không tự gỡ app hoặc xóa dữ liệu.
- Không dùng trực tiếp `installRelease`/`installDebug` và không cài APK unsigned, vì output Gradle chưa ký platform.
- Quy trình xác minh sau cài trên HU thật: [`docs/platform-install-verification.md`](docs/platform-install-verification.md).

## Chạy trên emulator

Khi không có HU thật, dùng emulator QEMU tại `~/code/IHU689G-emulator`: chạy **firmware thật** của head unit (Android 9, Flyme Auto, 1920×1080 @ 160 dpi, locale `zh-CN`) nên CarService, property Flyme và phân quyền hệ thống giống xe. Chi tiết ở [`docs/emulator-IHU689G.md`](docs/emulator-IHU689G.md).

```sh
cd ~/code/IHU689G-emulator
./run.sh         # boot + VNC 127.0.0.1:5901 (mật khẩu ihuemu) + adb 127.0.0.1:5555
./run.sh --stop  # tắt an toàn
```

Build, ký, cài và mở app trong một lệnh (tự khởi động emulator nếu chưa online):

```sh
sh scripts/run.sh
```

APK chỉ dùng datasource thật của HU, không có nhánh preview riêng cho emulator. Firmware emulator thiếu phần cứng xe thật (audio, camera/EVS, MCU, phím vô lăng, GPU Mali); hiệu năng, cold start và jank vẫn phải nghiệm thu trên HU thật. Dùng `prototype/` để thử ý tưởng giao diện.

## Kiểm thử

```sh
./gradlew check
```

`check` gồm ktlint, detekt, lint và unit test JUnit4 (JVM thuần với fake thủ công), là cổng chất lượng bắt buộc theo [ADR-0010](docs/adr/0010-gradle-check-quality-gate.md). Hiệu năng, bộ nhớ, cold start và jank phải nghiệm thu trên HU thật, không suy ra từ build hay emulator.

## Cấu trúc repo

```
src/main/java/app/coon/   một module :app, package-by-feature (ADR-0003)
├── app/                  AppContainer, navigation shell, CoonRail
├── core/                 designsystem, navigation, data — dùng chung ≥2 feature
└── feature/              home, apps, hub, settings, vehicleinfo
prototype/                prototype thiết kế bỏ đi (TSX), không build vào APK
scripts/                  build.sh, sign.sh, run.sh
docs/                     architecture.md, ADR, IHU689G, emulator, checklist
```

Quy tắc code mới (đặt ở đâu, một feature gồm những file nào) nằm ở [`docs/architecture.md`](docs/architecture.md); thuật ngữ thống nhất nằm ở [`GLOSSARY.md`](GLOSSARY.md); lý do các quyết định lớn nằm ở [`docs/adr/`](docs/adr/). Khi tài liệu khác mâu thuẫn, ADR thắng.

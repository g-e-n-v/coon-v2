# IHU689G — thông số nền tảng

Tài liệu tham khảo để phát triển phần mềm trên Head Unit của Geely Coolray 2026.

## 1. Nhận dạng & firmware

| Mục                    | Giá trị                                                                                                              |
| ---------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Model / device / board | `IHU689G`                                                                                                            |
| Brand / manufacturer   | `GEELY` / `250060`                                                                                                   |
| Build fingerprint      | `GEELY/full_IHU689G/IHU689G:9/PQ2A.190405.003/20:user/test-keys`                                                     |
| OS                     | Android 9 (API 28), incremental `20`, `build.type=user`, test-keys                                                   |
| Firmware               | `SW0A5LV0126H102000000` — build 03/02/2026, security patch `2021-09-05`                                              |
| MCU                    | `IHU689G0126AAU`                                                                                                     |
| ECU HW                 | `HW0SX110606A0002` (họ SX11), HW ver 2.1                                                                             |
| Nền tảng               | `ECARX_E02_C2_V1.0`, base build `noah`, MTK `alps-mp-p0.mp13-V1.184_ecarx.p0mp13.spm8666p1.64_TMP1` (chip_ver `S01`) |
| UI xe                  | Flyme Auto (`ro.build.flyme_auto=true`, `characteristics=carcorder`)                                                 |
| Treble                 | enabled, VNDK 28, first_api_level 26, zygote `zygote64_32`                                                           |
| Locale gốc             | zh-CN, timezone Asia/Shanghai                                                                                        |

## 2. Phần cứng

- **SoC**: MTK ECARXP (E02-class, hardware `xecarx`) — 8 nhân AArch64: 4× Cortex-A53 + 4× Cortex-A73; connsys chip id `0x6771`.
- **GPU**: GLES 3.2, Vulkan 1.0, Mali driver trong kernel.
- **RAM**: ~6 GB + zram swap 1 GiB. **Lưu trữ**: eMMC 58.2 GiB, 51 partition.
- **ABI**: arm64-v8a (+ armeabi-v7a).
- **Kernel**: Linux 4.4.146+ SMP PREEMPT (build 26/11/2025). Cmdline đáng chú ý: `verifiedbootstate=green`, `veritymode=enforcing`, `selinux=permissive`, `flash.locked=1`, `console=ttyS0,921600n1`, `maxcpus=8`, `has_battery_removed=1` (nuôi nguồn trực tiếp từ xe).
- **Runtime cho apps**: Dalvik heap 512m / growth limit 384m, JIT off, dex2oat speed-profile, sdcardfs reserved 600 MB.

## 3. Bảo mật (đặc tính build)

- `ro.secure=0`, `ro.debuggable=1` → adbd chạy root, ADB TCP port 5555.
- SELinux **Permissive** → đăng ký service riêng thuận tiện.
- `/system` mount ext4 ro thuần → sửa trực tiếp qua remount khả thi.
- `ro.crypto.state=unencrypted` → thao tác `/data` thuận tiện.

## 4. Partition map (cơ sở cho OTA)

| Partition  | Kích thước | Mount / ghi chú               |
| ---------- | ---------- | ----------------------------- |
| boot       | 32 MiB     |                               |
| recovery   | 32 MiB     |                               |
| lk, lk2    | 1 MiB      | bootloader A/B                |
| dtbo       | 8 MiB      |                               |
| vendor     | 1.84 GiB   | `/vendor` ro                  |
| system     | 6 GiB      | `/system` ro                  |
| cache      | 432 MiB    | `/cache`                      |
| **update** | **10 GiB** | `/update` rw — sân đỗ gói OTA |
| log        | 3 GiB      | `/log`                        |
| ivres      | 1 GiB      | `/mnt/ivres` — tài nguyên IVI |
| persist    | 53 MiB     | `/mnt/vendor/persist`         |
| userdata   | 30.9 GiB   | `/data`                       |

Còn lại là partition MTK/AUT: protect1–5 (protect3/4/5 = 1/1/2 GiB), nvram 64 MiB,
nvdata 64 MiB, nvcfg 32 MiB, md1img 100 MiB, hostos 128 MiB, tee1/2, gz1/2,
scp1/2, cam_vpu1–3, logo, seccfg, proinfo, frp, otp, flashinfo…

Mount chính đều ext4; `/system`, `/vendor` ro; `/data/media` qua sdcardfs.

## 5. Màn hình & input

- Display built-in **1920×1080 @ 60 Hz**, density 160, FLAG_SECURE + protected buffers; landscape cố định (`mSupportAutoRotation=false`).
- Độ sáng: range 10–255.
- Cảm ứng Himax (`himax-touchscreen`): 10 điểm, vùng 0–1919×0–1079, phím Home/Menu/Back/AppSelect.
- `ecarx-keypad`: ma trận phím vật lý xe nối qua MCU.
- `ACCDET`: jack audio detect headphone/mic/line-out, nút Vol±/Play/VoiceCommand.
- `gsensor-kpd` (phím qua gia tốc kế), `sensor_wakeup`.

## 6. Audio

- HAL `vendor.audio-hal-4.0` + `vendor.audiocontrol-hal-1.1` (tuning tool V2.2).
- Stream dạng **bus**, index max 39: voice_call / system / ring / music / alarm / notification / tts / navi / radar / ktv / ecall / virtual.
- Âm khóa xe: `/vendor/etc/carlock/yuedongyinghe.wav`.

## 7. Wireless

- **Wi-Fi**: CONSYS_ECARXP gen3 (driver MTK wmt); STA `wlan0`, P2P `p2p0`, tethering `ap0`, AP phụ `wlan1` (hostapd có vendor elements CarPlay); country code mặc định `cn`. `com.android.car` tắt Wi-Fi khi xe nghỉ và bật lại ~4–5 s sau khi có nguồn — app đừng giành quyền điều khiển Wi-Fi theo nguồn xe.
- **Bluetooth**: stack GOCSdk; vai trò sink/client — A2DP Sink, HFP HeadsetClient, AVRCP Controller, PBAP Client; tối đa 1 audio device; GATT server UUID `ad99c371-fc2b-48a6-be71-e164e3015acb`. Bật/tắt theo chu kỳ nguồn xe do `com.android.car` điều phối, tự khôi phục.
- **GNSS**: MTK GPS (chip `0x6771`), `gnss_service` + `mnld` + `lbs_hidl_service`, A-GPS bật. Stack vị trí: YGPS, LocationEM2, LPPeService, MtkNlp, FusedLocation, GeelyAutoLocationService.
- **Sensors**: accelerometer + uncalibrated gyro active (consumer SX11SensorManager); features khai báo: compass, barometer, light, proximity, gyroscope, step counter, hifi_sensors.

## 8. USB

- 1 cổng **dual-role USB 2.0** (`dual-role-usb20`, host ↔ device) + controller xHCI USB3 `11200000.usb3_xhci`.
- Hub hạ nguồn Microchip USB24915C (6 cổng) + USB2 hub `0424:49a0`.
- Chế độ device: VID/PID `0x0E8D`/`0x201C` (MediaTek), functionfs adb, MTP.

## 9. Camera & ADAS

- Camera xe chạy stack **EVS riêng**: `vendor.evs-hal`, `evsapp`, `evsengine`.
- **AVM**: ArcSoftAVM, `persist.camera.type=2`, `ro.ecarx.os_avm_qb_supported=1`, app OneOSAvmApp → `com.ecarx.parking`.
- **Radar**: `persist.radar.type=2`, `radar.warning.switch=1`.

## 10. Tích hợp xe (MCU / VHAL)

- VHAL `android.hardware.automotive.vehicle@2.0`; CarPropertyService expose hàng chục property custom ECARX (id 5578837xx…).
- `com.android.car.bicv.BDPowerManagerService` nhận property event nguồn xe → điều phối Wi-Fi/BT.
- MCU update qua `hal_mcuupdate_service`.
- Cấu hình xe dạng mask hex: `persist.sys.vehi.config`, `persist.sys.network.config`, `sys.ecarx.f101/f110_config`, `powermode=2`, `custom.KEY_CODE=1`.
- CarPlay/Android Auto bridge: `com.njda.*` (carplay/aauto/adapter), `sys.dadao.*` 1.4.8, services `CarplayMdnsd` / `CarplayMonitor` / `AAutoMonitor`.

## 11. Phần mềm nền

| Nhóm                   | Gói chính                                                                                                                                                                                                                                                                                                                                 |
| ---------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Shell Flyme Auto       | `com.flyme.auto`, `flyme_auto_coreservice`                                                                                                                                                                                                                                                                                                |
| UI                     | `com.flyme.auto.launcher`, SystemUI + `systemuiplugin`, CarNavigationBar                                                                                                                                                                                                                                                                  |
| Cài đặt                | `com.flyme.auto.settings` (105 MB), `connectivitysettings`                                                                                                                                                                                                                                                                                |
| HVAC                   | `com.flyme.auto.hvac` (124 MB)                                                                                                                                                                                                                                                                                                            |
| Media                  | `ecarx.xsf.mediacenter`, `localmusic.{usb,radio,bluetooth}`, `mediacontrol`, `gallery`                                                                                                                                                                                                                                                    |
| Đàm thoại              | `com.android.dialer` (GeelyAutoDialer), Telecom                                                                                                                                                                                                                                                                                           |
| CarPlay / Android Auto | `com.njda.carplay`, `com.njda.aauto`, `com.njda.adapter` (ConnAdaptor)                                                                                                                                                                                                                                                                    |
| Huawei                 | HiSight, HiViewLite, HwDMSDPDevice, HwNearbyCar                                                                                                                                                                                                                                                                                           |
| OTA                    | `com.chinatsp.update`, `com.android.car.systemupdater`, `fota_service`                                                                                                                                                                                                                                                                    |
| Kiểu / test            | `com.jsbd.autotest` (169 MB), `com.mediatek.engineermode`, MTKLogger, `ecarx.debugtools`, `com.geely.controlcenter`, `com.geely.lifecontrol`, `com.flyme.auto.customize`, `com.flyme.auto.keyserver`, `wirelesscharging`, `ecarx.automotive.openapi`, `com.ecarx.sdk.openapi`, `com.ecarx.eas.carservice`, `com.ecarx.deviceinfo.service` |
| Khác                   | Stagelight (23 MB), WebView `com.android.webview` (132 MB)                                                                                                                                                                                                                                                                                |

**IME mặc định**: `/system/priv-app/SogouInput/SogouInput.apk` = `com.iqqijni.car.keyboard` (bàn phím car).

**Config đáng nhớ**:

- `NET_CONFIG=PROD`, `FLYME_NET_CONFIG=PROD`.
- `persist.sys.disable_rescue=1`, `keyguard.no_require_sim=true`, `sys.ipo.disable=1` (IPO tắt).
- `install_non_market_apps=1` — cài được APK ngoài store.
- Accessibility services hệ thống dùng chung: `com.ecarx.sdk.openapi/.service.GlobalAccessibilityService`, `ecarx.xsf.mediacenter/.media.MediaWindowStateService`, `com.ecarx.parking/.MyAccessibilityService`.

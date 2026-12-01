# HU ↔ Mac M4: ADB over USB bằng cáp có khả thi không

Khảo sát ngày 2026-11-17. Câu hỏi: MacBook M4 (chỉ có cổng USB-C) nối ADB với IHU689G (Android 9) bằng **cáp USB** được không, khi đầu vào của HU là cổng USB-A dual-role. HU lần này **không nối được qua ADB Wi-Fi** (`adb connect 10.134.10.218:5555` → `Operation timed out`), nên toàn bộ trạng thái live của HU là **chưa kiểm chứng trực tiếp**; báo cáo phân tầng bằng chứng và cho lệnh tái kiểm tra. Tiền đề hạ tầng lấy từ [IHU689G].

Ký hiệu bằng chứng: **[R]** đã xác minh trong repo/firmware · **[W]** nguồn sơ cấp web (AOSP pie-release, kernel, Apple) · **[M]** đo trực tiếp trên Mac lần này · **[T]** suy luận, phải thử trên xe thật.

## 1. Kết luận

- **Có — với điều kiện role của cổng HU chuyển sang device-mode.** Cơ chế phía device chắc chắn tồn tại: firmware HU có gadget device-mode VID/PID `0x0E8D`/`0x201C` (MediaTek) với functionfs adb + MTP [R1]; Android 9 khởi adbd qua configfs/functionfs khi `sys.usb.config` chứa `adb` [W1]. Phần duy nhất không chứng minh được là **ai quyết role** (kernel VBUS-sensing hay MCU/firmware) — vì HU không nối được lần này [T1].
- **Cáp: USB-C ↔ USB-A có dây data** (đầu C vào Mac, đầu A vào HU), USB 2.0 đủ, < 2 m. Cáp chỉ-sạc không có D+/D− thì không bao giờ chạy. Đây là dùng cáp **ngược chiều định hướng chuẩn** (chuẩn định nghĩa đầu A phía host); điện học cho phép với host USB-C như Mac, nhưng là mục cần thử [W6][T2]. Phương án B nếu phương án A không enumerate: adapter USB-C→USB-A cắm vào Mac + cáp A-to-A (cáp hai đầu A **ngoài chuẩn USB-IF**, chỉ dùng được khi HU đã ở device-mode) [T3].
- **Điều kiện trên HU**: ADB USB bật (`persist.sys.adb_enabled=1`, toggle do vendor Settings quản) [R3]; adbd sống; role = device. **Lần đầu nối sẽ có prompt RSA** "Allow USB debugging?" hiện trên màn hình HU, cần người bấm OK (hoặc tick always allow) [W3].
- **Điều kiện trên Mac**: không cần cấu hình gì; `adb devices` tự liệt kê thiết bị USB, serial khác serial Wi-Fi [W4][M1].
- **Không nên**: đụng `MCU_USB_MODE_SELECT` (557860107) hay property xe USB nào từ app để "ép role" — chưa có mô tả trong source, sai giá trị có thể đổi hành vi cổng USB toàn xe [R2].

## 2. Cơ chế ADB over USB trên Android 9 (sơ cấp AOSP, tag pie-release)

- `init.usb.configfs.rc`: `on property:sys.usb.config=adb && property:sys.usb.configfs=1` → `start adbd`; adbd ghi descriptors vào functionfs → `sys.usb.ffs.ready=1` → symlink `functions/ffs.adb` vào config → `write /config/usb_gadget/g1/UDC ${sys.usb.controller}` → `sys.usb.state=adb`. Nhánh `mtp,adb` ghép hai function tương tự [W1]. Trên HU, `sys.usb.controller` sẽ trỏ UDC của cổng dual-role; firmware đã có functionfs adb nên chuỗi này có sẵn [R1].
- `init.usb.rc`: service `adbd` **disabled**, chỉ khởi qua property trigger; cấu hình fallback legacy `android_usb` (`idVendor 18d1`, `idProduct 4EE7`); lúc boot `persist.sys.usb.config` → `sys.usb.config` [W2]. Tức là nếu firmware set `persist.sys.usb.config` chứa `adb` thì ADB USB tự bật mỗi boot, không phụ thuộc toggle.
- Role switch có sẵn trong framework: `sys.usb.typec.mode=dfp|ufp` → `write /sys/class/dual_role_usb/otg_default/mode`; tương tự `data_role host|device`, `power_role source|sink` [W2]. Nếu firmware HU dùng đường AOSP này, đọc `/sys/class/dual_role_usb/*` sẽ thấy role hiện tại.
- Kernel: `/sys/class/udc/<udc>/state` có các giá trị `not-attached, attached, powered, reconnecting, unauthenticated, default, addressed, configured, suspended`; `function` (kernel ≥4.13) in gadget đang chạy [W5]. `soft_connect` cho phép ngắt pull-up dữ liệu (đây là lý do đọc-only khi audit).
- Xác thực host: `com.android.systemui.usb.UsbDebuggingActivity` — title `usb_debugging_title`, message `usb_debugging_message` kèm **RSA key fingerprint của máy tính**, checkbox "always allow", gọi `UsbService.allowUsbDebugging()/denyUsbDebugging()`; tự hủy khi USB rút [W3]. ADB key đã accept lưu `/data/misc/adb/adb_keys` [W2] — một lần OK là các lần sau tự nối (miễn key không bị xóa).

## 3. Cáp và định hướng

- Taxonomy cáp legacy của chuẩn: "every earlier valid USB cable had a host end A and a peripheral device end B"; cáp lai Type-C là "Type-C plug at one end and either a Type-A (host) or a Type-B (peripheral device) plug at the other" — **đầu A là đầu host, đầu C là đầu device** trong cáp C↔A chuẩn [W6].
- Vai trò USB Type-C do chân CC quyết, hai thiết bị negotiation qua cáp; vai trò data và power (DFP/UFP, source/sink) là hai trục độc lập [W6][W7].
- **Cách nối cần cho bài này (ngược chiều chuẩn)**: đầu **C vào Mac** (Mac là DFP/host cấp VBUS qua cổng USB-C [W7][W8]), đầu **A vào HU** (HU ở device-mode sẽ pull-up D+). USB-A không có CC nên role phía HU không bị cáp can thiệp; Mac nhìn pull-up D+ qua cáp và enumerate như một USB device bình thường — VID/PID kỳ vọng trên Mac: `0x0e8d:0x201c` [R1]. Cáp C↔A có sẵn Rd trên đầu C (tuyên bố device), Mac đã xử lý thường xuyên với điện thoại nên không có lý do từ chối. Đánh giá điện học này là [T2]: cần một lần thử thật để xác nhận.
- **Phương án B**: adapter USB-C→USB-A trên Mac (chiều hợp lệ: C cắm host) + cáp A-to-A. Cáp A-to-A không được chuẩn định nghĩa (hai đầu đều host); tồn tại ngoài thị trường cho debug HU/TV box; chỉ an toàn khi HU ở device-mode [T3].
- **Cáp chỉ sạc** (không có lõi D+/D−) hoặc hub chỉ-sạc: không thể nào, sẽ không bao giờ thấy thiết bị ở `system_profiler` [W4].

## 4. Điều kiện bật trên HU và trên Mac

| Bên | Điều kiện | Cách kiểm |
|---|---|---|
| HU | ADB USB bật: `persist.sys.adb_enabled=1` — datasource Settings của chính firmware đọc/ghi property này [R3] | `adb -s … shell getprop persist.sys.adb_enabled` |
| HU | adbd chạy và gadget configured | `getprop init.svc.adbd`; `getprop sys.usb.state` chứa `adb`; `cat /sys/class/udc/*/state` = `configured` |
| HU | Role cổng = device (hoặc firmware switch được) | `ls /sys/class/udc`; `/sys/class/dual_role_usb/*/mode`; `dumpsys usb` [T1] |
| HU | Không ai chiếm cổng (phone projection đang cắm thì cổng bận host-mode cho phone) [R4] | Rút cáp phone trước |
| Mac | Không cần cấu hình | `adb devices`; `system_profiler SPUSBDataType` [M1][W4] |
| Hai bên | Lần đầu: người bấm OK trên màn hình HU khi prompt RSA xuất hiện [W3] | Nhìn màn hình HU |

## 5. Bẫy

1. **Xung đột VBUS hai host** [T1]: nếu HU không switch sang device mà vẫn host-mode thì hai DFP nối nhau bằng cáp không hợp lệ → không enumerate, hai nguồn VBUS 5V cùng cấp ngược chiều nhau. Rủi ro cao nhất với cáp A-to-A phương án B. Vì vậy: **đọc role sysfs qua ADB Wi-Fi trước khi cắm cáp**, và chỉ thử cáp khi xe đang có nguồn.
2. **`MCU_USB_MODE_SELECT` (557860107)** [R2]: nằm trong `CarMcuManager` (nhóm ID 557860xxx điều khiển MCU, có đường `setIntProperty`); tên gợi ý MCU chọn mode cổng USB nhưng **source không có mô tả nào** — mọi ý nghĩa là suy đoán. Cùng nhóm fs11a3 có `DEVICEWARN_USB_CHARGE_STATE` (557883938, khối warning/diag xe), `USB_POWER` (557885027), `USB_HUB_UPGRADE` (557883942) + `USB_HUB_UPGRADE_INFO` (557883940) — cụm này củng cố nghi ngờ MCU/MPU cùng quản cổng USB và sạc, nhưng không đọc được giá trị enum. **Đọc được thì thôi (`dumpsys car_service`), tuyệt đối không set.**
3. **`com.njda.*` chiếm cổng** [R4]: CarPlay/Android Auto bridge (`com.njda.carplay/aauto/adapter`, services `CarplayMdnsd/CarplayMonitor/AAutoMonitor`) theo dõi USB cho projection; toast chuẩn của bridge là *"Please connect your phone to the vehicle using a USB data cable"*. Khi phone cắm, cổng chắc chắn host-mode; bridge có thể giữ state/monitor khi Mac cắm vào. Không phải blocker về điện, nhưng là nguồn log ồn và có thể đưa role về host.
4. **Chu kỳ nguồn xe** [R1][R5]: `com.android.car` tắt Wi-Fi khi xe nghỉ và bật lại ~4–5 s sau khi có nguồn; BT bật/tắt theo chu kỳ nguồn. USB qua MCU nhiều khả năng cũng reset theo — kết nối ADB (Wi-Fi lẫn cáp) sẽ rớt khi xe cắt điện, và xe Coolray cắt nguồn đột ngột không có callback (ADR-0008). Mọi session adb qua cáp là session sống theo ACC.
5. **Toggle USB debugging của vendor**: [R3] dùng `persist.sys.adb_enabled`, không phải Settings.Global.ADB_ENABLED thuần AOSP; label/đường vào trong `com.flyme.auto.settings` có thể khác máy thường. Nếu toggle này chỉ điều khiển Wi-Fi adb (5555) mà không đụng gadget config thì ADB USB phụ thuộc `persist.sys.usb.config` của firmware [W2] — kiểm getprop trước.
6. **Không dựng được "cáp qua Wi-Fi"**: `adb over Wi-Fi` và `adb over USB` là hai transport song song; nối cáp không tự tắt port 5555 và ngược lại, nhưng `adb devices` chọn `-s` phải đúng serial của transport đang dùng.

## 6. Phân tầng bằng chứng

**(a) Đã xác minh trong repo/firmware**
- [R1] `/Users/lucle/code/01-personal/coon/docs/IHU689G.md` §8 (dòng 82–86): 1 cổng dual-role USB 2.0 (`dual-role-usb20`, host ↔ device) + xHCI `11200000.usb3_xhci`; hub Microchip USB24915C + USB2 hub `0424:49a0`; device-mode VID/PID `0x0E8D`/`0x201C`, functionfs adb, MTP. §7 (dòng 77–78): Wi-Fi/BT theo chu kỳ nguồn xe. §10 (dòng 100): CarPlay/AAuto bridge `com.njda.*`.
- [R2] `.scratch/home-driving-modes/hu-debug/car-api/sources/android/car/hardware/mcu/CarMcuManager.java:63` `ID_MCU_USB_MODE_SELECT = 557860107` (trong danh sách property MCU theo dõi; có `setIntProperty` chung, không mô tả); `.../android/car/hardware/fs11a3/VehicleProperty.java:435,1155,1426–1428`: `DEVICEWARN_USB_CHARGE_STATE = 557883938`, `MCU_USB_MODE_SELECT = 557860107`, `USB_HUB_UPGRADE = 557883942`, `USB_HUB_UPGRADE_INFO = 557883940`, `USB_POWER = 557885027`. Chỉ tên, không comment.
- [R3] `src/main/java/app/coon/feature/settings/data/datasource/system/AndroidAdbDataSource.kt:15–28`: ADB USB = `persist.sys.adb_enabled` (1/0); ADB Wi-Fi = `persist.adb.tcp.port` + `ctl.restart adbd`.
- [R4] `.scratch/projection-tiles/spec.md:28–36`: cổng USB dùng cho phone projection qua `com.njda.adapter/.view.AutoMainActivity`; broadcast `com.njda.aauto.widget.broadcast` connected/disconnected; toast "USB data cable".
- [R5] `/Users/lucle/code/01-personal/coon/AGENTS.md` §Hard platform constraints: xe cắt điện không callback, process death là thường lệ (ADR-0008).

**(b) Đã kiểm chứng trực tiếp lần này**
- [M1] Trên Mac (đọc-only): `system_profiler SPUSBDataType` → **rỗng** (exit 0, không thiết bị USB ngoài nào); `ioreg -p IOUSB` → 3× `AppleT8132USBXHCI`, không có device con. Baseline sạch để so khi cắm cáp.
- HU **không nối được**: `adb devices` trống; `adb connect 10.134.10.218:5555` → `failed to connect … Operation timed out`. **Không có bất kỳ phép đọc getprop/dumpsys/sysfs nào chạy được trên HU trong phiên này.**

**(c) Nguồn web sơ cấp**
- [W1] AOSP pie-release `init.usb.configfs.rc` — chuỗi property trigger adbd/functionfs/configfs, nguyên văn đã đọc: <https://android.googlesource.com/platform/system/core/+/refs/tags/android-9.0.0_r1/rootdir/init.usb.configfs.rc>
- [W2] AOSP pie-release `init.usb.rc` — `adbd` disabled + trigger, fallback `android_usb`, `persist.sys.usb.config` lúc boot, và bridge `sys.usb.typec.*` → `/sys/class/dual_role_usb/otg_default/{mode,data_role,power_role}`: <https://android.googlesource.com/platform/system/core/+/refs/tags/android-9.0.0_r1/rootdir/init.usb.rc>
- [W3] AOSP pie-release `UsbDebuggingActivity.java` (SystemUI) — prompt RSA fingerprint + always allow + `allowUsbDebugging/denyUsbDebugging`: <https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-9.0.0_r1/packages/SystemUI/src/com/android/systemui/usb/UsbDebuggingActivity.java>
- [W4] adb client (local, platform-tools 37.0.1, `adb help`): `devices` list thiết bị đã nối; `-d` chọn USB device. Trang chính thức cùng nội dung: <https://developer.android.com/tools/adb>
- [W5] Kernel ABI `sysfs-class-udc` — các state của UDC, `function`, `soft_connect`: <https://www.kernel.org/doc/Documentation/ABI/stable/sysfs-class-udc>
- [W6] Wikipedia tổng hợp (trích verbatim trong phiên) — cáp legacy A=host/B=device, cáp C-to-legacy, negotiation CC: <https://en.wikipedia.org/wiki/USB-C>
- [W7] Kernel `sysfs-class-typec` — `data_role [host|device]`, `power_role [source|sink]`, `port_type source|sink|dual` (dual = dual-role-data + dual-role-power): <https://www.kernel.org/doc/Documentation/ABI/testing/sysfs-class-typec>
- [W8] Kernel DT bindings: `usb-connector.yaml` (`vbus-gpios`: "detect presence of VBUS 5V"; `id-gpios`; `data-role: dual` = DRD) <https://www.kernel.org/doc/Documentation/devicetree/bindings/connector/usb-connector.yaml>; `mediatek,musb.yaml` — "MediaTek MUSB DRD/OTG Controller", flag `usb-role-switch`, `dr_mode host|otg|peripheral`, ví dụ connector `gpio-usb-b-connector` + `id-gpios` + `vbus-supply` <https://www.kernel.org/doc/Documentation/devicetree/bindings/usb/mediatek,musb.yaml>
- [W9] Apple — "Identify the ports on your Mac" <https://support.apple.com/en-us/109523>; "Use USB-C cables with Mac" (cổng USB-C truyền data/kết nối thiết bị) <https://support.apple.com/guide/mac-help/mchl447b9239/mac>

**(d) Suy luận, phải thử trên xe thật**
- [T1] Role switch trên HU do firmware hay MCU quyết; việc cổng dual-role tự rời host-mode khi thấy VBUS từ Mac. Chưa thấy code init/vendor USB của HU trong repo; đặc điểm cổng USB-A không có chân ID nên VBUS sensing là cơ chế khả dĩ duy nhất [W8].
- [T2] Cáp C↔A dùng ngược chiều chuẩn enumerate được trên Mac M4.
- [T3] Phương án B (adapter + cáp A-to-A) hoạt động và an toàn khi HU ở device-mode.
- [T4] Giá trị enum/nghĩa của `MCU_USB_MODE_SELECT`, `USB_POWER`, `USB_HUB_UPGRADE` — chỉ là suy đoán từ tên.

## 7. Checklist kiểm chứng trên xe thật

Chỉ chạy lệnh đọc; không `setprop`, không cài/gỡ, không restart service, không ghi property xe. Nếu bước 1 không nối được Wi-Fi thì nhảy thẳng bước 2–3 (cáp là con đường duy nhất còn lại).

1. **Đọc trước qua ADB Wi-Fi** (nếu `adb connect 10.134.10.218:5555` thành công), nguyên văn:
   ```bash
   adb devices
   adb -s 10.134.10.218:5555 shell getprop persist.sys.adb_enabled
   adb -s 10.134.10.218:5555 shell getprop sys.usb.config
   adb -s 10.134.10.218:5555 shell getprop sys.usb.state
   adb -s 10.134.10.218:5555 shell getprop init.svc.adbd
   adb -s 10.134.10.218:5555 shell getprop | grep -Ei 'usb|adb'
   adb -s 10.134.10.218:5555 shell dumpsys usb
   adb -s 10.134.10.218:5555 shell 'ls /sys/class/udc; cat /sys/class/udc/*/state'
   adb -s 10.134.10.218:5555 shell 'ls /sys/class/dual_role_usb 2>/dev/null; cat /sys/class/dual_role_usb/*/mode 2>/dev/null; ls /sys/class/typec 2>/dev/null'
   ```
   Đọc kỹ: có `/sys/class/udc` nào không; `persist.sys.adb_enabled` đang 1 hay 0; `sys.usb.state` chứa `adb` chưa. Nếu ADB USB đang tắt thì phải bật bằng UI Settings trên HU (đường vendor), không bật bằng shell.
2. **Chuẩn bị cáp**: USB-C ↔ USB-A có dây data, kiểm bằng cách cắm thử một USB stick qua cáp vào Mac (cáp truyền được data thì stick hiện trong `system_profiler`).
3. **Cắm theo thứ tự A**: ACC bật, HU chạy bình thường, **rút phone projection** → cắm đầu A vào HU → cắm đầu C vào Mac → trên Mac:
   ```bash
   system_profiler SPUSBDataType   # kỳ vọng thiết bị VID 0x0e8d PID 0x201c
   adb devices -l                  # kỳ vọng một entry dạng USB serial
   ```
4. Nếu bước 3 không thấy thiết bị: **thứ tự B** — rút cáp, cắm cáp vào HU+Mac sẵn, rồi ngắt nguồn xe vài giây và bật lại (firmware quyết role lúc boot khi VBUS đã có từ trước); đợi boot xong, chạy lại hai lệnh trên.
5. Lần đầu nối: nhìn màn hình HU, xác nhận prompt "Allow USB debugging?" (RSA fingerprint của Mac) [W3].
6. Đối chiếu role phía HU (qua session adb vừa có): `cat /sys/class/udc/*/state` = `configured`; `getprop sys.usb.state` chứa `adb`. Nếu HU cho thấy `/sys/class/dual_role_usb`, ghi lại giá trị `mode`/`data_role` để biết role do đường nào quyết.
7. Ghi lại hành vi khi ACC OFF/ON và khi xe cắt điện: session adb có chết ngay không, có tự nối lại không — đối chiếu [R5] và bẫy số 4.
8. Kết thúc: rút cáp; không thay đổi bất kỳ property nào.

## 8. Giới hạn

- Chưa kiểm chứng trực tiếp bất kỳ trạng thái USB/adb nào trên HU lần này (Wi-Fi timeout). Mọi câu "đang 1 hay 0", "role hiện tại" đều chờ bước 1/6 của checklist.
- Spec USB-IF (USB Type-C C&C spec, USB 2.0 §6.4) không tải được công khai trong phiên này; các claim định hướng cáp dựa trích dẫn tổng hợp [W6] + bindings/ABI kernel [W7][W8] — đánh dấu đúng tầng (c), không claim số mục spec.
- Ý nghĩa `MCU_USB_MODE_SELECT`/`USB_POWER`/`USB_HUB_UPGRADE` chỉ có tên biến trong decompiled API; không tìm thấy doc hoặc caller trong repo — tuyệt đối không dùng làm cơ sở để set property.
- Chưa tìm được bằng chứng sơ cấp công khai cụ thể cho "head unit MTK/ECARX khóa host-only cổng USB-A"; nhận định đó rút từ [R4] (cổng phục vụ projection host-mode) và đánh dấu là suy luận [T1].
- Đánh giá điện học chiều cáp ngược [T2] chưa được thử nghiệm trên máy thật.

## 9. Tham chiếu nhanh

- Lệnh tái kiểm Mac: `adb devices -l`; `system_profiler SPUSBDataType`; `ioreg -p IOUSB -l -w 0 | grep -A5 USB_Device` (đọc-only).
- Lệnh tái kiểm HU: mục 7 bước 1 (nguyên văn như trên).
- Kỳ vọng VID/PID gadget device trên Mac: `0x0e8d:0x201c` [R1].

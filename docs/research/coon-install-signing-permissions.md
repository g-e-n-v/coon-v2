# Coon: vị trí cài, chữ ký, UID và quyền trên IHU689G

Khảo sát ngày 2026-11-09, khoảng 20:58–21:05 +07:00. So sánh repo hiện tại `/Users/lucle/code/01-personal/coon` với `/Users/lucle/code/01-personal/coolray-lab/projects/coon`. Đây là audit, không phải một đợt cài đặt hay chuyển mô hình quyền.

## 1. Kết luận

- **Không cần đặt APK vào `/system` để có chữ ký platform hoặc UID 1000.** Cài bằng Package Manager vào `/data/app` vẫn có thể dùng signer platform và, nếu manifest cùng điều kiện chữ ký cho phép, shared UID hệ thống. Ngược lại, đặt APK vào `/system/app` không tự đổi signer, UID hoặc cấp mọi quyền. Quy tắc nền tảng: [Android 9](android-9-install-permission-rules.md).
- **Bản `app.coon` đang cài trên HU tại thời điểm đo vẫn là app thường:** `/data/app`, UID `10032`, chữ ký debug, không có `sharedUserId`. **Source hiện tại đã chuyển sang ý định system UID**, thêm `NETWORK_SETTINGS` và script ký platform. Source, APK Gradle và APK đang cài là ba trạng thái khác nhau. [C1–C5, D1–D3]
- **Lab là package khác**, `vn.coon.app`, manifest có `android.uid.system`; `dist/Coon.apk` thực sự đã ký bằng chứng thư trùng signer framework và CarService trên HU. `scripts/run.sh` của lab dùng `adb install -r`, không copy `/system`. Điều này chứng minh đường deploy trong script, chưa chứng minh trạng thái live của `vn.coon.app`. [L1–L4, D3]
- **`NETWORK_SETTINGS` trên chính HU này là `signature`, không phải `signature|privileged`.** Chỉ đưa APK khác chữ ký vào `priv-app` và thêm allowlist không đủ cho quyền này. Ba quyền `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION` là `signature|privileged`. [D2]
- Không cập nhật trực tiếp bản cũ UID riêng/chữ ký debug sang bản platform/shared UID bằng `install -r`. Đây là migration danh tính và dữ liệu, cần chuẩn bị riêng, không tự gỡ app hoặc sửa dữ liệu Package Manager. [C5, Android 9](android-9-install-permission-rules.md)

## 2. Snapshot so sánh

| Thuộc tính | Coon hiện tại, source | Coon hiện tại, đang cài trên HU | Coon lab, source/artifact |
|---|---|---|---|
| Package | `app.coon` | `app.coon` | `vn.coon.app` |
| SDK | min/target 28 | min/target 28 | min/target/max 28 |
| Version | code 1, `0.1.0` | code 1, `0.1.0` | code 3, `0.3` |
| Shared UID | `android.uid.system` | Không có trong manifest APK; UID `10032` | `android.uid.system` |
| Signer output Gradle debug | Debug mặc định | Chính APK debug local được đo | Debug mặc định, chưa phù hợp shared UID HU |
| Signer output Gradle release | Khóa cá nhân từ Gradle properties | Không phải signer đang cài | Release unsigned trước bước ký riêng |
| Artifact dùng để deploy | `build/outputs/apk/platform/<variant>/Coon.apk` theo README/script mới | `/data/app/.../base.apk`, debug | `dist/Coon.apk`, platform |
| Đường deploy script | Ký rồi `adb install -r`, chỉ chọn emulator | App thường, không có flags SYSTEM/UPDATED_SYSTEM_APP/PRIVILEGED trong dump đã đọc | `adb install -r`, không chọn serial cụ thể |
| Quyền rộng của lab | Không tự động kế thừa | Không có | Có thêm cài/xóa app, reboot, secure settings, quản lý package |

Source hiện tại thay đổi đồng thời trong lúc khảo sát: khi đọc lần đầu `run.sh` còn dùng `installRelease`; khi đọc lại đã đổi sang `assembleRelease` → `sign.sh` → cài output platform. Bảng phản ánh lần đọc cuối. Không chạy các script deploy trong audit. [C1–C5, L1–L4]

## 3. Bằng chứng trực tiếp trên HU

### D1. Vị trí, UID, flags, manifest thực tế

Qua `adb devices`, chọn serial đang kết nối trong bộ nhớ, không ghi địa chỉ vào tài liệu. Chỉ dùng các lệnh đọc `getprop`, `id`, `pm path`, `dumpsys package`, `mount`, `ps`, `adb pull`; không gọi `adb root`, `remount`, cài/gỡ/cấp quyền, mở app hoặc setter xe.

```text
model=IHU689G
ro.build.version.sdk=28
ro.build.type=user
app.coon codePath=/data/app/app.coon-<random>/
app.coon userId=10032
app.coon versionCode=1, versionName=0.1.0
pkgFlags=[ DEBUGGABLE HAS_CODE ALLOW_CLEAR_USER_DATA ALLOW_BACKUP ]
dataDir=/data/user/0/app.coon
lastUpdateTime=2026-11-09 20:38:53
```

APK kéo từ `pm path app.coon`, đọc bằng `aapt dump xmltree`, không có `sharedUserId` và không yêu cầu `NETWORK_SETTINGS`; có `android.car` optional. SHA-256 APK trùng hoàn toàn APK debug local có sẵn. Điều này là bằng chứng mạnh hơn suy luận từ source đang sửa.

### D2. Quyền thực tế của `app.coon`

Protection level lấy trực tiếp từ declaration trong `dumpsys package android` và `com.android.car`. Grant lấy từ `dumpsys package app.coon`; với ba quyền signature không có trong danh sách granted, ghi rõ không thấy grant, không nhầm với chưa khai báo.

| Permission | Protection level trên HU | APK đang cài yêu cầu? | Grant quan sát |
|---|---|---|---|
| `CAR_EXTERIOR_ENVIRONMENT` | `normal` | Có | `true`, install |
| `CAR_INFO` | `normal` | Có | `true`, install |
| `CAR_TIRES` | `signature|privileged` | Có | Không có trong danh sách granted |
| `CAR_MILEAGE` | `signature|privileged` | Có | Không có trong danh sách granted |
| `CAR_VENDOR_EXTENSION` | `signature|privileged` | Có | Không có trong danh sách granted |
| `CAR_ENERGY` | `dangerous` | Có | `true`, runtime |
| `BLUETOOTH` | Chưa đọc declaration trong phiên này | Có | `true`, install |
| `ACCESS_WIFI_STATE` | Chưa đọc declaration trong phiên này | Có | `true`, install |
| `ACCESS_NETWORK_STATE` | Chưa đọc declaration trong phiên này | Có | `true`, install |
| `ACCESS_COARSE_LOCATION` | `dangerous|instant` | Có | `true`, runtime, `USER_SET` |
| `NETWORK_SETTINGS` | **`signature`** | **Không**, dù source mới có | Không thấy grant |

Không suy ra ai đã cấp `CAR_ENERGY` hoặc vị trí chỉ từ trạng thái này. Source có luồng `requestPermissions` cho cả hai. Không chạy `pm grant` trong khảo sát. [C6]

`CarVehicleStatusConnection` tự gọi `checkSelfPermission` trước GET: tire dùng `CAR_TIRES`, odo dùng `CAR_MILEAGE`, fuel percentage/average/unit dùng `CAR_VENDOR_EXTENSION`; range/fuel level dùng `CAR_ENERGY`, capacity dùng `CAR_INFO`. Vì vậy ba quyền chưa granted là blocker ngay trong app, dù một implementation CarService có thể kiểm tra lỏng hơn. Không lấy hành vi thiếu enforcement làm cơ chế cấp quyền. [C7–C8]

Tài liệu `vehicle-status-api.md` mục D4 ghi một snapshot cũ chưa có các requested permissions này. Snapshot live ở đây mới hơn; không sửa ngược tài liệu lịch sử thành trạng thái hiện tại. Tương tự, nghiệm thu theme không platform/shared UID là kết quả của bản cũ, không phải bằng chứng cho bản system UID mới. [H1–H2]

### D3. Chữ ký và hash artifact

Đo bằng Android SDK build-tools `35.0.0/apksigner verify --verbose --print-certs`; public certificate đọc bằng `openssl x509 -noout -fingerprint -sha256`. Không in hoặc sao chép private key.

| Nhãn signer | SHA-256 chứng thư |
|---|---|
| Debug local / Coon đang cài | `ffd88db1c06ab1dbdbc345f9ac3ef48c06ed4d4d066c2daeb2d029c1a1bcb104` |
| Release cá nhân hiện tại | `6b8617cbf01a22e5541243eefa733848b1622e068da379bb631dc77e90cd623e` |
| Platform HU, CarService, cert lab và lab dist | `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8` |

| Artifact đã kiểm tra | SHA-256 file | Kết quả |
|---|---|---|
| HU `app.coon` / local `build/outputs/apk/debug/coon-debug.apk` | `f50110ffa668350ab8cddcb40b75503ebf548d21bd3f06ae9da1588a0026aa95` | Debug, v2, không shared UID |
| Local `build/outputs/apk/release/coon-release.apk` | `9f2a284a0f64b425b9825c5c647226a82bce25db50fcf0a2e9dadfb39f31fb44` | Release cá nhân, v2, **có shared UID** |
| HU package `android`, APK lấy qua `pm path android` | `78980d86258e6ecfd59d016416f611631b0ec787949c058b974657db6322e6d0` | Platform, v3 |
| HU `com.android.car` | `28741f93a979ae80d8e1c3a663c58a84f4358afe4658df2183a7271fecce45d3` | Cùng platform, v3 |
| Lab `dist/Coon.apk` | `7adbf69487e28a614a39e8a4d2da242c47c8c406682686c3798057edc7ee6b25` | Cùng platform, v2 |

Cùng tên DN `CN=Android` không đủ kết luận cùng signer; ở đây đã so fingerprint. Scheme v2/v3 cũng không quyết định quyền: signer và policy mới quyết định; một APK v2 platform vẫn có thể phù hợp Android 9.

Lab debug output có signer debug ở trên và shared UID trong manifest, không phải bản deploy hợp lệ cho shared UID HU. Lab release output là `app-release-unsigned.apk`, `apksigner verify` thất bại như dự kiến. Tại 21:01:57 +07:00 chưa thấy output `build/outputs/apk/platform/...` của repo hiện tại; chưa xác minh một artifact platform mới của `app.coon` trong snapshot này.

### D4. Giới hạn quyền truy cập và trạng thái firmware

```text
/system: ext4, ro
/vendor: ext4, ro
/data: ext4, rw
ro.boot.verifiedbootstate=green
ro.boot.flash.locked=1
ro.boot.veritymode=enforcing
ro.control_privapp_permissions=<rỗng>
```

ADB shell **đã là root** `uid=0`, context `u:r:su:s0` từ trước lúc audit; không có lệnh nâng quyền trong phiên này. Đây không phải UID của Coon. Một lệnh shell thành công không chứng minh app có quyền tương ứng.

Các property trên không chứng minh có thể remount, sửa image hay dùng cơ chế update OEM. Không root/remount để thử. `ro.control_privapp_permissions` rỗng không đủ kết luận allowlist bị tắt; cần đối chiếu implementation/default của firmware. Sau khi kéo APK, thiết bị không còn xuất hiện ở `adb devices`; lần đọc bổ sung không chạy được. Vì vậy **chưa kiểm tra trực tiếp** XML privapp allowlist, SELinux enforcing/domain của process Coon, bản system ẩn, hoặc trạng thái live `vn.coon.app`. Không lấy `ps` không thấy process làm bằng chứng app lỗi.

## 4. Ma trận các cách cài và cấp quyền

Các hàng dưới là điều kiện thiết kế Android 9, không phải các cách đã cài thử trên HU. Xem [quy tắc và nguồn AOSP](android-9-install-permission-rules.md).

| Cách cài | Signer / UID | Quyền có thể đạt | Điều kiện và giới hạn |
|---|---|---|---|
| App thường trong `/data/app` | Debug hoặc release riêng, UID riêng | Normal; dangerous khi runtime granted; special access theo cơ chế tương ứng | Không có signature/privileged chỉ nhờ khai báo. Chính là snapshot `app.coon` đã đo |
| Platform-signed trong `/data/app`, **không shared UID** | Signer khớp permission owner, UID riêng | Signature đã request; dangerous vẫn phải kiểm tra grant thực tế | Không cần `/system` hoặc UID 1000 chỉ để đạt signature permission. Là lựa chọn ít chia sẻ tin cậy hơn nếu tính năng không cần UID1000 |
| Platform-signed trong `/data/app`, **system shared UID** | Manifest `android.uid.system`, signer tương thích shared user | Quyền signature và tập quyền liên quan shared UID theo Package Manager | Ý định hiện tại và lab. UID1000 không phải root, không bảo đảm mọi Binder/SELinux/AppOps check đều qua |
| APK trong `/system/app` | Signer bất kỳ được image tin cậy, UID theo manifest | System app, normal và quyền đủ điều kiện chữ ký | Không tự thành privileged. APK sai signer không được vào `android.uid.system`; signer riêng không có `NETWORK_SETTINGS` chỉ vì nằm ở đây |
| APK trong `/system/priv-app`, signer riêng, UID riêng | Privileged system app | Nhánh `privileged` của permission phù hợp, theo allowlist/policy Android9 | Không giải quyết `NETWORK_SETTINGS` **signature-only** trên HU. Không tự được UID1000 |
| APK trong `/system/priv-app`, platform-signed | Platform, UID riêng hoặc shared theo manifest | Signature và quyền privileged đủ điều kiện | Tăng mức đặc quyền, sửa image/read-only partition; không cần thiết nếu chỉ cần các signature permissions đã nêu |
| System app cập nhật bằng APK `/data/app` | Giữ package/signing/shared-user compatibility | Có thể giữ identity/flags system hoặc updated-system theo Package Manager | `pm path` trỏ `/data` một mình chưa phân biệt app thường với updated system app; phải đọc flags và package settings |
| Preload ở `/vendor` hoặc `/product` | Theo image/partition | Theo policy partition và protection flags | Không mặc định tương đương `/system/priv-app`; allowlist phải đúng partition, vendor còn giới hạn `vendorPrivileged` |
| APK tải từ market/file manager, PackageInstaller, ADB, `pm install` | Kết quả do manifest và signer, không do công cụ tải | Theo cùng quy tắc Package Manager | Cài bình thường thường vào `/data/app`. Root của installer không biến app thành root/system UID |
| OEM provisioning/firmware update | Payload đặt app ở partition nào thì theo hàng tương ứng | Theo policy firmware sau scan/reboot | Không phải một loại permission thứ ba. Chưa xác minh một payload Coon cụ thể trong khảo sát này |

Không đề xuất chỉnh `packages.xml`, ép grant signature, tắt verified boot/SELinux hoặc mượn root để thay cho mô hình quyền được hỗ trợ.

## 5. Hai dự án đang yêu cầu gì?

### Coon hiện tại

Manifest hiện tại yêu cầu 11 quyền: sáu quyền car (`CAR_EXTERIOR_ENVIRONMENT`, `CAR_TIRES`, `CAR_MILEAGE`, `CAR_ENERGY`, `CAR_INFO`, `CAR_VENDOR_EXTENSION`) và năm quyền framework (`BLUETOOTH`, `ACCESS_WIFI_STATE`, `NETWORK_SETTINGS`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`). `tools:ignore="ProtectedPermissions"` chỉ tắt cảnh báo lint, không cấp quyền. [C1]

Gradle release vẫn ký bằng keystore cá nhân lấy từ properties; **bước ký lại riêng** mới tạo artifact platform. `sign.sh` mặc định đọc public cert/key từ `../coolray-lab/projects/usb-upgrade/keys`, có override `COON_PLATFORM_KEYS_DIR`; bật v2 và tắt v1/v3/v4. Script so signer đầu ra với cert được cung cấp, không tự kiểm tra cert đó với firmware đang kết nối. Kết quả đối chiếu firmware trong D3 chỉ đúng snapshot HU này. [C2–C3]

`run.sh` hiện tại chỉ chọn emulator, không deploy HU thật; đặt `ANDROID_SERIAL`, build, ký lại rồi install. Có thể thất bại nếu cert/shared UID trên AVD không tương thích. Không coi một lần build hoặc mock tests đạt là nghiệm thu quyền trên HU. [C4]

### Coon lab

Manifest lab yêu cầu 19 quyền: [L1]

- Cấu hình/khởi động: `WRITE_SECURE_SETTINGS`, `CHANGE_CONFIGURATION`, `RECEIVE_BOOT_COMPLETED`, `REBOOT`.
- Kết nối: `ACCESS_NETWORK_STATE`, `NETWORK_SETTINGS`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `BLUETOOTH`, `INTERNET`.
- Xe: `CAR_VENDOR_EXTENSION`.
- Quản lý app: `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `CHANGE_COMPONENT_ENABLED_STATE`, `FORCE_STOP_PACKAGES`, `CLEAR_APP_USER_DATA`, `CLEAR_APP_CACHE`, `PACKAGE_USAGE_STATS`.
- Lưu trữ: `WRITE_EXTERNAL_STORAGE`.

Lab không khai báo riêng `CAR_TIRES`, `CAR_MILEAGE`, `CAR_ENERGY`, `CAR_INFO`, `CAR_EXTERIOR_ENVIRONMENT` như repo hiện tại. Việc lab có shared UID hoặc một API hoạt động không chứng minh mọi permission này đã được request/granted riêng cho package; cần đọc tập grant shared UID và API enforcement thực tế.

`HardKeyReceiver` có `android:permission="android.permission.INTERACT_ACROSS_USERS_FULL"`: đây là quyền **yêu cầu bên gửi** khi gửi broadcast vào receiver, không phải một `uses-permission` tự cấp cho lab. Boot receiver exported và các thao tác quản lý package làm tăng bề mặt tin cậy khi ứng dụng dùng UID1000; không sao chép nguyên mô hình lab chỉ để hiển thị dữ liệu xe. [L1:46–66]

Không có dump grant live của lab trong phiên này. Chưa kết luận các quyền special access như `PACKAGE_USAGE_STATS` hoặc storage đã usable chỉ vì signer platform, shared UID hay manifest có khai báo.

## 6. Cập nhật và khuyến nghị

1. **Nếu giữ quyết định ADR-0021:** dùng artifact đã ký platform, cài trong `/data/app` là đủ về vị trí cho mô hình đó; không cần nâng thêm sang `/system/priv-app` chỉ để lấy signature permissions. Phải kiểm tra lại signer, shared UID và grants trên APK cuối và device. [C5]
2. **Migration lần đầu:** backup có kiểm chứng/đường khôi phục và xác nhận chủ xe trước khi gỡ bản UID10032. Khác signer debug/platform và đổi shared UID là hai vấn đề độc lập. Không hứa `install -r`, `-g` hoặc re-sign giữ được dữ liệu. Cũng không copy nguyên app data từ UID cũ sang UID1000 rồi coi là tương thích. Audit không thực hiện migration.
3. **Nếu thiết kế lại theo quyền tối thiểu:** platform-signed nhưng UID riêng là phương án cần cân nhắc trước system shared UID; nó giải quyết signature permission mà không chia sẻ Linux identity. Đây là phương án so sánh, không tự đổi ADR hiện tại.
4. **Nếu không dùng platform signer:** giữ app thường cho phần normal/dangerous đã đủ quyền; các quyền car signature/privileged cần tích hợp được OEM hỗ trợ hoặc privileged provisioning đúng policy. `/system/priv-app` với signer riêng vẫn không giải quyết `NETWORK_SETTINGS` trên firmware này.
5. **System preload chỉ khi có yêu cầu sản phẩm riêng:** ví dụ tồn tại qua factory reset hoặc phân phối trong image OEM. Đó là yêu cầu triển khai/khôi phục, không phải prerequisite cho chữ ký platform. Vẫn phải xác minh boot policy, package flags, allowlist, update và rollback trên firmware cụ thể.
6. **Sau khi deploy được phép:** đọc `pm path`, `dumpsys package` (UID, shared user, flags, requested/install/runtime permissions), kiểm tra signer APK thực tế, AppOps và SELinux liên quan; thử API read/callback dưới chính UID Coon. Không dùng kết quả shell root hoặc app probe khác thay nghiệm thu sản phẩm.

## 7. Kiểm chứng đã chạy và việc còn thiếu

- `apksigner verify` trên năm APK hiện tại/HU và ba output lab; đọc manifest bằng `aapt`; đối chiếu public cert với framework và CarService. APK lab release unsigned thất bại verify đúng kỳ vọng.
- `python3 scripts/sign-test.py`: **22 tests đạt**; `python3 scripts/run-test.py`: **5 tests đạt**. Đây là kiểm thử fixtures, không gọi signer thật để tạo artifact hay cài lên device.
- Chỉ ghi tài liệu trong nhiệm vụ này; không thay code, chữ ký, dữ liệu hoặc grants của app. Source có thay đổi đồng thời từ ngoài audit.
- Chưa nghiệm thu `app.coon` platform/UID1000, grant sau migration, AppOps, SELinux, persistence qua reboot/factory reset, allowlist firmware, hoặc trạng thái lab live. Thiết bị ngắt ADB trước khi đọc bổ sung; không thử reconnect bằng địa chỉ đoán.

## 8. Nguồn local

Prefix **C** = `/Users/lucle/code/01-personal/coon`; **L** = `/Users/lucle/code/01-personal/coolray-lab/projects/coon`. Dòng tham chiếu là snapshot lúc đọc, có thể đổi khi working tree tiếp tục cập nhật.

- **C1:** `C/src/main/AndroidManifest.xml:2–27`, shared UID, 11 uses-permission và car library optional.
- **C2:** `C/build.gradle.kts:21–47`, package, SDK, version và release keystore.
- **C3:** `C/scripts/sign.sh:30–69`, nguồn cert/key, v2 signing và xác minh fingerprint.
- **C4:** `C/scripts/run.sh:15–19,81–86`, chọn emulator và deploy output platform; `C/README.md:5–25`.
- **C5:** `C/docs/adr/0021-platform-system-uid.md:3–7`, quyết định và migration constraints. Đọc sau khi file được tạo đồng thời trong lúc audit.
- **C6:** `C/src/main/java/app/coon/MainActivity.kt:48–53,147–154`, xin runtime `CAR_ENERGY` và vị trí.
- **C7:** `C/src/main/java/app/coon/feature/home/data/datasource/system/CarVehicleStatusConnection.kt:36–42`, lọc permission trước GET.
- **C8:** `C/src/main/java/app/coon/feature/home/data/datasource/system/VehicleStatusMapping.kt:25–34`, mapping property → permission.
- **L1:** `L/app/src/main/AndroidManifest.xml:2–23,46–66`, shared UID, 19 permissions và receiver gates.
- **L2:** `L/app/build.gradle.kts:8–33`, package/version/SDK và release chưa cấu hình signer.
- **L3:** `L/scripts/sign.sh:9–41`, platform cert/key, v2 signing, output `dist/Coon.apk`; chỉ in hai fingerprint để người đọc đối chiếu, không có bước so sánh tự động như script mới.
- **L4:** `L/scripts/run.sh:9–26`, build/sign/cài bằng Package Manager.
- **H1:** [Vehicle status API](vehicle-status-api.md), D4, snapshot quyền lịch sử và giới hạn CarService.
- **H2:** [Nghiệm thu theme](../theme-integration-verification.md), mục Build và cài đặt, dòng 5–9, bản debug không platform đã nghiệm thu trước đây.
- **D1–D4:** lệnh đọc thiết bị và artifact trực tiếp trong phiên này, giá trị đã rút gọn trong tài liệu; không lưu dump thô chứa identifier hoặc nội dung private key.

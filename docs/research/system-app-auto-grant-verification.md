# Verify cơ chế tự grant quyền runtime của system app UID 1000 trên Android 9

- **Ngày nghiên cứu:** 2026-11-10.
- **Phạm vi đã kiểm chứng:** mã nguồn AOSP tag **`android-9.0.0_r1`** (Android 9 / API 28), đọc trực tiếp các file gốc trên Gitiles; đối chiếu hành vi đo được trên IHU689G từ `docs/platform-install-verification.md` và giới hạn `pm grant` từ `docs/research/android-9-install-permission-rules.md` §7.
- **Câu hỏi gốc:** với Coon là system app (shared UID `android.uid.system`, UID 1000, ký platform), quyền runtime có được cấp tự động không, bằng cơ chế nào, và có cần cấu hình bổ sung (default-permissions XML, `pm grant`) không.
- **Giới hạn:** đây là nghiên cứu mã nguồn, không phải kết quả test firmware; protectionLevel của quyền car thực tế do firmware vendor định nghĩa, bảng AOSP bên dưới dùng để đối chiếu. Số dòng trích dẫn là vị trí trong file ở tag trên.

## 1. Kết luận nhanh

**Coon không cần bất kỳ cơ chế xin hay cấu hình grant nào.** Boot scan tự cấp mọi permission runtime của package có appId < `FIRST_APPLICATION_UID` (10000) — điều kiện xét ngay từ `appId`, không phụ thuộc package nằm trong system image hay ở `/data/app`. `install -g` cấp ngay tại lệnh cài cho luồng dev. Default-permissions XML thì ngược lại vô dụng với Coon vì nhánh đó loại chính nhóm appId < 10000. Lời thu hồi có ghi nhận (permission flags ≠ 0) thắng mọi cơ chế tự cấp.

## 2. Chuyển động tự grant khi boot scan

- `DefaultPermissionGrantPolicy.grantDefaultPermissions()` chạy trong boot scan (dòng 266–270) và gọi chuỗi ba nhánh; nhánh quan trọng cho Coon là `grantPermissionsToSysComponentsAndPrivApps` (dòng 304–319): duyệt **mọi package** trong `PackageList`, không lọc `isSystem()`.
- Điều kiện vào nhánh (dòng 312–316): `isSysComponentOrPersistentPlatformSignedPrivApp(pkg)` đúng + `doesPackageSupportRuntimePermissions` đúng + có `requestedPermissions`. Hàm đầu tiên (dòng 1285–1287) trả `true` ngay ở kiểm tra đầu tiên: `UserHandle.getAppId(pkg.applicationInfo.uid) < FIRST_APPLICATION_UID` — UID 1000 của Coon thoả, bất kể vị trí cài.
- `grantRuntimePermissionsForPackage` (dòng 272–286) thu tập permission có `BasePermission.isRuntime()` trong manifest rồi cấp một lượt (dòng 283–284). Với targetSdk 28 của Coon, `doesPackageSupportRuntimePermissions` thoả.
- Kết quả: **sau một lần boot bất kỳ kể từ khi cài, mọi quyền runtime Coon yêu cầu đều granted**, kể cả khi APK được `adb install` vào `/data/app` mà không qua preload.

## 3. Cờ "đã quyết định" của user/system thắng lại boot scan

- `grantRuntimePermissions(...)` (dòng 1196–1283) chỉ cấp khi permission flags == 0 hoặc caller muốn override (dòng 1245: `if (flags == 0 || ignoreSystemPackage)`); grant thành công gắn `FLAG_PERMISSION_GRANTED_BY_DEFAULT` (dòng 1260–1266).
- Hệ quả: sau khi user hoặc policy thu hồi/quyết định một quyền, boot scan **không cấp lại** quyền đó. Coon phải degrade có kiểm soát ở nhánh này, không được giả định grant vĩnh viễn.

## 4. Default-permissions XML là dead config cho Coon

- File XML ở `/system/etc/default-permissions`, `/vendor/...`, `/odm/...`, `/product/...` và `/oem/...` (chỉ IoT) được đọc tại `getDefaultPermissionFiles` (dòng 1343–1368) và áp qua `grantDefaultPermissionExceptions` (dòng 1309–1341).
- Áp dụng tra package qua `getSystemPackage()` (dòng 1133–1139): nếu package thuộc nhóm `isSysComponentOrPersistentPlatformSignedPrivApp` — tức đúng nhóm appId < 10000 mà Coon nằm trong — hàm trả `null` và grant bị bỏ qua. **Tạo XML default-grant cho `app.coon` không có hiệu lực**, nền tảng cố ý loại để tránh cấp trùng với nhánh sys-component ở mục 2.

## 5. Grant ngay tại install: `install -g`

- `PackageManagerService` đọc `INSTALL_GRANT_RUNTIME_PERMISSIONS` từ install flags trong POST_INSTALL handler (dòng 1694–1695) rồi truyền vào `handlePackagePostInstall` (dòng 1703–1705); tại đó `grantPermissions` dẫn tới `mPermissionManager.grantRequestedRuntimePermissions` (dòng 1978–1982).
- `PermissionManagerService.grantRequestedRuntimePermissionsForUser` (dòng 1325–1358) cấp từng permission có `bp.isRuntime() || bp.isDevelopment()` (dòng 1347), bỏ qua permission immutable có `FLAG_PERMISSION_SYSTEM_FIXED`/`FLAG_PERMISSION_POLICY_FIXED` (dòng 1334–1335, 1354–1355).
- Shell uid giữ cả `GRANT_RUNTIME_PERMISSIONS` (dòng 88) và `INSTALL_GRANT_RUNTIME_PERMISSIONS` (dòng 90, 111) trong `packages/Shell/AndroidManifest.xml` → `adb install -g` hợp lệ không cần root.
- Hệ quả: `scripts/run.sh` cài bằng `install -r -g` thì quyền runtime có ngay tại lệnh cài, không phụ thuộc lần boot kế tiếp. Cờ này vô hại khi cập nhật (`install -r`) vì grant cũ vốn được giữ.

## 6. protectionLevel đo được trên AOSP 9, đối chiếu với manifest của Coon

Từ `core/res/AndroidManifest.xml` và `packages/services/Car/service/AndroidManifest.xml`, tag `android-9.0.0_r1`:

| Quyền trong manifest Coon | protectionLevel AOSP 9 | Cơ chế cấp cho Coon |
|---|---|---|
| `CAR_ENERGY` | dangerous | boot scan / install-time |
| `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION` | system\|signature | scan-time (Coon là system app) |
| `CAR_EXTERIOR_ENVIRONMENT`, `CAR_INFO` | normal | scan-time |
| `ACCESS_COARSE_LOCATION` | dangerous\|instant | boot scan / install-time |
| `WRITE_EXTERNAL_STORAGE` | dangerous | boot scan / install-time |
| `BLUETOOTH` | normal | scan-time |
| `ACCESS_NETWORK_STATE`, `INTERNET` | normal\|instant | scan-time |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `RECEIVE_BOOT_COMPLETED` | normal | scan-time |
| `NETWORK_SETTINGS` | signature | scan-time qua chữ ký platform |
| `WRITE_SECURE_SETTINGS`, `CHANGE_CONFIGURATION` | signature\|privileged\|development | scan-time qua chữ ký platform |
| `REBOOT`, `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `FORCE_STOP_PACKAGES`, `CHANGE_COMPONENT_ENABLED_STATE`, `CLEAR_APP_CACHE` | signature\|privileged | scan-time qua chữ ký platform |
| `CLEAR_APP_USER_DATA` | signature\|installer | scan-time qua chữ ký platform |
| `PACKAGE_USAGE_STATS` | signature\|privileged\|development\|appop | cần bật AppOps riêng nếu dùng API |

Đối chiếu firmware: nghiệm thu trên IHU689G (`docs/platform-install-verification.md`) thấy 24/25 granted sau cài và chỉ `CAR_ENERGY` cần `pm grant` — khớp chính xác nhóm dangerous duy nhất trong sáu quyền car của AOSP. `pm grant` chỉ cấp được runtime/development (`android-9-install-permission-rules.md` §7, `BasePermission.enforceDeclaredUsedAndRuntimeOrDevelopment`), trùng điều kiện dòng 1347 của nhánh install-time.

## 7. Hàm ý

- Không cần cấu hình grant nào đi kèm preload: boot scan đã phủ mọi quyền runtime; `install -g` chỉ là tối ưu cho luồng dev trước lần boot đầu.
- Cấm viết luồng xin quyền (`requestPermissions`, dialog, cờ "đã hỏi"): gọi hàm là dead code, chỉ là chướng ngại khi đọc.
- `checkSelfPermission` hợp lệ duy nhất ở vai trò degrade khi có lời thu hồi có ghi nhận; đây là nhánh ngoại lệ, không phải luồng chính.
- Không tạo default-permissions XML cho Coon — nền tảng loại package appId < 10000 khỏi nhánh này.
- Khi OTA vendor đổi protectionLevel của một quyền car, quyền đó có thể rời nhóm tự grant; bước nghiệm thu `dumpsys package app.coon` (so N/N granted) là nơi phát hiện.

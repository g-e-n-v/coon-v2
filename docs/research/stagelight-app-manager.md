# Stagelight (App Manager) trên IHU689G: cơ chế cài app và quản quyền

Ngày 2026-11-19, đo trên emulator IHU689G (firmware thật) + decompile APK bằng jadx. Câu hỏi gốc: vì sao Coon cài vào vẫn phải cấp quyền trong Stagelight, và Coon có thay thế được Stagelight ở phần quản lý ứng dụng không.

## Nhận diện package

| Thuộc tính | Giá trị đo được |
| --- | --- |
| Package | `com.dmkcv.stagelight` |
| Tên hiển thị | "App Manager" |
| Bản preload | `/system/app/Stagelight`, versionCode 104, versionName 1.2 |
| Bản đang chạy | versionCode 105, cập nhật trong `/data/app` (`UPDATED_SYSTEM_APP`), tự cập nhật qua chính nó |
| UID | 1000, `sharedUser=android.uid.system` — cùng UID với Coon |
| targetSdk | 28 (minSdk = targetSdk = 28) |

Quyền manifest của Stagelight: `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES`, `GET_APP_OPS_STATS`, `MANAGE_APP_OPS_MODES`, `CHANGE_COMPONENT_ENABLED_STATE`, `DEVICE_POWER`, storage, network.

## Stagelight làm ba việc

1. **Installer mặc định của ROM.** `InstallActivity` đăng ký nhận mọi intent mở file APK/XAPK/APKM (`application/vnd.android.package-archive`, xapk, apkm…). Menu: "Install from USB", "Install over Wi-Fi".
2. **Quản lý ứng dụng.** Trang chi tiết app có Disable, Uninstall updates, Force stop, Open; tách "User apps" và "System apps".
3. **Quản lý quyền.** Trang "Permissions and access" liệt kê từng quyền kèm trạng thái ("Granted · Allow", "Not granted") và nút Grant/Revoke, có nút "Grant all missing permissions"; ngoài ra trang "AppOps · advanced" cho phép đổi mode AppOps (Allow/Default/Deny/Foreground/Ignored).

Cơ chế bên trong (decompile):

- **Cài app**: `PackageInstaller.SessionParams(MODE_FULL_INSTALL)` qua Session API — **không set** cờ `INSTALL_GRANT_RUNTIME_PERMISSIONS` (`BundledPackageInstaller.kt`, dòng 208–211).
- **Cấp/thu hồi quyền dangerous**: `Runtime.exec("pm grant|revoke <pkg> <perm>")` (`PermissionHelper.setAccess`, dòng 273–279); các quyền không dangerous chỉ đổi AppOps kèm theo bằng `AppOpsHelper.setMode` (allow=0 / ignore=1). Nó không gọi trực tiếp `grantRuntimePermission` mà đi qua CLI `pm`.
- Có thêm màn hình Dealer (kiosk cài cho đại lý) và plugin floating widget cho launcher Flyme; mở app trên emulator thiếu cấu hình xe sẽ báo "Cấu hình chức năng xe không bình thường" (đọc cấu hình xe/VHAL trước khi dùng).

## Vì sao app UID 1000 vẫn phải cấp tay trong Stagelight

Lộ trình cấp quyền của Android 9 cho package có appId < 10000 (UID 1000) khớp `docs/research/system-app-auto-grant-verification.md`:

- Quyền signature/normal: cấp ngay lúc scan package.
- Quyền runtime (dangerous — với Coon gồm `CAR_ENERGY`, `ACCESS_COARSE_LOCATION`, nhóm storage, và các quyền shared-UID nhóm SMS/call log/location): **chỉ tự cấp ở boot scan**, tức lần khởi động kế tiếp sau khi cài.
- Lúc cài qua PackageInstaller, quyền runtime chỉ được cấp nếu session có cờ `INSTALL_GRANT_RUNTIME_PERMISSIONS` (tương đương `adb install -g`). Stagelight không đặt cờ này.

Hệ quả theo từng đường cài:

| Đường cài | Trạng thái quyền runtime ngay sau cài |
| --- | --- |
| Fresh install qua Stagelight (data app) | **Chưa granted** → phải mở Stagelight bấm "Grant all missing permissions", hoặc reboot (boot scan tự cấp đủ) |
| Fresh install qua `adb install -r -g` | Granted ngay lúc cài |
| Update khi Coon đã là system app (bản `/system/app` vẫn còn) | `UPDATED_SYSTEM_APP` giữ nguyên trạng thái grant cũ → không phải cấp lại |
| Cài vào `/system/app` + reboot | Boot scan tự cấp đủ, không cần thao tác nào |

Bằng chứng trong hồ sơ: `docs/platform-install-verification.md` — bản `/data/app` trước đây thiếu `CAR_ENERGY`, phải `pm grant` tay; bản `/system/app/Coon` sau reboot đủ 25/25 không cần thao tác. Trên emulator hiện tại Stagelight hiển thị Coon "Manageable accesses granted · 26 total" vì Coon đã là system app qua một lần boot.

Lưu ý chiều ngược lại: nếu từng Revoke một quyền runtime (trong Stagelight), lời thu hồi được ghi nhận và boot scan sẽ không cấp lại quyền đó ở các lần boot sau.

## Coon có thay thế Stagelight ở phần quản lý ứng dụng không

Về năng lực: được. Coon cùng UID 1000; package `android` cùng UID giữ `GRANT_RUNTIME_PERMISSIONS` + `INSTALL_GRANT_RUNTIME_PERMISSIONS` granted, và check quyền diễn ra theo union cả UID nên Coon có thể cấp/thu hồi quyền app khác và cài app kèm grant flag mà không cần exec shell. Coon manifest đã có `INSTALL_PACKAGES`, `DELETE_PACKAGES`; muốn đủ bộ Stagelight chỉ cần khai báo thêm `QUERY_ALL_PACKAGES`, `GET_APP_OPS_STATS`, `MANAGE_APP_OPS_MODES`, `CHANGE_COMPONENT_ENABLED_STATE`, `REQUEST_INSTALL_PACKAGES` (đều signature/normal — tự granted nhờ platform key) rồi gọi thẳng `AppOpsManager.setMode` và Session API của PackageManager.

Không khuyến nghị, vì:

1. Không có nhu cầu thật: mục tiêu "Coon có đủ quyền ngay sau cài" đã đạt bằng quy trình cài đúng (system app tại `/system/app/Coon` + reboot, hoặc `adb install -r -g`), đúng mô hình "quyền cấp sẵn" trong `.scratch/system-permissions/spec.md`.
2. Stagelight là installer chủ đích của firmware, gắn plugin launcher Flyme và luồng dealer; vô hiệu hoá nó là mất đường cài app dự phòng trên xe. Gỡ khỏi firmware thì phải can thiệp system image — ngoài tầm app-level.
3. Feature quản lý app mở rộng bề mặt đặc quyền của Coon (research `coon-install-signing-permissions.md` đã cảnh báo mô hình này), và nằm ngoài phạm vi companion app trong `docs/architecture.md`.

Quy tắc thực dụng: giữ Coon là system app; nếu bắt buộc fresh-install qua Stagelight thì reboot HU một lần là đủ quyền, hoặc dùng `adb install -r -g`.

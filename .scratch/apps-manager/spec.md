# Feature Ứng dụng: Coon thay Stagelight quản lý app và quyền trên HU

Status: ready-for-agent

> Triển khai: issue 01–07 và 10 resolved (gate xanh, feature chạy đủ trên QEMU, hồ sơ `docs/apps-verification.md`). Issue 08 wontfix: bỏ toggle Stagelight, giữ Stagelight enabled (Nhóm sống còn chỉ-đọc), resolver xử lý trùng intent APK. Issue 09 còn phần nghiệm thu HU thật: fresh-install + auto-grant với app mẫu, thao tác phá hủy thật, cold start gate ≤350 ms.

## Problem Statement

Stagelight (`com.dmkcv.stagelight`, tên hiển thị "App Manager") là trình quản lý ứng dụng duy nhất của firmware: installer mặc định cho mọi intent mở file APK, trang quản lý app (disable, force stop, gỡ cập nhật) và trang quản lý quyền (grant/revoke runtime + AppOps). App này chỉ có tiếng Anh/Ả Rập, mở lên hay báo dialog lỗi cấu hình xe gây nhiễu, và app người dùng cài mới qua nó không có quyền runtime ngay vì installer không đặt cờ `INSTALL_GRANT_RUNTIME_PERMISSIONS` — quyền runtime của app thường chỉ được cấp khi người dùng cấp tay trong Stagelight hoặc khi app tự mở dialog xin quyền. Trên HU đang dùng, thao tác cài app và sửa quyền phải đi qua app ngoại lai này dù Coon đã có đủ tư cách: UID 1000, ký platform key, manifest đã khai sẵn `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `FORCE_STOP_PACKAGES`, `CLEAR_APP_USER_DATA`, `CLEAR_APP_CACHE`, `CHANGE_COMPONENT_ENABLED_STATE`. Hub chỉ lo cài app từ catalog remote, không có nơi nào quản lý app đã cài và quyền của chúng.

## Solution

Feature `apps` mới trên đích Rail APPS (`coon://apps`, nhãn "Ứng dụng", icon sẵn có) thay trọn ba vai của Stagelight:

1. Trang danh sách mọi app trên HU (app người dùng + app hệ thống) với thao tác: mở, force stop, disable/enable, Gỡ cập nhật app hệ thống về bản gốc, clear data/cache, gỡ app người dùng.
2. Trang chi tiết per-app: thông tin (phiên bản, loại, chữ ký Platform/Custom + vân tay SHA-256), thao tác (mở, force stop, disable/enable, Gỡ cập nhật, clear data/cache, gỡ app), trang Quyền và truy cập (quyền runtime + AppOps gắn quyền, grant/revoke từng quyền, nút "Cấp tất cả quyền còn thiếu"), trang AppOps đầy đủ (đổi mode mọi op: Cho phép/Bỏ qua/Mặc định/Từ chối/Chỉ nền trước) và miễn trừ tối ưu pin.
3. Nhận intent mở file APK (một phần họ mime mà Stagelight từng nhận) → modal hiển thị tên/package/phiên bản/signer/danh sách quyền → cài silent → tự cấp toàn bộ quyền runtime khi cài mới.

Stagelight giữ nguyên trạng thái enabled: Coon không có đường vô hiệu Stagelight trong UI của đợt này; khi cả hai cùng bật, hệ thống hiện resolver cho người dùng chọn khi mở file APK. Nhóm app hệ thống sống còn (gồm Stagelight) bị khoá chỉ-đọc. Quyết định thay thế và trade-off ghi tại ADR-0030.

## User Stories

1. As a chủ xe, I want to thấy toàn bộ app trên HU kèm trạng thái trong một màn tiếng Việt, so that biết xe đang có gì mà không mở app lạ.
2. As a chủ xe, I want to force stop hoặc disable một app gây lỗi, so that xử lý sự cố nhanh không cần adb.
3. As a chủ xe, I want to Gỡ cập nhật một app hệ thống về bản gốc firmware, so that quay lại trạng thái gốc khi bản vá có vấn đề.
4. As a chủ xe, I want to gỡ app người dùng không còn dùng, so that giải phóng dung lượng và gọn danh sách.
5. As a chủ xe, I want to xem và đổi quyền từng app (grant/revoke + AppOps gắn quyền) và đổi mode mọi AppOps, so that kiểm soát quyền và hành vi nền của app tập trung trong Coon.
6. As a chủ xe, I want to nút "Cấp tất cả quyền còn thiếu" cho một app, so that sửa nhanh app thiếu quyền mà không đi từng quyền.
7. As a chủ xe, I want to file APK mở từ USB/file manager đi vào Coon với modal thông tin rõ ràng trước khi cài, so that cài app ngoài catalog mà vẫn thấy mình đang cài gì.
8. As a chủ xe, I want to app mới cài (qua Hub hoặc modal APK) có sẵn toàn bộ quyền runtime đã khai báo, so that mở lên là dùng được ngay, không phải vào trình quản lý cấp tay.
9. As a chủ xe, I want to thấy loại chữ ký (Platform/Custom) và trạng thái miễn trừ tối ưu pin của từng app, so that nhận biết app hệ thống thật và app không bị hệ thống đánh thức khi tiết kiệm pin.
10. As a developer, I want to mọi thao tác phá hủy đi qua dialog xác nhận riêng ghi rõ hậu quả, so that không thao tác nhầm và hành vi khớp tinh thần ADR-0024.
11. As a developer, I want to nhóm app hệ thống sống còn khoá cứng chỉ-đọc trong UI, so that không lỡ tay làm HU mất launcher/SystemUI.
12. As a developer, I want to feature không chạy gì khi Coon khởi động, so that cold start giữ gate ≤350 ms.
13. As a maintainer, I want to quy tắc thay Stagelight ghi thành ADR và thuật ngữ vào GLOSSARY, so that người sau hiểu vì sao một app firmware bị vô hiệu và không "sửa lại" thành bug.

## Implementation Decisions

- Feature theo anatomy chuẩn ADR-0007 đặt tại `app.coon.feature.apps`: `ui/` gồm AppsScreen (khung master-detail + danh sách), AppsDetailPane (pane chi tiết/quyền/AppOps), AppsModalView (modal chung), AppsStateHolder + AppsUiState/AppsEvent; `data/AppsRepository.kt` (interface + Impl), `data/ApkInstaller.kt`, datasource hệ thống `data/datasource/system/`; route nối vào `Destination.APPS` sẵn có. MainActivity lazy start như Hub/Settings, không đụng cold start. Render theo phạm vi: danh sách, pane chi tiết và modal vẽ lại độc lập theo phần state thay đổi, giữ scroll danh sách.
- Phạm vi đợt này: quản lý app + quyền + AppOps + miễn trừ pin + nhận intent APK. Không "Install over Wi-Fi". Cài app từ catalog remote vẫn là việc của Hub; hai feature không gộp UI.
- Nguồn dữ liệu: PackageManager truy vấn trực tiếp khi mở màn, không persist danh sách app; trạng thái cài đặt luôn đọc lại thực tế theo production-spec Hub.
- Thao tác app dùng quyền UID 1000 đã khai: force stop (`FORCE_STOP_PACKAGES`), disable/enable (`CHANGE_COMPONENT_ENABLED_STATE`), clear data/cache (`CLEAR_APP_USER_DATA`/`CLEAR_APP_CACHE`), gỡ cập nhật và gỡ app qua PackageInstaller (`DELETE_PACKAGES`); mở app bằng launch intent chuẩn.
- Quyền: đọc qua PackageManager + AppOpsManager; grant/revoke runtime gọi API PackageManager trực tiếp (UID 1000 đi được check `GRANT_RUNTIME_PERMISSIONS` theo union cả UID — đo được trong `docs/research/stagelight-app-manager.md`); AppOps gắn quyền đổi mode qua `AppOpsManager.setMode`. Không exec shell `pm` như Stagelight. Quyền + AppOps gắn quyền là seam dùng chung `core/permissions` (Hub + Ứng dụng cùng dùng).
- Trang AppOps đầy đủ: đọc mọi op của package qua `getOpsForPackage` (reflection, API @hide) với tên op từ `opToName`; đổi mode Cho phép/Bỏ qua/Mặc định/Từ chối/Chỉ nền trước qua `setMode` với `MANAGE_APP_OPS_MODES`; Nhóm sống còn chỉ xem.
- Miễn trừ tối ưu pin: đọc qua `PowerManager.isIgnoringBatteryOptimizations`; đặt qua whitelist `IDeviceIdleController` (`add/removePowerSaveWhitelistAppName`, reflection, UID 1000); Nhóm sống còn chỉ xem.
- Manifest thêm đúng hai quyền signature: `GET_APP_OPS_STATS`, `MANAGE_APP_OPS_MODES` — tự granted theo mô hình quyền cấp sẵn (spec system-permissions, ADR-0022). Android 9 không có package visibility filtering nên không cần `QUERY_ALL_PACKAGES`; không dùng `REQUEST_INSTALL_PACKAGES` vì cài silent đi qua `INSTALL_PACKAGES`.
- Tự cấp quyền runtime chỉ khi cài MỚI (fresh install) qua Hub và qua modal APK; khi cập nhật phiên bản không đụng trạng thái quyền. Nút "Cấp tất cả quyền còn thiếu" thủ công luôn có trong trang quyền của từng app.
- Chữ ký app trong pane chi tiết: đọc `GET_SIGNATURES`, vân tay SHA-256; nhãn "Platform" khi khớp chữ ký package `android` của firmware, ngược lại "Custom" kèm CN chứng chỉ. Chữ ký + trạng thái pin đọc nền trên executor cùng chữ ký (binder I/O không chạy trên main thread).
- Modal APK: nhận VIEW cho `application/vnd.android.package-archive` và các mime xapk/apkm mà Stagelight từng nhận; modal hiển thị tên, package, phiên bản, signer, danh sách quyền; cài silent không dialog hệ thống; huỷ được ở mọi bước trước khi commit; sau cài thành công tự cấp quyền theo quy tắc trên.
- Nhóm sống còn khoá tuyệt đối chỉ-đọc: SystemUI, `com.android.car` + car services, HVAC, launcher Flyme, dialer/Telecom, `com.flyme.auto` core service, Stagelight và Coon — blocklist cứng trong feature, không công tắc nâng khoá; Stagelight thuộc nhóm này nên không có đường disable trong UI; adb là đường thoát khi cần can thiệp sâu.
- Xác nhận: force stop, disable/enable, Gỡ cập nhật, gỡ app, clear data/cache — mỗi thao tác một dialog riêng ghi rõ hậu quả; sau khi commit không rollback.
- Stagelight: giữ nguyên enabled như firmware xuất xưởng, không persist nguồn trạng thái nào; Coon đăng ký intent-filter APK nên resolver hiện khi cả hai cùng bật, đường cài từ file manager luôn có nơi tiếp nhận.
- Gỡ cập nhật app hệ thống về bản `/system` thực tế của firmware hiện tại, không tải APK factory để ghi đè (giữ nguyên tắc production-spec Hub và ADR-0029); không cho gỡ bỏ hoàn toàn app hệ thống khỏi HU; tiếp tục chặn mọi thao tác của Coon lên chính package `app.coon`.

## Testing Decisions

- JUnit4 thuần JVM, fake tự viết; seam test là model entry/action + gate nhóm sống còn + luồng xác nhận và auto-grant, không test API framework.
- Test bắt buộc: blocklist chặn mọi thao tác phá hủy lên toàn bộ nhóm sống còn (kể cả Stagelight và `app.coon`); mỗi thao tác phá hủy phải đi qua xác nhận; auto-grant chỉ chạy ở fresh install, không chạy khi cập nhật; trang quyền phân loại đúng runtime vs AppOps gắn quyền; chữ ký + miễn trừ pin đọc nền trên executor, không chặn main thread.
- Không unit test PackageInstaller/AppOps thật; thao tác thật, intent từ file manager, disable Stagelight, visual ngày/đêm, lifecycle và hiệu năng nghiệm thu trên emulator + HU thật theo `docs/emulator-IHU689G.md`; build/emulator không thay thế nghiệm thu thiết bị.
- `./gradlew check` xanh trước commit; review diff theo `docs/code-review-checklist.md` vì feature chạy trên HU.

## Out of Scope

- Install over Wi-Fi của Stagelight.
- Vô hiệu Stagelight từ UI của Coon (Stagelight giữ enabled; đường thủ công là adb `pm disable-user`; khi cùng bật, resolver hiện cho intent APK).
- Gỡ bỏ hoàn toàn app hệ thống khỏi HU hoặc đụng `/system` (phẫu thuật firmware).
- Công tắc nâng khoá nhóm sống còn qua Chế độ nhà phát triển.
- Ép Coon thành trình xử lý mặc định ngoài intent-filter (không set preferred activity; khi cả Coon và Stagelight cùng bật, hệ thống hiện resolver cho người dùng chọn).
- Quản lý app theo user/profile khác user 0.

## Further Notes

- Cơ sở kỹ thuật (decompile Stagelight, cơ chế cấp quyền Android 9 cho UID 1000, bằng chứng pm grant) nằm ở `docs/research/stagelight-app-manager.md`.
- Quyết định thay thế và trade-off: ADR-0030; liên quan ADR-0024 (commit không rollback), ADR-0029 (Gỡ cập nhật về bản gốc firmware), ADR-0022 (quyền cấp sẵn).
- Thuật ngữ mới: Ứng dụng, Stagelight, Nhóm sống còn — đã vào GLOSSARY.
- Implementation issues đã tách tại `.scratch/apps-manager/issues/01`–`10` (dependency order, ticket 01 và 02 có thể bắt đầu ngay).

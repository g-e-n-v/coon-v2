# Nghiệm thu signing và permissions giống Coon lab

Ngày 2026-11-09, hoàn tất kiểm tra trên IHU689G khoảng 21:25 +07:00. Thực hiện theo yêu cầu đồng bộ signing/permissions với Coon lab và cài lên HU. [ADR-0021](adr/0021-platform-system-uid.md) ghi mô hình được chọn; [audit](research/coon-install-signing-permissions.md) là snapshot trước chuyển đổi, không phải trạng thái cài hiện tại.

## Trạng thái cuối: gỡ lab và dùng `/system/app/Coon`

Theo yêu cầu tiếp theo ngày 2026-11-09, đã gỡ bản cập nhật `vn.coon.app` bằng Package Manager, clear dữ liệu lab và force-stop. Xóa APK lab nền đã xác minh hash khỏi `/system/app/Coon`, xóa thư mục rỗng đó rồi đổi `/system/app/CoonCurrent` thành `/system/app/Coon`; không thay nội dung APK hiện tại. Đã chạy `restorecon`, sync và reboot để Package Manager loại package lab và nhận đường dẫn mới. Lần remount ro trước reboot báo resource busy; sau reboot đã kiểm tra trực tiếp `/system` trở lại ro.

Kết quả cuối sau reboot:

- `pm path app.coon` trả **`package:/system/app/Coon/Coon.apk`**, package UID1000, flag `SYSTEM`, không `UPDATED_SYSTEM_APP` hoặc `DEBUGGABLE`.
- SHA-256 APK giữ nguyên `b9986c036790725a369d60d6a4ce1ef54336792b5d9be04f1c55cf47fe0fe367`; đủ 25/25 requested permissions granted.
- `pm list packages -u vn.coon.app` không trả package; cả CE/DE data của lab không còn. `/system/app/CoonCurrent` không còn.
- `/system` read-only, SELinux Enforcing. Mở `app.coon/.MainActivity` thành công, process còn chạy và bounded log không thấy fatal exception.

Các giai đoạn dưới giữ lại diễn biến lịch sử; không dùng đường dẫn `CoonCurrent` hoặc nhận xét còn giữ lab bên dưới làm trạng thái hiện tại.

## Cài thành system app sau yêu cầu bổ sung

Ngày 2026-11-09 khoảng 21:31 +07:00, theo yêu cầu rõ ràng cài Coon hiện tại thành system app và cho phép xóa dữ liệu, đã đưa cùng APK release platform vào `/system/app/CoonCurrent/Coon.apk`. Không đè `/system/app/Coon` vì đó là package lab `vn.coon.app` khác.

Đã remount `/system` sang rw trên HU có root sẵn, tạo thư mục owner/group `0:0`, mode `0755`, APK `0644`, chạy `restorecon` cho label `u:object_r:system_file:s0`, đối chiếu hash rồi sync và remount về ro. Sau đó gỡ bản `/data/app` của **chỉ `app.coon`**, xóa dữ liệu qua uninstall, reboot HU để Package Manager quét bản system. Không thay Package Manager settings, không tắt SELinux hay verified boot.

Kết quả đọc lại sau reboot:

```text
pm path app.coon=package:/system/app/CoonCurrent/Coon.apk
codePath=/system/app/CoonCurrent
userId=1000
sharedUser=android.uid.system/1000
pkgFlags=[ SYSTEM HAS_CODE ALLOW_CLEAR_USER_DATA ]
/system mount=ro
SELinux=Enforcing
process domain=u:r:system_app:s0
```

Không có `UPDATED_SYSTEM_APP` hoặc `DEBUGGABLE`; đây là **system app thực**, không chỉ UID1000 trong data. Hash APK system khớp artifact ở mục Build. Kiểm tra đủ **25/25 requested permissions granted** sau reboot, không cần cấp thêm lần này. Mở `app.coon/.MainActivity` trả `Status: ok`, `TotalTime: 356 ms`; process còn chạy, bounded log theo PID không thấy `FATAL EXCEPTION`. Giữ nguyên bản lab, không gỡ package `vn.coon.app`. Các mục cài `/data/app` phía dưới là giai đoạn trước yêu cầu bổ sung này.

## Cấu hình đã đồng bộ

- Giữ package `app.coon`, versionCode 1, versionName `0.1.0`, SDK min/target 28. Không thay package lab `vn.coon.app`.
- Manifest dùng shared UID `android.uid.system`, đủ 19 permission lab và giữ sáu quyền riêng của Coon: `CAR_EXTERIOR_ENVIRONMENT`, `CAR_TIRES`, `CAR_MILEAGE`, `CAR_ENERGY`, `CAR_INFO`, `ACCESS_COARSE_LOCATION`. Tổng cộng 25 requested permissions, không tính quyền thư viện tự sinh.
- `allowBackup=false` giống lab; không sao chép boot receiver, cleartext policy, UI hoặc tính năng quản lý package của lab.
- Release Gradle unsigned, không còn dùng keystore cá nhân `COON_STORE_*`. Script ký platform ngoài repo, scheme v2; ưu tiên release unsigned mới khi còn output signed cũ.
- Không thêm private key vào Git; chỉ đối chiếu public certificate fingerprint với APK framework lấy trực tiếp từ HU.

## Build và artifact

- `./gradlew check assembleRelease`: đạt.
- `git diff --check`: đạt.
- Artifact deploy: `build/outputs/apk/platform/release/Coon.apk`, 1.215.287 byte.
- SHA-256 file APK: `b9986c036790725a369d60d6a4ce1ef54336792b5d9be04f1c55cf47fe0fe367`.
- SHA-256 chứng thư: `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8`, khớp signer framework HU và lab `dist/Coon.apk`.
- `apksigner verify --verbose --print-certs`: một signer, v2=true, v1/v3/v4=false. Manifest trong APK cuối có đủ 25 quyền, system shared UID, không debuggable.

## Cài đặt và quyền thực tế

Bản cũ là UID10032, signer debug, không thể cập nhật giữ nguyên identity sang platform/shared UID. Trước chuyển đổi đã sao lưu APK và archive CE/DE vào `build/hu-before-platform-20261109-211741/`, không commit dữ liệu; archive 22 entry đã kiểm tra đọc được. Không phục hồi dữ liệu UID cũ vào UID1000.

Đã gỡ **chỉ** `app.coon`, sau đó cài APK platform bằng Package Manager, cả hai lệnh trả `Success`. Không gỡ/sửa lab, không remount, không sửa `/system`, không reboot và không chỉnh dữ liệu Package Manager.

Sau cài:

```text
package=app.coon
codePath=/data/app/app.coon-<random>
userId=1000
sharedUser=android.uid.system/1000
pkgFlags=[ HAS_CODE ALLOW_CLEAR_USER_DATA ]
SELinux=u:r:system_app:s0
SELinux mode=Enforcing
```

Đây là APK platform/shared UID cài trong `/data/app`, **không phải system preload hoặc priv-app**. Khác với lab live: lab đang là updated system app, bản nền `/system/app/Coon`, bản cập nhật trong `/data/app`. Không cần sửa partition để đồng bộ signer, UID và quyền theo yêu cầu.

APK kéo lại từ `pm path app.coon` có hash trùng artifact deploy và cùng signer platform. `dumpsys package app.coon` sau cài xác nhận 24/25 requested permissions trong tập granted (bao gồm tập quyền shared UID). `CAR_ENERGY` chưa granted, đã cấp bằng cơ chế runtime hợp lệ `pm grant app.coon android.car.permission.CAR_ENERGY`, sau đó kiểm tra lại đủ **25/25 granted**. Không ép grant signature/privileged.

Các quyền quan trọng đã thấy granted: `NETWORK_SETTINGS`, `WRITE_SECURE_SETTINGS`, `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `REBOOT`, `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION`, cùng normal/runtime permissions còn lại. Shared UID còn có các grant từ package khác; không diễn giải toàn bộ output shared UID thành các quyền manifest riêng của Coon.

`cmd package check-permission` không được hỗ trợ trên firmware này (exit 255); xác minh grant bằng package dump thay vì coi lỗi CLI là denied. `GET_USAGE_STATS` AppOp hiện mode default, lab cũng default; chưa xác minh usage API end-to-end và không tự bật AppOp. Permission granted không chứng minh mọi API tương ứng đã được nghiệm thu.

## Smoke test trên HU

- Mở `app.coon/.MainActivity` bằng `am start -W`: `Status: ok`; lần cold start sau cấp runtime permission `TotalTime: 306 ms`. Đây là một lần đo, không phải benchmark.
- Activity của Coon là resumed, process chạy với user `system`, SELinux domain `system_app`.
- Bounded log theo PID sau mở không thấy `FATAL EXCEPTION`. Không còn các lỗi tiền kiểm permission cho nhóm dữ liệu xe trong đoạn log đã đọc.
- Chính process Coon đọc được tire pressure cả bốn area, range, odometer và average fuel với status 0. Chỉ kiểm tra GET/callback tự nhiên, không thao tác chế độ lái, theme hoặc cấu hình xe.
- Vẫn thấy property chế độ lái `570491136` status 3; fuel level/capacity/fuel percentage/unit cũng có status 3 hoặc timestamp 0. Đây là availability/data-contract chưa được sửa trong nhiệm vụ signing, không tuyên bố tất cả tính năng đã hoạt động chỉ vì đủ quyền.

Không kiểm thử destructive API như reboot, cài/xóa app khác, clear data, đổi secure settings; không kiểm thử boot/factory reset, provisioning system image hay rollback thực tế. Coon được để mở sau kiểm tra.

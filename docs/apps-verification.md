# Nghiệm thu feature Ứng dụng (thay Stagelight) trên QEMU

Ngày 2026-11-19, nghiệm thu trên QEMU IHU689G (`adb 127.0.0.1:5555`, firmware thật `GEELY/full_IHU689G/IHU689G:9/PQ2A.190405.003`), build release platform-signed `build/outputs/apk/platform/release/Coon.apk` (1.72 MiB, signer SHA-1 `27196e38…`), cài bằng `adb install -r -g`. Bằng chứng ảnh tại `.scratch/apps-manager/qemu/`. Quyết định thay thế và giới hạn theo [ADR-0030](adr/0030-apps-feature-replaces-stagelight.md); hồ sơ này chứng minh hành vi runtime, không phải gate phát hành (gate hiệu năng ≤350 ms phải đo trên HU thật).

## Kết quả

### UI màn Ứng dụng — PASS

- Layout 2 cột kiểu Stagelight: card ~nửa chiều rộng (icon 56 trái + tên + package + "phiên bản · loại" + nút ⓘ phải), ripple/token Coon (`tile`, `border`, Lexend), placeholder icon Solar `ic_rail_apps_linear` khi thiếu icon. Lưới xuống hàng đúng 2 card/hàng; card lẻ cuối nhóm giữ nửa chiều rộng (`apps-2col-day.png`, `apps-2col-scrolled.png`).
- Ba nhóm theo loại app: Người dùng (7) → Hệ thống (cập nhật) (3) → Hệ thống (75), header kèm số lượng, đọc PackageManager khi mở màn (85 app khớp `pm list packages`).
- Night mode: `cmd uimode night yes` → nền tối token, chữ sáng, không lỗi tương phản (`apps-night.png`).

### Toggle Stagelight — PASS (bản toggle đã bị bỏ)

> Cập nhật 2026-11-19: UI đổi master-detail và toggle Stagelight bị bỏ (issue 08 wontfix, ADR-0030). Phần dưới là hồ sơ lịch sử của bản toggle trước khi bỏ; các ảnh `stagelight-*` không còn phản ánh UI hiện tại.

- Toggle trong header, đọc enabled state từ danh sách PackageManager (không persist nguồn thứ hai); ẩn khi Stagelight không cài.
- Tap tắt → dialog xác nhận riêng "Tắt App Manager?" với nội dung riêng nêu mất Dealer kiosk/widget (`stagelight-confirm2.png`); Xác nhận → `dumpsys` cho `enabled=3` (`COMPONENT_ENABLED_STATE_DISABLED_USER`), `cmd package query-activities` VIEW APK chỉ còn `app.coon` (`stagelight-disabled.png`, toggle OFF, card App Manager mờ).
- Tap bật → dialog "Bật lại App Manager?" → `enabled=0` (DEFAULT), resolver VIEW APK có lại App Manager. Toggle bật lại ngay (`stagelight-enable-confirm.png`).
- USER_DISABLED bền qua reboot là hành vi PackageManager; lần reboot giữ trạng thái chưa chạy trên QEMU lần này (mục còn chờ).

### Trang Quyền và truy cập — PASS

- Card Waze → ⓘ → modal chi tiết → "Quyền và truy cập": liệt kê quyền runtime kèm AppOps gắn quyền với trạng thái "Đã cấp · AppOps cho phép" (`waze-permissions.png`).
- Round trip qua UI: Thu hồi ACCESS_FINE_LOCATION → modal "Chưa cấp · AppOps chặn", `dumpsys` mất FINE + BACKGROUND khỏi granted list (`waze-revoked.png`); Cấp lại → `granted=true` cả hai trở lại (`waze-regranted.png`). Gọi thẳng PackageManager/AppOps API, không exec shell `pm`.
- Nhóm sống còn: card App Manager/Coon chỉ mở modal chi tiết read-only, không có nút phá hủy (đã thấy khi mở App Manager trong test toggle).

### Cài APK từ file manager — PASS (sau khi vá 1 bug core)

- Intent VIEW `file:///sdcard/sample-app.apk` + mime `application/vnd.android.package-archive`: hệ thống hiện resolver (App Manager và Coon đều nhận — đúng spec khi cả hai cùng bật) (`apk-resolver3.png`); chọn Coon → modal của Coon.
- Modal hiển thị đủ: tên (App Manager), package (`com.dmkcv.stagelight`), phiên bản (1.2), chữ ký (`CN=Android…`), vân tay SHA-256 (`c8a2e9bc…`), quyền khai báo, ghi chú "bản cập nhật — giữ nguyên trạng thái quyền" (`apk-modal-direct2.png`).
- Cài đặt → DONE "Đã cài App Manager" không cảnh báo (`apk-installed3.png`); `pm path` xác nhận.
- **Bug tìm thấy và vá trong core (ảnh hưởng cả Hub update):** trên Android 9 `SessionParams(MODE_FULL_INSTALL)` không bật `INSTALL_REPLACE_EXISTING` — mọi cài đè/cập nhật fail `INSTALL_FAILED_ALREADY_EXISTS`. Đã set cờ @hide qua reflection trong `PackageInstallerDataSource` (`enableReplaceExisting`); `pm install -r` đối chứng Success trước/sau vá.
- **Bug tìm thấy và vá trong holder:** intent APK nhận khi danh sách chưa load xong (state Loading) bị rơi — `openApk` giờ buffer vào `pendingApkUri` và tự phát sau khi danh sách sẵn sàng; hoạt động cả khi session tạo mới (CLEAR_TASK relaunch).
- XAPK/APKM: nhận mime, trích `base.apk` (hoặc apk lớn nhất) từ zip rồi cài; đường này chưa chạy thử với file bundle thật (mục còn chờ).

### Force stop / Gỡ cập nhật / Gỡ app / Clear data

- Các thao tác dùng đúng API platform đã khai (`forceStopPackage` reflection, disable-user, PackageInstaller uninstall, `clearApplicationUserData`, `deleteApplicationCacheFiles`) và gate Nhóm sống còn chặn mọi thao tác lên 17 package blocklist (test JVM `vitalGateBlocksEveryDestructiveOperation` + gate repository). Trên QEMU lần này chưa bấm từng thao tác phá hủy thật (mục còn chờ) để không phá trạng thái lab; modal xác nhận riêng từng thao tác đã qua review UI (Waze detail: Mở/Dừng cưỡng chế/Tắt/Gỡ/Xoá dữ liệu/Xoá bộ nhớ đệm, `waze-detail.png`).

### Cold start (tham khảo, không phải gate)

- QEMU `am start -W` sau force-stop, 5 lần: 448–470 ms, median 452 ms. Gate ≤350 ms chỉ có giá trị đo trên HU thật theo protocol ADR-0008/mục 8 `docs/architecture.md`; số QEMU chỉ để hồi quy.

## Logcat bounded

- Không FATAL EXCEPTION của `app.coon` trong toàn bộ phiên verify. `AppManager` khởi động service từ Stagelight lúc cài phát log riêng của nó, không thuộc Coon.

## UI master-detail (đợt 2, ngày 2026-11-19)

- Đổi bố cục theo yêu cầu: **trái = danh sách app (~400 px, icon + tên + package, nhóm theo loại, selected nổi accent), phải = panel chi tiết bo góc** — cùng ngôn ngữ layout với Cài đặt, icon Solar, token Coon.
- Panel phải gồm: header (icon/tên/package/version/loại/trạng thái), nhóm thao tác (Mở, Dừng cưỡng chế, Tắt/Bật, Gỡ cập nhật, Gỡ, Xoá dữ liệu, Xoá bộ nhớ đệm — Nhóm sống còn chỉ xem), và mục "Quyền và truy cập" với trạng thái 2 lớp runtime+AppOps, nút Cấp/Thu hồi từng quyền và "Cấp tất cả quyền còn thiếu".
- Verify QEMU: chọn Waze → quyền hiển thị kèm nút Thu hồi (`md-permissions.png`); placeholder khi chưa chọn (`master-detail.png`). Toggle Stagelight đầu cột trái đã bị bỏ theo issue 08 wontfix.
- Fix kèm theo: `select` giờ publish trạng thái loading quyền ngay khi chọn (trước đó quyền không render khi vào detail); modals chỉ còn confirm-op và APK (detail/quyền chuyển sang pane).

## Còn chờ

1. Reboot giữ trạng thái disable app thường (USER_DISABLED bền) — cần đợt reboot HU/lab kế tiếp. (Mục cũ "reboot giữ toggle Stagelight" hết áp dụng vì toggle đã bỏ — issue 08 wontfix.)
2. Cài APK mẫu mới (fresh install → tự cấp đủ quyền runtime, verify dumpsys 25/25 theo `system-app-auto-grant-verification.md`) — cần APK mẫu có quyền dangerous; đường bundle XAPK/APKM với file thật.
3. Bấm thật các thao tác phá hủy trên HU/lab: force stop (process kết thúc), disable/enable app ngoài, Gỡ cập nhật app hệ thống (về bản `/system`), gỡ app người dùng, clear data/cache.
4. Cold start gate ≤350 ms median 10 lần + đo trên HU thật; kiểm chứng khung nhìn first-frame usable.
5. Visual + hành vi trên HU thật (màn 1080p thật, ngày/đêm theo hệ thống xe).

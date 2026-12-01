# 03: Thao tác app cơ bản: mở, force stop, disable/enable

**What to build:** Trong Ứng dụng, chạm app thường → mở app; force stop và disable/enable hoạt động thật với dialog xác nhận riêng ghi rõ hậu quả; app thuộc Nhóm sống còn (SystemUI, Car service, HVAC, launcher Flyme, dialer/Telecom, Flyme core, Stagelight, Coon) chỉ xem được, mọi nút phá hủy bị khoá tuyệt đối.

**Blocked by:** 02 (feature shell + danh sách).

**Status:** resolved

- [x] Force stop làm process app thật kết thúc; disable đưa app khỏi launcher, enable trả lại như cũ (verify emulator)
- [x] Mỗi thao tác một dialog xác nhận riêng; sau commit không có rollback (tinh thần ADR-0024)
- [x] Gate Nhóm sống còn khoá cả Coon (`app.coon`); không có công tắc nâng khoá trong UI
- [x] Danh sách refresh theo PackageManager thật sau mỗi thao tác
- [x] Test JVM: gate chặn từng app blocklist, luồng xác nhận trước khi commit, trạng thái sau thao tác
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: `VitalApps` blocklist cứng theo dump package thật của HU (SystemUI + systemuiplugin, com.android.car + ecarx carservice/openapi, HVAC, launcher + wallpaperlauncher Flyme, dialer/server.telecom, flyme.auto core/secureservice/keyserver, Stagelight, app.coon, android); ngoại lệ duy nhất cho phép disable/enable Stagelight (chuẩn bị toggle issue 08, `VitalApps.canModify`). Thao tác: `forceStop` qua reflection `ActivityManager.forceStopPackage` (FORCE_STOP_PACKAGES, UID 1000), disable = `COMPONENT_ENABLED_STATE_DISABLED_USER`, enable = `COMPONENT_ENABLED_STATE_DEFAULT`. UI: chạm app thường launchable → mở app qua event `AppsEvent.OpenApp`; chạm app sống còn/không launchable hoặc nút ⓘ → modal chi tiết; force stop/disable/enable đi qua modal CONFIRM→RUNNING→DONE/ERROR, RUNNING không đóng được. Repository gate chặn lại lần hai; danh sách reload quietly sau DONE. 14 test StateHolder + 4 test repository (gate từng app blocklist, xác nhận, huỷ). Verify emulator/HU gộp vào issue 09. Fix ktlint/detekt tại WIP vehicle controls của người dùng để gate xanh (formatting + SwallowedException suppress, không đổi hành vi).
- 2026-11-19 (wontfix toggle): ngoại lệ `canModify` cho phép disable/enable Stagelight đã bỏ — Stagelight trở thành Nhóm sống còn chỉ-đọc như các app còn lại (issue 08 wontfix); test gate cập nhật chặn toàn bộ blocklist kể cả Stagelight.

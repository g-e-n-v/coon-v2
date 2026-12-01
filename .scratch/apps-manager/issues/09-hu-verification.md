# 09: Nghiệm thu HU + quality gate

**What to build:** Chạy đủ spec trên emulator và HU thật, ghi hồ sơ nghiệm thu: quản lý app, quyền, trang AppOps + miễn trừ pin, modal APK, visual ngày/đêm, cold start gate — rồi qua quality gate trước khi commit.

**Blocked by:** 04, 05, 06, 07, 08.

**Status:** ready-for-agent

- [ ] Kịch bản end-to-end trên HU: cài APK từ USB qua modal (app mới có đủ quyền), force stop/disable/Gỡ cập nhật/clear data thật, grant/revoke quyền thật, đổi mode AppOps + miễn trừ pin thật (toggle Stagelight đã bỏ — issue 08 wontfix)
- [ ] Factory reset/OTA không kiểm thử phá hoại; Stagelight giữ enabled nên không còn hành vi "toggle lại" cần ghi nhận
- [ ] Visual ngày/đêm theo chuẩn design system; giải pháp mật độ khớp Hub/Home
- [ ] Cold start đo lại trên HU đạt gate ≤350 ms; feature không đụng khởi động
- [ ] `./gradlew check` xanh; diff review theo `docs/code-review-checklist.md`, mục P0 không còn
- [ ] Hồ sơ nghiệm thu ghi docs theo mẫu các doc verification hiện có

## Comments

- 2026-11-19 (rework master-detail): UI đổi master-detail (danh sách trái + pane chi tiết phải); toggle Stagelight bỏ (issue 08 wontfix) nên mục reboot giữ USER_DISABLED của toggle không còn áp dụng; thay bằng AppOps + miễn trừ pin + chữ ký Platform/Custom (issue 10). Hành vi ảnh hưởng reboot còn lại: disable app thường (USER_DISABLED) verify trong kịch bản force stop/disable.
- 2026-11-19 (đợt QEMU): UI đổi layout 2 cột kiểu Stagelight (card icon + tên + package + meta, Solar icons, token Coon) trước khi nghiệm thu. Nghiệm thu trên QEMU theo `docs/apps-verification.md`: UI 2 cột + 3 nhóm + night mode PASS; toggle Stagelight qua UI PASS (disable-user `enabled=3`, resolver APK mất Stagelight, enable về `enabled=0`); trang quyền PASS (revoke/grant ACCESS_FINE_LOCATION round trip qua UI, verify dumpsys); modal APK PASS sau khi vá 2 bug: (1) core thiếu `INSTALL_REPLACE_EXISTING` trên Android 9 → mọi cinstall đè/update fail `ALREADY_EXISTS` (ảnh hưởng cả Hub update, đã set cờ @hide qua reflection), (2) intent APK nhận khi danh sách chưa load bị rơi (holder buffer `pendingApkUri`). `./gradlew check` xanh. Cold start QEMU tham khảo 448–470 ms (median 452), không phải gate. Còn chờ: reboot giữ USER_DISABLED, fresh-install app mẫu + auto-grant verify dumpsys, bấm thật force stop/Gỡ cập nhật/gỡ app/clear data, cold start gate ≤350 ms + visual trên HU thật.

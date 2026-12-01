# 08: Toggle vô hiệu Stagelight

**What to build:** ~~Toggle trong màn Ứng dụng vô hiệu/kích hoạt lại Stagelight bằng disable-user/enable~~ — BỎ sau khi UI đổi sang master-detail: Stagelight được đưa hẳn vào Nhóm sống còn chỉ-đọc, giữ nguyên enabled, không còn đường disable nào trong UI của Ứng dụng.

**Blocked by:** 03 (thao tác disable/enable + gate nhóm sống còn).

**Status:** wontfix

- [x] (lịch sử) Bản toggle đã chạy được trên QEMU: disable-user `enabled=3`, resolver APK mất Stagelight, enable về `enabled=0` — xem `docs/apps-verification.md`
- [x] Quyết định cuối: giữ Stagelight enabled; resolver hệ thống xử lý trùng intent APK (ADR-0030)
- [x] Dọn sạch code remnant: `AppSwitch`, `StagelightToggle`, `VitalApps.canModify` ngoại lệ Stagelight, dialog riêng, strings toggle — `./gradlew check` xanh

## Comments

- 2026-11-19: `StagelightToggle.state(apps)` đọc enabled từ danh sách PackageManager (đã refresh sau mỗi thao tác), không persist nguồn thứ hai; Stagelight không cài → ẩn toggle. UI: `AppSwitch` tự vẽ trong header Ứng dụng; flip → `requestAction(ENABLE/DISABLE, Stagelight)` đi qua đường CONFIRM chung (VitalApps chỉ mở đúng DISABLE/ENABLE cho Stagelight, mọi thao tác khác vẫn khoá). Dialog xác nhận riêng có nội dung riêng nêu mất Dealer kiosk/widget và đường quay lại. Disable-user bền qua reboot là hành vi PackageManager (USER_DISABLED), verify toggle + reboot trên HU gộp issue 09. 3 test mới (mapping + luồng disable/enable qua xác nhận + refresh).
- 2026-11-19 (wontfix): UI đổi master-detail, bỏ hẳn toggle; Stagelight trở thành app Nhóm sống còn chỉ-đọc như SystemUI/launcher. Coon + Stagelight cùng bật → hệ thống hiện resolver cho intent APK (đã ghi Out of Scope của spec). Lý do: reversible tuyệt đối, không đụng pm trên từng xe, giữ luồng Dealer kiosk/widget của Stagelight; ai cần Coon làm duy nhất thì adb disable. Toàn bộ code + strings + test của toggle đã xoá; ADR-0030 cập nhật theo.

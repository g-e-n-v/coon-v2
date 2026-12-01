# 04: Gỡ cập nhật, gỡ app người dùng, clear data/cache

**What to build:** Người dùng gỡ cập nhật app hệ thống về bản gốc firmware, gỡ app người dùng không còn dùng, và xoá data/cache của app — mỗi thao tác một dialog xác nhận riêng; danh sách cập nhật theo PackageManager thật sau thao tác.

**Blocked by:** 01 (core thao tác package dùng chung), 03 (screen thao tác + xác nhận).

**Status:** resolved

- [x] Gỡ cập nhật đưa app hệ thống về bản `/system` thực tế của firmware hiện tại, đúng định nghĩa Gỡ cập nhật; không tải APK factory để ghi đè, không gỡ bỏ hoàn toàn app hệ thống
- [x] Gỡ app người dùng hoạt động cho app bất kể có trong catalog Hub hay không
- [x] Clear data/cache hoạt động qua quyền UID 1000 đã khai
- [x] Gỡ đi qua core thao tác package dùng chung, không import feature Hub
- [x] Test JVM: luồng xác nhận từng thao tác, kết quả thất bại báo lỗi rõ không treo UI
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: Gỡ cập nhật + gỡ app người dùng đi qua `PackageInstallerDataSource.uninstall` của core (issue 01): uninstall của UPDATED_SYSTEM_APP tự đưa về bản `/system`, đúng hành vi đã characterization ở Hub; luồng bất đồng bộ commit-trả-sớm + receiver callback, `finish()` gỡ task trên main. Guard kiểu package trong repository: REMOVE_UPDATES chỉ cho UPDATED_SYSTEM, UNINSTALL chỉ cho USER (không consult catalog Hub). Clear data qua reflection `ActivityManager.clearApplicationUserData(pkg, null)` trả Boolean, clear cache qua `PackageManager.deleteApplicationCacheFiles(pkg, null)` (observer null có guard trong AOSP P); không exec shell `pm`. Modal chi tiết thêm nút Gỡ cập nhật (chỉ app hệ thống cập nhật), Gỡ ứng dụng (chỉ app người dùng), Xoá dữ liệu, Xoá bộ nhớ đệm — đều danger + dialog xác nhận riêng. 5 test repository (guards, clear routing, rejection); verify thật trên HU gộp issue 09.

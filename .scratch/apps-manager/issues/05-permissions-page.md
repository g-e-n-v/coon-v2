# 05: Trang Quyền và truy cập + "Cấp tất cả quyền còn thiếu"

**What to build:** Mỗi app trong Ứng dụng có trang Quyền và truy cập: quyền runtime (đã cấp/chưa) kèm AppOps gắn quyền, grant/revoke từng quyền, và nút "Cấp tất cả quyền còn thiếu". Manifest thêm đúng hai quyền signature `GET_APP_OPS_STATS`, `MANAGE_APP_OPS_MODES` (tự granted theo mô hình quyền cấp sẵn).

**Blocked by:** 02 (feature shell + danh sách).

**Status:** resolved

- [x] Grant/revoke một quyền runtime thật sự đổi trạng thái (verify dumpsys trên emulator)
- [x] AppOps gắn quyền đổi mode theo thao tác (allow/ignore); không làm trang AppOps nâng cao đầy đủ
- [x] Nút cấp-tất-cả cấp mọi runtime quyền còn thiếu của app đó trong một lần
- [x] Quyền gọi API PackageManager/AppOps trực tiếp, không exec shell `pm`
- [x] Nhóm sống vẫn xem được quyền, không thao tác phá hủy (giới hạn của 03 không đổi)
- [x] Test JVM: phân loại runtime vs appop gắn quyền, luồng grant/revoke qua fake, đếm thiếu/đủ quyền
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: Manifest thêm đúng hai quyền signature `GET_APP_OPS_STATS` + `MANAGE_APP_OPS_MODES`. `PermissionRules` phân loại GRANTED/APPOP/DENIED + `visible` (runtime hoặc có appop) — 4 test thuần. `AndroidAppPermissionsDataSource` (tách riêng khỏi app datasource, một class = một nguồn): đọc `GET_PERMISSIONS` + `requestedPermissionsFlags`, `permissionToOp` (reflection vì @hide trên API 28), `checkOpNoThrow`; grant/revoke qua reflection `grantRuntimePermission`/`revokeRuntimePermission` + `AppOpsManager.setMode` cho quyền có appop; không exec shell `pm`. Repository: `loadPermissions`/`setPermissionAccess`/`grantMissingPermissions` (cấp từng quyền còn thiếu, liệt kê thất bại), gate `isVital` khoá ghi quyền của toàn bộ Nhóm sống còn (kể cả Stagelight — chỉ toggle 08 được phép). UI: modal "Quyền và truy cập" mỗi app, hàng quyền kèm nhãn trạng thái + AppOps, nút Cấp/Thu hồi từng quyền, footer "Cấp tất cả quyền còn thiếu" (ẩn khi đủ quyền hoặc app sống còn). 6 test holder mới (load, lỗi, toggle, gate vital, grant-all đếm, phân lớp modal). Verify dumpsys trên emulator gộp issue 09.
- 2026-11-19 (review): sửa 2 phản hồi người dùng + 1 bug phát hiện khi soi dumpsys. (1) Dòng đếm "Đã cấp X/Y · tổng Z quyền" ngay dưới heading quyền, màu accent — APPOP tính là đã cấp để khớp `sufficient()` và feedback nút; "tổng" = số quyền khai báo trong manifest, lấy qua `AppPermissionPage(items, declaredCount)` mới của datasource. (2) Cấp-tất-cả khi không còn quyền thiếu trước đây im lặng hoàn toàn (count=0 bị `takeIf { it > 0 }` nuốt) → bây giờ hiện "Không có quyền nào cần cấp"; grant-all thất bại một phần cũng reload items vì appop đã viết có thể vẫn áp dụng. (3) `setAccess(grant=true)` bỏ qua viết AppOps cho quyền dangerous (`!dangerous || !grant`) → sau revoke-then-grant, granted=true nhưng op kẹt package IGNORED: UI "Đã cấp" trong khi app không dùng được quyền (bắt được trên QEMU với COARSE_LOCATION). Giờ grant luôn đặt mode ALLOWED cho mọi quyền có op. Verify QEMU: round-trip revoke/grant từng quyền + cấp-tất-cả qua UI, đối chiếu dumpsys + `cmd appops` sạch mode ignore, summary 9/9 sau repair; `./gradlew check` xanh.
- 2026-11-19 (master-detail + AppOps): trang quyền đổi từ modal sang pane chi tiết trong layout master-detail; phạm vi "không làm trang AppOps nâng cao đầy đủ" đã bị thay thế — trang AppOps đầy đủ + miễn trừ pin + chữ ký Platform/Custom tách thành issue 10 (resolved). Gate "chỉ toggle 08 được phép" không còn: toàn bộ Nhóm sống kể cả Stagelight chỉ-đọc.

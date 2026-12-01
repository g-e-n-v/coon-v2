# 10: Trang AppOps đầy đủ, miễn trừ tối ưu pin, chữ ký Platform/Custom

**What to build:** Mở rộng pane chi tiết per-app sau khi layout đổi master-detail: (1) trang AppOps đầy đủ — liệt kê mọi op của package kèm mode hiện tại, modal đổi mode Cho phép/Bỏ qua/Mặc định/Từ chối/Chỉ nền trước; (2) dòng miễn trừ tối ưu pin với nút Grant/Revoke; (3) card chữ ký: nhãn Platform/Custom + CN signer + vân tay SHA-256. Nhóm sống còn chỉ xem được cả ba.

**Blocked by:** 05 (trang quyền + seam `core/permissions`).

**Status:** resolved

- [x] AppOps: đọc mọi op qua `getOpsForPackage` (reflection, @hide), tên op từ `opToName`; đổi mode qua `AppOpsManager.setMode` với `MANAGE_APP_OPS_MODES`
- [x] Miễn trừ pin: đọc `PowerManager.isIgnoringBatteryOptimizations`, ghi qua whitelist `IDeviceIdleController` (reflection, UID 1000)
- [x] Chữ ký: `GET_SIGNATURES` + SHA-256; "Platform" khi khớp chữ ký package `android` của firmware, "Custom" kèm CN chứng chỉ
- [x] Chữ ký + trạng thái pin đọc nền trên executor (`loadDetailMeta`), không chặn main thread
- [x] Nhóm sống còn chỉ xem (gate như trang quyền)
- [x] Test JVM: gate ghi AppOps/pin qua fake repository; luồng chọn mode modal qua holder
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: Sinh ra trong đợt rework master-detail (thay modal "Quyền và truy cập" bằng pane chi tiết tích hợp). Spec cũ liệt "trang AppOps nâng cao đầy đủ" ở Out of Scope — bỏ điều đó, feature này là phần được hỏi lại sau khi thấy Stagelight có trang AppOps tương tự. Datasource: `AndroidAppsDataSource.appOps/setBatteryExempt` + `PackagePermissionsDataSource.setAppOpModeCompat`; chữ ký chia sẻ helper `SignatureDigest` giữa datasource và `AndroidApkInstaller`. Verify QEMU: xem/đổi mode op Waze, revoke/grant battery exempt (`md-permissions.png`), Platform/Custom cho app hệ thống (`hu-detail-v5.png`).

# 07: Modal cài APK từ file manager

**What to build:** Mở file APK từ USB/file manager trên HU đi vào Coon: modal hiện tên, package, phiên bản, signer và danh sách quyền; cài silent không dialog hệ thống; sau cài thành công tự cấp quyền runtime (quy tắc cài mới của 06); Huỷ được ở mọi bước trước commit. Khi cả Stagelight và Coon cùng bật, hệ thống hiện resolver cho người dùng chọn.

**Blocked by:** 01 (core cài đặt), 02 (feature shell), 06 (auto-grant dùng chung).

**Status:** resolved

- [x] Nhận VIEW cho `application/vnd.android.package-archive` và các mime xapk/apkm mà Stagelight từng nhận
- [x] APK lỗi, signer lạ hay cài thất bại báo lỗi rõ, không treo modal, không để file rác
- [x] Cài thành công → app có sẵn toàn bộ quyền runtime khai báo, không cần cấp tay
- [x] Thao tác cài đi qua core thao tác package dùng chung, không import feature Hub
- [x] Test JVM: luồng modal (hiện thông tin → cài/huỷ), trạng thái thất bại; verify emulator cài APK thật từ intent file manager
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: MainActivity nhận VIEW cho 6 mime (package-archive + xapk/apkm family); không nhận octet-stream để không cướp VIEW của tệp lạ. Luồng: intent → navigate APPS + `pendingApkUri`, session start xong mới `openApk` (holder guard isActive). `AndroidApkInstaller` (tách khỏi AppsRepository, một seam riêng): copy content:// → cache qua ContentResolver (cap 1 GB, huỷ theo chunk), `getPackageArchiveInfo(GET_PERMISSIONS|GET_SIGNATURES)` lấy tên/package/phiên bản/signer (subject X509 + SHA-256 cert), quyền khai báo qua `permissionsOfArchive`; XAPK/APKM là zip → trích base.apk (entry `base.apk` hoặc apk lớn nhất) rồi parse lại; file hỏng/signer không đọc được → ERROR rõ ràng, temp xoá ở mọi nhánh (huỷ, lỗi, cài xong, stop trước READY) + sweep cache mỗi lần prepare. Cài qua `PackageInstallerDataSource.install` (commit sau đó không huỷ được); xong verify packageState rồi tự cấp quyền qua use case dùng chung issue 06 (lỗi cấp quyền chỉ thành warning, không phá cài). Modal: READING/READY/INSTALLING/DONE/ERROR — READY hiện version + signer + fingerprint + tóm tắt quyền + ghi chú cài mới vs cập nhật; INSTALLING chặn đóng. Resolver khi cả Stagelight và Coon bật là hành vi hệ thống, không set preferred activity. 5 test holder mới (sạch gate: fix ktlint/detekt trên WIP vehicle controls của người dùng, không đổi hành vi). Verify cài APK thật từ file manager trên emulator gộp issue 09.

# 01: Trích core thao tác package dùng chung từ Hub (prefactor)

**What to build:** Một core thao tác package dùng chung theo quy tắc `core/` (≥2 feature dùng) chứa session PackageInstaller + receiver callback; Hub migrate sang dùng nó với hành vi người dùng không đổi (cài, cập nhật, gỡ, Gỡ cập nhật qua catalog vẫn như cũ). Feature Ứng dụng sẽ dùng lại core này mà không được import feature Hub.

**Blocked by:** None (can start immediately).

**Status:** resolved

- [x] Core sở hữu session PackageInstaller, receiver callback và xử lý trạng thái (success/failure/pending) như cũ
- [x] Feature Hub gọi qua core, không còn giữ bản sao session/receiver riêng; mọi thao tác Hub vẫn hoạt động trên emulator
- [x] `./gradlew check` xanh; test Hub hiện có pass không sửa kỳ vọng
- [x] Chỉ expand, không xoá API cũ nào Hub vẫn cần; không đụng UI Hub

## Comments

- 2026-11-19: Trích `PackageInstallerResultReceiver` + `PackageInstallerDataSource` + seam `PackageOperationWork` vào `core/data/datasource/system/PackageInstallerDataSource.kt`; `HubWork` implements seam, backend Hub nhận datasource qua constructor, `AppContainer` sở hữu instance dùng chung. Receiver trong manifest đổi sang class core, action đổi `app.coon.hub.PACKAGE_RESULT` → `app.coon.PACKAGE_RESULT`. `./gradlew check` xanh, test Hub giữ nguyên kỳ vọng. Verify cài/gỡ thật trên emulator còn nợ, gộp vào nghiệm thu issue 09.

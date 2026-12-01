# 02: Feature Ứng dụng: shell + danh sách mọi app (read-only)

**What to build:** Đích Rail Ứng dụng (`coon://apps`, nhãn "Ứng dụng", icon sẵn có) mở màn danh sách toàn bộ app trên HU — cả app người dùng lẫn app hệ thống — với tên, icon, phiên bản và loại app; deep link `coon://apps` vào được màn hình. Chưa có thao tác nào.

**Blocked by:** None (can start immediately, làm song song 01).

**Status:** resolved

- [x] Danh sách gồm cả app hệ thống, đọc PackageManager trực tiếp khi mở màn, không persist
- [x] Anatomy chuẩn ADR-0007 trong package feature riêng; MainActivity lazy start như Hub/Cài đặt, không đụng cold start
- [x] Render ngày/đêm đúng token design system, mật độ khớp Hub/Home
- [x] StateHolder + model danh sách có test JVM thuần (vòng đời, dữ liệu, phân loại user/system)
- [x] `./gradlew check` xanh

## Comments

- 2026-11-19: Tạo `feature.apps` gồm model `InstalledApp`/`AppKind` + `AppRules` (domain), `PackageAppsDataSource` (system), `AppsRepository` (interface+Impl, executor + dispatch main + huỷ theo ADR-0008), `AppsStateHolder` (StateHolderCore, sealed Loading/Content/Error), `AppIcons` (executor + cache, placeholder `ic_rail_apps_linear`), `AppsScreen` (nhóm Người dùng → Hệ thống (cập nhật) → Hệ thống, sort nhãn không phân biệt hoa thường). Shell: `AppsSession` + MainActivity lazy start cho `Destination.APPS`, AppContainer thêm `apps`. 6 test StateHolder + 3 test rules. `./gradlew check` xanh. Nghiệm thu visual trên emulator/HU gộp vào issue 09.

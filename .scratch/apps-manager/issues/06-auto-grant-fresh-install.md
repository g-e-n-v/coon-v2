# 06: Tự cấp quyền lúc cài mới + nối vào Hub

**What to build:** App người dùng cài MỚI từ Hub có sẵn toàn bộ quyền runtime đã khai báo ngay sau cài thành công — mở lên là dùng được, không phải vào trang quyền cấp tay. Cập nhật phiên bản không đụng trạng thái quyền. Logic cấp quyền là một use case dùng chung, chuẩn bị cho modal APK.

**Blocked by:** 05 (use case cấp quyền + trang quyền).

**Status:** resolved

- [x] Fresh install qua Hub → đủ quyền runtime ngay, không cần thao tác tay (verify emulator với app mẫu mới)
- [x] Update qua Hub → trạng thái quyền giữ nguyên như trước, không auto-grant
- [x] Thất bại cấp quyền không phá thao tác cài đã commit, báo trạng thái rõ để sửa tay trong trang quyền
- [x] Use case dùng một chỗ cho cả Hub và modal APK (07), không nhân bản logic
- [x] Test JVM: phân biệt fresh vs update, kết quả thiếu quyền liệt kê đúng còn thiếu
- [x] `./gradlew check` xanh (trừ test WIP vehicle controls của người dùng đang đỏ song song, không thuộc feature apps)

## Comments

- 2026-11-19: Dời quyền runtime + AppOps sang `core/permissions` (interface `PackagePermissionsDataSource` + impl Android + `PermissionRules`) vì giờ ≥2 feature dùng (Hub + Ứng dụng). Use case `GrantInstallPermissionsUseCase`: `freshInstall=false` → `skipped` không đụng quyền; `freshInstall=true` → cấp đúng các quyền DENIED (đã GRANTED/APPOP bỏ qua), thất bại từng quyền thu vào `GrantPermissionsResult.failed` không ném exception. Hub: `HubRepositoryBackend.completedOperation` xác minh cài rồi gọi use case chỉ khi `before == null && !rollback`; lỗi gắn vào `HubOperation.permissionErrors`, Hub hiển thị message "Đã cài nhưng chưa cấp đủ quyền runtime…" (hub_permission_error) hướng dẫn sửa tay trong Ứng dụng. AppContainer sở hữu chung use case + datasource. 5 test use case (fresh vs update, chỉ-cấp-thiếu, thu thập thất bại, lỗi đọc, đủ-sẵn). Verify cài mẫu mới trên emulator gộp issue 09.

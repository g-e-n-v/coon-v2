# Quyền của Coon là quyền cấp sẵn — xoá luồng xin quyền runtime

Status: ready-for-agent

## Problem Statement

Coon là app đồng hành chạy trên HU với tư cách system app (ADR-0021): package dùng shared UID hệ thống (UID 1000), APK ký platform key khớp firmware. Với tư cách đó, Android 9 tự cấp mọi quyền Coon yêu cầu, nhưng code hiện tại vẫn mang luồng xin quyền runtime của app thường: một quyền car được xin lại lúc mở app, một sự kiện xin quyền vị trí nằm trong hàng đợi sự kiện của Home kèm cờ "đã xin một lần" lưu riêng, và Activity có nhánh xử lý kết quả xin quyền. Các luồng này là dead code trên HU vì quyền đã có trước khi UI mở, gây nhầm cho người viết tính năng mới: không rõ nên xin quyền hay giả định đã có, và dễ ai đó thêm lại dialog hoặc cấu hình default-permissions XML không có tác dụng.

## Solution

Chuẩn hoá mô hình "quyền cấp sẵn": mọi quyền Coon khai báo được nền tảng cấp tự động (quyền signature nhờ chữ ký platform lúc scan; quyền runtime nhờ boot scan cho package có appId dưới ngưỡng app thường; luồng dev cài kèm cờ grant-at-install để có ngay trước reboot đầu). Code mới giả định quyền đã granted, chỉ kiểm tra để degrade có kiểm soát khi bị thu hồi. Xoá sạch nhánh xin quyền runtime. Ghi mô hình này vào một spec chuẩn và một ADR để mọi tính năng sau tuân thủ.

## User Stories

1. As a developer adding a new Feature, I want to call protected APIs directly without writing permission-request flows, so that feature code stays focused on behavior.
2. As a developer, I want one documented place that explains how each permission of Coon gets granted, so that I don't re-derive Android 9 policy every time.
3. As a driver on the HU, I want vehicle data available immediately after boot without any permission popup, so that glanceable info works the moment I sit down.
4. As a driver, I want Coon to never interrupt me with permission dialogs, so that interaction stays glanceable and safe while driving.
5. As a developer reviewing a diff, I want an explicit rule that forbids permission dialogs, so that review can reject dead permission code in seconds.
6. As a maintainer, I want the runtime request code removed rather than left as dead branches, so that the codebase reflects the platform contract.
7. As a fleet owner, I want grants restored automatically after factory reset, so that no manual provisioning step is needed per vehicle.
8. As a developer running the emulator, I want install-time grants so that emulator behavior matches the HU without waiting for a reboot.
9. As a developer, I want predictable behavior when a grant is revoked, so that features degrade with diagnostics instead of crashing.
10. As an agent implementing tickets, I want a table classifying each declared permission by how it is granted, so that I can predict grant behavior per permission.
11. As a security reviewer, I want the privilege surface tied to actually-used permissions only, so that undeclared or unused access never ships.
12. As a security reviewer, I want AppOp-backed permissions flagged separately, so that usage-stats APIs are not assumed granted like runtime ones.
13. As a developer onboarding to the repo, I want an ADR explaining why requestPermissions is banned here, so that I don't "fix" the absence of dialogs as a bug.
14. As a developer writing tests, I want the event-queue tests to reflect the policy (no permission event), so that the suite pins the real contract.
15. As an integrator deploying firmware updates, I want the model documented against the firmware's actual permission definitions, so that an OTA protection-level change is caught by the verification step instead of silently breaking data sources.

## Implementation Decisions

- Coon chạy với shared UID hệ thống, APK ký platform khớp firmware theo ADR-0021; đây là điều kiện nền của toàn mô hình và không đổi trong spec này.
- Nền tảng Android 9 cấp mọi permission runtime của package có appId dưới ngưỡng app thường ngay trong boot scan, bất kể APK nằm trong system image hay ở data; chỉ lời thu hồi có ghi nhận chặn việc cấp lại ở các boot sau.
- Quyền signature/privileged/normal được cấp lúc scan nhờ chữ ký platform; nhóm runtime gồm quyền vị trí, quyền storage và `CAR_ENERGY` (dangerous trên AOSP 9 và khớp hành vi đo được trên HU); `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION` là system|signature, `CAR_EXTERIOR_ENVIRONMENT` và `CAR_INFO` là normal trên AOSP — Coon thoả cả ba nhóm nhờ tư cách system app.
- Cấm mọi hình thức xin quyền runtime: gọi requestPermissions, hiện dialog quyền, lưu trạng thái "đã xin quyền", hoặc dựng nhánh UX chờ cấp quyền.
- Đã xoá: yêu cầu quyền car trong onCreate của shell Activity, sự kiện xin vị trí trong hàng đợi sự kiện Home cùng cờ "một lần", nhánh xử lý kết quả xin quyền của Activity.
- Nghi thức degrade: checkSelfPermission chỉ dùng để log diagnostic và bỏ qua nguồn dữ liệu, theo mẫu hiện có của datasource kết nối (try/catch từng nguồn, giữ giá trị trước đó) và datasource trạng thái xe (lọc property trước khi GET).
- default-permissions XML bị loại khỏi mô hình: nền tảng loại package appId đặc biệt khỏi nhánh này, nên file đó là cấu hình chết cho Coon.
- pm grant chỉ hợp lệ cho permission runtime/development; không dùng để bù permission signature, và nghiệm thu vẫn dùng nó khi cần khôi phục một quyền runtime thiếu.
- Luồng cài dev dùng cờ grant-at-install; lệnh cài tay trên HU theo AGENTS.md cũng dùng cờ đó.
- PACKAGE_USAGE_STATS cần bật AppOps riêng nếu sau này có Feature dùng API usage stats; không tính là quyền được cấp qua các cơ chế trên.

## Testing Decisions

- Chỉ test hành vi quan sát được từ bên ngoài: hàng đợi sự kiện Home qua nextEvent/acknowledge, không test chi tiết nội bộ của holder.
- Prior art: HomeStateHolderTest và HomeConnectivityTest đã có test vòng đời sự kiện (giao hàng đợi, acknowledge sau stop đồng bộ, thứ tự sự kiện, hàng đợi rỗng sau stop); đã cập nhật bỏ kỳ vọng sự kiện xin quyền và giữ nguyên các thuộc tính còn lại của hàng đợi.
- Giữ test chống late-result và stop đồng bộ của lifecycle (HomeSessionLifecycleTest) — không thêm seam test mới; seam duy nhất là EventQueue + state đã có.
- Không viết unit test cho checkSelfPermission (API framework); độ phủ grant thực tế do nghiệm thu trên HU đảm nhận bằng dumpsys (so số requested granted N/N) như hồ sơ nghiệm thu hiện có.

## Out of Scope

- Đổi tập 25 quyền hiện có hoặc thêm quyền mới chưa có Feature dùng ngay.
- Chuyển vị trí cài sang priv-app kèm allowlist privileged.
- Cơ chế bật AppOps cho PACKAGE_USAGE_STATS (làm kèm Feature dùng nó).
- Đổi protectionLevel quyền car trên firmware (thuộc OTA vendor); spec chỉ ghi nhận hành vi đo được và yêu cầu cập nhật khi OTA đổi.

## Further Notes

- Hồ sơ nghiệm thu grant trên HU (25/25 granted, một quyền car được cấp tay như tiền lệ) đã có trong docs; spec không thay đổi kết luận đó, chỉ chuẩn hoá quy tắc phát sinh.
- Nghiên cứu nguồn sơ cấp Android 9 cho cơ chế tự grant và giới hạn pm grant nằm ở `docs/research/system-app-auto-grant-verification.md`, kèm giới hạn `pm grant` trong tài liệu research android-9 hiện có.
- GLOSSARY không thêm thuật ngữ mới; dùng lại vocabulary hiện có (HU, Coon, Feature).
- Spec thay thế chính sách "hỏi một lần" của quyền vị trí ghi trong spec home-connectivity cũ; các kết luận UX khác của spec đó giữ nguyên.

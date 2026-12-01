# Điều khiển xe trên Home dùng hợp đồng VehicleLink với logical ID đã verify trên HU

5 tile Điều khiển xe (Hỗ trợ đổ đèo, Giữ phanh tự động, Tắt cân bằng điện tử, Đèn nội thất, Sạc không dây) đọc/ghi qua `VehicleLink` (ADR-0026) với hợp đồng pending/settle giống Điều hòa. Verify trên HU 2026-11-19 (đọc qua dump CarPropertyService + probe chỉ-đọc + route thực tế trong app):

- App KHÔNG dùng raw VHAL ID trực tiếp: framework CarPropertyService map raw → **logical ID** (app-facing). Đọc raw sẽ nhận về CarPropertyValue với `propertyId` đã bị map, route theo raw sẽ rớt âm thầm.
- ID đã verify (đọc + ghi xác nhận qua callback trên xe): HDC `537265408`, Auto Hold `537265152`, ESC sport `537002752`, Sạc không dây `637600000` area `5`, đèn viền `553979904`. Nguồn đối chiếu: `AutoFuncId`/`SafetyModule`/`WPCModule` decompile tại `.scratch/home-driving-modes/hu-debug/`.
- Nhiều switch là **Boolean**: gateway chuẩn hoá về 0/1 để giữ hợp đồng Int của `VehicleLink`.
- Ngữ nghĩa giá trị giữ nguyên panel OEM (không đảo), xác minh bằng đối chiếu dump UI panel Flyme với giá trị Coon đọc cùng thời điểm.
- Trạng thái khóa theo xe: Auto Hold trả status 1 (ACC/engine chưa đủ) và tile khóa; dome raw `557850729` bị gate config (status 3) trên xe này nên tile "Đèn nội thất" dùng đèn viền thay thế. Status != 0 không được bỏ qua để hiển thị giá trị (nhất quán ADR-0019).
- Tile Giao diện không thuộc nhóm này: ADR-0019/0026.
- Enable/disable theo panel OEM (`BaseFuncLiveData`): `mActive = (status == 0)` áp cho **mọi** tile — status 1 là gate ACC/engine khi tắt máy (Auto Hold là ví dụ rõ), status 3 là gate config. Tile disabled thì chặn toggle; giá trị hiển thị giữ last-known.
- Toggle optimistic giống panel: set giá trị mục tiêu ngay, timeout 3 s rồi đọc lại snap về giá trị xe; SET lỗi thì revert.
- Auto Hold phức tạp ở tầng adaptapi (không qua được từ Coon): GET kết hợp switch raw `557850763` + `AUTO_HOLD_SWITCH_STATUS` raw `557883745` (== 2 nghĩa là điều kiện chưa đáp → ép not-active, ví dụ cửa/đai an toàn); callback đăng ký cả hai signal. Framework chỉ expose logical `537265152` với status riêng, nên Coon thể hiện đúng theo status đó; tầng điều kiện chi tiết thuộc xe.

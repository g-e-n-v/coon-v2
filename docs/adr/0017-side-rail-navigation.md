# Side rail trái icon-only — navigation cấp app của Coon

Coon có nhiều feature cần điều hướng nhanh, và Flyme Auto đã chiếm cả hai mép ngang (status bar trên, dock dưới) nên bottom bar là pattern bị cấm. Chọn side rail trái cố định 120px, icon-only, đặt trong vùng app (giữa status bar và dock) làm navigation cấp app cho 5 đích: Trang chủ, Ứng dụng, Hub (label hiển thị "Cửa hàng"), Cài đặt, Thông tin xe.

## Quyết định

1. **Import pattern ngoài AAOS**: AAOS không có component rail cho app (chỉ có System rail của hệ thống, nằm đáy màn). Rail trái là pattern lấy từ Material 3 rail + tiền lệ rail trái trên xe thật (AOSP left system bar 96dp, RivianOS 2.0 vertical status bar, GM application tray). Top tabs theo AAOS bị loại vì tabs phải luôn nằm trong app bar và không đạt yêu cầu "đích hiện tại nhận ra trong 1 glance khi rail luôn hiện".
2. **Rail trong vùng app, không có TopBar chung**: prototype đặt rail từ y=0 đến mép trên dock giả lập; Home và các pane trống không render top bar. Trong app Android không vẽ dock giả lập, lấy inset system bars runtime để rail và pane chỉ chiếm vùng app thực sự. App không ẩn system bars (MainActivity bỏ `insetsController.hide`); pane co lại theo inset đã kiểm chứng trên device.
3. **Icon-only, không label, không collapse**: rail rộng 120dp, năm hàng full-width cao 88dp, cách nhau 12dp (gap chạm ≥ 24dp), căn giữa theo chiều dọc; icon Solar 40dp (linear/bold). Khi dựng app thật thêm contentDescription tiếng Việt cho mỗi đích.
4. **Rail transparent, không viền phải**: pane bên phải rail không trôi dưới rail; nền gradient ngày/đêm xuyên suốt rail và pane, không cần scrim/blur.
5. **Active state theo prototype**: icon Solar đổi linear→bold và màu muted→ink, đặt trên tile kính mờ 76×76dp bo góc 24dp; inactive không có nền, hover trong prototype web có nền nhẹ. Trên Android, selection theo route hiện tại và giữ tile khi chọn.

Chi tiết nghiên cứu: `docs/research/navigation-rail-car-ui.md`, `docs/research/side-rail-icon-only-layout.md`, `docs/research/rail-active-state.md`.

## Consequences

- `Cài đặt` trở thành feature thật mới (`app.coon.feature.settings`), nội dung stub để trống như prototype.
- Mỗi đích là một route thật + deep link `coon://home`, `coon://apps`, `coon://hub`, `coon://settings`, `coon://vehicle-info` theo scheme ADR-0011; prototype dùng path `/coon/` (không áp dụng cho app).
- Rail sống trong shell cấp app (`app/`), đọc system bar insets runtime, không hardcode 80/112; bốn pane feature giữ trống.
- Không a11y contentDescription ở prototype là chủ đích; app thật thêm đầy đủ (WCAG 1.1.1, 4.1.2).

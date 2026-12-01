# Modal Settings không đổi theme khi uiMode đổi khi đang mở

Status: ready-for-agent

## Mô tả

Mở một modal của Settings (chọn ngôn ngữ, chọn action phím vô lăng, xác nhận reset) rồi hệ thống đổi theme ngày/đêm → toàn app chuyển palette mới, **riêng modal giữ nguyên theme lúc mở**. Chiều day → night rất lộ: panel trắng + scrim day nổi giữa app nền tối.

Screenshot: `.scratch/screenshots/theme-flip-settings-modal-stale.png` (modal mở ở day, app đã sang night).

Lưu ý: chữ trong modal và panel cùng một snapshot nên **trong** modal vẫn đọc được; lỗi là modal lệch hẳn palette app, không phải chữ chìm vào nền như issue 01.

## Tái hiện

1. `sh scripts/run.sh`
2. Vào Settings → bấm hàng "Ngôn ngữ hệ thống" để mở modal
3. `adb shell cmd uimode night yes` (ngược mode hiện tại)
4. Nhận xét modal so với phần app xung quanh

## Nguyên nhân

- `SettingsModalView` (`src/main/java/app/coon/feature/settings/ui/SettingsModalView.kt`) quyết định toàn bộ màu (scrim `modalScrim`, panel `modalPanel`, chữ ink/muted, nút, accent check) **một lần trong `init`/khi `addOption`/`addFooterButton`**, không có API refresh.
- Modal được gắn lên `CoonStage` như overlay qua `SettingsModalHost.attach` — **không nằm trong** `SettingsScreen`.
- Chuỗi refresh khi `uiMode` đổi (`MainActivity.onConfigurationChanged` → `stage.refreshTheme()` + các screen) không đụng tới overlay: `CoonStage.refreshTheme()` chỉ refresh background + rail + statusBar; `SettingsScreen.refreshTheme()` không biết modal đang mở.

Đối chiếu: modal của Hub (`HubModalView`) cùng họ lỗi nhưng **tự hồi phục** vì `HubScreen.refreshTheme()` dựng lại modal; modal Settings thì không.

## Đề xuất hướng sửa

Một trong hai (chọn phương án sâu hơn nếu rẻ):

1. Đestroy/tạo lại modal khi theme đổi: `SettingsScreen.refreshTheme()` kiểm tra `modal != null`, đóng và dựng lại modal với state hiện tại (giống cách Hub đang làm).
2. Cho `SettingsModalView` API `refreshTheme()` và gọi nó cho modal đang mở từ `SettingsScreen.refreshTheme()`; `CoonStage.refreshTheme()` cũng cần chạm tới `overlay` hoặc điều phối qua host.

Phương án 1 đơn giản và khớp pattern Hub đã có.

## Điểm cần verify sau fix

- Modal mở ở day, flip sang night (và ngược lại): panel/scrim/chữ/nút đúng palette mới.
- State modal (option đang chọn, footer) không mất sau flip.
- Modal Hub vẫn hoạt động đúng như hiện tại.

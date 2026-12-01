# Hub card giữ màu chữ theme cũ sau khi đổi uiMode

Status: ready-for-agent

## Mô tả

Đang mở Hub, hệ thống đổi theme ngày/đêm → nền card tô lại đúng palette mới, nhưng **tên app, package name và dòng mô tả vẫn giữ màu mực của theme cũ** → chữ chìm vào nền.

Chiều night → day (đã chụp lại được): chữ sáng `0xE7E9EE`/muted trên card trắng day, gần như không đọc được. Chiều ngược day → night cùng cơ chế, chữ tối trên nền tối.

Screenshot: `.scratch/screenshots/theme-flip-hub-stale-day.png` (sau flip) so với `theme-flip-hub-night-reference.png` (trước flip, chữ đọc rõ).

## Tái hiện

1. `sh scripts/run.sh` (emulator `coon-ihu689g`)
2. Vào Hub (tile thứ 3 trên rail), đợi danh sách card render
3. `adb shell cmd uimode night no` (hoặc `yes`, ngược mode hiện tại)
4. Chú ý tên/mô tả card

## Nguyên nhân

`HubCardView` (`src/main/java/app/coon/feature/hub/ui/HubViews.kt`) bake màu token vào view **một lần lúc `init`**:

- `titleText`/`packageText`/`summaryText` tạo qua `Context.hubText()` — set màu theo token tại thời điểm tạo.
- View kẻ ngang (divider) tạo với `coonTokens(context).border` lúc init.
- Icon card (`hubIcon`) tint `mutedInk` lúc tạo (trước khi bitmap thật về).

`HubScreen.refreshTheme()` gọi lại `bind(model)` cho từng card, nhưng `bind()` chỉ set lại `background`, text và dựng mới metadata/tags/footer — **không tô lại** 3 TextView trên, divider và icon fallback. `hubText()` không có đường refresh riêng.

## Đề xuất hướng sửa

Trong `bind()` (hoặc một `refreshTheme` của card được `HubScreen.refreshTheme()` gọi), tô lại bằng token hiện tại: màu chữ của `titleText`/`packageText`/`summaryText`, màu divider, tint icon fallback (chỉ khi chưa có bitmap). Chú ý giữ đúng logic muted/ink từng dòng.

## Điểm cần verify sau fix

- Flip night↔day nhiều lần khi Hub đang mở: chữ card luôn đúng palette, đọc rõ ở cả 2 mode.
- Metadata/tags/footer (đã đúng từ trước) không bị hồi quy.

# Theme refresh khi uiMode đổi

## Bối cảnh

Manifest khai báo `android:configChanges="...|uiMode|..."` nên Activity **không bị recreate** khi hệ thống đổi theme ngày/đêm (ADR-0019: palette hiệu dụng đến từ cấu hình Android). Toàn bộ view dựng bằng code phải tự tô lại màu qua chuỗi `MainActivity.onConfigurationChanged → stage/home/hub/settings .refreshTheme()`.

## Bất biến cần giữ

> Sau mỗi lần `uiMode` đổi, mọi view đang tồn tại (kể cả overlay gắn ngoài screen) phải hiển thị đúng palette của theme mới — không chỗ nào giữ lại màu snapshot lúc view được tạo.

Rà soát code + xác minh bằng mắt trên emulator cho thấy chuỗi refresh hiện **hụt** ít nhất 2 chỗ (xem `issues/`).

## Cách tái hiện nhanh (emulator)

```sh
sh scripts/run.sh                 # build + cài + mở app
adb shell cmd uimode night yes    # đổi theme khi app đang chạy
adb exec-out screencap -p > after.png
```

So với screenshot trong `.scratch/screenshots/`:
- `theme-flip-hub-stale-day.png` — Hub dựng ở night, flip sang day: tên/mô tả card vẫn màu mực night, chìm vào nền card trắng.
- `theme-flip-settings-modal-stale.png` — modal Ngôn ngữ mở ở day, flip sang night: cả modal giữ theme day giữa app night.

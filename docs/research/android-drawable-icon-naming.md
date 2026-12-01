# Đặt tên drawable icon Android cho rail

- **Ngày:** 2026-11-08
- **Câu hỏi:** `ic_` có bắt buộc không; đặt tên 10 vector rail sao cho dễ hiểu mà không nhầm nguồn glyph Solar và biến thể?
- **Phạm vi:** Quy ước tên resource; đổi tên file và tham chiếu Kotlin, giữ nguyên hình học icon. Đối chiếu [nghiên cứu bộ icon hiện có](ui-icon-set-candidates.md) và [rail prototype](../../prototype/src/ui/side-rail.tsx).

## Yêu cầu được tài liệu Android ghi rõ

- Vector XML nằm trong `res/drawable/filename.xml`; **filename (bỏ đuôi) là resource ID**, tham chiếu bằng `R.drawable.filename` hoặc `@drawable/filename`. `drawable` là loại resource, **không có namespace riêng cho icon hay vector**. Các thư mục drawable có qualifier dùng **cùng tên file** khi là alternative của cùng resource. [Android: Drawable resources](https://developer.android.com/guide/topics/resources/drawable-resource), [Android: App resources overview](https://developer.android.com/guide/topics/resources/providing-resources).
- Vector Asset Studio cho đổi tên resource và ghi rõ tên chỉ gồm **chữ thường, dấu gạch dưới, chữ số** ("lowercase characters, underscores, and digits only"). Ví dụ `ic_speedometer` là ví dụ của công cụ, **không phải quy định phải có `ic_`**. Không có quy tắc Android chính thức về tiền tố `ic_`, tên semantic, hay hậu tố trạng thái trong các tài liệu này. [Android: Vector Asset Studio](https://developer.android.com/studio/write/vector-asset-studio).

## Quy ước, không phải yêu cầu nền tảng

- `ic_` giúp phân biệt icon trong `R.drawable` nhưng chỉ là **quy ước dự án**. Tên theo chức năng đích đến giúp đọc call site; tên theo catalog giúp truy lại SVG gốc. Android không áp đặt chọn một trong hai. Tương tự, `_selected`/`_unselected`, `_filled`/`_outlined` chỉ là quy ước đặt tên cho file riêng, không phải cú pháp Android. Android có state-list drawable nhưng không quy định các hậu tố này. [Android: Drawable resources — State list](https://developer.android.com/guide/topics/resources/drawable-resource#StateList).
- Google Material Symbols dùng `FILL` (0/1) và style `Outlined`/`Rounded`/`Sharp`; đó là **tên/axis của bộ Material Symbols**, không phải quy tắc tên drawable. Với rail đang dùng **Solar**, `linear` và `bold` là cặp variant của **Solar** theo [quyết định icon của dự án](ui-icon-set-candidates.md), không nên đổi thành `outlined`/`filled` rồi ngụ ý chúng là Material Symbols hoặc giống hệt về hình học. [Google: Material Symbols guide](https://developers.google.com/fonts/docs/material_symbols).

## Quy ước áp dụng cho Coon

Dùng **`ic_rail_<đích đến>_<variant>.xml`**; tên semantic thể hiện màn hình, hậu tố `linear`/`bold` giữ đúng tên variant Solar. Cặp `linear`/`bold` hiện được rail dùng cho inactive/active; không dùng `_selected` vì đó là trạng thái sử dụng, không phải tên glyph gốc. Mapping provenance dưới đây giúp truy được icon gốc; tên resource không tự nó chứng minh path fidelity. [Rail prototype](../../prototype/src/ui/side-rail.tsx), [10 drawable hiện tại](../../src/main/res/drawable/).

| Đích đến | Tên đã áp dụng (`linear` và `bold` = hai file) | Glyph Solar gốc |
|---|---|---|
| Trang chủ | `ic_rail_home_linear/bold` | `solar:home-2-linear/bold` |
| Ứng dụng | `ic_rail_apps_linear/bold` | `solar:widget-linear/bold` |
| Cửa hàng | `ic_rail_hub_linear/bold` | `solar:shop-2-linear/bold` |
| Cài đặt | `ic_rail_settings_linear/bold` | `solar:settings-linear/bold` |
| Xe | `ic_rail_vehicle_info_linear/bold` | `solar:info-square-linear/bold` |

Dấu `/` trong bảng viết tắt **hai tên file riêng**, không nằm trong tên resource. Các tham chiếu `R.drawable` trong `CoonRail.kt` đã đổi đồng thời; vector path được giữ nguyên. Mapping này giữ rõ khác biệt giữa *ngữ nghĩa màn hình* (`apps`, `hub`, `vehicle_info`) và *tên glyph gốc* (`widget`, `shop-2`, `info-square`). Tên resource dùng `hub` (theo GLOSSARY), không dùng `store` — từ nằm trong danh sách _Avoid_.

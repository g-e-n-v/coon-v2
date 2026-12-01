# Active state cho rail icon-only — line→fill, pill, hay chỉ màu?

Research question: với rail icon-only không label, trạng thái active nên thể hiện thế nào — đổi icon line→fill, thêm background/pill sau icon, hay chỉ đổi màu icon? Mỗi hướng có nguồn chuẩn nào, xe thật làm kiểu gì? Nguồn primary, trích dẫn từng claim.

## Kết quả chính

| Nguồn | Active state quy định | Hướng |
|-------|----------------------|-------|
| **M2 bottom navigation** (m2.material.io/components/bottom-navigation, archived) | *"Bottom navigation uses **opacity and text** to show when a destination is active. **Inactive destination states are represented with reduced opacities; active states have full opacity**"*; active: *"color the icon and text label with the app's primary color"* (inactive 76% opacity) | **Chỉ màu + opacity** — không có fill swap trong spec |
| **M3 navigation rail/bar** (token md.comp.navigation-rail v0.192, material-web repo) | Active indicator pill **56×32px, corner-full, `secondary-container`**; icon active `on-secondary-container`, inactive `on-surface-variant`; **spec navigation không bắt buộc fill swap** — fill chỉ là axis tùy chọn: *"A fill attribute can be used to convey a state of transition, such as unfilled and filled states"* | **Pill background + đổi màu token**; fill = optional |
| **Apple HIG** (tab-bars + sf-symbols) | *"use the **fill variant to indicate selection**"*; *"an **iOS tab bar prefers the fill variant**, whereas a toolbar takes the outline variant"*; *"solid areas … making it a good choice for iOS tab bars and swipe actions and places where you use an **accent color to communicate selection**"* | **Fill swap + accent** — chuẩn Apple |
| **AAOS Tabs** (docs.partner.android.com/drivingux/automotive-os/components/tabs) | Phân biệt active/inactive **chỉ bằng màu/opacity**: active = **White** (night: White @88%), inactive = **White @56%** (night: @50%); không có guidance fill variant nào | **Chỉ màu + opacity** — tiền lệ xe chính thức |
| **WCAG 1.4.11** (Understanding non-text-contrast) | *"the visual effects which indicate state, such as whether a component is selected or focused, must also provide the minimum **3:1** contrast with the background"*; color-only hợp lệ nếu *"luminosity contrast ratio between the colors of the states differ by at least **3:1**"* | Ràng buộc chung mọi hướng |

## Đối chiếu với ràng buộc Coon

- **Thin UI (ADR 0013 + thin-ui research)**: chữ ký thị giác của Coon là icon MingCute line (stroke 6.25%). Fill swap đưa icon active sang weight nặng hơn — viętual đúng chuẩn Apple nhưng **phá nhất quán thin** trong cùng một rail (active nặng, inactive mảnh). MingCute có sẵn cặp `-line`/`-fill` cho mọi icon nên khả thi kỹ thuật (icon set research đã xác minh 4.526 glyph line+fill).
- **Pill M3 car-scale** (~88×72 radius 24–28 sau icon): tín hiệu mạnh nhất, nhưng thêm một khối hình học vào rail — ngược hướng "quiet" của top bar transparent hiện tại.
- **Màu + opacity**: khớp AAOS (tiền lệ xe), khớp M2, khớp triết lý thin, và là thứ user đã chọn ở Q6-v2 (c). Điều kiện duy nhất: chênh luminance active/inactive ≥ 3:1 hoặc thêm chỉ báo khác — với neutral ~56% opacity vs accent full, rơi vào khoảng đạt.
- **Night mode**: AAOS hạ trắng đêm (88%/50%) — Coon cần cặp giá trị day/night cho cả active lẫn inactive, không dùng opacity tuyệt đối 100% trắng đêm (glare, color.md).

## Sources

m2.material.io/components/bottom-navigation (archived), m2.material.io/design/interaction/states (archived), m1.material.io/components/bottom-navigation.html, m3.material.io/components/navigation-bar/guidelines, github.com/material-components/material-web tokens v0_192 (_md-comp-navigation-rail.scss, _md-comp-navigation-bar.scss) + docs/components/icon.md, github.com/androidx/androidx NavigationBarTokens.kt / NavigationRailColorTokens.kt, m2.material.io/design/iconography/system-icons (archived), m3.material.io/styles/icons/applying-icons, developer.apple.com/design/human-interface-guidelines/{tab-bars,sf-symbols}, docs.partner.android.com/drivingux/automotive-os/components/tabs, w3.org/WAI/WCAG21/Understanding/non-text-contrast.html.

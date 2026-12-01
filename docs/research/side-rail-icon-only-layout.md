# Side rail icon-only — quan hệ với status bar, độ rộng, surface transparent + bento

Research question: rail trái icon-only cho Coon — (1) rail chạy full-height cạnh status bar hay bắt đầu dưới status bar? (2) icon-only có được không theo guidance chính thức? (3) rail rộng bao nhiêu là chuẩn xe? (4) rail transparent như topbar được không khi content sau này là bento? Nguồn primary, trích dẫn từng claim.

## 1. Rail vs status bar — M3 scaffold model + tiền lệ AOSP

| Nguồn | Phát biểu | Ý nghĩa cho Coon |
|-------|-----------|------------------|
| M3 scaffold (m3.material.io/foundations/layout/scaffold/{overview,rails,bars,panes}) | *"Rails … filling the perimeter space surrounding panes"*; rail đặt *"outside any panes, always along the leading edge of the window"*; **bars** *"can span a single pane or across the full width of a window"*; *"When a navigation rail or drawer is present, it only reduces the size of one pane"* | Model chuẩn: rail là vùng biên leading-edge full-height; top bar chỉ cần phủ pane còn lại. Rail dưới top bar full-width vi phạm "outside any panes… leading edge" |
| MDC `NavigationRailView` sample + Compose `NavigationRail.kt` | Rail `layout_height="match_parent"` / `Modifier.fillMaxHeight()` với insets `Vertical + Start` — **rail tự né status bar bằng insets padding, vẫn span full window height** | Structurally rail là cột full-height; điểm bắt đầu thị giác do insets quyết định |
| AOSP CarSystemUI `SystemBarConfigsImpl.java` | Left bar window: width 96dp, height **MATCH_PARENT**, gravity LEFT từ **đỉnh màn**; corner với status bar giải quyết bằng **z-order config** — cả hai biến thể đều chính thức ("rail dưới status bar" hoặc "rail chạy cạnh status bar") | Cả hai layout đều có tiền lệ chính thức trong AOSP; lựa chọn là quyết định thiết kế, không phải ràng buộc kỹ thuật |
| AOSP `car_left_system_bar_default.xml` | Reference rail nhét **clock + status icons vào đỉnh rail**, nav buttons giữa (Maps/Media/Phone), Home + App-grid ở **đáy rail**; icon-only, label chỉ là contentDescription | Tiền lệ "rail band liên tục từ y=0" kèm status icons trong rail; và tiền lệ sắp xếp đích: nav trên, Home/app-grid dưới |
| AAOS app guidance (developer.android.com/training/cars) | App layer nằm giữa status bar và nav bar; edge-to-edge được phép với status bar transparent (*"Use transparency to avoid covering app content"*); OEM có thể chặn app điều khiển system bars | App sideload như Coon có thể thử "rail band kéo lên sau status bar transparent", nhưng phụ thuộc Flyme Auto cho phép — phải test trên xe |

**Tóm lại cho câu hỏi "rail trước hay dưới topbar":** cả hai đều hợp lệ, M3 canonical nghiêng về cột full-height; với Coon (app không sở hữu status bar) có 2 phương án thực thi: (A) rail trong vùng app y=80..968, status bar full-width riêng; (B) band rail kéo dài từ y=0 sau status bar transparent (icons vẫn bắt đầu dưới inset) — AOSP reference làm đúng kiểu B, nhưng cần Flyme Auto cho phép transparent status bar.

## 2. Tiền lệ rail trái trên xe thật

| Hệ thống | Rail trái? | So với status bar | Icon-only? | Width |
|----------|-----------|-------------------|-----------|-------|
| **AOSP AAOS reference** (primary: source.android.com/docs/automotive/hmi/system_ui + source) | Có — left system bar chính thức | Full-height từ đỉnh, z-order config với status bar | **Icon-only** | **96dp mặc định** (button 64dp, icon 44dp) |
| RivianOS 2.0 (2026, press republishing official notes) | Có — "Vertical status bar" | **Floating, hẽ khỏi mép** — không full-bleed | Icon-based | Không công bố |
| GM Ultifi-era | "Application Tray" trái (home-screen) | Không tài liệu hóa | App icons | Không tài liệu hóa |
| MBUX 2 | Không xác nhận được văn bản nào | Top status + bottom climate bar | — | — |
| Polestar / Volvo (AAOS) | **Không** — *"status bar and bottom bar are always visible"* | — | Bottom bar icons | — |
| Tesla / Flyme Auto | Không — top status row + bottom dock (Flyme: Smart Bar dock) | — | Icons | — |

**Mọi left rail xe thật đã xác minh đều icon-only.** Persistent labeled navigation trên xe nằm ở **bottom bar** (Polestar/Volvo) — vốn bị cấm với Coon vì Flyme Auto dock chiếm đáy màn.

## 3. Icon-only: guidance chính thức

- M3 rail: *"All navigation items **require a one word label text**"*; M3 bottom nav có don't rõ: *"Don't remove the labels from navigation items"* (m3.material.io/components/navigation-{rail,bar}/guidelines).
- M2 rail: icon-only chỉ được sanction cho **dense layout** (56dp, bỏ label) — m2.material.io/components/navigation-rail.
- M2 bottom nav: 4–5 đích thì inactive có thể icon-only, **active luôn icon + label**.
- Apple HIG tab bars: *"Include tab labels"*; visionOS: *"Supply a symbol and a text label for each tab"*.
- WCAG: icon-only control bắt buộc accessible name (SC 1.1.1, 4.1.2); icon cần **3:1 contrast** với nền (SC 1.4.11 + technique G207) — bao gồm cả trạng thái active/inactive.
- Compose M3: `label` optional, `alwaysShowLabel = false` → **label chỉ hiện khi selected** — đường giữa chính thức trong implementation.

→ Icon-only là lựa chọn **ngược guidance M3/HIG nhưng đúng bản sắc xe**: không có hệ thống xe nào dùng rail trái có label. Rủi ro duy nhất là mơ hồ icon — giảm bằng bộ icon công sai cao + accessible name + (tùy chọn) label dưới item active.

## 4. Width — quy đổi vật lý (màn 14.6", 1920px ≈ 32.3cm → ~5.94px/mm)

| Giá trị | px | cm thật | Nguồn |
|---------|----|---------|-------|
| AOSP car left bar | 96 | **1.62** | AOSP `car_left_system_bar_width` |
| Icon 72 + padding 24×2 | 120 | **2.02** | suy từ touch token Coon (min 72, row 96) |
| Cột thoáng | 160 | 2.69 | — |
| Rail icon+label (cũ, Q1-v1) | 280 | 4.71 | skill coon-ui-design dải 200–320 |

M3 collapsed rail = 96dp nhưng là **phone scale**; AOSP car bar 96dp đã là **car scale** với icon 44dp. Skill Coon yêu cầu target ≥72 — hàng rail full-width 120px với icon ~52px (đồng bậc icon top bar ~52px theo research status-bar) thỏa cả hai.

## 5. Transparent rail + bento + GPU không blur

- M3 rail guidelines: *"The container fill can be turned off so the nav rail appears directly on the surface. When doing this, make sure all items have a minimum of **3:1 color contrast**"*; *"A vertical divider can help separate the rail from app content"*; content scroll dưới rail → *"use a divider or add elevation"*. Compose API chính thức: `containerColor = Color.Transparent` hợp lệ.
- Apple Liquid Glass dùng **blur thật** cho glass trên content — IHU689G không đủ GPU (patterns.md: *"no real-time blur — use scrim/surface steps"*); Qt: *"Performing blur live is a costly operation"*.
- Scrim chuẩn nếu muốn content trôi dưới rail: dark scrim **20–40%** opacity, gradient dài 3× chiều cao bar (m1.material.io/style/imagery).
- **Bento: không có guidance chính thức nào** (flagged — chỉ là trend từ slide keynote Apple 2019/2022–2023). Thực hành phổ biến: tile bento nằm **trong** content area với gutter, không tràn dưới rail.

→ Hai cấu trúc khả dĩ: **(a)** bento gói trong pane phải của rail, rail transparent chỉ lộ canvas background — luôn sạch, không cần scrim; **(b)** tile full-bleed trôi dưới rail + scrim 20–40% + divider — động hơn nhưng phải kỷ luật scrim và tuyệt đối không blur. (a) khớp thực hành phổ biến + triết lý thin UI + tiết kiệm GPU.

## Sources

Primary: m3.material.io/foundations/layout/scaffold (overview/rails/bars/panes), m3.material.io/components/navigation-rail/{guidelines,accessibility}, m3.material.io/components/navigation-bar/guidelines, m2.material.io/components/navigation-rail, m2.material.io/components/bottom-navigation, m1.material.io/style/imagery.html, github.com/material-components/material-components-android (NavigationRail.md, BottomNavigation.md, dimens.xml), android.googlesource.com (NavigationRail.kt, tokens NavigationRail*, NavigationRailSamples.kt), developer.android.com (reference NavigationRailView; develop/adaptive-apps/guides/build-adaptive-navigation; training/cars/platforms/automotive-os), source.android.com/docs/automotive/hmi/system_ui + CarSystemUI source (dimens.xml, SystemBarConfigsImpl.java, car_left_system_bar_default.xml), developer.apple.com/design/human-interface-guidelines/{tab-bars,materials}, w3.org/WAI/WCAG21 (non-text-content, name-role-value, label-in-name, non-text-contrast, G207), doc.qt.io (GaussianBlur), polestar.com manuals, volvocars.com support, tesla.com owners manual, chevrolet.com quick-start guides, mbusa.com Hyperscreen, news.gm.com.

Secondary (đã tách rõ trong bảng): riviantrackr.com (2026.31 release notes), autonews.gasgoo.com (Flyme Auto Smart Bar), mercedesblog.com, notateslaapp.com, en.42how.com, designbinders.com, appleslides.com, wikipedia.org/wiki/Glassmorphism.

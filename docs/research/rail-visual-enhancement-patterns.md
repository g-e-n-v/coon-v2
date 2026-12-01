# Rail trái icon-only — pattern nâng cấp thẩm mỹ (island nổi, accent bar, state layer, phân nhóm)

Research question: rail trái icon-only hiện tại bị chê "không thẩm mĩ, thanh lịch" — pattern thị giác/cấu trúc nào làm rail icon-only trông refined? (1) floating/island rail, (2) accent bar dọc cạnh item active, (3) state layer hover/pressed, (4) nhịp dọc & phân nhóm, (5) tiền lệ xe thật. Nguồn primary, trích dẫn từng claim. Bổ sung trên nền 4 research sẵn có (`navigation-rail-car-ui.md`, `side-rail-icon-only-layout.md`, `rail-active-state.md`, `thin-ui-philosophy.md`) — không re-research phần đã chốt.

## Hiện trạng rail Coon (đo từ `prototype/src/ui/side-rail.tsx`)

| Thuộc tính | Giá trị hiện tại |
|---|---|
| Width | 120px, băng full-height dính mép trái, `border-r white/10` chạy 888px |
| Row | 96px, 5 item xếp sát từ đỉnh, không phân nhóm, không spacer |
| Icon | MingCute line 48px (chuẩn ADR 0013) |
| Inactive | `#e7e9ee` @56% — hover nhảy thẳng lên 100% |
| Active | chỉ đổi màu icon → `#67e8f9` (cyan) |
| Hover/press | không có state layer, không nền |
| Nền rail | transparent (không fill, không radius) |

Chẩn đoán vì sao "thiếu thanh lịch": (a) băng full-height + 1 hairline 888px tạo khối cứng vô ngữ cảnh; (b) 5 item đồng nhịp từ đỉnh → không có hierarchy; (c) active = đổi màu icon là tín hiệu yếu nhất trong mọi họ indicator đã khảo sát (repo `rail-active-state.md`); (d) không affordance hover/press; (e) không có thành phần hình học nào (radius, fill, indicator) để mắt "neo".

## 1. Floating / island rail — rail nổi, tách khỏi mép

| Nguồn | Phát biểu | Ý nghĩa cho Coon |
|-------|-----------|------------------|
| **RivianOS 2 (2026.31)** release notes (via riviantrackr.com/2026-31, republish official) | *"**Vertical status bar:** … displays key vehicle information and gives easier access to frequently used controls and Settings"*; preview teardown: *"a vertical dock that **floats over whatever app or screen you're using**"*; owner: *"a floating slightly transparent bar that **sits away from the edge of the screen**"*; *"rounded corners everywhere … It's clean"* | Tiền lệ xe lớn nhất hiện nay: rail trái = **island nổi, bán trong suốt, bo góc, không full-bleed**. Đây là hướng thẩm mỹ đang định hình kỳ vọng "thanh lịch" của user |
| **M3 Expressive FloatingToolbar** (androidx `FloatingToolbar.kt` + token `FloatingToolbarTokens.kt`) | `ContainerShape` = **CornerFull** (pill); `StandardContainerColor` = **SurfaceContainer**; shadow elevation = **0dp** cả expanded/collapsed; `ContentPadding` = **8dp**; `ScreenOffset` = **16dp** khỏi mép; width chuẩn **64dp** | Google chính thức hóa "island nổi": bo tròn hoàn toàn, nền fill, **không shadow** (khớp ràng buộc GPU Coon — no blur, flat), inset 16dp khỏi mép |
| Hệ xe khác dùng island rail | Không tìm thấy primary source nào khác (MBUX/BMW/Lucid/NIO còn flag) | Rivian là tiền lệ duy nhất verified — island là quyết định thẩm mỹ import, phải ghi ADR |

→ Island rail = fill bán trong suốt nhẹ + radius-full + inset khỏi mép + **không shadow** (Rivian "slightly transparent", M3 elevation 0 — hai nguồn đồng ý). Coon không làm được blur "Liquid Glass" (GPU) → fill phẳng trắng thấp-opacity là bản dịch trung thành.

## 2. Chỉ báo nhấn dọc (accent bar cạnh item active)

| Nguồn | Phát biểu | Ý nghĩa cho Coon |
|-------|-----------|------------------|
| **Fluent 2 / WinUI NavigationView** (Windows 11, `NavigationView_themeresources.xaml` — primary) | `SelectionIndicatorWidth` = **3**, Height = **16**, Radius = **2** (pill hoàn chỉnh); fill = accent; đặt **sát mép trái item, căn giữa dọc**; row 36px; *"Selected items will draw their selection indicators along their left edge"*; chỉ **1 indicator** trong cả nav | Con số chuẩn của họ indicator "bar": tỉ lệ **3×16 trên row 36**. Car-scale ~1.6× (WinUI row 36 → Coon row 96) ≈ **4×24 trên row 96** |
| VSCode `activityBar.activeBorder`, Discord server pill, Telegram Desktop | Bar/pill 2–3px cạnh item active, Discord animate 8→40px | ⚠️ chưa verify (closed-source, teardown) — chỉ dùng làm bằng chứng pattern phổ biến, không lấy số |
| shadcn/ui Sidebar, Radix | Active = nền accent tint, **không** bar | Hai họ song song: bar (Fluent) vs tint (shadcn) vs pill (M3) — chọn 1, không mix |

→ Accent bar là indicator tiết chế nhất sau color-only, khớp triết lý thin (thêm 1 nét, không thêm khối). Kết hợp chuẩn: bar + icon màu accent + (tùy chọn) label micro dưới item active.

## 3. State layer hover/pressed (M3 — primary)

| State | Opacity | Nền màu |
|-------|---------|---------|
| Hover | **8%** | màu *content* của component (với rail = `#e7e9ee`) |
| Focus | 10% | như trên |
| Pressed | **10%** | như trên |
| Dragged | 16% | như trên |

Trích: *"Hover +8% … Press +10% … The state layer is an overlay with a fixed opacity for each state and uses the same color as the content."* State layer chỉ **xếp trên** style selected, không thay thế; selection trong M3 đổi container color, không phải state layer. Không dùng scale/press-motion trên target 96px màn xe (distraction — repo `navigation-rail-car-ui.md`).

→ Hover 8% / pressed 10% trắng trên rail; nếu island thì tint áp trên pill island hoặc row-radius-full inset.

## 4. Nhịp dọc & phân nhóm

| Nguồn | Phát biểu | Ý nghĩa cho Coon |
|-------|-----------|------------------|
| AOSP `car_left_system_bar_default.xml` (repo `side-rail-icon-only-layout.md`) | status icons đỉnh → nav giữa → **Home + App-grid đáy** | Tiền lệ chia nhóm theo chiều dọc trong rail xe |
| M3 NavigationRail anatomy (repo `navigation-rail-car-ui.md`) | Header slot (FAB) đỉnh rail, items bên dưới | Cấu trúc chuẩn: đầu rail = 1 slot đặc biệt, sau đó là items |
| Rivian dock (§1) | logo/voice trên, car/notifications/profile dưới | Cùng mô hình: đỉnh = brand/assistance, đáy = utility |
| shadcn/ui Sidebar API | `SidebarHeader` / `SidebarGroup` / `SidebarFooter` bake vào API | ⚠️ pattern phổ biến nhưng chưa fetch — dùng làm bằng chứng hướng, không số |

→ Tách 5 item Coon: nav (home, apps, hub) nhóm trên; utility (settings, vehicle-info) neo đáy bằng spacer. Nhóm cách nhau ≥ 1 row (96px). Giảm "5 ô đều tăm tắp" thành 2 khối có ý nghĩa.

## 5. Tiền lệ rail trái trên xe thật (bổ sung)

| Hệ thống | Rail trái? | Hình thái | Trạng thái |
|---|---|---|---|
| RivianOS 2 | Có | **Island nổi**, bán trong suốt, bo góc, icon-only | ✅ (release notes + teardown + owner report) |
| AOSP AAOS reference | Có | Full-bleed 96dp, icon-only, nhóm trên/đáy | ✅ (repo cũ) |
| Polestar/Volvo | Không (bottom bar) | — | ✅ (repo cũ) |
| Tesla/Flyme Auto | Không (top + dock) | — | ✅ (repo cũ) |
| MBUX, BMW iDrive, Lucid, NIO, XPeng, HiPhi | Có dấu hiệu rail/sidebar trái nhưng chưa fetch manual chính thức | — | ⚠️ flagged |

→ Điểm chung verified: mọi rail xe đều icon-only; **chỉ Rivian dùng island nổi** — và Rivian đang là chuẩn thẩm mỹ mà user ngầm so sánh khi nói "thanh lịch".

## Đề xuất 3 mức (proposal — cần ADR/chọn bằng mắt)

1. **Mức 1 — giữ cấu trúc, sửa tín hiệu (CSS only):** phân nhóm đáy (§4) + state layer hover 8%/press 10% (§3) + accent bar 4×24 radius-full `#67e8f9` bám mép trái row active, car-scale của Fluent 3×16/36 (§2). Width giữ 120.
2. **Mức 2 — island nổi (Rivian/M3 Expressive):** rail thành island width 96–104, inset 8–16px khỏi mép, radius-full pill, fill trắng 4–6%, **bỏ `border-r` full-height**, không shadow; hairline chỉ chạy phần island (nếu cần). Mọi tín hiệu của Mức 1 giữ nguyên bên trong island.
3. **Mức 3 — pill active M3 car-scale (~88×72, radius 24–28):** tín hiệu mạnh nhất; đã phân tích trade-off "thêm khối hình học, ngược quiet" trong `rail-active-state.md`.

Test theo thứ tự 1 → 2 → 3 trên prototype (`?variant=`), chọn bằng mắt, chốt ADR.

## Không kiểm chứng được (flagged)

- Số geometry island Rivian (inset chính xác, radius, opacity nền) — press không công bố; con số đề xuất là suy từ M3 FloatingToolbar + screenshot teardown.
- VSCode activeBorder / Discord pill / Telegram bar — closed-source, chỉ teardown.
- shadcn Sidebar API, Apple HIG sidebar grouping — chưa fetch trang gốc.
- MBUX / BMW iDrive / Lucid / NIO / XPeng / HiPhi — chưa fetch manual/support chính thức nào; hàng xe này chỉ dùng khi cần mở rộng nghiên cứu, không chặn quyết định hiện tại.

## Sources

Primary mới (2026-11-05):
- https://m3.material.io/foundations/interaction/states/state-layers (+ applying-states) — state layer 8/10/10/16%, màu content
- https://learn.microsoft.com/en-us/windows/apps/design/controls/navigationview + https://raw.githubusercontent.com/microsoft/microsoft-ui-xaml/main/controls/dev/NavigationView/NavigationView_themeresources.xaml — indicator 3×16 r2, row 36, animate
- https://developer.android.com/reference/kotlin/androidx/compose/material3/HorizontalFloatingToolbar.composable (+ VerticalFloatingToolbar, FloatingToolbarDefaults) + https://raw.githubusercontent.com/androidx/androidx/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/FloatingToolbarTokens.kt — CornerFull, SurfaceContainer, elevation 0, padding 8, offset 16
- https://rivian.com/stories/new-software-rivianos-2 (official) — "vertical status bar"; chi tiết floating dock từ https://riviantrackr.com/news/r2-ui-preview-shows-rivians-next-gen-design + https://riviantrackr.com/2026-31/ (secondary, republish official notes + owner quotes)

Sẵn có trong repo (đọc lại, không re-research): `docs/research/{navigation-rail-car-ui,side-rail-icon-only-layout,rail-active-state,thin-ui-philosophy}.md`

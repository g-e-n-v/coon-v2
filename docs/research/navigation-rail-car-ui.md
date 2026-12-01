# Navigation rail (sidebar trái) trên màn xe — guidance chính thức AAOS + Material 3

Research question: app Coon có nhiều feature, cần side rail bên trái để điều hướng nhanh. AAOS / Material có guidance nào về rail — vị trí so với status bar, độ rộng, anatomy icon+label, active state, persistent hay collapse? Nguồn primary, trích dẫn từng claim.

## Kết quả chính

| Nguồn | Giá trị / phát biểu | Ý nghĩa cho Coon |
|-------|---------------------|------------------|
| AAOS Design frameworks (docs.partner.android.com/drivingux/automotive-os/design-frameworks/dashboard) | *"App layer … dynamically occupies the full vertical space **between the Status Bar and the Navigation Bar**"*; *"Status bar: Located at the top"*; AAOS chỉ có **System rail** và nó nằm ở **đáy màn** (launcher, voice, notification, climate) | App không được vẽ đè vùng status bar → rail trái phải bắt đầu **dưới** status bar, không full-height kiểu launcher |
| AAOS component overview (CAL + AAOS design, developer.android.com/design/ui/cars + developers.google.com/cars/design/automotive-os) | Danh mục component **không có rail, không có drawer** cho app; chrome do host render; chuyển view trong app dùng **Tab template** | Left rail là pattern import từ Material 3 (canonical Android), không phải pattern AAOS — cần ADR ghi rõ lựa chọn này |
| AAOS Tabs spec (developers.google.com/cars/design/automotive-os/components/tabs) — car analog gần nhất của rail | 2–4 tab, **bắt buộc icon + title**, chỉ 1 tab active; icon chính **44dp**, **icon touch target 76dp**, label **24dp** Roboto Medium/Regular; active = White (night: White 88%), inactive = White **@56%** (night @50%); nền tab bar Black, Black@84% khi scroll | AAOS đã car-scale sẵn (~2× phone): 44dp icon, 76dp target, 24dp label — cùng bậc với design system Coon (row 96dp, icon 72dp, label 24sp) |
| Material 3 NavigationRail (github.com/material-components/material-components-android `NavigationRail.md` + m3.material.io/components/navigation-rail) | Mặc định **80dp** (M3 Expressive: 80–96dp); **3–7 đích**; anatomy: container + icon + **active indicator pill 56×32dp** (colorSecondaryContainer, radius 50%, margin ngang 4dp) + label; icon 24dp, label inactive colorOnSurfaceVariant / active colorOnSurface | Con số 80–96dp là tablet/phone, chưa car-scale; nguyên tắc đáng lấy là **active indicator pill** và cap 7 đích |
| Android responsive navigation (developer.android.com/develop/ui/views/layout/build-responsive-navigation) | Bảng size class: expanded width + nhiều item → **persistent navigation drawer (leading edge)**; medium → rail; M3 Expressive: *"expanded nav rail is meant to **replace the navigation drawer**"* | 1920×1080 landscape = expanded → navigation **persistent** (luôn hiện), không collapse; modal/collapse drawer là pattern compact |
| System bar layout (developer.android.com/training/cars/platforms/automotive-os) | Bar trong xe *sized and positioned differently*; có thể nằm trái/phải/đáy; **dùng window insets, không hardcode padding**; edge-to-edge chỉ đặt non-critical content sau bar; OEM có thể chặn app ẩn bar | Prototype hardcode 80/112px là mô phỏng Flyme Auto cụ thể — khi port Kotlin phải đọc insets runtime |
| UX restrictions (developer.android.com/training/cars/platforms/automotive-os + source.android.com/docs/automotive/driver_distraction) | Chỉ activity **CarAppActivity** của Car App Library được mark `distractionOptimized`; app không tối ưu cho driving bị OS chặn khi đang lái | Rail phải dùng được khi đang lái (tap 1 chạm, target lớn) — design system Coon đã bảo đảm; màn parked-only để riêng |

## Không kiểm chứng được / không tồn tại trong nguồn primary (flagged)

- AAOS **không chỉ định width cho rail** (vì không có component rail) — mọi con số width đều từ Material 3 tablet (80–96dp), chưa car-scale. Dải 200–320dp của skill `coon-ui-design` là suy ra từ car-scale, không có con số chính thức nào cạnh nó.
- Không có guidance chính thức nào về rail "kéo lên ngang hàng status bar" — ngược lại, spatial model của AAOS cấm (app layer nằm giữa status bar và nav bar).
- Không có so sánh A/B chính thức giữa "hàng ngang icon+label" và "tile dọc icon trên label dưới" cho màn xe.

## Suy ra cho Coon (1920×1080, 160dpi, glance ~70cm)

1. **Vị trí dọc**: rail sống trong vùng app (giữa TopBar 80px và HuDock 112px, cao 888px), sát mép trái — khớp spatial model AAOS.
2. **Car-scale khớp nhau từ hai hướng**: AAOS Tabs (icon 44dp, target 76dp, label 24dp) ≈ design system Coon (icon 72dp trong row 96dp, label 24sp) — cùng ~2× phone; rail 280dp nằm trong dải 200–320dp của skill, rộng hơn M3 tablet vì label tiếng Việt dài.
3. **Active state**: AAOS (white vs white@56%) và skill Coon (fill + accent vs opacity 60%) đồng nguyên tắc: đích active nhận ra trong 1 glance. M3 thêm tùy chọn thẩm mỹ: **active indicator pill** sau icon.
4. **Persistent, không collapse**: expanded size class + "expanded nav rail thay drawer" → collapse là pattern compact, chỉ thêm state không thêm giá trị trên 1920dp.
5. **Chờ ADR**: AAOS không có rail → chọn rail trái là quyết định import pattern có trade-off thật (vs top tabs như AAOS khuyến nghị) — đủ 3 tiêu chí ADR (khó đảo ngược ở mức shell app, bất ngờ nếu không biết bối cảnh, có trade-off thật).

# Nghiên cứu: chọn bộ icon cho app Coon trên IHU689G (car HMI)

- **Ngày:** 2026-11-05
- **Câu hỏi:** Bộ icon nào phù hợp làm bộ icon chính cho app Coon chạy trên màn xe IHU689G (1920×1080, 160 dpi/1x, Android 9, Flyme Auto), xét theo: giấy phép, khả năng kiểm soát độ mảnh (triết lý thin UI), độ phủ icon chuyên ô tô, và lộ trình tích hợp Jetpack Compose?
- **Phương pháp:** Đọc trực tiếp README + LICENSE của từng repo gốc (nguồn sơ cấp), API metadata của Iconify (số icon, license, style), và tra cứu riêng độ phủ icon ô tô bằng tìm kiếm "steering / defrost / charging" trên Iconify. Không dựa vào mô tả marketing.
- **Liên quan:** `docs/research/thin-ui-philosophy.md` (đã xác minh MingCute không kiểm soát được stroke, Lucide override được), ADR-0012 (Lexend).

---

## Phễu sàng lọc

1. Sàng theo giấy phép trước: loại mọi bộ có license không permissive hoặc có ràng buộc đặc biệt.
2. Giữ 9 bộ nổi bật cho UI màn hình (grid chuẩn hóa, active maintenance), đo bằng metadata Iconify + LICENSE gốc.
3. Đo thêm độ phủ "ô tô" cho 5 bộ đầu bảng (Lucide, Tabler, Phosphor, MingCute, Material Symbols).

## Bảng so sánh (nguồn sơ cấp, 2026-11-05)

| Bộ | License | Số icon (Iconify) | Grid / style | Kiểm soát độ mảnh | Coverage ô tô | Android/Compose |
|---|---|---|---|---|---|---|
| **Material Symbols** (Google) | Apache 2.0 | 2.500+ glyph độc lập; 15.761 biến thể (outline/rounded/sharp × fill) | 24px, outline | **Axis wght 100–700** khi xuất SVG; grade −50 khuyến nghị cho icon trắng trên nền đen | **Sâu nhất** (mục dưới) | Không có package Android chính thức; SVG → VectorDrawable |
| **Tabler** | MIT | 6.257 (5.203 outline + 1.054 filled) | 24px, stroke 2px | **Stroke-width override được** (README chính thức khuyến nghị 1.5/1) | Khá (steering-wheel, charging-pile, air-conditioning, parking) | SVG → VectorDrawable; lib compose-icons đang ghim bản cũ 1.39.1 |
| **Phosphor** | MIT | 9.072 = ~1.512 × 6 weights | 24px, 6 weights đóng gói sẵn (thin→fill) | Chọn weight khi tải (`-thin`/`-light`), không override stroke | Trung bình (steering-wheel, plug-charging, charging-station) | Port community cho Compose (adamglin0/compose-phosphor-icons) |
| **Lucide** | ISC | 2.020 | 24px, stroke 2px | Stroke-width override được (đã xác minh trong thin-ui) | **Yếu**: không có steering-wheel trong set chính (chỉ lucide-lab) | Không có package Android; SVG → VectorDrawable |
| **MingCute** (đang dùng ở prototype) | Apache 2.0 | 4.526 (line + fill) | 24px, stroke 2px bake vào path fill | **Không** (path đã outline-converted, không còn thuộc tính stroke) | Trung bình (steering-wheel, charging-pile) | SVG → VectorDrawable |
| Fluent UI System Icons (Microsoft) | MIT | ~3.000 thiết kế (~5.900 regular+filled) | 24px + mixed | Không override stroke trực tiếp; chọn regular/filled | Yếu–trung bình | **Duy nhất có AAR chính thức Maven Central** (`com.microsoft.design:fluent-system-icons`) |
| Remix Icon | ⚠️ **Đổi license 01/2026** thành Remix Icon License v1.0 | 3.188 | 24px, line/fill | Không override stroke | Trung bình (steering-line/fill) | SVG → VectorDrawable |
| Heroicons (Tailwind) | MIT | 316 × 4 style | 24/20/16px | Outline cố định | Yếu | SVG → VectorDrawable |
| car-ui-lib icons (AOSP) | Apache 2.0 | ~13 glyph chức năng | 24dp vector XML | Path Material chuẩn | Chỉ glyph hệ thống (back/close/search/menu…) | Vector XML dùng trực tiếp |

## Độ phủ icon ô tô — bằng chứng đo được (Iconify search, 2026-11-05)

| Cần cho app xe | Material Symbols | Tabler | Phosphor | MingCute | Lucide |
|---|---|---|---|---|---|
| Vô lăng (`steering`) | ✓ (kèm `steering-wheel-heat`, `-cool`) | ✓ (+ filled, + off) | ✓ (6 weights) | ✓ | ✗ (chỉ lucide-lab) |
| Sấy kính (`defrost`) | ✓ (car-defrost-left/right, windshield-defrost-rear/auto, hvac-max-defrost) | ✗ | ✗ | ✗ | ✗ |
| Sạc / pin (`charging`) | ✓ (charging-station, battery-charging-20/30/50/60/80/90) | ✓ (charging-pile, battery-charging) | ✓ (plug-charging, charging-station) | ✓ (charging-pile) | chỉ battery-charging |

Material Symbols là bộ duy nhất trong 5 bộ đầu có icon HVAC/defrost/steering-heat — đúng nhóm icon mà màn xe cần nhiều nhất. Lý do kỹ thuật: Google thiết kế Material Symbols cho cả hệ Android Automotive; icon trong car-ui-lib (AOSP) dùng chính path geometry Material, nên đây là style "tự nhiên" của xe Android.

## Tiêu chí chấm cho car HMI

1. **License permissive (bắt buộc):** Apache 2.0 / MIT / ISC, không ràng buộc sử dụng.
2. **Kiểm soát độ mảnh (triết lý thin UI):** điều chỉnh được weight/stroke mà không sửa path.
3. **Coverage icon ô tô:** defrost, HVAC, vô lăng, sạc, pin — nhóm icon decider cho app xe.
4. **Glanceability:** stroke chuẩn Material 2/24 = 8,3% là trần (đã ghi ở thin-ui); icon trắng trên nền đen cần grade thấp hơn (khuyến nghị −50 của Google cho reversed contrast).
5. **Lộ trình Android:** SVG → VectorDrawable/ImageVector chuẩn Android 9, không phụ thuộc icon font hoặc CDN.

## Kết quả: loại và giữ

**Loại:**
- **SF Symbols (Apple):** Xcode and Apple SDKs Agreement §2.13 cho phép dùng "solely for the purpose of developing Applications for Apple-branded products" — cấm tuyệt đối trên Android/màn xe. Apple không bán license riêng cho nền tảng khác. Dù đẹp và giống aesthetic CarPlay, không dùng được.
- **Remix Icon:** license mới v1.0 (01/2026) vẫn cho dùng trong app UI và không cần attribution, nhưng thêm các điều khoản không chuẩn (cấm tạo icon library cạnh tranh, cấm dùng làm logo). Iconify metadata vẫn ghi "Apache 2.0" — lệch với upstream, rủi ro hiểu nhầm license khi audit.
- **MingCute (bộ hiện tại của prototype):** license tốt (Apache 2.0) nhưng stroke bake vào path — không đạt tiêu chí 2, và thin-ui đã kết luận tương tự.
- **Heroicons:** coverage ô tô gần bằng 0.

**T1 — ứng cử viên chính:**
1. **Material Symbols Outlined** — thắng tiêu chí 3 (coverage ô tô) và 4 (grade axis cho day/night), Apache 2.0. Chỉ trừ: không có package Android chính thức (tự quy trình export).
2. **Tabler** — thắng tiêu chí 2 (stroke-width override chính thức được nhà phát triển khuyến nghị: "every path is drawn so that it also renders well at other stroke widths"), MIT, 6.257 icon, coverage ô tô khá. Thiếu defrost/HVAC chuyên sâu.

## Khuyến nghị

**Chọn Material Symbols Outlined làm bộ icon chính của app**, Tabler làm bộ dự phòng cho icon thin generic mà Material Symbols không có hoặc không đẹp ở weight mảnh.

Quy trình tích hợp Android (không cần thư viện):
1. Chọn icon trên fonts.google.com/icons (set = Material Symbols, style = Outlined), đặt **Weight 200–300** cho UI thường, **Fill = 1** cho state active/selected (có thể animate), **Grade −50 cho theme night**.
2. Tải SVG → import bằng Vector Asset (Android Studio) hoặc `vd-tool` → đặt vào `res/drawable`, tint qua `Icon(imageVector, tint = ...)`.
3. Cần số lượng lớn / tự động hóa: generate `ImageVector` bằng svg-to-compose; bỏ qua thư viện community compose-icons cho Tabler (đang ghim bản 1.39.1 cũ).
4. Touch target theo hướng dẫn Android Auto: tối thiểu **76×76dp** cho icon bấm được trên màn xe (kích thước vẽ icon vẫn 48dp chuẩn Material, target là vùng bắt sự kiện).

Điều chưa kiểm chứng được trên nguồn sơ cấp (flagged):
- Chất lượng render của weight 200–300 ở mật độ 160 dpi/Android 9 cần **so sánh trực tiếp trên màn xe** (làm như typography: xuất vài icon 48/60px ở weight 250 vs Tabler stroke 1.25 rồi xem trên xe cả 2 theme).
- Không có hệ thiết kế ô tô nào (BMW/Mercedes…) công bố icon set open source để đối chiếu aesthetic — con số "8,3% stroke" của Material là chuẩn gần nhất có thể đo.
- License Figma "Car App Templates Design Kit" (Google, I/O 2025) chưa ghi rõ trên trang — chỉ tham khảo, không copy asset vào app nếu chưa xác nhận.

## Cập nhật 2026-11-05: chuyển sang Solar + các bộ cùng vibe

Quyết định mới của user: **Solar** (480 Design) là bộ icon ưu tiên cho toàn app; không tìm thấy icon phù hợp thì phải báo user trước khi dùng bộ khác (ghi trong `prototype/AGENTS.md`). Đã đo trên Iconify API cùng ngày:

- **Solar**: 8.706 icon, license **CC BY 4.0** (cần attribution khi xuất bản — khác các bộ MIT trong bảng trên), grid 24px, stroke linear **1.5/24 = 6.25%** (bằng MingCute line, mảnh hơn Tabler/Lucide 2px). Family đầy đủ 6 biến thể: linear/outline/broken/line-duotone/bold/bold-duotone — active state dùng **bold** (fill swap).
- Đã migrate toàn bộ icon hiện có sang Solar (rail, weather, wifi, bluetooth, zoom tooling). Mapping không hoàn hảo duy nhất: "Mưa rào" → `solar:cloud-storm-linear` (Solar không có cặp rain/heavy-rain riêng; storm kèm sét).
- **Coverage ô tô của Solar yếu**: không có `steering` (đo bằng search Iconify trên solar,iconoir,mynaui,hugeicons,mage — chỉ `hugeicons:steering` tồn tại). Khi cần icon xe sâu (vô lăng, defrost, HVAC) phải báo user chọn bộ phụ — Material Symbols vẫn là khuyến nghị cũ cho nhóm này.

### Coverage icon chức năng xe ở các bộ vibe-Solar (Iconify search 2026-11-05)

Tra trên solar, iconoir, mynaui, hugeicons, mage cho 3 nhóm glyph xe mà màn HVAC/an toàn cần:

| Glyph | Solar | Iconoir | Myna UI | HugeIcons | Mage | Gần nhất tìm được |
|---|---|---|---|---|---|---|
| Hướng quạt gió (blow direction) | ✗ | ✗ | ✗ | ✗ | ✗ | `hugeicons:fan-01/02` = quạt để bàn; `wind` generic |
| Chống trượt (ESP/traction) | ✗ | ✗ | ✗ | ✗ | ✗ | `iconoir:slips` là **quần lót** (false friend), không dùng được |
| Đổ đèo (HDC) | ✗ | ✗ | ✗ | ✗ | ✗ | `mynaui:mountain`, `hugeicons:mountain` = núi generic, không có xe trên dốc |
| Defrost kính | ✗ | ✗ | ✗ | chỉ `credit-card-defrost` (vô dụng) | ✗ | ✗ |
| Airbag | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |

**Material Symbols cũng không có** traction-control/ESP và hill-descent (`traction` → chip-extraction, `hill` → downhill-skiing); chỉ có nhóm HVAC/steering (`car-defrost-left/right`, `hvac-max-defrost`, `steering-wheel-heat` — đã verify ở research gốc).

Kết luận: glyph dashboard xe là domain symbols chuẩn ISO 2575, **không bộ icon generic nào (kể cả Solar, Material Symbols) phủ đủ**. Phương án khi cần: (1) Material Symbols cho nhóm HVAC/steering có sẵn; (2) tự vẽ SVG tailoring theo ISO 2575 cho ESP/HDC/blow-direction; (3) OEM symbol library. Quyết định chờ user.



### Các bộ cùng vibe Solar (rounded caps, stroke 1.5, geometry mềm) — verify body SVG 2026-11-05

| Bộ | License | Số icon | Stroke đo được | Ghi chú |
|---|---|---|---|---|
| **Iconoir** | MIT | 1.671 | **1.5** rounded caps | Gần Solar nhất về weight + nét tròn; set nhỏ |
| **Myna UI** | MIT | 2.620 | **1.5** rounded caps | Cùng weight, hơi "cứng" hơn Solar một chút |
| **HugeIcons** (free trên Iconify) | MIT | 6.065 | 1.5 stroke-rounded | Set lớn; duy nhất có `steering` trong nhóm; bản pro ngoài Iconify có license riêng |
| **Mage** | Apache 2.0 | 1.042 | **1.5** rounded caps | Set nhỏ nhất |
| Lucide | ISC | 2.020 | 2.0 | Đậm hơn một bậc |
| Tabler | MIT | 6.257 | 2.0 | Đậm hơn một bậc; stroke override được |
| Phosphor | MIT | 9.072 | regular 16/256 ≈ 1.5 đương lượng; light mảnh hơn | 6 weights đóng gói |

Số liệu: `api.iconify.design/collections?prefixes=...` + body SVG từng bộ (fetch 2026-11-05).

### Cập nhật 2026-11-06: tìm icon HDC (Hỗ trợ đổ đèo), MingCute ưu tiên theo yêu cầu user

Tra Iconify search API (`mountain|hill|slope|down|descent|steep|incline|downhill|descending`) cho mingcute và cross-set:

- **MingCute không có glyph đổ đèo** (xác nhận lại dòng 91 ở trên): chỉ có `mountain`/`mountain-2` (núi generic, không chiều hướng xuống), `escalator-down` (thang cuốn, sai domain), `trending-down` (chart). Solar cũng không có `mountain` nào (search trả rỗng).
- Tìm được mới (không có trong bảng 2026-11-05): **`iconoven:steep-hill`** (IconOven, MIT) — núi có mũi tên xuống dốc bên trong, stroke 1.5 rounded-cap khớp vibe thin 6.25%; **`mdi:slope-downhill`** (MDI, Apache 2.0) — dốc + mũi tên xuống nhưng fill solid, lệch thin UI.
- Sheet so sánh trực quan: `.scratch/icons/hdc-candidates.html` (render Iconify 48/56px).
- Vẫn khuyến nghị cũ (dòng 97): glyph HDC chuẩn ngành là symbol ISO 2575 (xe nhìn từ sau trên dốc xuống) → tự vẽ SVG theo style MingCute line là phương án duy nhất đạt cả ngữ nghĩa lẫn nhất quán visual.

## Sources

- https://raw.githubusercontent.com/google/material-design-icons/master/README.md (license Apache 2.0, axes wght 100–700/grade −50/fill 0–100, android/ chỉ chứa Material Icons cũ)
- https://developers.google.com/fonts/docs/material_symbols ("over 2,500 glyphs", "3,800+ icons", Apache 2.0)
- https://api.iconify.design/collections?prefixes=lucide,tabler,mingcute,ph,ri,material-symbols (tổng số icon, license, style từng bộ)
- https://api.iconify.design/search?query=steering|defrost|charging (độ phủ ô tô đo được 2026-11-05)
- https://raw.githubusercontent.com/lucide-icons/lucide/main/README.md (ISC, 1600+ icon, không nhận brand logo)
- https://raw.githubusercontent.com/tabler/tabler-icons/main/README.md (MIT, 6.257 icon, stroke-width overridable chính thức, webfont 300/200)
- https://raw.githubusercontent.com/phosphor-icons/core/main/README.md (MIT, catalog 6 weights, codepoints)
- https://raw.githubusercontent.com/mingcute-design/mingcute-icons (Apache 2.0; core regular/filled, stroke 2px bake; SVG moon.svg không có thuộc tính stroke — kiểm tra file gốc)
- https://raw.githubusercontent.com/Remix-Design/RemixIcon/master/README.md + /License (Remix Icon License v1.0, effective January 2026)
- https://fluent2.microsoft.design/iconography + https://github.com/microsoft/fluentui-system-icons (MIT, AAR Maven Central `com.microsoft.design:fluent-system-icons`)
- https://heroicons.com + https://github.com/tailwindlabs/heroicons (MIT, 316 icon × 4 style)
- https://android.googlesource.com/platform/packages/apps/Car/libs/+/refs/heads/main/car-ui-lib/car-ui-lib/src/main/res/drawable/car_ui_icon_arrow_back.xml (Apache 2.0, path Material chuẩn) + https://source.android.com/docs/automotive/hmi/car_ui/integrate
- https://www.apple.com/legal/sla/docs/xcode.pdf §2.13 + https://developer.apple.com/design/human-interface-guidelines/sf-symbols (SF Symbols chỉ cho Apple-branded products)
- https://developers.google.com/cars/design (Design for Cars; target 76dp Android Auto; docs CC BY 4.0)
- https://github.com/DevSrSouza/compose-icons (compose-icons: tabler ghim 1.39.1, MIT)

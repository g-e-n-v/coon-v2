# Bộ nền dark "midnight/space gray" thay pure black — research + bảng token

Research question: màn HU đang có nền pure black (`bg-black` ở stage, các nền `#1a1a1a`/`#0f0f0f` trung tính) — bộ nền dark chuẩn cho màn xe nên là gì giữa các họ "midnight" (phân blue nhẹ) và "space gray" (trung tính), lấy số từ nguồn primary nào, và ánh xạ sang token Tailwind trong prototype ra sao? Kèm rule cấm Tailwind JIT arbitrary values.

## Nguồn primary

| Nguồn | Giá trị | Ý nghĩa cho Coon |
|-------|---------|------------------|
| Material M2 dark theme (m2.material.io/design/color/dark-theme.html) | *"A dark theme uses dark gray, rather than black, as the primary surface color... easier to see shadows on gray"*; nền chuẩn **#121212**; *"Dark gray surfaces also reduce eye strain"* | Căn cứ cấm pure black làm nền surface. Nền xe nhìn buổi đêm + LCD (không OLED nên không có lý do tiết pin của true black) |
| Material M2 — branded surface | #121212 + **8% primary = #1F1B24**; overlay trắng theo elevation **5%→16%** (1dp #1E1E1E → 24dp #383838) | Cơ chế dựng ramp: surface = nền + trắng % — dùng đúng cơ chế này cho fog-500 (38% white) và phân tầng elevation |
| Material M2 — text opacity | High **87%** / medium **60%** / disabled **38%** white; *"pure #FFFFFF text against a dark background can harm legibility... light appears to bleed"* | Fog ramp của Coon bám đúng 3 mức này (87→91%, 57%, 38%) |
| Material M2 — saturation | *"More saturated colors tend to visually 'vibrate' against darker backgrounds"*; nền đủ tối để white-text đạt **≥15.8:1** trước khi elevated surface rớt dưới 4.5:1 | Accent desaturated; nền #12151b cho fog-100 15.05:1 — đạt mốc 15.8 gần đúng |
| Material M3 tone-based surfaces (token chính thức material-web v0.192, `_md-ref-palette.scss`) | Neutral tones: **4 #0F0D13, 6 #141218, 10 #1D1B20, 12 #211F26, 17 #2B2930, 22 #36343B, 24 #3B383E**; *"dedicated surface color roles... no longer tied to elevation"* | Ramp night bám cấu trúc tone 6 (nền) → 10–12 (surface) → 17–22 (raised/pressed); M3 baseline hơi tím, Coon shift hue sang blue "midnight" |
| Apple HIG Dark Mode | Base = **black** + elevated = **#1C1C1E** (Gray 6 dark = rgb(28,28,30)) trên iOS OLED; contrast custom **7:1** (min 4.5:1) | Apple dùng true black vì OLED iPhone — **không áp dụng** cho LCD recessed của HU; đáng lấy là giá trị elevated #1C1C1E ≈ tone 12 của M3, khớp night-800 #1c2028 |
| GitHub Primer dark (v7 `dark.ts` + v11 `dark.json5`) | scale gray: **#010409, #0d1117, #151b23, #212830, #262c36, #2a313c, #2f3742, #3d444d, #656c76, #9198a1...**; canvas.default **#0d1117** (gray.9), canvas.subtle **#161b22** (gray.8), border.default **#30363d** (gray.6), fg default/muted/disabled **#c9d1d9 / #9198a1 / #656c76** | Bộ "midnight" công khai duy nhất có đầy đủ ramp + role đã ship ở quy mô lớn; đa số token night/fog lấy nguyên từ đây |
| Tailwind palette (docs/colors, v4 OKLCH → hex) | slate 950→700: **#020618, #0f172b, #1d293d, #314158**; zinc 950→800: **#09090b, #18181b, #27272a**; neutral 950→800: **#0a0a0a, #171717, #262626**; sky-400 **#38bdf8**; gray-500 **#6b7280** | Tham chiếu hue: slate = midnight đậm chất blue, zinc/neutral = space gray trung tính; overlay + paper dùng đúng hex ramp Tailwind |
| Harvard Health *"Blue light has a dark side"* | Blue light *"suppressed melatonin for about twice as long as the green light"* (3h vs 1.5h circadian shift); *"Use dim red lights for night lights"* | Tint blue **saturation ~3–5%, luminance < 10%** của nền midnight không nằm trong vùng rủi ro (bằng chứng của Harvard là về ánh sáng xanh **sáng**); rule thật là **giới hạn accent xanh bão hòa** — skill `coon-ui-design` ghi đúng điều đó ("Limit blue at night") |

## Chọn họ: midnight (blue-tint) hay space gray (trung tính)?

- **Space gray** (zinc/neutral): nền trung tính `#09090b → #262626`. Rẻ cảm xúc, nhưng trùng tông với viền đen bezel + panel recessed của HU → ranh giới màn/bazel nhòe, và pane app khó tách khỏi dock hệ thống Flyme.
- **Midnight** (slate/Primer): nền `#0d1117 → #1c2028` hơi chất blue. **Được chọn**, vì: (1) anchor trong skill đã định sẵn `#12151B`/`#1C2028` — chính là blue-tint; (2) Flyme Auto system UI bản thân dark blue-tint, app cùng họ mới "nằm vào" hệ thống; (3) chroma nền < 5% + luminance < 10% nên không đụng rủi ro melatonin/glare của Harvard — rủi ro thật nằm ở accent bão hòa, giữ nguyên rule desaturate accent; (4) blue-tint nhẹ giúp tách nền khỏi viền đen vật lý của panel.
- Hệ quả: mọi giá trị trung tính không hue (`#1a1a1a`, `#0f0f0f`, `#404040`, `#4d4d4d`, `#595959`, `#808080`) phải chuyển sang họ midnight.

## Bảng token (`@theme` trong prototype/src/style.css)

Họ nền **night** (surface, hue midnight):

| Token | Hex | Nguồn | Vai |
|-------|-----|-------|-----|
| night-850 | #161b22 | Primer gray.8 / canvas.subtle | Nền panel chrome, rail hover, nền dock |
| night-800 | #1c2028 | skill color.md (night surface) | Surface HU: tile rail active, hatch dock |
| night-700 | #21262d | Primer gray.7 | Nút chrome rest, rail pressed |
| night-600 | #30363d | Primer gray.6 / border.default | Border chrome, nút hover |
| night-500 | #3d444d | Primer v11 bgColor-emphasis | Nút active / selected |
| night-400 | #484f58 | Primer gray.5 | Border mạnh, dash dock |
| night-900 | #12151b | skill color.md (night background) | **Nền HU thay bg-black** |
| canvas | #212830 | Primer v11 gray-3 | Nền workbench quanh stage |
| canvas-dot | #262c36 | Primer v11 gray-4 | Chấm grid workbench |

Họ chữ/icon **fog** (foreground, cơ chế M2 "white overlay trên nền midnight"):

| Token | Hex | Nguồn | Vai | Contrast đo |
|-------|-----|-------|-----|-------------|
| fog-100 | #e7e9ee | ADR 0013 chốt (near-white ≈91%) | Text chính HU + title chrome | 15.05:1 trên night-900; 13.44:1 trên night-800 |
| fog-200 | #c9d1d9 | Primer fg.default v7 (≈82%) | Text nút chrome | 9.86 / 7.91 / 6.38 trên night-700/600/500 |
| fog-300 | #9198a1 | Primer fg.muted v11 (≈57%) | Text phụ HU (ngày, sub, caption dock) | 6.28 trên night-900; 5.94 trên night-850 |
| fog-400 | #7c8290 | giữ từ design hiện tại (≈46%, cùng hue) | Caption chrome nhỏ (11–12px) | 4.49 trên night-850 (flagged) |
| fog-500 | #6c6e71 | M2 disabled **38% white** trên night-900 | Muted/disabled + icon rail nghỉ | 3.57 trên night-900 (icon ≥3:1 ✓) |

Còn lại:

| Token | Hex | Nguồn | Vai |
|-------|-----|-------|-----|
| accent-cyan-900/800/700/300 | #164e63 / #155e75 / #0e7490 / #67e8f9 | Tailwind cyan v3 | Nút "Show grid" bật (chrome-only, không lên HU) — cyan-300/900 = 6.29:1 |
| overlay-grid | #38bdf8 | Tailwind sky-400 | Lưới overlay designer (đi kèm modifier `/7`, `/35`) |
| overlay-grid-soft | #2784ae | giữ từ design hiện tại | Chú thích chân overlay |
| paper-bg/ink/muted/border | #f4f5f7 / #1c2027 / #6b7280 / #d8dbe2 | giữ; muted = Tailwind gray-500 | Trang specimen sáng |

Khác biệt so với design cũ: `#14161c`+hatch `#1d1f25` (dock) → night-850/night-800; `#181b22` (toolbar/footer) → night-850; `#20232e`+chấm `#2c2f3a` (canvas) → canvas/canvas-dot; `#2a2e39` (nút/border) → night-700 (nút) và night-600 (border); hover/active `#343947`/`#3d4353` → night-600/night-500; `#1a1a1a`/`#0f0f0f`/`#141414` (rail) → night-800/night-850/night-700; bezel `#565b68` → fog-500 (2.95:1 trên canvas, cao hơn cũ 2.33:1); `bg-black` stage → **bg-night-900**.

## Contrast đã đo (script WCAG, xem bảng trên)

Đạt mọi ngưỡng skill cho màn HU: text chính 15.05:1, phụ 6.28:1, caption dock 5.94:1, icon nghỉ 3.57:1 ≥ 3:1. Không còn cặp nào dưới 4.5:1 cho text ngữ nghĩa.

## Flagged

- **fog-400 trên night-850 = 4.49:1** — thiếu 0.01 so với 4.5:1. Chỉ dùng cho caption công cụ 11–12px của workbench (không phải màn HU); chấp nhận, nâng lên fog-300 nếu muốn chuẩn tuyệt đối.
- **paper-muted trên paper-bg = 4.43:1** — trang specimen, cùng tình trạng; chấp nhận.
- **Bezel fog-500 trên canvas = 2.95:1** — viền khung stage, phần tử trang trí; đã cao hơn bản cũ (2.33:1).
- Apple dùng true black trên iOS nhưng là OLED — không copy cho LCD của HU; giá trị elevated #1C1C1E của Apple vẫn khớp night-800 nên nhất quán chéo hệ.
- Tailwind v4 đổi ramp sang OKLCH (slate-500 v4 = #62748e khác v3 #64748b) — token ở đây **pin giá trị v3** đang render để tránh nhảy màu khi nâng cấp; có chủ đích.
- M3 baseline neutral là hue tím (#141218...); Coon shift sang hue blue của Primer — một lần shift có chủ đích, không trộn hai hue.

## Rule kèm theo: cấm Tailwind JIT arbitrary values

- Cấm mọi utility dạng bracket `bg-[#...]`, `text-[12px]`, `w-[76px]`, `shadow-[...]`. Mọi giá trị phải đi qua token trong `@theme` (màu `--color-*`, chữ `--text-*`, radius `--radius-*`, shadow `--shadow-*`) hoặc constants TS cho px HU chính xác (pattern `constants/hu-display.ts`).
- Gradient/inline style cũng phải tham chiếu `var(--color-*)`, không ghi hex trần.
- Scale utilities thường (`p-4`, `gap-6`, `w-11`, `z-1000`) không phải JIT arbitrary — vẫn dùng được.
- Lý do: bracket làm màu trôi tự do giữa các file (trước khi dọn có 30+ hex rải trong 10 file, 3 hệ hue lẫn nhau); token ép mọi màu mới phải được quyết định một chỗ.

## Trạng thái

Đã áp dụng vào prototype (tokens + toàn bộ migration 10 file). Quyết định đã formal hoá ở **ADR 0014**.

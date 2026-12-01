# Nghiên cứu: chọn font cho app Coon (tiếng Việt, IHU689G)

> **Kết quả cuối (2026-11-05):** sau khi xem trực tiếp trên xe, đã chọn **Lexend + Roboto Mono cho số** (định hướng B, Phụ lục B) — vượt khuyến nghị T1 của tài liệu này. Lý do và ràng buộc: ADR-0012. Đọc phần dưới với tư cách "khuyến nghị ban đầu đã bị bỏ qua có chủ đích".

- **Ngày đo:** 2026-11-05
- **Câu hỏi:** Ngoài Roboto, Inter, Noto Sans, Be Vietnam Pro (đã so sánh trước đó) còn ứng cử viên nào cho font body/UI của app chỉ dùng tiếng Việt trên IHU689G (1920×1080, 160 dpi/1x, Android 9)?
- **Phương pháp:** Đo trực tiếp file font bằng `fontTools` 4.60.2 (không dựa vào mô tả marketing), file tải từ repo `google/fonts` (nguồn sơ cấp chính thức của Google Fonts). Bộ ký tự kiểm tra tiếng Việt: 142 ký tự ghép sẵn (a–ư, A–Ư + 5 dấu thanh, đ/Đ) — lưu ý: `Ḍḍ` (D chấm dưới) **không phải** ký tự tiếng Việt, bỏ khỏi kết luận.
- **Trích dẫn:** đường dẫn `ofl/<font>` trên github.com/google/fonts, METADATA.pb của từng font, fontsource.org (số ngôn ngữ), fonts.google.com/metadata/fonts (phễu lọc).

---

## Phễu sàng lọc

1. Google Fonts: **1.959** family → lọc subset `vietnamese` + category sans-serif → **225** family.
2. Chọn 23 ứng viên nổi bật theo tiêu chí UI màn hình (thiết kế cho legibility, có variable hoặc weight 400/500/600, nguồn uy tín) → đo bằng fontTools cùng 4 font đã so sánh trước đó.

## Kết quả đo (đầy đủ 27 font)

Tất cả 27 font **đủ dấu tiếng Việt ghép sẵn** (0 ký tự thiếu trong bộ 142).

| Font | KB | Axes | Digits mặc định | `tnum` | `zero` | x-height | Cap | Nhà thiết kế (METADATA.pb) |
|---|---|---|---|---|---|---|---|---|
| Open Sans | 520 | wght,wdth | **tabular** | ✓ | ✓ | 0.54 | 0.71 | Steve Matteson (2011) |
| Roboto | 477 | wght,wdth | **tabular** | ✓ | ✗ | 0.53 | 0.71 | C. Robertson, ParaType, Font Bureau |
| Inter | 856 | opsz,wght | 9 độ rộng | ✓ | ✓ | **0.55** | 0.73 | Rasmus Andersson |
| IBM Plex Sans | 524 | wght,wdth | **tabular** | ✗ | ✗ | 0.52 | 0.70 | Mike Abbink, Bold Monday (2018) |
| Source Sans 3 | 631 | wght | **tabular** | ✗ | ✓ | 0.48 | 0.66 | — |
| Public Sans | **100** | wght | 10 độ rộng | ✓ | ✗ | 0.52 | 0.72 | USWDS (2019) |
| Fira Sans* | ~1.400/3w | static | 10 độ rộng | ✓ | ✓ | 0.53 | 0.69 | Carrois Apostrophe cho Mozilla (2014) |
| Overpass | 311 | wght | 8 độ rộng | ✓ | ✓ | 0.51 | 0.70 | Delve Withrington, D. Bailey, T. Jockin (2016) |
| Reddit Sans | 255 | wght | 8 độ rộng | ✓ | ✓ | 0.52 | 0.72 | Stephen Hutchings (2023) |
| TikTok Sans | 744 | opsz,slnt,wdth,wght | 8 độ rộng | ✓ | ✓ | 0.51 | 0.70 | — |
| Space Grotesk | 133 | wght | 9 độ rộng | ✓ | ✓ | 0.49 | 0.70 | Florian Karsten (2020) |
| Signika | 622 | wght,GRAD | **tabular** | ✓ | ✓ | 0.49 | 0.68 | Anna Giedryś (2011) |
| Geist | 165 | wght | 9 độ rộng | ✓ | ✗ | 0.53 | 0.71 | Vercel (2024) |
| Manrope | 160 | wght | 9 độ rộng | ✓ | ✗ | 0.54 | 0.72 | Mikhail Sharanda (2019) |
| Plus Jakarta Sans | 172 | wght | 9 độ rộng | ✓ | ✗ | 0.54 | 0.74 | Tokotype (2022) |
| Mona Sans | 340 | wght,wdth | 9 độ rộng | ✓ | ✗ | 0.52 | 0.73 | — |
| Lexend | 171 | wght | 10 độ rộng | **✗** | ✓ | 0.53 | 0.70 | B. Shaver-Troup, T. Jockin (2021) |
| Sarabun* | 88/w | static | **tabular** | ✗ | ✗ | 0.50 | 0.70 | Suppakit Chalermlarp (2013) |
| Hanken Grotesk | 129 | wght | **tabular** | ✗ | ✗ | 0.49 | 0.70 | Hanken Design Co. (2022) |
| Mulish | 207 | wght | **tabular** | ✗ | ✗ | 0.50 | 0.70 | Vernon Adams, Cyreal, J. Le Bailly |
| Chakra Petch* | 76/w | static | 10 độ rộng | **✗** | ✗ | 0.50 | 0.70 | — |
| Wix Madefor Text | 154 | wght | 9 độ rộng | **✗** | ✗ | 0.49 | 0.71 | — |
| Be Vietnam Pro* | 129/w | static | 8 độ rộng | **✗** | ✗ | 0.53 | 0.74 | Lâm Bảo, Tony Le, ViệtAnh Nguyễn (2021) |
| Noto Sans | 2.001 | wght,wdth | **tabular** | ✓ | ✓ | 0.54 | 0.71 | Google |

\* static: KB mỗi file weight; tổng 3 weight (400/500/600) ≈ 3×.

## Tiêu chí chấm cho car HMI

1. **Số an toàn (bắt buộc):** digits mặc định đã tabular (không phụ thuộc cấu hình) hoặc có feature `tnum`. Font không có cả hai (Lexend, Chakra Petch, Wix Madefor Text, Be Vietnam Pro) → **loại**: đồng hồ/nhiệt độ/thời lượng sẽ giật.
2. **x-height ≥ 0.52:** mắt cách màn ~70 cm, x-height cao = đọc nhanh hơn trong 1–2 s glance.
3. **Di sản thiết kế cho màn hình + hinting trưởng thành** ở mật độ 1x (Android 9).
4. **Kích thước** (APK) và có variable (1 file cho mọi weight).

## Phân loại

**T1 — giữ lại làm lựa chọn chính**

| Font | Vì sao |
|---|---|
| **Open Sans** ⭐ phát hiện mới | Duy nhất hội tụ mọi tiêu chí: digits **tabular mặc định** + `tnum` + `zero`, x-height 0.54 (chỉ thua Inter), 520 KB, 15 năm battle-tested (Steve Matteson, GF từ 2011, font fallback chuẩn của hệ Android/ChromeOS). |
| **Roboto** | Chuẩn Android-native, gọn nhất trong T1, tabular mặc định, có trục wdth. Chưa có `zero`. |
| **Inter** | x-height cao nhất, `tnum` + `zero`; nhược điểm cũ: digits proportional mặc định → phải bật `tnum` ở mọi TextStyle số; 856 KB. |

**T2 — khả dụng, có tradeoff**

- **IBM Plex Sans** — tabular mặc định (không cần cấu hình), cá tính riêng, nhưng không `zero`, xh 0.52.
- **Overpass** — kết diễn giải "Highway Gothic" (Standard Alphabets for Traffic Control Devices của FHWA Hoa Kỳ) + được tinh chỉnh "optimal presentation at smaller sizes on-screen", có TrueType hinting riêng (Jason Campbell) — đúng chủ đề ô tô; cần bật `tnum`; xh 0.51. Nguồn: fontsource.org/fonts/overpass/about.
- **Public Sans** — chỉ 100 KB, `tnum`, chuẩn accessibility chính phủ Hoa Kỳ (USWDS); nhưng digits proportional mặc định và không `zero`.
- **Geist / Manrope / Plus Jakarta Sans** — trẻ, đẹp, ~160–172 KB, có `tnum`; hinting chưa qua battle-test nhiều năm trên 1x Android; digits proportional mặc định.
- **Fira Sans** — thiết kế cho Firefox OS, `tnum` + `zero`; nhưng chỉ static trên Google Fonts → ~1,4 MB cho 3 weight.

**T3 — hẹp/niche**

Sarabun (88 KB, tabular mặc định, static), Reddit Sans, TikTok Sans, Mona Sans, Signika (di sản signage nhưng xh 0.49), Space Grotesk (display), Source Sans 3 (xh 0.48 — thấp nhất), Mulish, Hanken Grotesk (không `tnum` nhưng digits tabular mặc định).

**Loại**

- **Lexend, Chakra Petch, Wix Madefor Text, Be Vietnam Pro** — digits proportional mặc định + không có `tnum` → vi phạm tiêu chí số bắt buộc. (Chakra Petch "trông rất automotive" nhưng sập ở số — tiếc.)
- **Noto Sans** — 2 MB để trả cho Cyrillic/Greek mà app không dùng.
- **Google Sans / Google Sans Flex** — không được phép redistribute trong app bên thứ ba.
- **SF Pro, Segoe UI, font Flyme hệ thống** — giấy phép không cho đóng gói; thêm rủi ro zh-CN ROM đã ghi ở lần phân tích trước.

## Kết luận cập nhật

1. **Open Sans là bổ sung quan trọng nhất** so với lần phân tích trước: mọi thứ Roboto có, cộng `zero` và x-height cao hơn, chỉ tốn +43 KB — rủi ro thấp nhất trong nhóm có thể "đo được".
2. **Roboto** vẫn là mặc định an toàn (Android-native, hẹp hơn, tabular mặc định).
3. **Inter** giữ vị trí T1 nếu team cam kết bật `tnum` tập trung qua một helper duy nhất.
4. Đề xuất: **A/B Open Sans vs Roboto trên thiết bị thật** (độ nhạt ở brightness 255 trong nhà — cabin không có nắng trực tiếp, xem ADR 0013; độ sắc ở 20sp/1x) trước khi chốt. Inter chỉ khi muốn "cảm giác hiện đại-tech" mạnh hơn.
5. Tái lập phép đo: tải TTF từ `https://raw.githubusercontent.com/google/fonts/main/ofl/<font>/<file>.ttf`, rồi chạy script fontTools đo độ rộng digits qua `hmtx`, feature qua `GSUB`, `sxHeight/sCapHeight` từ `OS/2`.

---

## Phụ lục B: Định hướng A (Open Sans, 1 font) vs Định hướng B (Lexend + font số riêng)

Đo thêm (2026-11-05): Lexend digits có độ rộng **0.500em (`1`) đến 0.620em (`4`)** — giãn 24%. Ở display 72–96sp, "11:11" → "08:08" làm tổng bề rộng thay đổi ~1 em (~72px) mỗi lần cập nhật: giật rõ rệt, đúng lý do Lexend bị loại khỏi T1 ở bảng chính.

### Ứng viên ghép đôi cho số (mono, digits tabular vốn có)

| Font | KB | wght | Digit 0 | zero | x-height | Cap | Khớp với Lexend (0.53/0.70) |
|---|---|---|---|---|---|---|---|
| **Roboto Mono** | 179 | 100–700 | 0.60em | ✗ | 0.53 | 0.71 | **Gần hoàn hảo** |
| Geist Mono | 167 | 100–900 | 0.60em | ✗ | 0.53 | 0.71 | Gần hoàn hảo |
| JetBrains Mono | 182 | 100–800 | 0.60em | ✓ | 0.55 | 0.73 | Cao hơn Lexend (số trông to hơn chữ) |
| Overpass Mono | 252 | 300–700 | 0.62em | ✓ | 0.51 | 0.70 | Thấp hơn nhẹ; có DNA Highway Gothic |
| IBM Plex Mono | 133/w | static | 0.60em | ✓ | 0.52 | 0.70 | Khớp; nhưng static |
| Red Hat Mono | 66 | 300–700 | 0.60em | ✓ | 0.49 | 0.70 | xh thấp quá |
| Martian Mono | 144 | 100–800 | 0.75em | ✗ | 0.60 | 0.80 | Quá rộng — chỉ hợp hero numbers |
| Noto Sans Mono | 1.668 | 100–900 | 0.60em | ✓ | 0.54 | 0.71 | Khớp nhưng 1,7 MB |

### So sánh hai định hướng

| Tiêu chí | A — Open Sans (1 font) | B — Lexend + Roboto Mono |
|---|---|---|
| Đọc nhanh (glance) | xh 0.54 | xh 0.53 — hòa |
| Số đồng hồ/temp | Tabular mặc định, zero-config | **Bắt buộc** mọi TextStyle số dùng font số riêng |
| Cá tính | Vô danh ("font Google mặc định") | ấm, mở, có câu chuyện nghiên cứu đọc (B. Shaver-Troup, T. Jockin) |
| Độ phức tạp | 1 hệ metric | 2 hệ metric + 1 helper numeric + review discipline |
| Kích thước | 520 KB | **350 KB** (171 + 179) |
| Weight 400/500/600 | 300–800 ✓ | Lexend 100–900 + Roboto Mono 100–700 ✓ |
| Tiếng Việt | OK (đo đủ 142 ký tự) | OK (đo đủ 142 ký tự) |
| Slashed zero | ✓ (bật khi cần) | Roboto Mono ✗ (Geist Mono ✗, JetBrains ✓) |

### Kết luận phụ lục B

- **A (Open Sans)** thắng ở đơn giản: một hệ metric, số ổn ngay từ mặc định, rủi ro vận hành thấp nhất — hợp ưu tiên "không có gì phải nhớ khi code" của app xe.
- **B (Lexend + Roboto Mono)** đáng chọn nếu muốn bản sắc ấm/hiện đại hơn: metric khớp gần hoàn hảo, nhẹ hơn 170 KB, nhưng cái giá là kỷ luật code — mọi chỗ có số (đồng hồ, temp, media, pin, quãng đường — phần lớn UI glance-critical) phải đi qua helper numeric. Quên một chỗ là clock giật đúng lỗi mà A miễn nhiễm.
- Trên bối cảnh IHU689G (1 màn hình duy nhất, người dùng không so sánh font), cá tính của B là điểm cộng thật nhưng không cứu được lỗi glance nếu discipline tuột. Khuyến nghị giữ: **A làm mặc định; B là phương án có chủ đích nếu team cam kết helper numeric từ ngày đầu.** Cả hai cần A/B trên thiết bị thật.

# Triết lý UI thanh mảnh — weight chữ, stroke icon, kỹ thuật "thin"

Research question: nếu Coon theo đuổi một triết lý UI thanh mảnh (thin/slim), các con số chuẩn là gì — font weight bao nhiêu, stroke icon mảnh đến đâu, và kỹ thuật nào kiểm soát được độ mảnh trong prototype hiện tại? Nguồn primary, trích dẫn từng claim. Thực nghiệm trực tiếp trên prototype (browser, 60px icon) ghi ở cuối.

## Kết quả chính

| Nguồn | Giá trị | Ý nghĩa cho Coon |
|-------|---------|------------------|
| Apple HIG Typography | *"avoid Ultralight, Thin, and Light font weights, which can be difficult to see, especially when text is small"* | Apple cấm cho màn phone nhỏ nhìn ngoài nắng — Coon bỏ luật này cho panel recessed trong xe (ADR 0013), chứng minh bằng đo thực nghiệm bên dưới |
| AOSP SystemUI (research trước) | Đồng hồ status bar 14sp/**Medium 500** | Giờ 500 là chuẩn chrome hệ thống; hạ 400 làm giờ mất vai "mốc thời gian" trong glance |
| Material system icons (M2) | Stroke chuẩn **2/24 = 8.3%** kích thước icon | Đây là trần; mọi thứ mảnh hơn là intentional |
| MingCute (đang dùng) | Fill-based, stroke "line" ≈ **1.5/24 = 6.25%** | Không override stroke được — độ mảnh đã bake vào path. Muốn mảnh hơn phải **đổi bộ icon** |
| Lucide (xác minh qua `api.iconify.design/lucide.json`) | Stroke-based 24px grid, mỗi path mang `stroke-width="2"` dạng **presentation attribute** | CSS declaration đè presentation attribute (SVG2) → **`svg { stroke-width: N }` override được, không cần sửa icon data** |
| Phosphor (iconoop, phosphoricons.com) | 6 weights: thin / light / regular / bold / fill / duotone, vẽ trên grid 256×256 | Có sẵn biến thể `-thin`/`-light` dùng trực tiếp qua `@iconify/react` mà không cần CSS trick |

## Tỉ lệ stroke thực (icon 60px trên grid 24)

| Phương án | Tỉ lệ | Stroke thật ở 60px | Cảm nhận (đã test trong browser) |
|-----------|-------|--------------------|--------------------------------|
| MingCute line (hiện tại) | 6.25% | ~3.75px | Đậm, vuông, "chữ ký MingCute" rõ |
| Lucide sw=2 (default) | 8.3% | ~5px | Đậm hơn MingCute về tỉ lệ nhưng nét tròn mềm hơn |
| **Lucide sw=1.25** | **5.2%** | **~3.1px** | Mảnh hơn MingCute, vẫn đủ cứng ở brightness 255 indoor |
| Lucide sw=1 | 4.2% | ~2.5px | Hairline — hợp lệ vì cabin không bao giờ có nắng trực tiếp (ADR 0013) |
| Lucide sw=0.75 | 3.1% | ~1.9px | Quá mong manh cho màn xe |
| Phosphor thin/light | chưa đo (grid 256, flagged) | — | Cần đo riêng nếu chọn set này |

## Thực nghiệm trên prototype (2026-11-05)

Inject 5 icon cloud 60px cạnh nhau trong `[data-area="top-bar"]`: MingCute hiện tại + Lucide sw=2/1.25/1/0.75. Kết quả khớp bảng trên; CSS `stroke-width: 1` đè thành công `stroke-width="2"` inline của Lucide — kỹ thuật override xác nhận hoạt động, không cần đụng icon data.

## Size tối ưu cho MingCute line (thực nghiệm 2026-11-05)

Đo stem chữ Lexend bằng canvas pixel-scan trên prototype: 24px → **2px**, 28px → **2px**, 32px → **3px** (300 và 400 chênh lệch dưới-subpixel, không đo được ở size nhỏ). Stroke MingCute line = size/24 × 1.5:

| Icon size | Stroke thật | So với stem chữ kế bên (2px @ 28px) |
|-----------|-------------|-------------------------------------|
| 60px (hiện tại) | 3.75px | ~2× stem chữ → nguyên nhân "nặng" |
| 52px | 3.25px | 1.6× |
| **48px** | **3.0px** | 1.5× — cân quang học với value 28px |
| 44px | 2.75px | 1.4× |
| 40px | 2.5px | 1.25× — bắt đầu lép bên text |

Strip so sánh trực quan (60→40px cạnh "26°C" 28px/300, trắng 70%): 60px át text; từ 48px xuống bar bắt đầu cân; 44–40px mảnh hơn cần thiết cho glance bar. **Đề xuất: 48px.** Lưu ý: ở 24–28px, hạ 400→300 ít đổi quang học (stem đều ~2px); khác biệt weight rõ ở display (44px+).

## Kỹ thuật "thin" hợp lệ cho màn xe (tổng hợp)

1. **Weight**: 300 được phép làm weight cơ bản (ADR 0013 bỏ luật "No Light 300" của skill; Apple HIG chỉ cấm cho màn phone ngoài nắng). Mảnh bằng cách *giảm số lượng mức nhấn* trong một vùng nhìn (một bar chỉ 2 mức: value + caption).
2. **Icon stroke**: MingCute giữ nguyên bộ, kiểm soát độ mảnh bằng **size**: 48px là điểm cân quang học với text 28px (đo bên dưới).
3. **Contrast thay weight**: hạ trắng 80% → 60–70% cho icon/value làm cả bar "nhẹ" tức thì mà không mất legibility ở brightness 255 indoor (cần test cả 2 theme).
4. **Hairline**: đường phân cách 1px / opacity thấp thay vì block nền đậm.
5. **Whitespace**: tăng gap giữa block (đang 48) để thu hẹp "khối thị giác" — mảnh về bố cục, không chỉ nét vẽ.

## Không kiểm chứng được nguồn primary (flagged)

- Giá trị stroke đúng theo px của từng weight Phosphor trên grid 256 (docs không tabulate; cần đo SVG thật nếu chọn).
- Không có hệ thiết kế lớn nào công bố "triết lý thin UI" thành spec — các con số trên là suy ra từ guideline legibility + tỉ lệ stroke đo được.
- ~~Ngưỡng glare thực tế của panel IHU689G~~ — đã chốt bằng quyết định thiết kế: cabin không có nắng trực tiếp (ADR 0013), câu hỏi glare không còn là rủi ro.

## Quyết định đã chốt (ADR 0013)

- Weight hạ một bậc toàn prototype: display/title/heading **500**, body+ **400**, body/caption/micro **300**
- MingCute giữ nguyên bộ, icon chuẩn **48px**
- Icon + value + giờ near-white **#e7e9ee** (70% bị chìm — vòng 3), muted 30%, sub/ngày 50%
- Số glance-critical giữ Lexend (supersede phần font-num của ADR 0012)

## Sửa lỗi vòng 2 (feedback thực nghiệm của user, 2026-11-05)

Scale body 28px cho value là quá đậm cho **chrome**: user review trực tiếp và chốt value (SSID, nhiệt độ) đẹp ở **24px**, sub/ngày xuống **20px**, giờ tăng **36px**. Sai lầm gốc của research: scale type trong skill được chỉnh cho *content* (chuỗi dài, đọc lần đầu), còn top bar là chrome (chuỗi quen thuộc, vị trí cố định) — không cần dự phòng size cho việc decode nội dung mới. Bài học: với chrome, hạ một bậc so với scale content; hierarchy giữ bằng contrast (70%/50%), không bằng size.

## Sources

- https://developer.apple.com/design/human-interface-guidelines/typography (avoid Ultralight/Thin/Light)
- https://api.iconify.design/lucide.json?icons=cloud,wifi,bluetooth (stroke-width="2" inline mỗi path)
- https://lucide.dev/guide/packages/lucide (stroke-based, attrs override)
- https://iconoop.com/phosphor-icons.html + https://phosphoricons.com (6 weights, grid 256)
- SVG2 — presentation attributes có specificity thấp hơn mọi CSS declaration (cơ chế override stroke-width)
- Thực nghiệm in-browser trên prototype `/coon/` (so sánh 5 mức stroke ở 60px)

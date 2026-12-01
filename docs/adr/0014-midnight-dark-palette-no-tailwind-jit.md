# Nền dark HU dùng họ midnight (blue-tint), cấm Tailwind JIT arbitrary values

Từ research `docs/research/dark-surface-palette-midnight-space-gray.md` (2026-11-05): nền dark của màn HU chuyển từ pure black/trung tính sang họ **midnight** (blue-tint, chroma < 5%, luminance < 10%) — `night-900 #12151b` làm nền stage, ramp surface `night-850 → night-400`, ramp chữ `fog-100 → fog-500`; mọi giá trị lấy từ nguồn primary (Material M2/M3, Primer dark, skill color.md) và chỉ sống trong token `@theme` của `prototype/src/style.css`. Kèm theo: **cấm tuyệt đối Tailwind JIT arbitrary values** (`bg-[#...]`, `text-[12px]`, `w-[76px]`...) — muốn dùng giá trị mới phải tạo token trước; trước khi dọn có 30+ hex rải trong 10 file với 3 hệ hue lẫn nhau.

## Considered Options

- **Pure black**: loại — Material M2 (bóng/depth vô hình, eye strain), LCD recessed không có lý do OLED, nền đen trùng bezel vật lý.
- **Space gray trung tính** (zinc/neutral `#09090b → #262626`): loại — trùng tông viền đen + dock Flyme, khó tách pane app khỏi hệ thống; skill đã anchor sẵn nền blue-tint (`#12151B`/`#1C2028`).
- **Apple true black base**: không copy — đó là OLED iPhone; chỉ lấy giá trị elevated `#1C1C1E` (khớp night-800).

## Consequences

- Đừng "sửa lại" nền về `bg-black`, `#1a1a1a`, `#404040` hay gray trung tính không hue — đã có chủ đích, ADR này là căn cứ. Cả hex Tailwind trong token **pin giá trị v3** (v4 OKLCH đổi một số shade) — cố ý để không nhảy màu.
- Màu mới phải được quyết một chỗ (`@theme`), không hex trần trong component, kể cả inline style (dùng `var(--color-*)`).
- Contrast đã đo WCAG cho các cặp chính (text chính 15.05:1, phụ 6.28:1, caption 5.94:1, icon nghỉ 3.57:1); hai cặp borderline đã flag trong research doc (fog-400 4.49:1, paper-muted 4.43:1 — chỉ dùng cho công cụ designer, không phải màn HU).
- Rule cấm JIT ghi trong `prototype/AGENTS.md` để mọi agent run sau tuân thủ.

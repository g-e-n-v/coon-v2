# Accent HU chuyển cyan → Flyme Azure h207, track picker recessed night-850

Từ research `docs/research/hu-accent-color-candidates.md` (2026-11-06): accent của app đổi từ Tailwind cyan v3 (h187–196, `#155e75` đứng đầu — bị chê "không công nghệ lắm", và đo WCAG chỉ đạt **2.52:1** trên nền night-900, dưới ngưỡng UI 3:1; trên track night-800 chỉ 2.25:1) sang họ **Flyme Azure h207** — bám brand blue `#008CFF` mà Meizu công bố kèm phát biểu chính hãng "tương lai, dịu" cho chính hệ điều hành đang chạy trên xe (Flyme Auto), nằm giữa dải "tech" 207–226° mà AAOS ("car accent" của Google), CarPlay `#0A84FF`, AGL `#2962FF`, Tesla `#3E6AE1`, MBUX đều chọn. Ramp mới, token `@theme` pin hex: `accent-azure-900 #173349`, `accent-azure-800 #2d6c99` (thumb picker + hover chrome), `accent-azure-700 #31709e` (pressed), `accent-azure-300 #9fd0f5` (text/icon accent), `accent-azure-400 #4f89b3` (variant thumb sáng nếu cần). Day anchor (khi làm day theme): gần `#008CFF`.

Cặp thumb/track được sửa bằng cách **làm recessed track**: track picker `night-800 → night-850` — thumb azure-800 vs track đạt **3.06:1 ✓**, thumb vs nền night-900 **3.24:1 ✓**, fog-100 trên thumb **4.65:1 ✓**. Phương án thay thế đã đo (không chọn): thumb sáng azure-400 + chữ night-900 (4.84/4.32 ✓) — giữ lại khi muốn thumb nổi mạnh hơn. Label thumb luôn `fog-100`; fog-200 trên azure-800 chỉ 3.66 ✗, cấm đặt làm chữ.

## Considered Options

- **HarmonyOS Royal h220** (`#0A59F7`): nhường lại — anchor xác minh được nhưng đọc "Huawei", hue 220 trôi về tím khi desaturate sâu, fog-100/800 chỉ còn 4.55.
- **NIO Teal h180** (`#00BEBE`): loại — hue nằm đè dải cyan cũ (187–196), không xử được khiếu nại gốc.
- **XPeng Lime h76** (`#A4CE4C`): loại — anchor chỉ là accent web, đụng semantic success.
- **Xiaomi Warm Orange h25** (`#FF6900`): loại — warm đọc premium/sport (Maybach/Lucid/Genesis/Rivian), đụng semantic warning; Google đã chốt car accent = blue.
- **Thumb tối + viền night-600**: loại — viền/track 1.34:1, không sửa được contrast ranh giới.

## Consequences

- Đừng "sửa lại" accent về cyan/teal h180–196 hay đổi track về night-800 (thumb/track rớt 2.89 ✗) — đã đo fail, ADR này là căn cứ.
- Màu accent mới phải đi qua token `accent-azure-*` trong `@theme`, không hex trần (rule ADR 0014 giữ nguyên).
- Flyme Auto không công bố token cockpit (xác nhận qua Galaxy E5 OTA 4/2026: màu đổi theo bản) — ramp là giá trị tự dựng desaturated 40–55% sat, **không** đem anchor sat 100% lên nền đêm (glare).
- Day theme chưa thiết kế: khi làm, accent day lấy gần anchor hơn (vùng `#008CFF`), không tái dùng stop đêm.
- Nút chrome toolbar giữ cấu trúc rest/hover/active = 900/800/700, text accent-300 (300/900 = 7.98:1 ✓).

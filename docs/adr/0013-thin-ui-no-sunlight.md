# Thiết kế không cho nắng trực tiếp, weight hạ một bậc, số giữ Lexend trên prototype

Ba quyết định từ buổi review top bar (2026-11-05), thay đổi các guidance đang cấm weight mảnh và cấm số dùng Lexend.

## Quyết định

1. **Cabin không bao giờ có nắng trực tiếp chiếu vào panel** (HU nằm recessed trong dashboard Coolray). Không thiết kế cho glare trời; requirement legibility giữ nguyên ở brightness 10 (đêm) và 255 (max trong nhà, không phải nắng gắt). Mọi câu "sunlight/glare/noon sun" trong skill `coon-ui-design` và docs research được sửa theo.
2. **Thang weight hạ một bậc cho toàn prototype**: display/title/heading 600→**500**, body+ 500→**400**, body/caption/micro 400→**300**. Weight 300 được phép (bỏ luật "No Light 300" trong skill). Đo thực nghiệm canvas cho thấy 300 vs 400 gần như identical ở 24–28px — quyết định này vì triết lý mảnh, không phải độ mỏng đo được.
3. **Số glance-critical giữ Lexend trên prototype** — supersede phần `font-num` của ADR 0012. Jitter khi đổi digit được chấp nhận vì số nằm trong thanh mảnh, thay đổi ±vài px khó nhận ra. Token `--font-num` (Roboto Mono) giữ lại trong `style.css` để revisit khi dựng app Compose thật.

## Consequences

- Icon MingCute giữ nguyên bộ, size chuẩn mới 48px (stroke 3.0px — số đo trong `docs/research/thin-ui-philosophy.md`)
- Icon + value + giờ dùng near-white **#e7e9ee** (vòng review 3: 70% bị "chìm" trên nền đen); sub/ngày 50%, muted 30%. Độ mảnh do weight + size đảm nhiệm, contrast không kiêm nhiệm "làm nhẹ" nữa. #e7e9ee thay cho #FFF thuần theo rule off-white của skill
- Hierarchy top bar (vòng review thứ 2, thực nghiệm trên màn): time **36px/400** (token `chrome-time`), value **24px/300** (= size caption), sub + ngày **20px/300** (= size micro). Scale type của skill được chỉnh cho content; **chrome (top bar) nhỏ hơn một bậc so với content** — chuỗi quen thuộc (SSID, nhiệt độ, giờ) không cần cỡ body 28px để đọc trong 1 glance
- Đừng "sửa lại" weight về 600/500/400 hay đổi số sang font-num trong prototype — cả ba đều có chủ đích, có ADR này làm căn cứ

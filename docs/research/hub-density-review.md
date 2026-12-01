# Hub density review

## Phạm vi và đính chính

- Chỉ sửa tài liệu này; không sửa code, không tạo ADR, không chạy server/browser trong scope nghiên cứu. Kết quả browser dưới đây **do parent cung cấp**, không phải phép đo độc lập của người viết note.
- **Các recommendations ban đầu đã được thay thế bởi kết quả browser và yêu cầu ảnh của user bên dưới.** Bỏ các dự tính chiều cao card vì cộng số sai và không phản ánh flex layout thực. Không suy chiều cao rendered từ tổng các khối source.
- Stage cố định 1920×1080 theo `/Users/lucle/code/01-personal/coon/prototype/src/constants/hu-display.ts:1-2`; không giả định kích thước browser hoặc zoom. Quy tắc fixed HU, tokens/constants, không thêm arbitrary utilities: `/Users/lucle/code/01-personal/coon/prototype/AGENTS.md:5-8`.
- File:line bên dưới tham chiếu **source trước sửa** đã đọc trong nghiên cứu; số dòng có thể dịch chuyển sau khi parent sửa code.

## Đối chiếu trước sửa: source và browser

| Vùng | Kết quả browser trước sửa do parent cung cấp | Source giải thích |
|---|---|---|
| Search | Cao **96px** | `h-24`, padding ngang 24, gap 16, icon 36, input body 28px. `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:101-111`. |
| Chip | Cao **72px** | `h-18`, chữ caption 24px, count micro 20px; padding ngang 24, gap giữa chip 24. `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:122-128`. |
| Card | Cao **360px**; title **32px/48px** | Card không có height cố định; padding 24/gap 16, title body-plus với `leading-normal`, description caption cũng có `leading-normal`; CTA cao 72. Không cộng các giá trị này để dự đoán rendered height. `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:48-75`. |
| Home đối chiếu | Text **20px/24px** | Home picker option dùng micro; media artist và toggle label dùng micro. `/Users/lucle/code/01-personal/coon/prototype/src/ui/home/segmented-picker.tsx:90-97`; `/Users/lucle/code/01-personal/coon/prototype/src/ui/home/media-card.tsx:47-48`; `/Users/lucle/code/01-personal/coon/prototype/src/ui/home/toggle-tile.tsx:57-59`. Đây không phải kích thước mọi chữ Home: ambient clock/date có phân cấp riêng. |
| Padding đáy | Main **48px**, grid **24px** | Scroll owner không có pb; main `pb-12`, grid `pb-6`. `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:99,134-140`. Phàn nàn cần xử lý là **bỏ padding đáy**, không thêm trailing inset. |
| Rail clock | Chữ **44px/52.8px**, gap **12px** | Hai dòng giờ/phút, rail rộng 120, top 32; có tabular-nums nhưng chưa có font-num. `/Users/lucle/code/01-personal/coon/prototype/src/ui/side-rail.tsx:8,18-33,38-46`. |

Typography chung: Lexend cho sans, Roboto Mono qua `font-num`; body-plus/body/caption/micro lần lượt 32/28/24/20px. `/Users/lucle/code/01-personal/coon/prototype/src/style.css:6-35`. `leading-normal` của card title ghi đè line-height token 1.2. Hub to hơn Home ở title và search; không cần scale toàn trang hay đổi global type tokens. Home inset X/Y 32, zone gap 24 là nhịp tham chiếu, không phải lý do giữ padding đáy Hub trái yêu cầu user. `/Users/lucle/code/01-personal/coon/prototype/src/constants/hu-display.ts:14-16`.

## Quyết định và kết quả sau sửa do parent cung cấp

- **Card 284px**, title **24px**; thay cho card 360px/title 32px trước sửa. Đây là số browser đo, không phải dự tính từ source.
- **Search 72px**, **chip giữ 72px**. Touch target giữ **≥72px**; hủy đề xuất search 64px, chip/CTA/clear target 56px trước đây. Không thu touch target theo cỡ icon/chữ.
- **Grid cố định 3 cột** để package/mô tả đủ rộng. Bỏ switch 3/4 và plumbing variant/navigate, không chỉ ẩn UI mà để query tiếp tục điều khiển mật độ. Nguồn switch/plumbing trước sửa: `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:7-10,81-82,113-120,136`. Đề xuất 4 cột trước đây đã bị thay thế.
- Bỏ dòng `Prototype · Dữ liệu mẫu · Tải về mô phỏng · … đã tải`; giữ title Hub/result status hữu ích. Nguồn trước sửa: `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:130-132`.
- **Main padding-bottom = 0, grid padding-bottom = 0**, không thêm padding-bottom vào scroll owner hoặc margin card cuối. Tại scroll end, parent đo **card.bottom = scroll.bottom = pane.bottom**, sai số **<1px**. Đề xuất trailing padding 32px trước đây đã bị thay thế hoàn toàn.
- **Giữ clock hai dòng đúng ảnh user**, không đổi thành HH:mm một dòng. Đổi sang **Roboto Mono 56px, line-height 1, gap 8px**; parent đo width chữ **67px trong rail 120px**. Đề xuất HH:mm trước đây trái yêu cầu ảnh và đã bị hủy. Không bê clock Home 88px vào rail; Home clock thuộc AmbientStatus riêng (`/Users/lucle/code/01-personal/coon/prototype/src/ui/home/ambient-status.tsx:19-28`).
- Các size/type khi triển khai vẫn tuân thủ constants/tokens theo AGENTS; tài liệu không chỉ định thêm các chỉnh sửa hình học chưa được parent cung cấp hoặc đo xác nhận.

## Kiểm tra browser được parent báo cáo

- **Day/night: không overflow.**
- **Search/filter/download mock: pass.**
- **Scroll end:** card cuối, scroll và pane khớp đáy, sai số <1px như trên.
- Không suy rộng kết quả này thành kiểm thử download/install production hay mọi viewport/font fallback; không tự giả định kích thước browser.

## Placeholder download ≠ chức năng app production

- Catalog trước sửa là mảng 12 item hard-code; tải chỉ thêm packageId vào state cục bộ, disable nút và hiện `Đã tải (mô phỏng)`. Không có request tải, progress, persist, install hay kiểm tra package trong file đã review. `/Users/lucle/code/01-personal/coon/prototype/src/routes/coon/_shell/hub.tsx:26-39,66-74,85,137`.
- Bỏ dòng debug **không biến placeholder thành download thật**. Giữ ý nghĩa mô phỏng trong trạng thái/accessible copy, không đổi thành khẳng định “Đã cài”. Kết quả download mock pass chỉ xác nhận hành vi prototype; review không kiểm chứng hoặc đề nghị sửa luồng tải/cài native production.

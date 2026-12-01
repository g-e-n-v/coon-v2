# Nghiên cứu: Widget Waze trên Android & khả năng nhúng widget "vị trí hiện tại" vào app thứ ba

> Ngày research: 13/11/2026. Các claim đều kèm link nguồn gốc (Waze Help chính thức, Google for Developers, Android Developers).

---

## 1. Waze có chính thức phát hành home-screen widget trên Android không?

**Kết luận: KHÔNG.** Waze không phát hành bất kỳ AppWidget nào cho màn hình chính trên Android.

Bằng chứng:
- Trung tâm trợ giúp chính thức của Waze (support.google.com/waze) **không có bất kỳ bài viết nào về "widget"** — kết quả tìm kiếm trong Help Center chỉ trả về các bài về car icon, dark mode, always-on display… (nguồn: https://support.google.com/waze/?hl=en — duyệt toàn bộ chuyên mục "Manage your driving experience", không có article widget).
- **Trang Google Play của Waze không nhắc đến chữ "widget" trong phần mô tả ứng dụng** (đã kiểm tra toàn văn mô tả tại https://play.google.com/store/apps/details?id=com.waze).
- Trên cộng đồng Waze có các yêu cầu ("feature request") về widget nhưng không được Waze đáp ứng, ví dụ thread "Widget for waze": https://support.google.com/waze/thread/162421789/widget-for-waze (chỉ là yêu cầu của người dùng, không phải tính năng chính thức).

Do đó:
- **Không có widget Waze nào hiển thị vị trí hiện tại / ETA trên home screen.** Thông tin ETA/vị trí chỉ hiển thị trong giao diện của chính app Waze, hoặc qua Android Auto.

---

## 2. Một app thứ ba có thể host/nhúng widget của Waze không?

**Kết luận: Không khả thi — vừa không có widget để host, vừa bị giới hạn kỹ thuật.**

Yêu cầu kỹ thuật đối với AppWidget host (nguồn: https://developer.android.com/develop/ui/views/appwidgets/host):
- Host phải khai báo quyền `BIND_APPWIDGET` trong manifest, và **người dùng phải cấp quyền theo từng lần bind** qua `bindAppWidgetIdIfAllowed()` hoặc dialog `ACTION_APPWIDGET_BIND`.
- Tài liệu Android nêu rõ AppWidget host là việc của **"home screen replacement or a similar app"** (tức launcher) — "This isn't something that most apps need to do".
- Điểm mấu chốt: **Waze không xuất bản bất kỳ AppWidgetProvider nào**, nên không có gì để bind — dù app của bạn là launcher hay được cấp `BIND_APPWIDGET` cũng không thể hiển thị "widget Waze" vì nó không tồn tại.
- Lưu ý thêm: một app thường (không phải launcher) vẫn *có thể* implement `AppWidgetHost` về mặt API, nhưng Waze cũng không có chính sách/SDK cho phép nhúng map hoặc giao diện điều hướng của nó (xem mục 3).

---

## 3. Các lựa chọn thay thế cho app trên head unit ô tô (Android 9, system app UID 1000)

### 3.1. Waze Deep Links (khuyến nghị — officially supported)
Nguồn chính thức: https://developers.google.com/waze/deeplinks
- Waze hỗ trợ URL `https://waze.com/ul?...` (hoặc scheme `waze://` khi chắc chắn app đã cài) để **app thứ ba mở Waze**: tìm kiếm (`q=`), điều hướng tới toạ độ (`ll=...&navigate=yes`), tới favorite (`favorite=work|home`), set zoom (`z=`), tránh phí (`avoid_tolls=`), v.v.
- Đây là **lighweight alternative** được chính Waze khuyến nghị khi không cần real-time data (trích từ trang Transport SDK).
- Hạn chế: chỉ **mở Waze và điều hướng trong app Waze**; **không** trả về ETA/vị trí hiện tại cho app gọi. Không thể hiển thị dữ liệu Waze trong UI của app của bạn.
- Mẹo theo docs: luôn thêm `utm_source` vào deep link để được hỗ trợ tốt hơn.

### 3.2. Waze Transport SDK / Navigation Connect
Nguồn chính thức: https://developers.google.com/waze/intro-transport
- Waze Transport SDK cung cấp **ETA & routing points** dựa trên dữ liệu giao thông real-time của Waze — nhưng **chỉ dành cho đối tác (partnership)** với Waze, chủ yếu công ty vận tải/taxi có số lượng driver lớn.
- **Quan trọng: hỗ trợ Transport SDK sẽ kết thúc ngày 01/11/2026**, Waze khuyến nghị chuyển sang **"Navigation Connect"** — sản phẩm điều hướng hợp nhất mới (link dẫn tới Waze Partner Hub: https://www.waze.com/partnerhub).
- Docs ghi rõ SDK **KHÔNG** hỗ trợ:
  - nhúng bản đồ & điều hướng Waze vào app của bạn ("The Waze map and navigation embedded in your app" — không được phép),
  - truy cập dữ liệu Waze phía server,
  - xây dựng app điều hướng riêng.
- Yêu cầu kỹ thuật: Android 4.4+, Waze 4.43+ (nên Android 9 trên head unit đáp ứng nếu được duyệt làm partner).
- **Không có API công khai nào trả về "vị trí hiện tại của người dùng trên Waze" hoặc ETA cho app thường** — chỉ có thể lấy ETA/routing qua chương trình đối tác (Transport SDK / Navigation Connect).

### 3.3. Car App Library (Android for Cars App Library)
- Waze **không** được xây trên Jetpack Car App Library; nó chạy trên Android Auto qua cơ chế projection của riêng Waze. Trên Android Auto, chỉ app đáp ứng tiêu chí của Google mới được phép; danh sách app trên head unit do Google kiểm duyệt.
- App của bạn (system app trên head unit Android 9) **không thể** dùng Car App Library để "nhúng" Waze — thư viện này chỉ để app tự render UI trên màn hình xe, không phải container cho app khác.
- (Không tìm thấy tài liệu công khai nào của Waze về hỗ trợ Car App Library — phần này là đánh giá dựa trên kiến thức nền, **không có URL nguồn chính xác**.)

### 3.4. Giới hạn & ghi chú hệ thống
- App của bạn là system app UID 1000 → có thể tự cấp `BIND_APPWIDGET` và làm host, nhưng như mục 2: Waze không có widget/provider nào để bind.
- Deep link là con đường thực tế duy nhất **không cần đối tác**: app head unit gọi `waze://ul?...` để mở Waze full-screen; hoặc nếu head unit cho phép chạy nhiều cửa sổ/split-screen, Waze có thể chạy cạnh app của bạn (phụ thuộc ROM, không phải API của Waze).

---

## 4. Tương thích Waze trên Android Auto / Flyme Auto (điểm cộng)

- **Android Auto: được hỗ trợ chính thức.** Nguồn: https://support.google.com/waze/answer/15113302 — "Android Auto brings Waze to your car display", hỗ trợ cả **instrument cluster** trên xe hỗ trợ; tương thích trang: https://support.google.com/androidauto/answer/7441088. Điều này là điểm cộng lớn: nếu head unit của bạn hỗ trợ Android Auto (kể cả AppMode/wireless), Waze hiển thị full tính năng kèm ETA ngay trên màn hình xe mà không cần tích hợp gì.
- **Flyme Auto (Meizu):** không tìm được trang tài liệu chính thức (Waze Help / developers) xác nhận Waze hỗ trợ Flyme Auto trong lần research này (công cụ tìm kiếm bị chặn bot). **Không xác nhận được từ nguồn chính thức** — cần kiểm tra thêm trực tiếp trên thiết bị hoặc forum Meizu.

---

## Tóm tắt kết luận

| Câu hỏi | Trả lời |
|---|---|
| Waze có widget home-screen trên Android? | **Không** — không phát hành widget nào, kể cả widget vị trí/ETA |
| App thứ ba nhúng được widget Waze? | **Không** — không có provider để bind; AppWidget host vốn là việc của launcher |
| Lấy ETA/vị trí qua API công khai? | **Không có API công khai**; chỉ Transport SDK (đối tác, sắp kết thúc 01/11/2026, thay bằng Navigation Connect) cung cấp ETA/routing |
| Giải pháp thực tế cho head unit | ① Deep link `waze://ul?...` (chính thức), ② Android Auto trên head unit (chính thức, có ETA trên màn hình xe), ③ đăng ký đối tác Navigation Connect nếu cần dữ liệu |

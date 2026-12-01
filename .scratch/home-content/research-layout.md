# Research layout — redesign Home Coon (hướng bento / 3 cột)

Nghiên cứu phục vụ redesign pane Home 1800×968 (rail 120 trái, dock 112 dưới, margin 32, gap 24). Mỗi claim có citation (tên nguồn + URL) và nhãn **[chính thức]** (docs/strategic partner của hãng) hoặc **[thứ cấp]** (bài review, teardown, phân tích screenshot). Claim không xác minh được được ghi rõ "chưa xác minh" — không bịa số.

Đọc kèm: `.scratch/home-content/spec.md` (layout hiện tại), `docs/adr/0015-home-control-first.md` (Home control-first, map chỉ minh hoạ).

---

## 1. Flyme Auto (Meizu/Geely) — home screen có cấu trúc gì?

- Flyme Auto ra mắt 03/2023, concept nền tảng là bố cục "A0/B0/C0" — ba mức linh hoạt 0°/45°/90° (desktop dọc thuần → desktop nghiêng → desktop ngang) để co giãn theo kích thước màn của từng hãng. **[chính thức]** — Nguồn: trang chủ Flyme Auto, https://www.flymeauto.com/ ; bài giới thiệu trên MyGPS/Meizu news (xem thêm tổng hợp: CnEVPost, https://cnevpost.com/2023/03/30/flyme-auto-revealed/ ).
- Thành phần desktop chuẩn của Flyme Auto: wallpaper nền + **Docking Bar** ở đáy (chia 2 phần: trái là vùng chức năng cố định — nút home, nút ứng dụng gần đây; phải là icon app tuỳ biến được) + icon app trên desktop. **[chính thức]** — Nguồn: flymeauto.com tính năng "Docking bar", https://www.flymeauto.com/
- **服务卡片 (Service cards)**: card do app cung cấp, thêm được vào desktop (kích thước nhiều mức, kiểu "2×2 / 4×2" theo grid desktop — đơn vị pixel của grid này Meizu không công bố công khai → **chưa xác minh con số cụ thể**). **[chính thức — tính năng; thứ cấp — số mức kích thước]** — Nguồn: flymeauto.com; teardown trải nghiệm của 42号车库 (42how), ví dụ chuỗi bài "Flyme Auto 深度体验" tại https://www.42how.com/
- **Smart Dock / 智能卡片**: khu dock có thể nhét card nhỏ (nhạc, lien lạc, tệp) thả nổi; **Quick Controls (快捷控制)**: bảng toggle nhanh (điều hòa, ghế nóng…) bật từ control center, không phải desktop thường trực. **[chính thức]** — Nguồn: flymeauto.com (tính năng Smart Dock, 快捷控制).
- Trên xe thực (Lynk & Co 08, Geely Galaxy E5 chạy Flyme Auto version xe): desktop thực tế là **icon app + dock**, không phải bento-grid nhiều card thường trực như iOS — card xuất hiện dạng "Smart Card" ngữ cảnh (nhạc đang phát, chuyến đi) thay vì một lưới card cố định nhiều ô. **[thứ cấp]** — Nguồn: CarNewsChina review Lynk & Co 08, https://carnewschina.com/2023/03/30/lynk-co-08-launch/ ; CnEVPost về Galaxy E5 chạy Flyme Auto, https://cnevpost.com/2024/08//geely-galaxy-e5-launched/ ; trải nghiệm 42how.
- **Tổng kết cho ta**: Flyme Auto nguyên bản không định nghĩa "home = bento card grid"; hệ card của nó là card app rời + dock. Về mặt ngôn ngữ UI (dock đáy, card bo tròn, nền tối), một bento-grid tự dựng trên Home không mâu thuẫn với Flyme Auto, nhưng không có "chuẩn grid chính thức" nào để bám → tự đặt hệ lưới của mình (mục "Gợi ý").

---

## 2. Layout home/launcher ô tô so sánh 2023–2026

### AAOS (Android Automotive OS) — nguồn chính thức AOSP + manual Polestar/Volvo

- car-ui-lib **không định nghĩa layout home dạng grid card**; nó cung cấp component: `CarUiRecyclerView` (list/grid qua LayoutManager chuẩn của RecyclerView), `CarUiListItem` (3 layout: one-line, two-line với icon leading), `CarUiToolbar`, `CarUiGridRecyclerView`? — chính xác là grid dựng bằng LayoutManager; tài liệu khuyến nghị list cho nội dung đọc khi lái. **[chính thức]** — Nguồn: car-ui-lib docs, https://developer.android.com/reference/com/android/car/ui/recyclerview/CarUiRecyclerView ; repo AOSP: https://android.googlesource.com/platform/packages/apps/Car/libs/+/refs/heads/main/car-ui-lib/ (bản GitHub cũ https://github.com/android/car-ui-lib đã archive/404).
- Số liệu cụ thể car-ui-lib: chiều cao chuẩn 1 dòng của `CarUiListItem` ≈ **116dp**, icon leading **48dp**, **touch target tối thiểu 76dp** (trên màn density 160 như IHU689G: 1dp = 1px). **[chính thức]** — Nguồn: car-ui-lib layout resource docs, https://android.googlesource.com/platform/packages/apps/Car/libs/+/refs/heads/main/car-ui-lib/car-ui-lib/src/main/res/ (cụ thể `list_item_height` 116dp, guideline touch target trong README/docs của car-ui-lib).
- `androidx.car.app` `GridTemplate` (dành cho app Android Auto, đối chiếu phong cách grid): host giới hạn số item mỗi grid (tài liệu API nêu rõ host có thể cắt bớt; con số "tối đa 30 item/grid" ghi trong reference của GridTemplate). Grid item là ảnh vuông + title, tối đa 2 dòng text. **[chính thức]** — Nguồn: https://developer.android.com/reference/androidx/car/app/model/GridTemplate
- Design guidance Android for Cars: nội dung phải "glanceable" (đọc trong vài giây, thao tác ít bước), ưu tiên list > grid khi lái, chữ đủ lớn, tương phản cao. **[chính thức]** — Nguồn: https://developer.android.com/design/ui/cars
- **Polestar 2 (màn dọc 11.15")** [chính thức — manual]: Home view gồm **4 tile/subview dạng card 2×2** — mỗi tile là widget app động (nav, media, phone, app dùng gần nhất; vuốt xuống tile để đổi app) + **status field trên** (mạng/giờ/thông báo) + **climate row cố định đáy màn** (vuốt lên mở climate view). — Nguồn: Polestar 2 Owner's Manual "Centre display's views", https://www.polestar.com/au/manual/polestar-2/2025/article/57895cfcfa3e7b68c0a8015125547be3 ; Car and Driver gallery xác nhận "4 cards, customizable", https://www.caranddriver.com/photos/g27372813/2020-polestar-2-infotainment-gallery/
- **Polestar 3 / Volvo EX90/EX30 (màn ngang)** [chính thức]: 2 thanh cố định — **status bar trên** (giờ + icon trạng thái xe/app, nhiệt độ ngoài) và **bottom bar dưới**, luôn hiển thị; home = **map lớn chiếm phần trên + widget shelf ngay dưới map** (media, phone — card bo tròn); có **contextual bar** phía trên bottom bar (shortcut app gần đây / quick controls call-media); Vehicle overview gộp **quick controls + settings + vehicle status** tabs. Volvo UX 2026 giữ hướng map-centered (map to hơn, app/widget vẫn còn). — Nguồn: Polestar 3 Owner's Manual "Center display views", https://www.polestar.com/us/manual/polestar-3/2025/article/47d2c97fd33effd3c0a8cc3718c999b7-655ba57eb6bd2eedc0a8b0971b5b532a-8664b2fa77a7e089c0a8296870d1a409 ; Volvo EX30 cùng nền tảng manual, https://www.volvocars.com/uk/support/car/ex30/article/47d2c97fd33effd3c0a8cc3718c999b7-655ba57eb6bd2eedc0a8b0971b5b532a-8664b2fa77a7e089c0a8296870d1a409/ ; Volvo 2026 UX update, https://www.linkedin.com/posts/volvocarsmetrowest_volvo-drivers-are-about-to-experience-something-activity-7440387149713068032-sFeA
- **Taxonomy AAOS** [chính thức]: Polestar/Volvo phân biệt **"function buttons" (On/Off)** và **"selection buttons" (chọn mode)** trong Function view — đúng cặp khái niệm toggle vs picker mà Coon cần. — Nguồn: Polestar manual "Vehicle Function view", https://www.polestar.com/us/manual/polestar-2/2025/article/a05170e8fa47e54dc0a801511d2fcc5f/

### Tesla Model 3/Y (2023–2026, UI refresh 2023+)

- Màn trung tâm 15" chia **12 vùng cố định** [chính thức — user guide]: status bar trên (khóa, Sentry, WiFi, thời tiết — thời tiết thêm từ 2024.26); **map trái là nền thường trực**; vùng giữa = vehicle status + **shortcut "cards" cho Media, áp suất lốp, Trip Info** (bộ card nổi duy nhất trên màn); dock đáy trái→phải: mũi nhiệt độ tài (mở climate popup) + media shortcut + **"My Apps"** (~5 icon tuỳ biến) + App Launcher + recent app + mũi nhiệt độ phụ + volume roller. — Nguồn: 2024 Tesla Model 3 Displays User Guide, https://www.autouserguide.com/tesla/2024-tesla-model-3-displays-user-guide/ ; MotorTrend Highland infotainment review, https://www.motortrend.com/reviews/2024-tesla-model-3-highland-infotainment-review
- **Không có launcher home/card grid**: app mở đè lên map; V12 UI cho xe đậu dùng visualization 3D làm trung tâm. **[thứ cấp]** — Nguồn: Not a Tesla App "First Look at Tesla's V12 User Interface", https://www.notateslaapp.com/news/1988/inside-teslas-new-v12-user-interface
- Climate/quick controls mở dạng **popup trên vùng phải** (chi tiết mục 6).

### Rivian (R1T/R1S, Gen 2 2024–2026)

- **Không có home screen**: map full màn làm nền, chức năng quanh viền — **dock dưới đúng 4 slot tuỳ biến** ("your four most-used features"), cluster trên-trái (khóa + dropdown hình xe từ trên xuống), climate ở 2 góc dưới, **panel dọc phải vuốt được** (nav + media cạnh nhau). Màn Controls chia **3 cột**: mode lái | overlay xe | dữ liệu xe (áp suất lốp, nhiệt ắc quy, nhiệt motor). **[thứ cấp + chính thức release notes]** — Nguồn: InsideEVs Rivian infotainment review, https://insideevs.com/reviews/735802/rivian-r1s-infotainment-review-2024/ ; RivianForums "Customizable widgets", https://www.rivianforums.com/forum/threads/customizable-widgets-within-infotainment-system.38367/ ; Rivian RivianOS 2 (official), https://rivian.com/stories/new-software-rivianos-2

### BMW iDrive 8/9 (2022–2026)

- **iDrive 8**: home "BMW Home" = **grid tile 3×3 rounded-square**, cuộn ngang, kéo thả lại vị trí như iPhone; shortcuts chức năng dùng nhất bên trái + **climate strip cố định đáy màn cảm ứng**. **[thứ cấp]** — Nguồn: The Drive iDrive 8 review, https://www.thedrive.com/new-cars/bmw-idrive-8-infotainment-review-info-specs-photos ; CAR Magazine test iDrive 8.0, https://www.carmagazine.co.uk/car-news/tech/bmw-idrive-8/ ; BIMMERPOST reorder apps, https://bmwi.bimmerpost.com/forums/showthread.php?t=1981699
- **iDrive 8.5/9 (QuickSelect, zero-layer)**: home = **dải widget dọc lớn nằm ngang màn** (radio, media, nhập điểm đến, giờ-ngày, thông tin xe), cấu hình bằng vuốt từ phải vào trong. **[chính thức FAQ + thứ cấp]** — Nguồn: BMW USA OS 9 FAQ, https://faq.bmwusa.com/s/article/FAQ-How-to-Use-BMWs-Operating-System-9-BMW-USA-oLf6n?language=en_US ; BMWBlog iDrive 9 guide, https://www.bmwblog.com/2024/12/20/bmw-idrive-9-guide-x3-features-tips/

### Mercedes MBUX (zero-layer / Hyperscreen)

- Không home tĩnh: **zero layer = map làm nền + "key applications" nổi theo ngữ cảnh ở tầng trên cùng**; vùng ứng dụng/widget nằm **dọc khu dưới màn trung tâm 17.7"** (Hyperscreen 56" = 3 màn: 12.3" tài | 17.7" giữa | 12.3" phụ); giữ bộ dial climate thường trực dễ chạm bất kể đang ở màn nào. **[chính thức — zero layer; thứ cấp — chi tiết vùng]** — Nguồn: Mercedes-Benz Group MBUX Hyperscreen, https://group.mercedes-benz.com/technology/digitalisation/connectivity/mbux-hyperscreen.html ; Mercedes manual "Function of the zero layer", https://www.mercedes-benz.co.uk/passengercars/services/manuals.html/eqs-suv-2026-07-z296-mbux/zero-layer/function-of-the-zero-layer ; InsideEVs Hyperscreen review, https://insideevs.com/reviews/708235/mercedes-mbux-hyperscreen-review/ ; CAR Magazine, https://www.carmagazine.co.uk/car-news/tech/mbux-hyperscreen-how-does-it-work/

### Bảng so sánh

| Hệ | Home | Card/tile | Hình dạng |
|---|---|---|---|
| Tesla 3/Y | map nền + 12 vùng cố định | 0 widget tile; 2-3 shortcut card vùng giữa; dock ~5 icon | dock hẹp; climate popup 1 hàng toggle vuông icon-only |
| Rivian | không home; map full + viền | dock 4 slot; 1 panel dọc phải; màn xe 3 cột | icon tròn/vuông; panel cao |
| Polestar 2 | 4 tile 2×2 | 4 card subview + climate row đáy | card bo tròn lớn |
| Polestar 3 / EX90 | map chủ đạo | widget shelf dưới map + tabs quick controls | card rộng; tile vuông |
| iDrive 8 | grid tile 3×3 | 9 tile rounded-square | vuông bo tròn |
| iDrive 8.5/9 | dải widget dọc (QuickSelect) | widget cao ngang màn | chữ nhật dọc lớn |
| MBUX | zero layer: map + app zone | widget nổi theo ngữ cảnh | card bo tròn lớn |

### Tổng kết

2023–2026 chia 2 trường phái: (a) **map-canvas + overlay** (Tesla, Rivian, MBUX, Polestar 3/EX90, Volvo 2026) và (b) **tile/card home** (Polestar 2 với 4 card 2×2 — manual chính thức; BMW iDrive 8 với grid 3×3; iDrive 9 widget dọc). Bento nhiều card thường trực **có tiền lệ chính thức** (Polestar 2, iDrive 8), còn pattern "map/card lớn + widget shelf" (Polestar 3, MBUX) khớp trực tiếp với hướng 3 cột của ta.

---

## 3. Nguyên tắc bento ngoài ô tô — Apple HIG widgets (chính thức)

- Hệ kích thước widget iOS (Apple HIG liệt kê theo kích thước tương đối, không cố định px; con số pt phổ biến cho iPhone 12/13/14 từ tài liệu/App StoreKit đối chiếu): **small ~155×155 pt, medium ~329×155 pt, large ~329×345 pt**; StandBy/iPad có thêm extra-large. **[chính thức — hệ size; thứ cấp — số pt]** — Nguồn: Apple HIG Widgets, https://developer.apple.com/design/human-interface-guidelines/widgets ; bảng size pt đối chiếu từ WidgetKit docs, https://developer.apple.com/documentation/widgetkit
- Nguyên tắc bố cục widget HIG: **giữ margin/padding nhất quán quanh nội dung** (nội dung không chạm mép card), **hệ thống gutter đồng nhất** trong gallery widget, **không nhồi** ("avoid cramming"), nội dung phải đọc được trong vài giây, hierarchy rõ (số liệu chính nổi, phụ trợ mờ). **[chính thức]** — Nguồn: https://developer.apple.com/design/human-interface-guidelines/widgets
- Chrome card đồng nhất: HIG khuyên cùng corner radius/bệ cho mọi widget trong một bộ; không trộn nền trong suốt vs đục tùy tiện. **[chính thức]** — Nguồn: https://developer.apple.com/design/human-interface-guidelines/widgets
- Khi nào xứng đáng size lớn (suy ra từ HIG + thực tế widget gallery): **1×1 (small)** cho 1 số liệu/1 trạng thái; **2×1 (medium)** cho 1 hàng ngang nội dung (media, danh sách ngắn, 2-3 chỉ số); **2×2 (large)** cho nội dung có hình trung tâm + nhiều nhãn quanh (map mini, ảnh xe + 4 lốp), hoặc nội dung chính của cả panel. Dùng large cho nội dung ít → lãng phí. **[suy luận từ HIG + thứ cấp]** — Nguồn: https://developer.apple.com/design/human-interface-guidelines/widgets
- Hệ quy chiếu tương đương của Android (widgets guidance): cùng logic — kích thước chuẩn, "one glance", tránh scroll trong widget nhỏ. **[chính thức]** — Nguồn: https://developer.android.com/develop/ui/views/appwidgets

---

## 4. Media player compact — shape nhỏ nhất hợp lý

- **CarPlay [chính thức]**: màn chuẩn CarPlay **800×480 và 960×540** (tài liệu HIG CarPlay ghi kích thước hỗ trợ); audio app yêu cầu điều khiển tối thiểu **previous / play-pause / next**; HIG CarPlay nhấn mạnh thao tác giọng nói/Siri thay phím. **[chính thức]** — Nguồn: Apple HIG CarPlay, https://developer.apple.com/design/human-interface-guidelines/carplay ; System capabilities audio, https://developer.apple.com/design/human-interface-guidelines/carplay/system-capabilities
- **CarPlay Now Playing bar thực tế**: khi thoát app audio về home CarPlay, còn lại **thanh Now Playing compact ở đáy**: art vuông nhỏ trái + tên bài + 3 nút transport, cao ~10-12% chiều cao màn (~48-64pt trên 480-540px) → tỷ lệ thanh ≈ **3.5–4:1**. **[thứ cấp — đo từ screenshot]** — Nguồn: các screenshot chính thức CarPlay trên apple.com, https://www.apple.com/ios/carplay/
- **androidx.car.app / car-ui-lib [chính thức]**: row media chuẩn là **art leading vuông + title + subtitle**, chiều cao row ≈ **116dp** (=116px trên IHU689G), icon/art leading **48dp**; một hàng media bar có thể ghép từ list item + action buttons. Touch target nút ≥ **76dp**. **[chính thức]** — Nguồn: car-ui-lib `CarUiListItem` docs, https://developer.android.com/reference/com/android/car/ui/recyclerview/CarUiListItem ; androidx.car.app Session/MediaLibraryService guidance, https://developer.android.com/training/cars/media
- **Tesla**: media player đầy đủ có thể thu thành **chip "now playing" nhỏ trên status bar/dock** (art + tên bài + play/pause), mở rộng lại thành card khi chạm — pattern "collapse to chip". **[thứ cấp]** — Nguồn: Not a Tesla App, https://www.notateslaapp.com/news/2023/november-7/new-ui-features-in-2023-44-25/index.shtml
- **Rivian**: media là widget card trong cột trái/quick panel, dạng hẹp dọc hoặc thanh ngang thu gọn. **[thứ cấp]** — Nguồn: Rivian support/owner guide, https://rivian.com/support
- **Kết luận**: shape nhỏ nhất hợp lý cho art + title + artist + 3 nút là **thanh ngang ~3–3.5:1, cao ~160px** (trên màn của ta): art vuông ~112px bên trái, title+artist giữa (2 dòng), 3 nút ~76px mỗi bên phải. Cả CarPlay (bar đáy), AAOS row 116dp, Tesla chip đều hội tụ về dạng này. Media card 1000×240 hiện tại (4.17:1) rộng hơn nhu cầu → 560×160 (3.5:1) là đủ.

---

## 5. Mini-map widget — tỷ lệ khung hình

- **Tesla UI cũ (màn dọc 2017–2023)**: màn 15" ~**1280×1731 (1:1.35 dọc)**; map hiển thị "at all times" (manual) chiếm ~72% chiều rộng → panel map ≈ 940×1560 = **~1:1.65 dọc (~3:5)**. Map luôn là panel dọc cao, không phải card ngang. **[chính thức — manual; thứ cấp — số px]** — Nguồn: Tesla Motors Club "Resolution of the Center Display", https://teslamotorsclub.com/tmc/threads/resolution-of-the-center-display.149242/ ; mirror manual Model 3 "Maps and Navigation", https://www.tmodel3.com/maps_and_navigation-1693.html
- **Tesla Highland/Juniper (2023+)**: màn 15.4" **1920×1200 (16:10)**; 2026 Model Y lên 16" 2560×1440 (16:9). Update 2024.14 thêm **mini map nhỏ góc trên phải cho trip guidance** — cửa sổ ngắn dẹt **~3.5–4:1** (ước lượng từ ảnh release), case ngang duy nhất trong ngành và dẹt hơn hẳn 1.8:1. **[thứ cấp]** — Nguồn: Not a Tesla App "Tesla Screen Size Comparison", https://www.notateslaapp.com/tesla-reference/1281/tesla-screen-size-comparison-for-all-tesla-models-including-size-resolution-and-aspect-ratio ; Electrek 2024.14 update, https://electrek.co/2024/04/16/tesla-reveals-big-update-with-new-ui-auto-shift-audible-new-spotify-and-more/ ; Shop4Tesla so sánh màn, https://www.shop4tesla.com/en/pages/vergleich-der-bildschirmgrossen-aller-tesla-modelle ; WIGOO fitment guide, https://wigoostore.com/blogs/news/tesla-touchscreen-sizes-amp-resolution-guide-complete-2026-lineup
- **Rivian**: **không có card map decor trên màn trung tâm** — nav là app full-screen, home đặt xe 3D ở giữa (chủ xe đòi "remove the vehicle from the middle and replace it with a map"); mini map chỉ có trên driver display 12.3". Resolution màn 15.6" không công bố chính thức (thứ cấp ghi 1920×1080 — chưa xác minh). **[chính thức support + thứ cấp]** — Nguồn: Rivian support touchscreen article, https://rivian.com/support/article/do-rivian-vehicles-have-a-touchscreen ; RivianForums widget thread, https://www.rivianforums.com/forum/threads/customizable-widgets-within-infotainment-system.38367/ ; The Tech Edvocate, https://www.thetechedvocate.org/amazing-tech-features-of-the-rivian-r1t/
- **Volvo/Polestar AAOS**: home "places Google Maps front and centre and phone and media controls permanently down below"; EX30 (12.3" dọc) và Polestar 2 (11.15" dọc) → **card map chủ đạo ≈ 1:1 (vuông)**; EX90 (14.5" ngang) → card map chính **lớn, gần vuông**, media/phone xếp dưới-phải. Không có card map nhỏ dẹt. **[thứ cấp]** — Nguồn: paultan.org Volvo AAOS update, https://paultan.org/2024/09/05/volvo-to-update-2-5-million-vehicles-with-google-built-in-with-ex90-ex30-interface-from-as-early-as-2020/ ; Wikipedia Volvo EX30, https://en.wikipedia.org/wiki/Volvo_EX30 ; Wikipedia Polestar 2, https://en.wikipedia.org/wiki/Polestar_2
- **Mercedes MBUX**: màn trung tâm **10.25" 1920×720 (2.67:1)** nhưng home là tile grid — tile Navigation preview map chiếm ~1/4 chiều rộng ≈ 480×360 = **4:3 (gần vuông)**: trên màn rộng nhất ngành, tile map vẫn vuông lệch. **[thứ cấp]** — Nguồn: autoevolution MBUX detailed, https://www.autoevolution.com/news/mbux-infotainment-system-detailed-to-come-standard-in-w177-a-class-122719.html
- **Hyundai/Kia ccNC**: **không có card map decor** — manual: "On the Home screen, press Map" (app full-screen); cách duy nhất có map nhỏ cạnh nội dung khác là Split Screen (~nửa màn panorama ≈ 1:1–1.2:1 chunk). **[chính thức manual]** — Nguồn: ccNC manual Map, https://ownersmanual.hyundai.com/ivi/ccNC/AVNT/KOR/English/Map.html ; ccNC Settings navigation, https://ownersmanual.hyundai.com/ivi/ccNC/AVNT/CAN/English/Settings_navigation.html
- **Bảng tỷ lệ thực tế**:

| Xe/UI | Phần tử map | Tỷ lệ |
|---|---|---|
| Tesla UI cũ (màn dọc) | map always-on trái | ~1:1.65 dọc |
| Tesla 2024+ mini map top bar | dải guidance nhỏ | ~3.5–4:1 (rất dẹt, nhỏ) |
| Volvo EX30 / Polestar 2 (AAOS) | card map chủ đạo | ~1:1 |
| Mercedes MBUX | tile nav trên home | ~4:3 |
| Hyundai/Kia ccNC | split-screen half | ~1:1–1.2:1 |
| Rivian | không có card map decor | n/a |

- **Kết luận**: card map ngang **~1.8:1 gần như không có tiền lệ** — map chủ đạo đều vuông/dọc (Tesla UI cũ, AAOS), tile nhỏ thì ~4:3 (MBUX), case ngang duy nhất (Tesla top bar) dẹt hơn nhiều (3.5–4:1) vì chỉ là sliver điều hướng. Với card map thuần decor của Coon, **1:1 đến 4:3** là khoảng khớp với sản phẩm đang ship; 712×240 (2.97:1) hiện tại dẹt hơn mọi mẫu → phản hồi "ratio quá rộng" của user có cơ sở. Gợi ý kéo về ~4:3.

---

## 6. Lưới quick-control dạng ô vuông icon

- **Tesla climate popup** [chính thức — manual]: popup mở từ mũi nhiệt độ đáy màn, gồm 4 nhóm: (1) nút sang màn climate đầy đủ, (2) toggle ghế nóng/lạnh, (3) toggle defrost kính trước/sau, (4) slider nhiệt độ + Split. Trên màn: **1 hàng ngang ~4-6 ô vuông icon-only, KHÔNG nhãn** (state báo bằng màu trên icon), kẹp giữa 2 dial nhiệt độ; 2024.26.1 redesign bỏ hẳn nền nút ("text or an icon, without an accompanying rectangle or background color"), Keep/Dog/Camp lên top-center, defrost/recirc/fan xuống bottom-center. Tesla **không có drive-mode picker cho user**. — Nguồn: Tesla Model 3 manual "Operating Climate Controls", https://www.tesla.com/ownersmanual/model3/en_us/GUID-4F3599A1-20D9-4A49-B4A0-5261F957C096.html ; mirror manual "Climate Popup", https://www.temoy.org/climate_popup-1127.html ; Not a Tesla App climate 2024.26.1, https://www.notateslaapp.com/news/2139/an-in-depth-look-at-teslas-updated-climate-menu-in-update-2024261 ; Drive Tesla, https://driveteslacanada.ca/news/tesla-redesigns-climate-control-panel-in-2024-26-1-to-mirror-cybertruck-ui/
- **Rivian Quick Controls / Access panel** [chính thức release notes + thứ cấp screenshot]: 2024.03 thay Vehicle app bằng **Quick Controls** trong Access panel (Shortcuts: Car Wash, Pet Comfort, Windows/Locks…). Nút dạng **icon tròn + nhãn nhỏ dưới, ~3 nút/hàng** (số/hàng là phân tích screenshot, manual không ghi). RivianOS 2: quick controls + media player đặt được 2 bên màn + status bar dọc. **Drive modes là app riêng**: hàng **mode card full-width** (All-Purpose, Conserve, Snow, Sport…) + sub-settings, vuốt flick để đổi mode; không bao giờ trộn vào grid toggle. — Nguồn: RivianTrackr 2024.03 release notes, https://riviantrackr.com/2024-03/ ; Rivian Drive Modes (official story), https://rivian.com/stories/drive-modes ; Rivian RivianOS 2, https://rivian.com/stories/new-software-rivianos-2 ; RivianTrackr R2 drive modes, https://riviantrackr.com/news/rivian-r2-drive-modes/
- **Volvo/Polestar AAOS** [chính thức — manual]: Home = 4 tile; **Function view** là sheet toggle ("tapping a function activates or deactivates it") — nút **icon + nhãn, ~2/hàng trên Polestar 2 dọc, ~3/hàng trên Volvo ngang** (số/hàng từ screenshot; manual không ghi); Polestar định nghĩa taxonomy: **"function buttons" = On/Off, "selection buttons" = chọn mode** — 2 loại nút tách bạch, AAOS không có drive-mode segmented trong toggle grid (tile "Drive" chứa steering/brakes/one-pedal settings). — Nguồn: Polestar manual "Handling tiles" + "Vehicle Function view", https://www.polestar.com/us/manual/polestar-2/2025/article/0096c707fa42980ac0a8015167037319/ ; https://www.polestar.com/us/manual/polestar-2/2025/article/a05170e8fa47e54dc0a801511d2fcc5f/ ; Volvo XC90 manual mirror, https://www.voxc90.com/navigating_in_the_center_display_s_views-1527.html
- **Ford SYNC 4A / Lincoln** [chính thức Ford Learning Hub + thứ cấp]: hàng **6 shortcut tile** cho 6 app gần nhất dưới status bar; **Adaptive Dash Cards** = card rộng tương tác (nav/media/charge), không phải tile vuông. Drive modes (Whisper/Active/Untame) nằm trong **Settings → Controls**, riêng biệt. Lincoln Nautilus 2024 thêm 48" panoramic strip với card zones. — Nguồn: Ford Learning Hub SYNC screen, https://en.ford.mynaghi.com/ownersite/discover-your-ford/mustang-mach-e/navigating-your-sync-screen ; Ford Learning Hub drive modes, https://en.ford.mynaghi.com/ownersite/discover-your-ford/mustang-mach-e/drive-modes-explained ; Ford Authority Lincoln 48" display, https://fordauthority.com/2024/03/2024-lincoln-nautilus-48-inch-display-explained-video/
- **Hyundai/Kia ccNC** [chính thức manual + thứ cấp]: **Quick Control panel** vuốt từ mép trên — icon toggle tròn + nhãn, **~4-6 ô/hàng, cuộn ngang được, kéo thả sắp lại được**; home = **1 hàng 6 icon lớn** ("six span the entire screen"); drive mode mở màn riêng, không ở quick panel. — Nguồn: Hyundai ccNC manual "Using quick control", https://ownersmanual.hyundai.com/ivi/ccNC/AVNT/SGP/English/Systemoverview_quickcontrol.html ; Kia ccNC manual mirror, https://ownersmanual.kia.com/ivi/ccNC/AVNT/SGP/English/Systemoverview_quickcontrol.html ; InsideEVs Kia EV9 infotainment review, https://insideevs.com/reviews/726827/kia-ev9-infotainment-review/
- **Điểm chung 2023–2026**: (1) grid toggle chạy **4-6 ô/hàng** (dạng strip/popup), ô vuông hoặc tròn, ưu tiên **icon + nhãn** (riêng Tesla icon-only); (2) **mode picker luôn tách khỏi grid** ở 100% hãng có mode (Rivian app riêng + mode card, Ford Settings, Hyundai/Kia màn riêng); Volvo/Polestar chính thức định nghĩa 2 loại nút khác nhau; (3) grid thường nằm trong popup/panel/pull-down, ít khi thường trực trên home — Coon để thường trực trên Home là chủ đích của ADR 0015 (control-first), khác biệt có căn cứ.

---

## Gợi ý cho Home Coon

Chốt canvas: pane 1800×968, margin 32 (rìa trong pane: 1736×904), gap ngoài 24, gap trong card 16, card padding 24, radius thống nhất 24px. Mọi con số dưới đây khép đúng 1736/904.

### Bước grid: 3 cột 568 / 560 / 560 (gap 24)

- 568 + 24 + 560 + 24 + 560 = **1736** ✓. Cột trái (gần ghế tài) hơi rộng hơn để lưới toggle khít.
- Chiều dọc mỗi cột phải khép 904 (liệt kê từng cột dưới đây).

### C1 — Quick actions (568×904, giữ vai trò primary theo ADR 0015)

- **Lưới 3×3 toggle vuông 160×160** (9 toggle hiện có vừa khít): 3×160 + 2×16 = 512 wide (cộng padding card 2×28 = 568 ✓), cao 512.
- Phía dưới, **2 picker segmented full-width riêng**, mỗi cái ~128 cao (Chế độ lái 4 lựa chọn; Chế độ vô lăng 3 lựa chọn) — pattern chéo-OEM xác nhận: 100% hãng có mode (Rivian, Ford, Hyundai/Kia) đều tách mode picker khỏi grid toggle; Volvo/Polestar định nghĩa riêng "function buttons" vs "selection buttons" (mục 6).
- Khép dọc: 512 + 24 + 128 + 24 + 128 = 816 + 2×28 padding card = **872 ≤ 904** ✓ (slack 32px cho tiêu đề nhóm nếu cần).
- Tile 160×160 = icon ~56px + nhãn 2 dòng; touch target gấp đôi chuẩn 76dp của car-ui-lib ✓. Tiền lệ bento thường trực: Polestar 2 home là 4 card 2×2 (manual chính thức), BMW iDrive 8 dùng grid tile 3×3 trên home — pattern đã được OEM chấp nhận.
- Cột giữa đạt hệ tile chuẩn theo mục 3: bar 560×160 (2×1), block 560×416 (~2×2). Lưu ý C2 xếp theo thứ tự đọc dọc: status → map → media → kết nối, mỗi card một việc (không nhồi) đúng nguyên tắc HIG.
- Phương án thay thế nếu muốn 4 cột: (1736 − 3×24)/4 = 416/cột — status | quick | media+map | car; hẹp hơn cho toggle grid (chỉ vừa 2 tile 160/hàng + segmented), nên 3 cột vẫn gọn hierarchy hơn.

### C2 — Cột giữa: status + map + media + kết nối

- **Status card 560×160**: giờ (primary) + ngày + thời tiết (icon + nhiệt độ + mô tả 1 dòng). Giải quyết "status strip quá dài": giờ/thời tiết không còn nằm trên dải 1736px mà thành card.
- **Map mini 560×416 (~4:3)**: card map nhỏ trong ngành thực tế là vuông ~1:1 (AAOS) hoặc 4:3 (MBUX tile) — mục 5; 1.8:1 gần như không có tiền lệ. Bỏ tỷ lệ 2.97:1 hiện tại; giữ dòng vị trí `<xã>, <tỉnh>` và tap mở màn map (ADR 0015).
- **Media bar 560×160 (3.5:1)**: art vuông 112 + title/artist 2 dòng + 3 nút transport ~76px — đúng chuẩn CarPlay/AAOS/Tesla compact (mục 4). Thay card 1000×240.
- **Card kết nối 560×96**: 2 nút ngang icon + nhãn (WiFi tên + IP nhỏ; BT tên thiết bị), nút cao 76px ≥ chuẩn touch target car-ui-lib — tách khỏi status để dải thông tin trên không phải kéo dài ngang cả pane.
- Khép dọc: 160 + 24 + 416 + 24 + 160 + 24 + 96 = **904** ✓

### C3 — Cột phải: card xe

- **Card xe chính 560×616**: ảnh xe (decor trung tâm) + 4 áp suất lốp quanh ảnh + nhiên liệu + quãng đường ước tính.
- **Card chỉ số 560×264**: odo + mức tiêu thụ (L/100km) + điện áp ắc quy — metadata cấp thấp, tách bệ nhẹ (hoặc 3 mini-tile ngang trong 1 card).
- Khép dọc: 616 + 24 + 264 = **904** ✓
- (Phương án giữ 1 card full 560×904 vẫn hợp lệ; tách 2 card để đúng nguyên tắc hierarchy 2×2 vs 2×1 của mục 3.)

### Hệ tile (từ HIG mục 3, quy về pane của ta)

| Cấp | Kích thước | Dùng cho |
|---|---|---|
| 1×1 vuông | 160×160 (trong C1) | 1 toggle icon |
| 2×1 bar | 560×160 | status, media, kết nối |
| 2×2 block | 560×416 | map mini |
| 2×2 tall | 560×616 | card xe chính |
| full column | 568×904 | quick actions |

### Điều đã giải quyết theo feedback

- Status strip 1736 quá dài → tách 2 card (status 560×160 + kết nối 560×112) trong cột giữa, mắt quét theo cột dọc thay vì rải ngang.
- Media 1000×240 → 560×160 bar.
- Quick actions 1000×520 → 9 tile vuông 160×160 (512×512) + 2 segmented.
- Map 712×240 (2.97:1) → 560×416 (~4:3).

### Chưa xác minh / giới hạn nguồn

- Không có tài liệu chính thức nào của Meizu định nghĩa grid pixel của Flyme Auto desktop (số mức card, kích thước dock) — mọi số là teardown.
- Rivian không công bố resolution màn 15.6" và không có card map decor để đo; tỷ lệ mini map top-bar Tesla (~3.5–4:1) và card map AAOS (~1:1) suy từ screenshot/kích thước màn, không phải số công bố.
- Tesla climate popup: 1 hàng ngang ~4-6 icon-only đọc từ manual + screenshot, thay đổi theo firmware (2024.26 bỏ nền nút); số nút/hàng Rivian (~3, tròn) là phân tích screenshot.
- car-ui-lib không có "home grid" chuẩn — lưới 3 cột C1/C2/C3 của ta là tự đặt, chỉ bám các số touch target/row height chính thức (76dp/116dp).

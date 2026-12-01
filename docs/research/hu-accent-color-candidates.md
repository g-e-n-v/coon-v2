# Accent "công nghệ" cho HU thay cyan — research + 5 hướng + bảng token đề xuất

Research question: accent hiện tại là Tailwind cyan v3 (`accent-cyan-900/800/700/300` = #164e63/#155e75/#0e7490/#67e8f9), đang dùng ở thumb segmented picker màn home HU (`prototype/src/ui/home/segmented-picker.tsx:67`, chữ fog-100 trên thumb) và nút chrome "Show grid" (`prototype/src/components/toolbar.tsx:8`, 900/300). Chủ app chê cyan này "không công nghệ lắm" — accent nào cho dark cockpit vừa tech vừa hợp night theme, dựa trên nguồn primary nào? Kèm đo contrast: script WCAG (relative luminance chuẩn) lưu tạm rồi xoá, số đo ghi trực tiếp dưới đây.

Phát hiện quan trọng nhất khi đo baseline: **cyan cũ vi phạm UI contrast 3:1** — thumb cyan-800 trên nền night-900 chỉ **2.52:1**, trên track night-800 **2.25:1** (fog-100 trên thumb thì đạt 5.98:1). Đổi accent vì đẹp là chưa đủ: ramp mới phải sửa luôn lỗi này.

## Nguồn primary

| Nguồn | Giá trị | Ý nghĩa cho Coon |
|-------|---------|------------------|
| Google — Design for Driving (designguidelines.withgoogle.com/cars, *Accent color*) | *"a shade of blue referred to as 'car accent'"* — **accent duy nhất của Android Automotive OS là blue**, dịch khỏi Google blue để *"vibrancy"* và *"designed to work well in the dark-themed interface during both day and night driving"* | Phát biểu chính hãng Google: **blue là hue "tech" mặc định trong xe**, và thiết kế cho dark cockpit ngày lẫn đêm — đúng bài toán night-900/850 của Coon |
| AOSP `car-ui-lib` colors.xml + themes.xml (main, googlesource — fetch trực tiếp) | **Không pin accent nào**: `Theme.CarUi` dùng `?android:attr/colorAccent` (accent do OEM tự đặt); mặc định chỉ có `car_ui_activity_background_color` **#000000**, divider IME **#2E3134** | Accent trong xe là biến số nhận diện của app/OEM — đúng vai trò accent trong Coon trên nền night đã chốt; Android 9 của IHU689G dùng chính lib này |
| car-ui-lib rotary focus (android-11.0.0_r1, RRO `colors_car.xml`) | `car_ui_rotary_focus_color` **#4b9eff** — focus ring mặc định AAOS là light blue (hue ~210) | Ứng xử "tập trung/điều khiển" mặc định của Android trong xe = light blue |
| AOSP CarSettings/CarLauncher | Launcher bg **#1A73E8**, icon **#4285F4**, toolbar tint **#B0C5FF** (Google blues) | App hệ thống của Google trong xe cũng dùng blue family |
| AGL `flutter-ics-homescreen` (main, GitHub code) | `neonBlue` **#2962FF** (primary accent), buttonFillEnabled **#1C2D92**, periwinkle **#C1D8FF** (text trên nền), nền **#0D113F** | Sample homescreen Automotive Grade Linux — blue accent trên nền dark, dựng theo đúng cấu trúc 900-fill/300-text của Coon |
| Meizu/Flyme brand blue **#008CFF** (phát biểu chính thức tại launch Meizu 17, 5/2020, dẫn lại qua Sohu/高瑞品牌) | *"新的蓝色（#008CFF，蔚蓝色）更有生命力，相对更温和，更具未来感"* — blue mới = "sức sống, dịu hơn, **cảm giác tương lai**" (hue 207 azure, sat 100%) | **Anchor quan trọng nhất**: #008CFF là màu brand có phát biểu chính hãng của chính hệ điều hành trên xe (Flyme Auto) — và Meizu tự đọc nó là "tương lai/tech, dịu" |
| DreamSmart/Meizu group #FF4132 (decode inline SVG trên open.flymeauto.com) | Red-orange là brand đỏ của tập đoàn hiện tại | **Từ chối** làm accent HU: đỏ đụng semantic error; brand tập đoàn ≠ màu HU |
| UISDC teardown Flyme Auto (Lynk & Co 08, ~92k reads) | *"中性饱和度的黑白灰配色"* — nền Flyme Auto là đen/trắng/xám trung tính bão hòa thấp; **accent màu hóa theo brand từng hãng OEM** (build 08 theo "THE NEXT DAY" của Lynk) | Flyme Auto chủ ý để trống lớp màu cho brand → accent của app Coon là lớp nhận diện riêng trên nền night-900; nền trung tính = accent nào cũng nổi |
| Galaxy E5 — Flyme Auto 2 OTA (Autohome, 4/2026) | *"系统HMI图标、控件、色彩与形状全面优化"* — màu đổi theo bản, không công bố token | Xác nhận: **không tồn tại hex công khai cho cockpit Flyme Auto**; phải dựng ramp riêng từ brand anchor |
| HarmonyOS (Huawei) | Brand blue **#0A59F7** (Pantone 2728C; colorcodeguide), logo SVG chính thức gạch chân **#1F69FF** (Wikimedia SVG), Huawei DevUI dùng **#0a59f7** cho link/active (ng-devui GitHub) | Royal blue hue 220 = chuẩn "digital" hệ sinh thái Huawei; cockpit AITO không công bố hex nhưng highlight đi theo system blue |
| NIO | **#00BEBE** đo live từ CSS biến `--text_brand_default` của nio.cn (oh-my-design) / **#00D0C6** (brandcolor.dev, nguồn nio.com) | Teal-cyan hue 180 = "tech xanh" kiểu NIO, nhưng **trùng hue với cyan cũ** (187–196) → không xử được khiếu nại gốc |
| Tesla | **#3E6AE1** "Electric Blue" (CTA tesla.com, eyedrop) + Carbon **#171A20** | Brand blue của hãng xe chuẩn "tech"; HU v11/v12 không công bố hex |
| Rivian | **#FFAC00** (CTA rivian.com, eyedrop); "Compass Yellow" **#FFD200** (theme fan-built) | Vàng gold = adventure/individual, không phải tech mặc định |
| Polestar | **#F06E00** (site hiện tại) / **#FF7501** (site archive 2021); The Drive + 9to5Google xác nhận **orange accent trong UI Polestar 2 trên AAOS** | Cam = sport/individual trên nền AAOS; design language Polestar là "minimalist, ambient trắng, không màu ồn ào" |
| Lucid Air | Champagne **#D7BE96** (lucidmotors.com) / **#CBA052** (configurator); nền **#0F0F0F/#1A1A1A** | Gold/champagne = premium "surreal luxury" — đối trọng warm của blue |
| Mercedes-Benz MBUX (NTG7) | Trang thiết kế chính hãng (Wayback): *"blue and orange colour scheme"* — **blue là hue interactive/highlight chính** của MBUX | Hãng sang trọng nhất nước Đức cũng chọn blue làm màu tương tác mặc định |
| BMW iDrive OS8/9 | Press kit chính hãng: màu UI **recolor theo mode lái**; không hex | Accent gắn trạng thái lái — không phải anchor hex |
| VW ID | Blue là accent mặc định, đỏ khi mode performance; brand blues bị conflict giữa nguồn: **#151F5D / #0093D0 / #001E6C** | Blue = default của nhóm Đức; giá trị brand không nhất quán giữa nguồn |
| Hyundai "Seon" design system (2023) + web | Seon không công bố màu; web Hyundai: teal chọn **#007fa8**, highlight cyan **#00aad2**, navy **#002c5f** (oh-my-design đo live); nghiên cứu mood chính hãng: *blue/green = tập trung, royal blue = rõ ràng/tĩnh tại, red/gold = sôi nổi* | Hyundai là hãng duy nhất công bố research **hue→mood** cho trải nghiệm trong xe — blue = tập trung/rõ ràng |
| Mercedes-Maybach | Rose gold **#AC7D62** — *"quiet opulence"* (spec chính hãng) | Gold = premium/luxury, đối trọng với "tech" |
| Genesis | Copper **#AD8B73** (nguồn thứ ba) | Copper = luxury |
| Audi MMI | "Monochrome UI + red accent" (press chính hãng); Audi red **#BB0A30** (nguồn thứ ba) | Đỏ = sport/performance, không phải mặc định |
| BYD DiLink | Không hex; press/review mô tả dark + highlights xanh dương/xanh ngọc; brand ocean blue **#003057** | Qualitative: mọi teardown mô tả highlight là blue/teal family |
| Apple CarPlay | Không hex công bố; de-facto **iOS systemBlue #007AFF (light) / #0A84FF (dark)** (community-extracted từ UI) | Blue de-facto của Apple trong xe — tương đương 3 stop đầu của hướng B |
| Xiaomi HyperOS cockpit | Brand orange **#FF6900** (Pantone 1505C); SU7 "thống nhất thị giác với phone/tablet" (Tencent News/皆电 1/2024) — accent cam trong cabin là suy luận từ brand, không hex | Cam = brand energy của Xiaomi, không phải quy ước ngành |
| XPeng | **#A4CE4C** đo live từ xiaopeng.com — **web accent**, không phải car UI | Yellow-green chỉ có anchor web, kém |
| OSS cockpit tự dựng (tabsla / maverick07 Tesla-style dashboard) | Active **#3B82F6**, selected **#60A5FA**, warn **#F59E0B** | Cả OSS EV-dash cũng mặc định blue active trên dark |

## Đọc gì từ bảng: tech vs premium

- **Hue "tech" của ngành chính thống nằm ở 207–226° (azure → royal blue):** Google tự gọi accent duy nhất của AAOS là *"a shade of blue… designed to work well in the dark-themed interface during both day and night driving"*; Meizu tự đọc brand blue của mình là "tương lai, dịu"; MBUX chọn blue scheme; VW default blue; BYD/Hyundai/BMW highlight đều blue; AGL #2962FF, car-ui-lib rotary #4b9eff, CarPlay #0A84FF, OSS #3B82F6. Blue là lựa chọn có bằng chứng nhiều nhất, kể cả nguồn OEM-authored.
- **Warm (gold/copper/champagne) đọc là premium, không phải tech:** Maybach rose gold "quiet opulence", Lucid champagne, Genesis copper, Rivian vàng. Nghiên cứu mood của Hyundai: royal blue = rõ ràng/tĩnh tại, red/gold = sôi nổi — warm không phải hue cho điều khiển ngày-đêm.
- **Cam/đỏ = sport hoặc semantic:** Polestar cam (individual trên AAOS), Xiaomi cam (brand energy), Audi đỏ #BB0A30 (performance), DreamSmart #FF4132 (brand tập đoàn). Đỏ/cam đụng error/warning của Coon.
- **Cyan/teal (180–196°) đã bị "đốt" rồi:** cyan cũ của Coon nằm đúng dải này; NIO teal #00BEBE đẹp trên web nhưng quay lại sẽ không giải quyết được khiếu nại "không công nghệ".
- **Rule night vẫn giữ:** mọi anchor trên là brand-day bão hòa 100%; đem nguyên vào night-900 là glare. Google nói rõ car accent được thiết kế cho dark interface **ngày lẫn đêm** — tức là một bộ blue được tone riêng cho nền tối, đúng kỹ thuật "desaturate, don't just darken" của skill.

## 5 hướng accent đề xuất (ramp tự dựng, desaturated cho night)

Mỗi ramp bám 1 anchor brand có nguồn ở bảng trên, dựng lại 4 stop 900/800/700/300 với vai giữ nguyên như cyan cũ: **900** = nền nút chrome rest (text 300 trên đó), **800** = thumb segmented picker HU + hover chrome, **700** = pressed chrome, **300** = text/icon accent trên nền night. Sat night dồn về 40–55% (vs anchor 100%).

### A. Flyme Azure — hue 207, anchor Meizu #008CFF ✅ khuyến nghị

| Token | Hex | HSL (đo) | Vai |
|-------|-----|----------|-----|
| accent-azure-900 | #173349 | hsl(206,52%,19%) | Nút chrome rest |
| accent-azure-800 | #2d6c99 | hsl(205,55%,39%) | **Thumb picker HU**, hover chrome |
| accent-azure-700 | #31709e | hsl(205,53%,41%) | Pressed chrome |
| accent-azure-300 | #9fd0f5 | hsl(206,81%,79%) | Text/icon accent trên night |
| accent-azure-400 (variant) | #4f89b3 | hsl(205,40%,51%) | Thumb sáng + chữ tối (nếu đổi pattern) |

Contrast đo: 800 trên night-900 **3.24 ✓**, trên night-850 **3.06 ✓**, trên night-800 (track hiện tại) **2.89 ✗**; fog-100 trên 800 **4.65 ✓**; 300 trên night-900 **11.16 ✓**, trên night-800 **9.96 ✓**; 300 trên 900 **7.98 ✓**, trên 700 **3.25 ✓**; fog-200 trên 800 3.66 (xem Flagged); 900 trên night-850 1.32 (giống hiện trạng). Variant 400: thumb trên night-900 **4.84 ✓** / night-800 **4.32 ✓**, chữ night-900 trên thumb **4.84 ✓**.

### B. HarmonyOS Royal — hue 220, anchor #0A59F7/#1F69FF/#0a59f7

| Token | Hex | HSL (đo) | Vai |
|-------|-----|----------|-----|
| accent-royal-900 | #1c3257 | hsl(218,51%,23%) | Nút chrome rest |
| accent-royal-800 | #4266b5 | hsl(221,47%,48%) | Thumb picker HU, hover chrome |
| accent-royal-700 | #365ba6 | hsl(220,51%,43%) | Pressed chrome (dìm tối, kiểu press-down) |
| accent-royal-300 | #9ab8f0 | hsl(219,74%,77%) | Text/icon accent trên night |

Contrast đo: 800 trên night-900 **3.31 ✓**, night-850 **3.13 ✓**, night-800 (track) **2.95 ✗**; fog-100 trên 800 **4.55 ✓** (dư địa mỏng); 300 trên night-900 **9.13 ✓**, trên 900 **6.38 ✓**, trên 700 **3.27 ✓**. Nhận xét: royal hơn Azure, gần Google/CarPlay blues (#4285F4/#0A84FF/#3B82F6); rủi ro fog-100/800 chỉ còn 4.55 và hue 220 trôi về tím khi desaturate sâu; đọc "Huawei" hơn là "Flyme".

### C. NIO Teal — hue 180, anchor #00BEBE/#00D0C6 — bị loại

Ramp đo: 900 #0d3d42 / 800 **#2b7079** (800/night-900 3.22 ✓, fog-100 4.68 ✓) / 700 #2f767f / 300 #82d8d4 (300/night-900 11.07 ✓, trên 900 7.22 ✓). Contrast đạt chuẩn nhưng **hue 187° của ramp nằm đè lên cyan cũ (187–196°)** — đổi accent chỉ để quay lại cùng dải màu thì khiếu nại "không công nghệ" không được xử lý; thêm anchor #00BEBE sat 100% dễ trượt về glare nếu nán sát anchor.

### D. XPeng Lime — hue 76, anchor #A4CE4C — bị loại

Ramp đo: 900 #3d471e / 800 **#5d6e2e** (800/night-900 3.25 ✓, fog-100 4.63 ✓) / 700 #66772f / 300 #d7e896 (300/night-900 13.82 ✓, trên 900 7.49 ✓). Bị loại vì: anchor chỉ là accent **website** XPeng, không có nguồn "trong xe"; đêm olive đọc mệt; lime sáng rơi vào vùng cảm giác hover/warning; đụng semantic success (xanh lá).

### E. Xiaomi Warm Orange — hue 25, anchor #FF6900 — bị loại

Ramp đo: 900 #53290e / 800 **#9a5720** (800/night-900 3.27 ✓, fog-100 4.60 ✓) / 700 #975820 / 300 #f2b482 (300/night-900 10.12 ✓, trên 900 6.87 ✓). Bị loại vì: hue ấm đọc premium/sport (nhóm Maybach/Lucid/Genesis/Rivian), đụng semantic warning-amber, và Google đã chốt car accent = blue — chọn orange là đi ngược cả quy ước lẫn source industry.

## Hướng khuyến nghị: A — Flyme Azure

Lý do:

1. **Anchor là của chính hệ điều hành trên xe.** Xe chạy Flyme Auto; Meizu công bố brand blue #008CFF kèm phát biểu chính hãng "tương lai, dịu". Cách này lặp lại đúng logic đã thành công của nền midnight (nền bám Primer/Flyme-dark để "nằm vào" hệ) — giờ là accent bám Flyme-blue. UISDC xác nhận Flyme Auto cố tình dùng nền trung tính + accent theo brand: lớp màu là chỗ app tự định vị.
2. **Đúng dải "tech" mà toàn ngành đã chốt:** hue 207 nằm giữa cụm AAOS/CarPlay/AGL/Tesla/MBUX (207–226°) — an toàn về cảm nhận, không cá biệt.
3. **Khác cyan cũ đủ rõ để giải quyết khiếu nại:** dịch hue ~11–19° (194→206/207), sáng hơn rõ (L 27%→39% ở stop 800), bớt bão hòa (70%→55%) — cùng lúc ba trục đổi, cảm giác chuyển từ "xanh ngọc đục" sang "azure thép".
4. **Sửa luôn lỗi contrast đang tồn tại:** thumb cũ 2.52:1 trên night-900 (dưới UI 3:1) → azure-800 3.24:1 ✓; mọi cặp bắt buộc đều pass (bảng trên).
5. **Night-safe theo rule:** sat 47–55% + L 19–41% ở các stop fill — desaturated + dimmed so với anchor 100%; #9fd0f5 chỉ dùng làm text/icon trên nền tối (đúng vai 300 cũ).

Khi implement (research này không đụng code): đổi 4 token `--color-accent-cyan-*` → `--color-accent-azure-*` trong `@theme`, swap usage ở `segmented-picker.tsx:67` + `toolbar.tsx:8`; và chọn 1 trong 2 fix đã đo cho cặp thumb/track — (a) track picker `night-800 → night-850` (thumb/track 3.06 ✓, 1 dòng), hoặc (b) pattern thumb sáng `accent-azure-400` + chữ night-900 (4.84/4.32 ✓, đổi màu chữ label được chọn). Không dùng fog-200 làm chữ trên accent-800 (3.66 < 4.5).

## Contrast đã đo (script WCAG, xem số trong từng hướng)

Đạt mọi ngưỡng skill cho cả 5 hướng ở các cặp bắt buộc: 800 trên night-900 3.22–3.31 ✓ (UI), fog-100 trên 800 4.55–4.68 ✓ (text), 300 trên night-900 9.13–13.82 ✓, 300 trên 900 6.38–7.98 ✓. Baseline cyan cũ: thumb **2.52:1 / 2.25:1** trên night-900/800 (vi phạm UI 3:1 — lỗi thiết kế đang tồn tại), fog-100 trên thumb 5.98 ✓, nút chrome 6.29 ✓.

## Flagged

- **Không OEM nào công bố hex accent cockpit** (Flyme Auto, HarmonyOS cockpit, Tesla v11/12, MBUX, iDrive, VW, Hyundai Seon, BYD, Xiaomi, NIO, XPeng, Li Auto đều im lặng hoặc không truy cập được) — mọi giá trị brand trong bảng là màu **brand/web chính hãng hoặc eyedrop từ site hãng** (ghi rõ từng dòng), dùng làm anchor hue, không phải token cockpit. Teardown UISDC (Flyme Auto) và nghiên cứu mood của Hyundai là nguồn chất lượng cao nhất về chất màu, không có hex.
- **Đo phỏng không được kiểm chứng:** HarmonyOS cockpit + SU7 HyperOS suy từ brand color + screenshot review (không eyedrop công khai); BYD chỉ qualitative; "Compass Yellow #FFD200" là theme fan-built, không chính hãng; VW brand blue conflict giữa 3 nguồn.
- **CarPlay:** Apple không công bố; #0A84FF là de-facto systemBlue dark của iOS, extract bởi cộng đồng.
- **AGL legacy HTML5** (era 2017–2021, #00ADDC/#6BFBFF) không còn maintain, chỉ giá trị mirror — số liệu chính là từ `flutter-ics-homescreen` (source hiện hành).
- **Bài viết UX-firm chuyên tách "tech hue vs premium hue" cho automotive không tìm thấy** — cặp khái niệm này được dựng từ chính phát biểu OEM (Google, Meizu, Maybach, Hyundai, Polestar) thay vì một bài nghiên cứu độc lập duy nhất.
- **fog-200 trên accent-800 mới = 3.58–3.68 < 4.5** (cyan cũ đạt 4.71 vì 800 cũ tối hơn): rule mới — trên thumb chỉ dùng fog-100 (label chính, đúng như component hiện tại); fog-200 không đặt trên accent.
- **900 trên night-850 = 1.32–1.75** (nút chrome dark-on-dark, hiện trạng cyan cũng 1.90): chấp nhận như hiện trạng — nút được nhận diện qua icon/text 300 trên 900 (7.98 cho Azure).
- **Bắt cặp ≥3:1 cho thumb bắt buộc đổi 1 thứ:** track→night-850 (khuyến nghị) hoặc thumb→400 + chữ tối; giữ nguyên cả hai như cyan cũ là tiếp tục vi phạm.
- **Day theme chưa thiết kế:** khi làm day palette, accent day lấy gần anchor hơn (sat cao hơn, vd vùng #008CFF) — chưa đo/thiết kế trong đợt này.
- **Li Auto:** không tìm thấy brand hex lẫn UI accent ở bất kỳ nguồn nào (logo monochrome) — không đưa vào bảng nguồn.
- Ramps là **giá trị tự dựng** (không còn pin ramp Tailwind như cyan cũ): phải pin hex trong `@theme` và cấm JIT arbitrary như rule ADR 0014.

## Trạng thái

**Đã áp dụng hướng A** (2026-11-06): 4 token `accent-cyan-*` → `accent-azure-*` (+ variant 400) trong `@theme` (prototype/src/style.css), swap usage ở `segmented-picker.tsx` + `toolbar.tsx`, formal hoá ở **ADR 0016**. Fix thumb/track chọn phương án **(a)** — track picker `night-800 → night-850` (thumb/track 3.06 ✓, thumb/night-900 3.24 ✓, fog-100/thumb 4.65 ✓ — đã kiểm chứng lại số đo độc lập và xác minh trên app render). Phương án (b) thumb sáng azure-400 + chữ tối được ghi ở ADR làm phương án dự phòng.

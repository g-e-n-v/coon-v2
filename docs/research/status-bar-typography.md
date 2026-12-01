# Status bar — typography & icon stroke (Coon top bar)

Research question: status bar text nên dùng cỡ chữ/weight nào, và stroke icon mảnh đến đâu là chuẩn? Nguồn primary, trích dẫn từng claim.

## Kết quả chính

| Nguồn | Giá trị | Ý nghĩa cho Coon |
|-------|---------|------------------|
| AOSP SystemUI `dimens.xml` + `styles.xml` | Đồng hồ status bar: **14sp, Roboto Medium (500)**, textStyle normal | Status clock dùng **Medium, không Bold** — weight 500 cho giờ là chuẩn Android, 400 cho phần còn lại |
| Material 3 `TypeScaleTokens.kt` | Label Large **14sp/500**; Body Medium 14sp/**400**; Title Medium 16sp/500 | Nhãn nhỏ = 500; nội dung = 400. Chỉ một mức nhấn duy nhất trong chrome |
| Apple HIG Typography | 11 text style: phần lớn **Regular**; chỉ Headline 17pt là SemiBold. Chỉ cấm Light/Thin ở chữ nhỏ, không có quy định chống weight đậm | Không có căn cứ "phải 400 tuyệt đối"; Regular là mặc định cho secondary text |
| Material system icons (M2 spec) | Icon 24dp, stroke **2dp = 8.3%** kích thước | MingCute stroke ≈ **1.5/24 = 6.25%** — mảnh hơn chuẩn Material; cảm giác "đậm" đến từ kích thước lớn + độ tương phản cao, không phải stroke |
| CarSystemUI (Automotive) `dimens.xml` | `status_bar_icon_scale_factor = 1.75`; signal icon 32dp; car text scale body 26–32sp | Trên xe, icon status bar được phóng to có chủ đích |
| AAOS Design for Driving | Status bar: *"Use transparency to avoid covering app content"*; Android Auto: opaque mặc định *"to protect legibility"* | Transparent (như Coon đang làm) là option chuẩn; không hệ thống nào dùng từ "quiet", nhưng framing chung là chrome phụ trợ, không cạnh mắt với content |

## Không kiểm chứng được nguồn primary (flagged)

- Cỡ chữ đồng hồ iOS status bar (con số "~15pt" thường được trích): Apple không công bố.
- Kích thước chữ nav/tab bar iOS: HIG không tabulate.
- Không có phát ngôn chính thức nào của Apple/Google bảo "status bar phải nhỏ hơn/nhạt hơn app content".

## Suy ra cho Coon (1920×1080, 160dpi, nhìn ~70cm — scale ~2× so với phone)

- AOSP 14sp × 2 = **28px** cho giờ (500) — khớp token `body` của design system.
- Value phụ: một bậc dưới = **24px/400**; nhãn thứ hai = **20px/400** (floor `micro` của skill).
- Icon: nếu giữ tỉ lệ icon/stack ≈ 0.85–0.9 như ảnh thật của xe thì stack 59.6px → icon ~52px; giảm độ tương phản (trắng 70% thay vì 80%) để stroke bớt "đậm" quang học.
- Bar 96px giữ nguyên: (96 − 59.6)/2 = 18px padding dọc, thoáng hơn trước mà không đổi số dock/content.

## Sources

- https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/packages/SystemUI/res/values/dimens.xml (`status_bar_clock_size` = 14sp)
- https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/packages/SystemUI/res/values/styles.xml (`TextAppearance.StatusBar.Clock` — headlineFontFamilyMedium)
- https://raw.githubusercontent.com/androidx/androidx/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/tokens/TypeScaleTokens.kt
- https://developer.apple.com/design/human-interface-guidelines/typography (+ bản archive 2019 của Apple HIG iOS typography)
- https://web.archive.org/web/20181013014419/https://material.io/design/iconography/system-icons.html (stroke 2dp/24dp)
- https://android.googlesource.com/platform/packages/apps/Car/SystemUI/+/refs/heads/main/res/values/dimens.xml (`status_bar_icon_scale_factor`)
- https://developers.google.com/cars/design/android-auto/product-experience/system-ui/status-bar (transparent/opaque)

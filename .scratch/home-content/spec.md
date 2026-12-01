# Home — bố cục vùng & nội dung

Màn Home của Coon: màn mặc định khi lên xe — dùng để nắm thông tin nhanh trước khi khởi hành và bấm thao tác nhanh. Lái xe (bản đồ lớn) là màn riêng, ngoài scope. Nền tảng sản phẩm ghi tại `docs/adr/0015-home-control-first.md`.

**Nguồn chuẩn hiện hành là prototype `prototype/src` (route `/coon/home`) — chạy tại http://localhost:5200/coon/home.** Buổi grill 05/11/2026 từng chốt layout V1–V5 (status strip ngang + lưới 2×2); khi dựng prototype thật, layout tiến hoá thành bento 3 cột **không status strip** (xem `docs/adr/0018-home-bento-3-cot.md`). Spec này mô tả layout prototype thật.

Scope của spec này: **các vùng layout lớn và vai trò nội dung mỗi vùng**. Chi tiết sắp xếp bên trong từng vùng (style từng control, thứ tự nhóm) làm ở giai đoạn chi tiết sau.

## Bối cảnh canvas

- Màn HU 1920×1080. Shell: **rail 120×968 cạnh trái, dock hệ thống 112px dưới, không top bar** (components top-bar dựng sẵn trong prototype nhưng chưa gắn vào shell nào).
- Pane Home = **1800×968** (1920 − rail 120, 1080 − dock 112).
- Dock hệ thống đã có điều khiển HVAC chính (nhiệt độ, cấp gió) và camera 360 → không lặp trên Home.
- Home hỗ trợ day/night theo cấu hình hệ thống, không có theme mặc định riêng. Tile Giao diện đọc và đổi mode thiết bị, không lưu lựa chọn trong app (ADR-0019).

## Sơ đồ vùng

```
pane 1800×968, margin 32 quanh pane, gap 24 duy nhất
┌──────────────────┬──────────────────────────────┬──────────────┐
│ CỘT TRÁI 616     │ CỘT GIỮA 664                 │ CỘT PHẢI 408 │
│ (gần ghế tài)    │                              │              │
│ A1 pickers 240   │ B1 ambient ~264 (KHÔNG card) │ C1 map mini  │
│ A3 6 toggle 312  │      (đuôi cột: B3 + B4)     │   408×376    │
│ A4 điều hòa ~195 │ B3 decor xe 664×392          ├──────────────┤
│ A5 wifi/bt 84.8  │ B4 media 664×168             │ C2 card xe   │
│                  │                              │   408×504    │
└──────────────────┴──────────────────────────────┴──────────────┘
```

Kiểm tra chiều dọc: 968 − 2×32 margin = 904 nội dung.
- Cột trái: 240 + 24 + 312 + 24 + ~195 + 24 + 84.8 ≈ 904 (A4 chiếm phần còn lại).
- Cột phải: 376 + 24 + 504 = 904 ✓.
- Cột giữa: B3 + B4 đảy xuống đáy cột (margin-top auto): 264 + slack + 392 + 24 + 168; B1 dính đỉnh.

Card dùng ngôn ngữ glass của prototype: nền `glass-surface` (night ≈ #2E364B/52%), radius 24 (tile) / 28 (panel), shadow mềm. Không có card nào tràn ra ngoài margin.

## Vùng

### A1 — Card pickers (616×240, đỉnh cột trái)

2 segmented picker xếp dọc trong 1 card: **Chế độ lái** (Thích ứng / Tiết kiệm / Thoả mái / Thể thao) và **Chế độ vô lăng** (Thích ứng / Thoả mái / Tiêu chuẩn / Thể thao).

### A3 — Lưới toggle (3×2, mỗi tile ~189×144)

6 tile toggle: Hỗ trợ đỗ đèo, Autohold, Tắt cân bằng điện tử (state bật = style cảnh báo), Đèn nội thất, Sạc không dây, Giao diện (đọc và đổi Sáng/Tối/Tự động của thiết bị; prototype chỉ mô phỏng thao tác này).

### A4 — Card điều hòa (chiếm phần còn lại của cột trái, ~195)

4 toggle: Gió vào chân, Gió vào mặt, Làm mát ghế tài, Làm mát ghế phụ.

### A5 — 2 card kết nối (đáy cột trái, mỗi card ~296×84.8)

- **WiFi**: icon + tên WiFi; kết nối thì hiện IP nhỏ mờ hơn. Tap → mở panel gốc WiFi.
- **Bluetooth**: icon + tên thiết bị. Tap → mở panel gốc Bluetooth.

### B1 — Ambient (đỉnh cột giữa, KHÔNG card — nền trong)

- **Giờ** — primary lớn nhất của Home (display).
- **Ngày** — ví dụ `Chủ nhật · 08/11/2026`.
- **Thời tiết**: icon + nhiệt độ + mô tả ngắn 1 dòng ("Nhiều mây", "Nắng nhẹ"…), căn phải.

### B3 — Card decor xe (664×392, đáy cột giữa)

- **Ảnh xe** (decor, tràn nhẹ lên trên mép card), **chọn màu sơn** (5 swatch: Trắng, Đỏ, Xám, Xanh cổ vịt, Bạc).

### B4 — Card media (664×168, đáy cùng cột giữa)

Trình phát: ảnh bìa, tên bài, nghệ sĩ, prev / play-pause / next, progress.

### C1 — Map mini (408×376, đỉnh cột phải)

Bản đồ minh hoạ vị trí hiện tại + dòng vị trí `<xã>, <tỉnh>`. Tap được → mở màn map riêng (đích chưa có trong rail — cần bổ sung khi dựng).

### C2 — Card xe (408×504, đáy cột phải)

- **Áp suất lốp** — 4 góc quanh ảnh xe (nổi hơn các chỉ số còn lại 1 chút).
- **Nhiên liệu + quãng đường ước tính** — luôn đi cùng nhau.
- **ODO**, **mức tiêu thụ** (L/100km), **điện áp ắc quy** — metadata, cấp thấp nhất.

## Đã loại khỏi Home

- Điều chỉnh nhiệt độ điều hoà, cấp gió chính — dock hệ thống.
- Camera 360 — dock.
- Tốc độ, P/R/N/D — cluster vật lý đã có.
- Gauge nhiên liệu dạng đồng hồ tròn — lãng phí diện tích.
- **Status strip ngang trên Home** — bị bỏ khi prototype hoá (giờ/thời tiết chuyển vào B1 ambient, WiFi/BT thành A5); ADR-0018 supersede mục 2 ADR-0015.
- Ngày tháng, IP, mô tả thời tiết trên status bar các màn khác — status bar rút gọn theo ADR 0015 mục 3, **chưa dựng trong prototype** (components sẵn, chưa gắn vào shell).

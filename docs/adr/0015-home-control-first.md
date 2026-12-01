# Home control-first — ẩn status bar trên Home, bản đồ chỉ minh hoạ

Home là màn mặc định khi lên xe: người dùng mở nó để nắm thông tin nhanh trước khi khởi hành và bấm thao tác nhanh; lái xe thì có màn bản đồ riêng. Từ đó Home được thiết kế control-first — quick actions là vùng primary gần ghế tài — còn bản đồ trên Home chỉ là minh hoạ. Vì Home phải tự chứa giờ, thời tiết đầy đủ, WiFi/BT, nó ẩn status bar chung và vẽ status strip riêng (quyết định từ buổi grill nội dung Home, 05/11/2026).

## Quyết định

1. **Home control-first**: quick actions (9 toggle + 2 picker) là nội dung primary, chiếm cột trái gần ghế tài. Alternative map-centric (bản đồ full-bleed làm nền, widget nổi trên) bị loại: nút bấm nằm trên hình chuyển động khó chạm ở 60 km/h, grouping khó đọc, và mắt bị kéo theo map thay vì nội dung.
2. **Home ẩn status bar, tự vẽ status strip**: giờ + ngày, thời tiết (icon + nhiệt độ + mô tả 1 dòng), nút WiFi (tên + IP nhỏ khi kết nối), nút Bluetooth (tên thiết bị); dòng vị trí `<xã>, <tỉnh>` sống trong vùng map mini. Supersede giả định "TopBar full-width trên mọi màn" của ADR 0014 (mục 2) trên Home.
   > _Cập nhật 08/11/2026_: mục 2 bị **ADR-0018** thay thế — status strip ngang bị bỏ; giờ/thời tiết thành ambient block cột giữa, WiFi/BT thành 2 card cột trái. Xem `docs/adr/0018-home-bento-3-cot.md`.
3. **Các màn khác có status bar rút gọn**: giờ, icon thời tiết + nhiệt độ, icon WiFi + tên WiFi, icon Bluetooth + tên thiết bị. Bỏ hẳn so với top bar hiện tại: ngày tháng, IP, từ mô tả thời tiết.
   > _Cập nhật 12/11/2026_: bỏ giờ khỏi status bar — Rail đã hiển thị giờ trên các màn ≠ Home. Status bar chỉ còn thời tiết + nhiệt độ, WiFi, Bluetooth, xếp trên một dòng bên phải.
4. **WiFi/BT mở panel gốc Flyme**, không tự dựng UI quản lý kết nối.
5. **Bản đồ trên Home chỉ minh hoạ** (map mini 712×240, tap mở màn map riêng) — bản đồ lái xe là feature riêng.

## Consequences

- Shell prototype: TopBar chỉ render trên màn ≠ Home, dạng rút gọn (mục 3); pane Home full 1800×968 (rail 120 trái + dock 112 dưới).
- Màn map riêng chưa có đích trong rail (Trang chủ, Ứng dụng, Cửa hàng, Cài đặt, Thông tin xe) — cần bổ sung đích mới khi dựng; map mini trên Home là cửa vào tự nhiên.
- Chi tiết bên trong từng vùng Home (kích thước tile, thứ tự nhóm, style control) tách sang giai đoạn chi tiết, spec vùng tại `.scratch/home-content/spec.md`.

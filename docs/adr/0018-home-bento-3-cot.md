# Home bento 3 cột — ambient status thay status strip

Buổi grill 05/11/2026 (ADR-0015) chốt Home dạng V1–V5: status strip ngang ~1736×96 trên đỉnh + lưới 2 cột 1000/712. Khi dựng prototype thật (`prototype/src`, route `/coon/home`), layout tiến hoá khác: strip ngang bị bỏ, các vùng co lại thành bento 3 cột. Prototype là nguồn chuẩn hiện hành — quyết định này ghi lại trạng thái đã kiểm chứng bằng mắt trên prototype (day + night).

## Quyết định

1. **Home = bento 3 cột** 616/664/408 trong pane 1800×968 (rail 120 trái, dock 112 dưới, margin 32, gap 24, không top bar). Supersede sơ đồ V1–V5 của ADR-0015; ADR-0015 vẫn đúng về ý đồ control-first (cột trái gần ghế tài là primary) và mục 3 (status bar rút gọn các màn khác — chưa dựng trong prototype).
2. **Bỏ status strip ngang trên Home** (supersede mục 2 ADR-0015): giờ + ngày + thời tiết thành **ambient block** đỉnh cột giữa, đặt trực tiếp trên nền stage, không bệ card; WiFi/BT thành 2 card riêng ở đáy cột trái, vẫn mở panel gốc Flyme khi tap.
3. **Map mini 408×376** (không phải 712×240 như ADR-0015 ghi), cột phải trên, tap mở màn map riêng; card xe 408×504 nằm dưới.
4. **Home theo giao diện hệ thống, hỗ trợ day và night**, không đặt mặc định riêng. Tile Giao diện đọc và đổi mode của thiết bị, không lưu trong app (ADR-0019 thay quyết định dark-only ban đầu).

## Consequences

- Spec vùng Home cập nhật theo prototype tại `.scratch/home-content/spec.md`; thuật ngữ `status strip` rút khỏi `GLOSSARY.md`, thay bằng `ambient status`.
- Skeleton các ô Home dựng sẵn trong app Kotlin (`feature/home`); nội dung bên trong từng card là giai đoạn chi tiết sau.
- App **không vẽ dock** (dock là của Flyme trên HU thật): shell chỉ chừa 112dp đáy làm khoảng trống cho dock hệ thống; app chạy fullscreen ẩn system bar của Android (AVD cũng không vẽ gì đè lên canvas 1920×1080).
- Shell prototype hiện chưa gắn top bar vào màn nào; khi dựng status bar rút gọn (ADR-0015 mục 3) cần ADR/ghi chú riêng.

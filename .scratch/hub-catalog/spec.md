# Prototype danh mục Hub

## Câu hỏi thiết kế

Các card chứa tên, package ID, ngày phát hành, phân loại, phiên bản và một dòng mô tả có dễ đọc trên HU, với mật độ cân bằng cùng Home?

## Phạm vi

- Route prototype hiện có: `/coon/hub`.
- Ô tìm kiếm ở trên cùng phần nội dung. Các trang ngoài Home không có topbar; đồng hồ nằm ở đỉnh rail, giờ ở trên và phút ở dưới với màu dịu hơn. Home giữ đồng hồ trong nội dung và không lặp lại ở rail.
- Tìm theo tên, package ID và mô tả; không phân biệt chữ hoa hoặc dấu tiếng Việt.
- Chip lọc: Tất cả, Bản đồ, Âm thanh, Giải trí, Tiện ích. Kết hợp với từ khóa tìm kiếm.
- Lưới cố định 3 cột, không switch số cột. Tên app 24px; mô tả, chip và metadata 20px; tìm kiếm và nút hành động cao 72px. Chip hiển thị cao 48px trong vùng bấm 72px.
- Không có dòng thông tin debug trong giao diện. Vùng cuộn đi đến mép dưới pane, không padding đáy ngoài. Cuối grid có padding 32px, chỉ lộ khoảng thở này khi cuộn đến cuối.
- 12 ứng dụng mẫu; tên gói, phiên bản, ngày phát hành và mô tả chỉ để đánh giá bố cục, không phải thông tin phát hành đã xác minh.
- Nút theo trạng thái: chưa cài → Cài đặt; đã cài → Gỡ cài đặt; có bản mới → Cập nhật. Cài đặt/cập nhật chuyển sang đã cài, gỡ chuyển về chưa cài. Spotify mẫu đã cài, YouTube mẫu có bản cập nhật, các app còn lại chưa cài.
- Các thao tác chỉ đổi trạng thái trong bộ nhớ, không gọi mạng, không tải APK và không cài/gỡ thật. Tải lại trang sẽ đặt lại trạng thái.
- Có trạng thái không tìm thấy và nút xóa bộ lọc.
- Dùng chung token ngày/đêm, rail và dock của prototype; canvas HU cố định 1920×1080.

## Trạng thái quyết định

Sau feedback, giữ lưới 3 cột để tên gói và mô tả đủ rộng; giảm card từ 360px xuống 284px theo đo browser. Đồng hồ rail dùng font monospace hệ thống 56px, line-height 1, gap 8px; giờ và phút xếp dọc, màu phút dịu hơn. Không có thay đổi kiến trúc production nên không tạo ADR.

Nghiên cứu đối chiếu source: `docs/research/hub-density-review.md`. Đã kiểm tra browser ngày/đêm, tìm kiếm không dấu, lọc kết hợp, trạng thái rỗng, tải mô phỏng, touch target và mép cuối vùng cuộn. TypeScript kiểm tra với `tsc --noEmit -p tsconfig.json --noUncheckedSideEffectImports false` do lỗi khai báo CSS import có sẵn.

## Nguồn

`prototype/src/routes/coon/_shell/hub.tsx`. Prototype vẫn ở working tree, chưa commit và chưa chuyển thành tính năng Android.

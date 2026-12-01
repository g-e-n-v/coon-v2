# Chỉ dùng Jetpack Compose, không XML View

Status: superseded by [ADR-0020](0020-native-framework-runtime.md).

Nội dung dưới đây lưu quyết định lịch sử, không còn là chuẩn cho migration mới.

Toàn bộ UI là Compose + Material3 với token của skill `coon-ui-design`. Đã xác minh rào cản thường gặp không tồn tại: Compose chính thức hỗ trợ từ API 21+, còn Android 9 là phiên bản mặc định chuyển HWUI sang renderer Skia. XML View chỉ thêm một hệ UI thứ hai phải maintain mà không mua lại gì.

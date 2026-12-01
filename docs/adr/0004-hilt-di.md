# Hilt cho dependency injection

Status: superseded by [ADR-0020](0020-native-framework-runtime.md).

DI thủ công và kiểm thử wiring thay lựa chọn Hilt; nội dung dưới đây giữ lý do lịch sử.

Lỗi DI bắt ở compile-time quan trọng hơn tốc độ build, vì vòng lặp deploy là cài tay lên xe qua adb — lỗi lộ ở runtime chỉ thấy khi đã lên xe. Koin build nhanh hơn nhưng đánh đổi đúng chỗ đó, nên chọn Hilt làm chuẩn.

_Considered options_: Koin (runtime resolution, build nhanh), DI thủ công — đều bị loại vì lỗi cấu hình phát hiện quá muộn trong vòng lặp xe.

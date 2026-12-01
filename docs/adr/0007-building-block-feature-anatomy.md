# Feature là tổ hợp building block, không phân loại khuôn

Status: partially superseded by [ADR-0020](0020-native-framework-runtime.md).

Giữ nguyên nguyên tắc tổ hợp; danh mục mục tiêu dùng StateHolder, Navigation và wiring AppContainer thay ViewModel AndroidX, route Compose và Hilt Module. Tên block trong đoạn dưới phản ánh stack cũ.

Feature sẽ có nhiều dạng không lường trước, nên tài liệu không định nghĩa khuôn "loại feature A/B/C". Thay vào đó mỗi building block (Screen, ViewModel, Repository, Datasource, UseCase, Route, Module) được chuẩn hóa riêng về vị trí, tên file và quy tắc; feature mới chỉ chọn tổ hợp các block nó cần.

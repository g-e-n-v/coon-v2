# Deep link scheme `coon://`

Status: partially superseded by [ADR-0020](0020-native-framework-runtime.md).

Giữ scheme và các deep link đã triển khai. Framework Intent/Uri và navigation thủ công thay cơ chế route Navigation Compose, không thay hợp đồng bên ngoài.

Scheme `coon://` là hợp đồng ra ngoài của Coon: launcher hoặc app khác trên xe có thể mở thẳng một màn hình qua `coon://<feature>/<tham-số>`. Mỗi feature đăng ký deep link của mình trong `navigation/XNavigation.kt` bên cạnh route. Scheme khó đổi sau khi app ngoài bắt đầu dùng, nên chốt ngay từ đầu thay vì thêm sau.

_Considered options_: không hỗ trợ deep link giai đoạn đầu — bị loại vì thêm sau đòi hỏi sửa mọi route và hợp đồng rải rác.

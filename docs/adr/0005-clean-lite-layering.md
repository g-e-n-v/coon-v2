# Clean-lite: domain layer là tùy chọn, không phải mặc định

Mọi feature có `ui` + `data`; layer `domain` (use case) chỉ xuất hiện khi có orchestration ≥2 nguồn, business rule có nhánh, hoặc logic dùng chung ≥2 feature. Pass-through use case bị cấm, và ViewModel được gọi repository trực tiếp khi không có domain logic.

**Consequences**: điều này cố ý khác checklist trong skill `android-kotlin` chung ("VMs don't call repositories directly") — với app một người, use case cho mọi thao tác chỉ tạo boilerplate; quy tắc trong tài liệu kiến trúc thắng skill chung.

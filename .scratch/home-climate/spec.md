# Kế hoạch tích hợp Điều hòa trên Home

Ngày khảo sát: 14/11/2026.
Trạng thái: bản nháp, chưa chốt hành vi phụ thuộc firmware và quyết định sản phẩm; chưa triển khai Android.

## 1. Phạm vi và căn cứ

- Chuẩn UI: [prototype đang chạy](http://localhost:5200/coon/home), nguồn `prototype/src/ui/home/climate-card.tsx:13-95`.
- Card gồm đúng bốn nút icon-only: Gió chân, Gió mặt, Làm mát ghế tài, Làm mát ghế phụ. Hai nút gió bật/tắt; hai nút ghế đi theo vòng tắt → cao → vừa → thấp → tắt, ba vạch biểu diễn mức đang bật.
- Không mở rộng thành màn điều khiển nhiệt độ, tốc độ quạt, A/C, AUTO, lấy gió hay sấy kính trong đợt này. Vẫn khảo sát các API đó để hiểu tương tác và tránh ghi đè ngoài ý muốn.
- [Glossary](../../GLOSSARY.md:127-137) đã định nghĩa Điều hòa, Điều hòa của xe và Làm mát ghế; không cần tạo thuật ngữ hay ADR mới cho một card Home.
- Chuẩn kiến trúc: [architecture](../../docs/architecture.md), ADR-0025 và ADR-0026. Chỉ dùng framework Views và shared Car link; không AndroidX, coroutine, SDK vendor runtime mới hay service nền.
- Nghiên cứu HU: [research-hu-api.md](research-hu-api.md). Khảo sát chỉ đọc, không gửi lệnh thay đổi điều hòa hoặc cài APK lên xe. Khả năng ghi phải nghiệm thu riêng, không suy từ dump hoặc tên hằng số.

## 2. Khác biệt prototype cần xử lý

Prototype giữ state cục bộ bằng `useState(0)` ở mỗi nút, không có đọc xe, lỗi, pending hoặc xác nhận lệnh. Không chuyển mô hình này sang Android.

`litSegments = levelNames.length - level` làm mức tắt vẫn có vạch sáng; bản thật cần tắt = 0 vạch, ghế cao/vừa/thấp = 3/2/1 vạch, gió bật = 1 vạch. Giữ bố cục, icon, trạng thái màu và chu kỳ tương tác, không sao chép lỗi biểu diễn.

Hai nút gió trên prototype độc lập về hình thức; chưa được suy ra chúng là hai property hoặc cho phép cùng tắt trên xe. Mapping phải xuất phát từ enum và tập giá trị firmware thực hỗ trợ, đặc biệt khi có hướng sấy kính đang bật.

## 3. Hợp đồng trạng thái và thao tác đề xuất

- Xe là nguồn chuẩn duy nhất. Không lưu preference mức ghế/hướng gió, không áp giá trị khi launch/resume, không replay lệnh sau mất kết nối hoặc process death.
- Tách trạng thái chưa đọc, giá trị xác nhận và lệnh đang chờ theo từng control. Chưa có giá trị hợp lệ thì khóa control, không hiển thị như tắt đã xác nhận.
- Chỉ đổi trạng thái active/vạch sau callback hoặc GET xác nhận. Pending có phản hồi chạm nhưng không giả trạng thái thành công.
- Nhóm hướng gió dùng chung một pending nếu thực tế là một enum; ghế tài/phụ độc lập nếu API cho phép. Chặn nhấn lặp cùng nhóm trong pending, không hàng đợi toggle mù.
- SET trả về không đồng nghĩa xe chấp nhận. Xác nhận có thời hạn bằng callback và GET có giới hạn; bỏ polling khi đã xác nhận hoặc rời foreground. Giá trị timeout/nhịp đọc chốt theo đo trên HU, không sao chép máy móc policy theme.
- Callback đến muộn, lỗi SET, dữ liệu sai kiểu/area/status/enum và xung đột với Điều hòa của xe phải có test. Không rollback bằng một SET ngược vì sẽ ghi đè thao tác người dùng ở panel gốc.
- Sau background → foreground, vô hiệu state điều khiển cũ và GET lại; callback/lệnh vòng cũ không được tác động vòng mới. Đổi Rail trong cùng foreground không tạo Car connection mới.
- Không tự bật nguồn điều hòa, A/C hoặc tắt AUTO để thỏa một lần bấm trước khi có bằng chứng OEM và quyết định sản phẩm. Không thay đổi hướng sấy kính đang hoạt động bằng suy đoán bitmask.

## 4. Các bước triển khai

### Bước 1: Đóng hợp đồng firmware

Từ nghiên cứu HU, lập bảng property/function, area, kiểu dữ liệu, quyền đọc/ghi, enum, mức ghế, quy tắc khi nguồn điều hòa tắt và ảnh hưởng AUTO/sấy kính. Phân biệt bằng chứng static, cấu hình runtime và thao tác đã nghiệm thu. Các ô chưa rõ là gate trước khi cho phép control ghi, không được điền bằng hằng AAOS hiện đại.

### Bước 2: Model và policy thuần Kotlin

Đặt trong `feature/home`, không đưa climate model vào `core` khi chỉ Home dùng. Tạo `ClimateStateHolder` cùng `ClimateUiState`/event và seam datasource nhỏ. Tách policy mapping/hướng gió nếu thực sự có business rule nhiều nhánh; không dựng repository hoặc UseCase pass-through.

Viết JVM test trước cho chu kỳ ghế, mọi hướng gió hợp lệ, transition bị cấm, trạng thái unknown/pending/confirmed, xung đột nguồn ngoài, lỗi và vòng đời. Raw ID/enum/area của firmware không được lộ ra View.

### Bước 3: Datasource HU

Tạo `ClimateDataSource` và adapter `AndroidClimateDataSource` tại `feature/home/data/datasource/system/`, theo cách tổ chức các nguồn Home hiện có. Dùng `VehicleSessionOwner` và `VehiclePropertySpec` trên link/worker foreground có sẵn, không `Car.createCar` riêng. Đọc/ghi IPC trên worker, callback state trên main; kiểm tra timestamp/status và generation theo contract nguồn xe.

`AppContainer` tạo datasource bằng `lazy`, `HomeSession` inject StateHolder và quản lý listener/start/stop/destroy. Nếu cần thêm quyền, chỉ khai quyền firmware thật kiểm tra; không thêm runtime permission dialog. Không nới `core/vehicle` thành framework climate hoặc thêm numeric API không dùng cho bốn nút.

### Bước 4: View và wiring

Thay placeholder `a4` trong `HomeScreen` bằng `ClimateCard`, thêm strings tiếng Việt và bốn VectorDrawable theo prototype. Card nhận state/callback, không gọi datasource/container. `HomeSession` nối rendering, thao tác và event; palette đổi theo cấu hình hệ thống.

Giữ vùng A4 hiện có, token/radius/spacing và bốn target ≥72dp, icon 48dp, chữ ≥20sp. Mô tả accessibility chứa tên nút và mức thật. Cả day/night và trạng thái chờ/chưa đọc đều phải nhận biết được, không chỉ bằng màu.

### Bước 5: Nghiệm thu

- `./gradlew check`: mapping, business rule, holder/listener/event, pending/timeout, late callback và owner foreground; không sửa kỳ vọng characterization không liên quan.
- Build release + platform-sign bằng `sh scripts/build.sh release`; không cài output unsigned, không uninstall/reset dữ liệu.
- Trên HU, trong một phiên nghiệm thu chủ xe cho phép điều khiển: đối chiếu Coon ↔ Điều hòa của xe theo từng nút; quan sát ghế/gió thực, không chỉ đọc lại giá trị vừa SET. Chụp state trước và sau, xác nhận cách trở lại cấu hình người dùng.
- Kiểm tra AUTO, nguồn điều hòa tắt, hướng sấy kính, cả ghế đang chạy, thay đổi từ panel gốc giữa pending, đổi Rail, background/resume, mất CarService và process death. Không tự động chạy kịch bản ảnh hưởng tầm nhìn khi đang lái.
- Day/night trên HU, touch/accessibility, không vẽ vào dock; đo cold start release median ≤350ms, jank và bộ nhớ, không thêm thread/connection riêng cho card.

## 5. Quyết định sản phẩm còn mở

1. Giữ phạm vi đúng bốn nút của prototype, không thêm điều khiển nhiệt độ/quạt trong đợt này.
2. Quy tắc Gió chân/Gió mặt khi firmware không biểu diễn mọi tổ hợp bật/tắt; không thể chốt trước kết quả nghiên cứu enum.
3. Khi nguồn điều hòa tắt/AUTO/sấy kính đang hoạt động: khóa hoặc giữ thao tác theo OEM; tuyệt đối không tự bật/tắt hệ thống theo suy đoán.
4. Phản hồi lệnh bị từ chối/timeout: giữ giá trị xác nhận, nhả pending và báo lỗi ngắn; không giả thành công, không SET rollback.

Các mục trên là đề xuất để chốt, không phải quyết định đã được chủ xe phê duyệt. Chỉ lập issue `ready-for-agent` sau khi đóng hợp đồng API và quyết định tương tác.

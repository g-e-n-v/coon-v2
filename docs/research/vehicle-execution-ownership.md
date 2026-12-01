# #4 — Quyền sở hữu thực thi của nguồn xe

- Khảo sát source tại HEAD `283378f1952757395aee3a07dbe57d9f8f03eca5` (`git rev-parse HEAD`), ngày 2026-11-15.
- Đây là ghi chú khảo sát lịch sử tại baseline nêu trên, **không phải mô tả implementation hiện tại**. Các câu “chưa chọn/chưa triển khai” bên dưới thuộc thời điểm khảo sát; quyết định sau grilling và kết quả triển khai nằm tại [spec](../../.scratch/vehicle-execution/spec.md) và [báo cáo triển khai](../../.scratch/vehicle-execution/implementation-report.md). Số dòng source/ADR bên dưới cũng thuộc baseline, không phải permalink bất biến.
- Phạm vi: `AndroidCarGateway → VehicleLinkCore → CarThemeConnection → ThemePolicy`, `SessionRuntime`, owner foreground và ngoại lệ Phím vô lăng. “Main/worker” dưới đây là đường thực thi production suy ra từ wiring, không phải kết quả trace trên HU.

## 1. Hợp đồng đang có, không được đánh đồng với implementation

- [ADR-0019:3–5](../adr/0019-system-theme-source-of-truth.md#L3-L5): selected mode thuộc hệ thống, I/O ngoài main, serialize ghi và xác nhận bất đồng bộ; effective palette vẫn theo cấu hình Android. Không optimistic update, fallback mode hay che lỗi integration.
- [ADR-0025:7–9](../adr/0025-process-lifetime-datasource-sessions.md#L7-L9): identity datasource theo process; tài nguyên theo vòng foreground, giữ qua đổi Rail; stop vô hiệu hóa vòng cũ, cleanup trước vòng mới; selected theme về `null`, Trạng thái xe về `--` tới dữ liệu mới.
- [ADR-0026:3–7](../adr/0026-core-vehicle-shared-car-link.md#L3-L7): nhóm foreground dùng chung link/worker, callback main, register/GET burst worker; policy giữ business logic. Phím vô lăng có link/worker theo process riêng, không thuộc gate foreground.
- [Architecture:47–53, 175–176](../architecture.md#L47-L53): framework native, không AndroidX/coroutines; chỉ thêm cơ chế bất đồng bộ khi có nhu cầu thật. [Quy tắc hiệu năng](../architecture.md#L173-L201) yêu cầu đo HU, không suy hiệu năng từ build/test.

## 2. Bản đồ thực thi đã truy được

| Điểm vào / thao tác | Thread hiện tại và bằng chứng source |
|---|---|
| Wiring foreground | [AppContainer:35–48, 65–71][container] tạo `VehicleSessionResources(runtime, AndroidVehicleLink(...))`; [MainActivity:75–97][activity] mở/đóng owner ở `onStart/onStop`. |
| Worker, main, timer | [SessionRuntime:96–109][runtime-factory] dùng `ScheduledThreadPoolExecutor(1)` cho execute **và** schedule; `Handler(Looper.getMainLooper())` cho post. Timer không tự chuyển sang main. |
| Wrapper link | [AndroidVehicleLink:15–44][wrapper] nối `post = runtime::post`, `schedule = runtime::schedule`; `observe/readInt/writeInt/release` gọi core trực tiếp, không dispatch hay assert thread. |
| Connect/setup | [Gateway:129–170][gateway-connect] tạo/connect và lấy properties trên worker, sau đó post `onReady` qua main Handler ([42–47][gateway-main]). |
| Register + GET burst | [Gateway:206–259][gateway-register] cleanup registration rồi dispatch worker, register và đọc từng area; reading/error nguồn được core post main tại [208–226][core-route]. |
| Đọc/ghi đơn lẻ | [Core:95–110][core-io] chuyển thẳng gateway; [Gateway:273–291][gateway-io] `readInt` đồng bộ trên thread gọi, `writeInt` enqueue worker; adapter cuối gọi `getIntProperty/setIntProperty` tại [356–365][platform-io]. |
| Theme entry/timer | [ThemeSession:251–271][theme-session] dispatch `start/cycle/close` sang worker, poll qua runtime schedule; chỉ publish/failure được post main. |
| Theme callback | [CarThemeConnection:18–35][theme-connection] chuyển reading thành `changed()` và giữ `connected/disconnected/failed` trực tiếp; không hop worker, không dùng giá trị reading. |
| Timeout/reconnect core | [Core:137–195][core-connect] schedule callback sửa state trực tiếp; wiring trên làm timer chạy worker, dù KDoc [42–45][core-contract] nói machine chạy main. |

Không nên kết luận “mọi GET đều main”: GET burst và poll/cycle khởi từ worker đã nằm ngoài main; vấn đề là các đường callback theme và state machine không cùng một miền thực thi. Tìm toàn bộ `src/main` cho thấy consumer `readInt` trực tiếp hiện chỉ là [theme][theme-connection] và [Phím vô lăng][keymap-link] (ngoài wrapper/core/gateway); không có implementation Chế độ lái/Điều hòa dùng API này trong HEAD khảo sát.

## 3. GET trên main: đường gọi cụ thể đã chứng minh

1. Ready: gateway post main → `VehicleLinkCore.onCarReady()` gọi observer `onConnected` ([167–174][core-ready]) → `ThemePolicy.connected` gọi `connection.read()` ([143–155][theme-subscribe]).
2. Reading: gateway gửi reading → core `routeReading` post main → `CarThemeConnection.onReading = { changed() }` → `ThemePolicy.changed` gọi `refresh()` ([157][theme-subscribe], [204–215][theme-refresh]). GET burst vốn chạy worker vẫn có thể dẫn tới GET thứ hai trên main ở bước này.
3. Cả hai đi tiếp `CarThemeConnection.read()` ([32][theme-connection]) → wrapper/core pass-through → `AndroidCarGateway.readInt()` → `manager.getIntProperty()`. Không có hop worker trên đường này.
4. Khi có pending tap, callback còn có thể gọi `writeNext()` và đọc thêm tại [170–181][theme-write]. Ngược lại `cycle()` và timer poll khởi từ worker vẫn đọc trên worker.
5. Cả spec selected và raw đều kích hoạt `changed()` ([20–24][theme-connection]); giá trị/property/status/timestamp của reading không được policy dùng trực tiếp. Đổi sang dùng payload không tự tương đương với GET tại thời điểm thực thi để tôn trọng chỉnh sửa từ Panel gốc. Không suy enum đầu ra chỉ từ ID raw: [nghiên cứu firmware](flyme-auto-theme-integration.md#L135-L137) đã ghi nhận vendor API adapt cả GET bằng raw ID sang enum.

**Đối chiếu Android chính thức qua Context7:** ngày khảo sát, resolve `Android Developers`, query `/websites/developer_android` trả [CarPropertyManager — getIntProperty](https://developer.android.com/reference/android/car/hardware/property/CarPropertyManager?auto_signin=false): “may take couple seconds … non-main thread”. Query `/websites/developer_android_reference` ban đầu không tìm đúng API, không được dùng làm bằng chứng. Query tiếp trả [ServiceConnection](https://developer.android.com/reference/kotlin/android/content/ServiceConnection?auto_signin=false): callback chạy main; adapter dùng chính callback này tại [Gateway:300–308][platform-connection]. Đây là tài liệu API hiện hành, **không phải phép đo latency hoặc xác minh firmware Flyme API 28**; không lấy API async mới từ tài liệu làm giải pháp cho HU.

Kết luận đủ chứng cứ: đường callback theme có GET đồng bộ trên main, trái yêu cầu I/O của ADR-0019 và hướng dẫn API. Chưa có trace/đo HU trong khảo sát này để khẳng định đã gây jank, ANR hay chậm bao nhiêu ms.

## 4. Mutation trộn thread: có thật, hậu quả chưa tái hiện

- **Core:** `observe()` thêm observer trực tiếp ([73–92][core-observe]); ThemeSession gọi nó trên worker. Ready đọc/sửa `connected`, `registeredSpecs`, timers và duyệt observers trên main; readings cũng duyệt observers trên main. Timeout/reconnect sửa state trên worker; owner gọi `release()` trực tiếp khi stop ([Owner:40–72][owner-stop]). Các field/map tại [63–71][core-state] không được confinement/assert/lock trong core bảo vệ.
- **Policy:** worker sửa `pending/target/confirmation` qua `cycle/poll`, main sửa `connected/previous/target/pending/confirmation` qua ready/changed; cleanup `close` chạy worker. Các field [120–126][theme-state] là mutable thông thường. `active()` chỉ kiểm tra runtime, không serialize các thao tác policy; `generation` tăng ở close nhưng không được dùng để serialize callback.
- **Gateway:** đã có các volatile flag/generation và guard trước/sau GET ([90–111][gateway-state], [238–255][gateway-register]); không được bỏ qua các bảo vệ này. Tuy nhiên chúng không biến các collection/state của core/policy thành single-threaded.
- **Owner:** giữ tài nguyên qua Rail, trả `null` trước release và chờ `onClosed` mới mở vòng khác ([24–37][owner-start], [40–83][owner-stop]); đây là bảo vệ vòng đời có thật, không phải bằng chứng toàn bộ link/policy đã thread-safe.
- **Phím vô lăng:** executor riêng chạy action ([29–30, 55–62][keymap-entry]); từ đó tạo link/observe/read/write trực tiếp ([122–163][keymap-link]), trong khi callback core vẫn về main và timer dùng worker runtime riêng. Vì vậy sửa chỉ adapter theme chưa giải quyết ownership của consumer này; không gộp nó vào owner foreground để “đơn giản hóa”.

Các đường trên chứng minh mutation xảy ra từ nhiều thread theo wiring. Chưa có lịch xen kẽ tái hiện lost tap, ghi sai mode, `ConcurrentModificationException`, stale publish hay race quan sát được trên HU; đó là **rủi ro cần kiểm thử**, không phải lỗi hậu quả đã xác nhận. Lock enqueue của `SessionRuntime` ([23–45][runtime-dispatch]) không bao quanh toàn bộ action và callback, nên không chứng minh serialize xuyên main/worker.

## 5. Baseline và khoảng trống kiểm thử

Baseline do phiên điều phối cung cấp: lệnh dưới và `./gradlew check` (43 tasks, 2 executed) đều **SUCCESSFUL**; tree ban đầu clean. Không chạy lại trong ghi chú này:

```sh
./gradlew testDebugUnitTest --tests 'app.coon.core.vehicle.*' --tests 'app.coon.feature.home.data.datasource.system.SystemThemeDataSourceTest' --tests 'app.coon.feature.home.data.datasource.system.VehicleForegroundSourcesTest' --tests 'app.coon.feature.home.data.datasource.system.VehicleStatusTest'
```

- [VehicleLinkCoreTest:8–38, 46–136][core-test] dùng queue/timer giả, kiểm union/retry/release nhưng không pin thread production. [AndroidCarGatewayTest:87–139][gateway-test] tách queue worker/main bằng list và drain tuần tự; `readInt` fake trả ngay tại [54–57][gateway-test-read].
- [SystemThemeDataSourceTest:28–105][theme-test] kiểm cycle/readback/timeout; [196–236][theme-blocking-test] **đã có** test thread/latch chặn read để xác nhận active guard khi stop. Không nên nói toàn bộ test là đơn luồng; test này vẫn không nối gateway→core→adapter theme với thread production.
- [VehicleForegroundSourcesTest:49–147][foreground-test] pin restart, state chưa xác nhận và bỏ callback vòng cũ qua link giả; không chứng minh không GET-main hoặc không concurrent mutation.
- Cần test tích hợp seam hiện có với hai lane có định danh: ready, GET burst, property callback, cycle, poll, retry, close; ghi thread cho từng GET/mutation, đặc biệt chứng minh callback không đọc chặn trên main theo phương án sau khi được chọn.
- Cần lịch xen kẽ có kiểm soát: callback giữa cycle/poll; attach/detach lúc ready/retry; stop khi GET chặn; start trước cleanup hoàn tất; event Phím vô lăng trong lúc foreground stop. Assert không publish/ghi muộn, không replay tap, không chồng vòng và không mất xác nhận.
- Gateway `writeInt` dispatch lại **kể cả caller đã trên worker** ([285–291][gateway-io]); `ThemePolicy.guarded` chỉ bao quanh enqueue nên không catch lỗi SET thật xảy ra sau đó. Fake policy ném write đồng bộ ([109–125][theme-test-errors]), fake gateway write no-op ([59–63][gateway-test-write]) và fake link ghi đồng bộ ([551–558][foreground-test-write]) chưa kiểm đường này. Cần test lỗi SET production được đưa về đúng owner, không chỉ test fake `ThemeConnection`.
- Tìm trong `src/test` không có tham chiếu/test `SteeringKeymapController`; cần bổ sung coverage execution/lazy link của controller nếu thay contract, không suy từ test mapping/detector.
- Trên HU cần trace thread + thời gian GET, frame khi vào foreground/đổi theme/đổi Rail và tốc độ phản hồi sau frame đầu; giữ raw mẫu. Test xanh hiện tại chỉ xác nhận các assertion đang có, không xác nhận latency/thread-safety.

## 6. So sánh tối thiểu trước khi chọn thiết kế

| Phương án còn mở | Lợi ích | Chi phí / điều phải chứng minh |
|---|---|---|
| Chỉ chuyển callback theme về worker hiện có | Ít thay đổi, loại đường GET-main theme và có thể gom mutation policy | Chưa giải quyết core: observe worker, ready main, timer worker, release từ shell; cần chứng minh thứ tự cleanup, không quảng bá là sửa ownership toàn cục. |
| Core + policy trên main, GET/SET bất đồng bộ qua worker hiện có | Giữ callback-main theo ADR; I/O được module chuyển worker | Theme phải thêm continuation/trạng thái chờ GET, phân biệt kết quả đọc cũ và serialize request; đồng thời chuyển start/cycle/timer/close về main. Keymap cũng phải migrate interface đọc đồng bộ. |
| Core + policy điều phối trên worker hiện có, chỉ giao kết quả UI lên main | Một hàng thực thi cho state và I/O; giảm handoff nội bộ | Đổi kỳ vọng callback-main ADR-0026; phải giải thích compatibility, detach/release bất đồng bộ và stop invalidation ngay; chưa được mặc nhiên áp dụng. |

**Hướng ưu tiên để user review: core + policy confined trên worker hiện có; đây là đề xuất, chưa accepted và chưa quyết định triển khai.** So với vá dispatch từng callback, hướng này cho một contract xuyên entry/callback/timer/cleanup; main chỉ nhận kết quả UI và thực hiện tác vụ Android cần main. Gateway blocking nội bộ nên chạy đồng bộ trên đúng worker (không enqueue SET lần nữa), callback platform phải marshal về worker trước mutation; nhờ vậy lỗi SET có thể quay về guard policy trong cùng call stack. Phải pin contract bằng test trước khi sửa, không claim chỉ thêm vài `dispatch` là đủ.

- Giữ `ThemeSession`/`VehicleSession` private ([theme][theme-session], [Trạng thái xe][vehicle-session]), interface datasource `observe/cycle` bên ngoài không đổi; wiring nội bộ `VehicleSessionResources(runtime, link)` vẫn phù hợp nếu cùng worker contract. Không tạo `createPolicy`, generic policy-session framework, scheduler framework, dependency hay executor mỗi policy.
- Teardown đề xuất: owner ngừng delivery/vô hiệu hóa vòng cũ ngay trên stop; cleanup policy đã enqueue trước close vẫn phải chạy. `runtime.close` finalize core/gateway **inline trên worker**, không dispatch tiếp sau khi runtime inactive; detach trong teardown không được khởi động lại registration. Đây là điều phải thiết kế/test, không phải mô tả HEAD: [Runtime:33–45, 73–89][runtime-close] hiện giữ cleanup đã nhận và chạy finalize trước shutdown.
- Phím vô lăng phải marshal **toàn chuỗi thao tác xe** sang runtime process riêng của chính link, gồm tạo link/observe, GET, quyết định, SET và state `avmOpen`; không chỉ dispatch GET/SET riêng lẻ. Factory link nhận runtime của controller thay vì tự tạo runtime bị giấu bên trong. Không tạo “compatibility execution mode” riêng cho foreground để né sửa caller này.
- Không cần gộp mọi action keymap vào queue Car chỉ để giảm số thread. Hướng ít đổi hành vi hơn là giữ executor action hiện có, chuyển riêng chuỗi thao tác xe vào runtime link đã có; không thêm executor. [GO_HOME:84–88][keymap-actions] vẫn post launcher trước chuỗi đọc xe; `OPEN_COON/CAR_SETTINGS/ANDROID_AUTO` ([65–80][keymap-actions]) không phụ thuộc queue Car hay tạo link. Giữ link lazy, lifetime process, hành vi hiện tại không await ready và fallback hiện có. Nếu chọn bỏ executor action để dùng một queue process duy nhất, phải chấp nhận và đo nguy cơ action mở app bị chặn sau Car I/O; đây không phải yêu cầu để sửa #4. Ordering giữa các thao tác xe và lỗi SET vẫn phải pin bằng test vì SET sẽ thực thi đồng bộ trong worker thay vì enqueue lần nữa.
- Chỉ sau user chấp thuận mới cập nhật **ADR-0026 hiện có** để phản ánh thay đổi callback-main; ghi chú này không sửa ADR hay tạo ADR mới.

Ràng buộc nghiệm thu mọi lựa chọn: giữ union/retry hiện có, cycle serialize + readback, lỗi integration lộ ra, palette hệ thống; identity process/tài nguyên foreground, không teardown theo Rail; invalidate ngay khi stop nhưng cleanup hoàn tất trước shutdown/vòng mới; ngoại lệ Phím vô lăng độc lập. Việc worker đang dùng chung cho timer và GET cũng phải được xét: GET chặn có thể hoãn poll/timeout, nên 30 × 100 ms tại [245–247][theme-timing] không phải cam kết timeout wall-clock 3 giây.

[container]: ../../src/main/java/app/coon/app/AppContainer.kt#L35-L71
[activity]: ../../src/main/java/app/coon/MainActivity.kt#L75-L97
[runtime-factory]: ../../src/main/java/app/coon/core/data/datasource/system/SessionRuntime.kt#L96-L109
[runtime-dispatch]: ../../src/main/java/app/coon/core/data/datasource/system/SessionRuntime.kt#L23-L45
[wrapper]: ../../src/main/java/app/coon/core/vehicle/AndroidVehicleLink.kt#L15-L44
[gateway-connect]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L129-L170
[gateway-main]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L42-L47
[gateway-register]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L206-L259
[gateway-io]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L273-L291
[gateway-state]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L90-L111
[platform-io]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L356-L365
[platform-connection]: ../../src/main/java/app/coon/core/vehicle/AndroidCarGateway.kt#L300-L308
[core-route]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L208-L226
[core-io]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L95-L110
[core-connect]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L137-L195
[core-ready]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L167-L174
[core-observe]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L73-L92
[core-state]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L63-L71
[core-contract]: ../../src/main/java/app/coon/core/vehicle/VehicleLinkCore.kt#L42-L45
[theme-session]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L251-L271
[theme-connection]: ../../src/main/java/app/coon/feature/home/data/datasource/system/CarThemeConnection.kt#L18-L35
[theme-subscribe]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L143-L167
[theme-refresh]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L204-L215
[theme-write]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L170-L181
[theme-state]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L120-L126
[theme-timing]: ../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt#L245-L247
[owner-start]: ../../src/main/java/app/coon/core/vehicle/VehicleSessionOwner.kt#L24-L37
[owner-stop]: ../../src/main/java/app/coon/core/vehicle/VehicleSessionOwner.kt#L40-L83
[keymap-entry]: ../../src/main/java/app/coon/feature/settings/keymap/SteeringKeymapController.kt#L29-L62
[keymap-link]: ../../src/main/java/app/coon/feature/settings/keymap/SteeringKeymapController.kt#L122-L163
[core-test]: ../../src/test/java/app/coon/core/vehicle/VehicleLinkCoreTest.kt#L8-L136
[gateway-test]: ../../src/test/java/app/coon/core/vehicle/AndroidCarGatewayTest.kt#L87-L139
[gateway-test-read]: ../../src/test/java/app/coon/core/vehicle/AndroidCarGatewayTest.kt#L54-L57
[theme-test]: ../../src/test/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSourceTest.kt#L28-L105
[theme-test-errors]: ../../src/test/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSourceTest.kt#L109-L125
[theme-blocking-test]: ../../src/test/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSourceTest.kt#L196-L236
[foreground-test]: ../../src/test/java/app/coon/feature/home/data/datasource/system/VehicleForegroundSourcesTest.kt#L49-L147
[gateway-test-write]: ../../src/test/java/app/coon/core/vehicle/AndroidCarGatewayTest.kt#L59-L63
[foreground-test-write]: ../../src/test/java/app/coon/feature/home/data/datasource/system/VehicleForegroundSourcesTest.kt#L551-L558
[vehicle-session]: ../../src/main/java/app/coon/feature/home/data/datasource/system/AndroidVehicleStatusDataSource.kt#L67-L89
[runtime-close]: ../../src/main/java/app/coon/core/data/datasource/system/SessionRuntime.kt#L33-L89
[keymap-actions]: ../../src/main/java/app/coon/feature/settings/keymap/SteeringKeymapController.kt#L65-L88

# Nguồn xe: một miền thực thi, đổi Giao diện có xác nhận

Status: ready-for-agent

Thiết kế Q1–Q5 đã chốt qua grilling. Người dùng đã yêu cầu triển khai bằng workflow implement; spec là chuẩn triển khai. Nghiệm thu HU vẫn là gate riêng, không suy ra từ việc đã cho phép triển khai.

## 1. Mục tiêu và bằng chứng

Sửa tận gốc GET theme trên main và state machine nguồn xe bị truy cập từ nhiều thread. Khép ownership execution, lỗi và cleanup trong implementation hiện có; không vá từng callback hoặc thêm framework.

Baseline source: HEAD `283378f1952757395aee3a07dbe57d9f8f03eca5`. Bằng chứng, đường gọi và khoảng trống test: [khảo sát nguồn xe](../../docs/research/vehicle-execution-ownership.md). Nếu source thay đổi trước triển khai, đối chiếu lại các đường bị ảnh hưởng, không mặc nhiên dùng số dòng lịch sử.

Các lỗi/chỗ yếu đã xác minh:

1. Gateway post ready về main; core gọi `ThemePolicy.connected`, policy GET đồng bộ ngay trên main. Reading callback cũng post main rồi kích hoạt GET khác. Cycle/poll chạy worker, nên cùng core/policy bị sửa từ hai thread.
2. Gateway enqueue SET thêm lần nữa dù policy đã chạy worker. Guard của policy không bắt lỗi SET thực tế; fake ghi đồng bộ che khác biệt production.
3. Owner release link trên main rồi đóng runtime. Chỉ bọc release bằng dispatch sẽ sai: runtime close vô hiệu hóa ordinary work ngay; enqueue cleanup lồng từ finalizer cũng bị từ chối.
4. Theme specs mặc định đọc Float dù selected mode là enum Int. Gateway còn bắt lỗi GET rồi diagnostic, làm mất nguyên nhân lỗi. Raw spec đang GET dù được mô tả chỉ để nhận lỗi.
5. `pending` cộng dồn mọi lần chạm, làm nhiều lần đổi mode nối đuôi. Đếm 30 lượt poll không giới hạn thời gian đã trôi qua khi GET/queue chậm.
6. Phím vô lăng dùng worker action và worker link khác nhau. Nhánh gear `null != reverse`, fallback `avmOpen` và return sau enqueue/post không chứng minh trạng thái hoặc thao tác đã được hệ thống xác nhận. Đây là rủi ro implementation, không phải lỗi camera đã tái hiện; người dùng xác nhận hành vi hiện tại chạy đúng và yêu cầu lấy nó làm baseline.

Chưa có trace hoặc phép đo HU mới để khẳng định jank, ANR hay mức tiết kiệm CPU/RAM.

## 2. Các quyết định đã chốt

| Câu hỏi | Quyết định của người dùng |
|---|---|
| Q1 | Core, policy và Car I/O cùng worker hiện có của link; chỉ kết quả UI về main. |
| Q2 | Không đóng khung thành bảo tồn code/hành vi tệ. Báo ngay antipattern có bằng chứng; lựa chọn thay đổi hành vi sản phẩm phải được chốt, không tự ý thay. |
| Q3 | Khi đổi Giao diện thì disable; không cho gửi nhiều yêu cầu liên tiếp, không có hàng đợi lần chạm. |
| Q4 | Phím vô lăng hiện chạy đúng; dùng hành vi đó làm baseline để sửa execution và bảo đảm chất lượng. Không áp dụng đề xuất bỏ thao tác camera khi GET chưa sẵn sàng rồi bắt người dùng bấm lại. |
| Q5 | Confirmation theme có deadline monotonic 3 giây từ khi SET thực thi xong; poll 100 ms trong hạn. Không thêm thread để ngắt Binder hoặc hứa timeout cứng khi IPC đang chặn. |

## 3. Phạm vi và những việc không làm

Trong phạm vi:

- `core/vehicle`: execution contract, callback routing, typed property I/O, error propagation, teardown.
- Session/policy theme và Trạng thái xe; wiring owner foreground.
- Trạng thái disable của tile Giao diện xuyên datasource, StateHolder và View.
- Execution wiring của Phím vô lăng vì dùng chung implementation link; characterization và hồi quy hành vi hiện tại.
- Test composition, tài liệu kiến trúc và ADR-0026 hiện có.

Không làm:

- Không AndroidX, coroutine runtime, dependency hoặc executor mới; không generic policy/session factory, scheduler framework hay execution mode tương thích song song.
- Không responsive, nhiều firmware, API-level branch, foreground service hoặc reconnect vô hạn.
- Không gộp link Phím vô lăng vào owner foreground; không đổi lifetime để giảm số thread.
- Không thay GET thật bằng snapshot/cache; không optimistic selected mode, tự chọn palette hoặc lưu theme riêng.
- Không redesign camera, thêm safety state machine, readiness queue, retry hành động Phím vô lăng hoặc sửa tính năng không liên quan.
- Không bỏ generation, active guard, cleanup barrier vì chỉ có một HU. Stop/start, callback trả muộn và process death là đường thực.
- Không thêm ADR hoặc thuật ngữ GLOSSARY mới cho những chi tiết execution này. Thuật ngữ nghiệp vụ hiện có đủ; không đưa implementation vào glossary.

## 4. Contract execution

### 4.1. Hai miền sở hữu rõ ràng

| Miền | Trách nhiệm |
|---|---|
| Main | Gate foreground, observer/snapshot của datasource, nhận lệnh UI và khóa thao tác ngay, StateHolder/View, launch Activity. |
| Worker của link | Toàn bộ mutable state core/gateway/policy, observe/detach nội bộ, connect/setup, registration union, GET/SET, xử lý callback, retry/poll và cleanup vật lý. |

Mỗi link chỉ có một worker sở hữu. Nhóm foreground dùng worker hiện có do AppContainer cấp; Phím vô lăng có runtime process riêng. Không chia sẻ cùng link giữa hai lifetime này.

`VehicleLink` là seam nội bộ worker-scoped, không phải interface main-safe. Giữ GET/SET đồng bộ bên trong worker; return của SET nghĩa là lời gọi SET thực sự đã chạy thành công, không nghĩa firmware đã áp dụng. External seam của theme/status vẫn là datasource; caller UI không nhận trách nhiệm chọn thread hoặc dùng raw link.

- Giữ `ThemeSession` và `VehicleSession` private, dùng runtime hiện có để nhận command từ main và giao snapshot về main.
- Gateway không tự enqueue thêm connect/register/GET/SET/cleanup khi đã ở worker.
- Callback nền tảng chỉ chuyển event vào worker trước khi chạm state core/gateway/policy. Giữ kiểm tra session/connection/registration generation tại lúc tiêu thụ event, không chỉ lúc enqueue.
- Callback link tới policy chạy worker, không vòng qua main. Attach vào link đã connected và cold connect phải có cùng contract thread.
- Timer core/theme cũng chạy worker. Không thêm lock cho từng field; chỉ giữ đồng bộ cần thiết ở admission/close của runtime.
- Registration và connected ordering phải nhất quán: observer nhận connected trước reading cần trạng thái connected; không phát reading reentrant từ giữa setup chưa hoàn tất. Giữ unregister registration cũ trước register union mới và GET burst.

### 4.2. GET/SET và lỗi

- Selected theme đọc đúng kiểu Int theo enum vendor đã xác minh; giữ area `0` và các enum hiện có, không map raw `0/1/2` thay thế.
- Raw spec chỉ phục vụ route lỗi thì không yêu cầu GET burst hoặc change registration; dùng khả năng spec hiện có, không thêm abstraction cho một property.
- GET trước khi tính mode tiếp theo vẫn lấy trạng thái hệ thống tại thời điểm thực thi, để tôn trọng Panel gốc.
- GET/SET thật ném lỗi phải giữ nguyên nguyên nhân tới owner/policy. Không chuyển mọi lỗi GET thành `null` rồi báo lỗi chung, không coi SET bị bỏ qua là thành công.
- Trạng thái link chưa ready được phân biệt với exception I/O thật. Giữ outcome chưa-ready cần cho characterization Phím vô lăng; không dùng nó để che permission/type/Binder error.
- Theme setup/GET/SET/enum/confirmation lỗi là integration failure theo ADR-0019: cleanup và surface lỗi theo đường hiện có, không Toast, default mode, unavailable hoặc tự retry lệnh ghi.
- Trạng thái xe giữ verification và degradation từng trường hiện có. Lỗi register/read từng property phải tới đường lỗi phù hợp, không chỉ diagnostic và không biến mọi lỗi telemetry thành crash app. Không mở rộng quy tắc fail-fast theme cho tất cả nguồn.
- Test phải gây lỗi tại fake platform Properties/Registration trong thời điểm thực thi worker, không chỉ fake ThemeConnection đồng bộ.

## 5. Đổi Giao diện: một yêu cầu đang xử lý

### 5.1. State nhỏ, đủ dùng

Datasource phát một snapshot immutable gồm selected mode nullable và cờ đang đổi. Tên đề xuất: `SystemThemeState(mode: ThemeMode?, changing: Boolean)` cùng file datasource; không thêm một hierarchy hoặc error model dự phòng.

- `mode == null`: chưa có selected mode được xác nhận trong vòng foreground hiện tại; không cho cycle.
- `mode != null && !changing`: được phép đổi khi UI active.
- `changing`: giữ selected mode đã xác nhận để render, nhưng tile disabled; không biểu diễn target như mode thành công.

Cập nhật mọi fake/caller tương ứng; interface datasource chỉ thay phần state thật sự cần để Q3 hoạt động, không hứa giữ nguyên chữ ký `observe(ThemeMode?)` khi nó thiếu busy state.

### 5.2. Admission và chuỗi thực thi

1. Datasource nhận lệnh trên main. Nếu chưa có mode hợp lệ, đã changing, không có resources active thì không nhận.
2. Đặt changing ngay và phát state trước khi enqueue worker. Hai lần chạm trước khi worker chạy vẫn chỉ tạo một request. Busy thuộc datasource, không chỉ View hoặc StateHolder.
3. Worker kiểm tra vòng còn active; GET mode mới nhất, tính mode tiếp theo, thực thi đúng một SET đồng bộ. Bỏ `pending` và mọi logic chạy tap tiếp theo.
4. Sau SET thành công, lập deadline và chờ xác nhận bằng callback-triggered GET hoặc poll. Không suy xác nhận chỉ từ return của SET hay callback payload.
5. GET xác nhận đúng target trong hạn: publish mode đã xác nhận và changing=false cùng một snapshot lên main. Callback/poll trùng không hoàn thành request hai lần.
6. Lỗi/timeout: kết thúc request bằng đường integration failure; không mở khóa như thành công, không enqueue yêu cầu khác. Chỉ kết quả của vòng còn hiệu lực mới được surface.

View, holder và datasource cùng dùng state để chặn thao tác. Policy không tích lũy lệnh nếu bị gọi lại trong lúc target chưa kết thúc. Không thêm debounce thời gian.

### 5.3. Deadline theo Q5

- Dùng đồng hồ monotonic được inject vào policy để JVM test, production lấy đồng hồ framework phù hợp; không dùng thời gian lịch.
- `deadline = thời điểm SET trả thành công + 3.000 ms`.
- Khi xác nhận bằng callback hoặc poll: kiểm tra chưa hết hạn trước GET; sau GET kiểm tra lại active và deadline trước khi nhận kết quả.
- Từ deadline trở đi, kết quả không được biến thành xác nhận thành công. Chỉ schedule lần poll tiếp theo trong khoảng thời gian còn lại, nhịp tối đa 100 ms.
- Timer cũ được hủy/vô hiệu hóa khi request xong hoặc session đóng; không poll tiếp khi idle.
- Không chặn UI chờ IPC. Deadline không cắt được GET/SET đang chạy; nếu worker bị chặn, xử lý quá hạn khi nó trả về. Không thêm worker watchdog hoặc hứa lỗi được giao đúng mốc 3 giây.

### 5.4. UI

- Khi changing, tile thực sự disabled, không chỉ giảm alpha. Giữ icon/nhãn mode đã xác nhận; dùng trạng thái/accessibility description để phân biệt đang xử lý nếu cần, qua string resource.
- Không thêm spinner lặp, animation liên tục hoặc thay layout. Phản hồi disabled phải nhìn được ở day/night và giữ touch target hiện có.
- Connectivity/projection update hoặc configuration/theme repaint không làm mất changing hoặc mở khóa.
- Đổi Rail rồi quay lại trong cùng foreground vẫn thấy request đang chờ, không gửi thêm SET hoặc tải lại link.

## 6. Foreground lifecycle và cleanup

- Identity datasource/snapshot theo process, tài nguyên active theo foreground; observer UI attach/detach không teardown link khi đổi Rail.
- Stop vô hiệu hóa vòng hiện tại ngay trên main: selected theme về chưa xác nhận, status về state rỗng theo ADR-0025; kết quả UI đã queued của vòng cũ không được phát.
- Ý định chưa thực thi bị bỏ; request đã SET không được rollback hoặc replay. Sau GET đang chặn, kiểm tra active trước khi ghi tiếp, xác nhận hay phát lỗi.
- Consumer enqueue policy cleanup bằng admission cleanup đã có trước runtime close. Owner dùng finalizer của runtime để release core/gateway trên worker, thay release trực tiếp trên main.
- Cleanup đã nhận vẫn chạy khi active=false. Trong giai đoạn đóng, detach không được mở lại registration/GET; core/gateway unregister/disconnect inline trên worker, không enqueue cleanup lồng vào runtime đã đóng.
- Dù unregister lỗi vẫn phải thử disconnect và shutdown; giữ nguyên cause/suppressed failure cần thiết. Owner không mở vòng mới nếu cleanup thất bại.
- Start đến trong khi closing chỉ mở gate; đợi completion cleanup bất đồng bộ trên main rồi mới tạo link/runtime vòng mới. Không chặn main và không chồng hai vòng.
- Foreground mới phát selected mode null và khóa cycle tới GET mới; Trạng thái xe không replay số cũ như dữ liệu hiện tại. Timestamp VHAL cũ của ON_CHANGE không bị coi là stale chỉ vì trước thời điểm start.

## 7. Phím vô lăng: bảo toàn baseline đã chạy đúng

- Trước migration, thêm characterization test cho GO_HOME, CAMERA_360 và đường launch. Pin reverse/non-reverse/null, show-mode manual/auto/hidden, fallback hiện có, lỗi launch/write và lần link chưa ready.
- Controller/factory nhận hoặc sở hữu runtime process riêng; link lazy nhận chính runtime đó, không tự tạo runtime bị giấu khác với nơi chạy command xe.
- Đưa toàn chuỗi xe vào cùng worker: lazy link/observe, GET, quyết định, SET và state `avmOpen`. Không chỉ dispatch từng GET/SET rồi tiếp tục quyết định ở executor khác.
- Giữ executor action hiện có nếu cần để không buộc OPEN_COON/CAR_SETTINGS/ANDROID_AUTO chờ queue Car. Không thêm executor; cũng không gộp hết action vào queue Car chỉ để giảm số thread.
- GO_HOME vẫn post launcher trước phần thao tác xe; không chờ kết nối Car rồi mới về launcher. Action không cần xe không dựng link/connection.
- Giữ cách xử lý chưa-ready/fallback mà người dùng đang dùng; không tự bỏ thao tác, thêm readiness queue, replay muộn hoặc bắt bấm lại. Không biến fallback thành giá trị được hệ thống xác nhận.
- Synchronous SET trong worker giúp lỗi thật tới caller, nhưng cần pin khác biệt với enqueue cũ. Return/post/diagnostic không được mô tả là camera đã đổi thành công. Nếu sửa lỗi propagation đòi đổi hành vi camera quan sát được, phải báo và chốt lại trước khi áp dụng.
- Foreground stop/start tuyệt đối không đóng hoặc tái tạo runtime/link process của Phím vô lăng. Không dựng state machine camera mới trong effort này.

## 8. Phạm vi file dự kiến

Đường dẫn Kotlin dưới đây tính từ `src/main/java/app/coon/`:

| File/nhóm | Thay đổi cần làm |
|---|---|
| `core/vehicle/{VehicleLink,VehicleLinkCore,AndroidVehicleLink,AndroidCarGateway}.kt` | Worker contract, marshaling callback, bỏ dispatch lồng, typed I/O/lỗi, cleanup. |
| `core/vehicle/VehicleSessionOwner.kt` | Invalidation main và release trong worker finalizer; giữ barrier restart. |
| `core/data/datasource/system/SessionRuntime.kt` | Chỉ sửa nếu test composition chứng minh primitive hiện tại thiếu; không rewrite runtime dùng chung theo suy đoán. |
| `feature/home/data/datasource/system/{SystemThemeDataSource,CarThemeConnection}.kt` | Snapshot mode/changing, admission main, bỏ pending, deadline monotonic, typed specs và lỗi. |
| `feature/home/data/datasource/system/{AndroidVehicleStatusDataSource,CarVehicleStatusConnection,VehicleStatusDataSource}.kt` | Policy callbacks cùng worker, giữ mapping/merge/verification. |
| `feature/home/ui/{HomeStateHolder,HomeScreen}.kt`, `res/values/strings.xml` | Truyền busy state, disable và accessibility day/night; không redesign screen. |
| `app/{AppContainer,HomeSession}.kt` | Wiring nếu interface/state cần; không service locator. |
| `feature/settings/keymap/SteeringKeymapController.kt` | Runtime process được chia sẻ đúng với link; giữ baseline Q4. |
| `src/test/...` | Characterization, regression và composition; sửa fake phản ánh contract mới. |
| `docs/adr/0026-core-vehicle-shared-car-link.md`, `docs/architecture.md` | Đồng bộ contract worker nội bộ/main UI và lifecycle đã chốt; không tạo ADR mới. |

Không buộc sửa mọi file trong bảng nếu interface hiện tại đã đáp ứng. Không chỉ di chuyển file hoặc xóa wrapper để làm đẹp số dòng.

## 9. Thứ tự triển khai

1. Đối chiếu baseline và đọc diff người dùng hiện có. Pin Phím vô lăng bằng characterization; ghi rõ test rapid-tap cũ được thay theo Q3, không âm thầm đổi expectation.
2. Thêm harness composition với main/worker queue tách biệt, virtual monotonic clock và fake platform. Tái hiện GET-main/lỗi SET tại seam thật trước khi sửa.
3. Sửa core/gateway/owner và wiring các consumer cùng một contract; migrate Phím vô lăng tương ứng, không để shared implementation đổi contract mà caller cũ vẫn chạy thread khác.
4. Nối state changing xuyên datasource/holder/View; bỏ pending, thêm deadline Q5. Giữ execution-time GET, enum mapping và xác nhận hệ thống.
5. Chạy test cụ thể ngay sau thay đổi, rồi `./gradlew check`. Loại test nội bộ dư khi composition đã chứng minh cùng outcome; giữ test business/mapping/lifecycle hữu ích.
6. Cập nhật ADR-0026 và architecture cùng implementation, ghi nhận thay đổi Q3/Q5. Không đánh dấu triển khai hoặc nghiệm thu HU hoàn tất khi mới có spec/test xanh.
7. Build platform-signed theo script repo và nghiệm thu HU. Không tự install unsigned output, không uninstall/wipe hoặc đổi dữ liệu để vượt test.

## 10. Tiêu chí nghiệm thu

### JVM và composition

Harness ghép production datasource/session/policy, core, gateway và runtime wiring; chỉ fake platform Connection/Properties/Registration, clock và queue ở seam hiện có. Không thay toàn link bằng fake rồi coi đó là bằng chứng thread.

- [ ] Cold ready, attach khi đã connected, initial burst, change/error, retry và cleanup: mọi mutation core/policy và raw Car operation chạy đúng worker; UI listener chạy main.
- [ ] Hai click trước worker chạy, click khi chờ và click sau đổi Rail: chỉ một request/SET; không tap nào tự chạy sau confirmation.
- [ ] Busy state phát ngay, giữ mode cũ đến xác nhận; reconnect/cấu hình/connectivity update không mở khóa nhầm.
- [ ] Panel gốc đổi mode trước khi worker thực thi: next được tính từ GET mới, không snapshot UI.
- [ ] SET return chưa phải xác nhận; callback/poll cùng target chỉ hoàn thành một lần; mismatch tiếp tục chờ trong hạn.
- [ ] Đồng hồ ngay trước deadline, đúng deadline, queue trễ và GET trả sau deadline: chỉ xác nhận trong hạn, không đếm lượt poll thay thời gian.
- [ ] Lỗi GET/SET/register tại platform fake đi đúng owner, giữ cause; type selected GET là Int; raw error-only không GET không cần thiết.
- [ ] Stop trước command, trong GET, sau SET, trước main delivery: không ghi tiếp/publish/throw kết quả cũ, không replay; pending IPC không chặn main.
- [ ] Start trước cleanup xong không tạo vòng tài nguyên mới; unregister lỗi vẫn disconnect/shutdown; cleanup thất bại chặn restart.
- [ ] Theme/status dùng chung một foreground link/runtime; status mapping, timestamp merge và verification không hồi quy.
- [ ] Phím vô lăng đúng characterization Q4; GET/quyết định/SET cùng worker process; non-Car action không dựng link, launcher không chờ Car; foreground stop không ảnh hưởng link riêng.
- [ ] `./gradlew check` xanh; không runtime dependency/executor mới và không warning/error mới ở phần sửa.

### HU thật

- [ ] Sáng/Tối/Tự động đúng enum và Panel gốc; palette chỉ theo configuration. Bấm nhanh trong khi đổi không tạo nhiều lần chuyển, tile disabled rõ ở day/night.
- [ ] Đổi Rail, background/foreground và external Panel gốc: state/busy đúng, không replay, không duplicate connection của nhóm foreground.
- [ ] Trace/log có kiểm soát chứng minh GET/SET ngoài main; không lấy emulator/build xanh làm bằng chứng HU. Không bật log đường nóng trong release để đo rồi quên tắt.
- [ ] Phím vô lăng: GO_HOME/CAMERA_360 và action mở app giữ baseline người dùng, cả khi Coon foreground và không foreground; không có hành vi mới bắt bấm lại do refactor.
- [ ] Đối chiếu latency tương tác/frame và cold start theo gate kiến trúc với release platform-signed. Chưa có HU thì ghi rõ phần chờ xác minh, không tuyên bố đạt.

## 11. Trạng thái và bước xác nhận cuối

Đã có quyết định Q1–Q5; không còn lựa chọn sản phẩm mở trong phạm vi đã khảo sát. Người dùng đã yêu cầu triển khai và commit trên nhánh hiện tại bằng workflow implement. Không push remote; không coi phép cho triển khai là bằng chứng đã nghiệm thu HU.

Baseline đã chạy trong phiên khảo sát: nhóm test core vehicle/theme/foreground/status và `./gradlew check` đều thành công. Những test cũ chưa chứng minh composition đúng thread, không thay thế các tiêu chí mới ở mục 10.

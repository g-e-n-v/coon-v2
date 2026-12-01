# Tính hợp lệ của callback Cài đặt: lifecycle và thao tác độc lập

- **Ngày nghiên cứu:** 2026-11-14.
- **Mốc đối chiếu:** HEAD `b5f60aaf8b9a2779de52d806c58db7d8b9e6dd7c`; đọc working tree hiện tại, không lấy số dòng của snapshot `3f42bc2` trong báo cáo cũ.
- **Phạm vi:** ứng viên #2, `c2`, tại `/private/var/folders/sx/6bcb813d6_x5fz0rt77tn7fr0000gn/T/architecture-review-20261114-134438.html:48–65`; holder, repository, datasource thật, shell/lifecycle, test và contract.
- **Giới hạn kiểm chứng:** nghiên cứu source; không sửa source/test, không cài APK hoặc nghiệm thu HU. Theo kết quả do luồng điều phối cung cấp, JVM repro trên holder thật + proxy fake đã xác nhận **3/3** nhóm lỗi bên dưới; tài liệu này không nhận đó là lần chạy độc lập của người viết, cũng không suy ra thứ tự mọi fake đều xảy ra trên production.
- **Quy tắc áp dụng:** đã đọc `AGENTS.md`, `GLOSSARY.md` và ba skill `android-kotlin`, `codebase-design`, `diagnosing-bugs`. ADR/architecture thắng gợi ý Compose, Flow, Hilt hoặc UseCase bắt buộc trong skill chung. Đây là nghiên cứu, không thực hiện pha sửa lỗi/hồi quy sau sửa.

## 1. Kết luận

Ứng viên #2 vẫn đúng, nhưng cần tách ba invariant, không gọi chung là “callback đảo thứ tự”:

1. **Thao tác độc lập không được vô hiệu hóa nhau.** Một `operationToken` dùng chung cho Ngôn ngữ hệ thống, ADB Wi-Fi và ADB USB làm mất readback hợp lệ ngay cả khi worker và callback đều FIFO.
2. **Callback phải thuộc đúng vòng start.** `isActive` chỉ nói holder đang chạy ở thời điểm callback; không xác nhận callback được tạo trong vòng hiện tại. `StateHolderCore` đã có `generation` và `isCurrent`, nhưng Cài đặt bỏ qua token `register(token)`.
3. **Load không được rollback lựa chọn mới hơn.** `loadToken` chỉ phân biệt các lần load; không đổi khi ghi auto-start, Wi-Fi sau boot hoặc mapping Phím vô lăng. Snapshot đã chụp trước thao tác vẫn có thể publish đè giá trị mới. Đây là rollback UI, không phải bằng chứng ghi ngược dữ liệu bền.

Cách sửa nhỏ nhất là giữ interface hiện có, dùng generation sẵn có cộng validity riêng từng trường/thao tác, và merge snapshot theo revision của các trường bị ghi. Không thêm async framework, không dời guard sang Screen/shell, không xóa `StateHolderCore` hoặc `EventQueue`.

## 2. Bản đồ bằng chứng hiện tại

Các ký hiệu bên dưới trỏ đến file tuyệt đối; số dòng trong phần sau theo các file này.

| Ký hiệu | File |
|---|---|
| H | [SettingsStateHolder.kt](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/ui/SettingsStateHolder.kt) |
| C | [StateHolderCore.kt](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/core/ui/StateHolderCore.kt) |
| R | [SettingsRepository.kt](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/SettingsRepository.kt) |
| S | [SettingsSession.kt](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/app/SettingsSession.kt) |
| A | [MainActivity.kt](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/MainActivity.kt) |
| T | [SettingsStateHolderTest.kt](/Users/lucle/code/01-personal/coon/src/test/java/app/coon/feature/settings/ui/SettingsStateHolderTest.kt) |

### 2.1 Contract và kiến trúc

- [Spec Cài đặt](/Users/lucle/code/01-personal/coon/.scratch/settings/spec.md):9 yêu cầu ngôn ngữ optimistic rồi hội tụ; :12 yêu cầu ADB publish sau readback thật; :10–15 yêu cầu prefs bền và I/O qua executor. Status tại :3 vẫn là `ready-for-human`.
- [Architecture](/Users/lucle/code/01-personal/coon/docs/architecture.md):161–168 quy định state/listener/lifecycle, đọc lại khi foreground và bỏ kết quả hết hiệu lực; :175–176 chỉ thêm executor/Handler khi cần; :184–187 phân biệt JVM test và hồi quy HU.
- [ADR-0020](/Users/lucle/code/01-personal/coon/docs/adr/0020-native-framework-runtime.md):13–18 giữ framework Views, holder thuần, manual DI, không coroutines/Flow; trách nhiệm cancellation/late-result thuộc code và test của Coon.
- [ADR-0005](/Users/lucle/code/01-personal/coon/docs/adr/0005-clean-lite-layering.md):3–5 cho phép gọi repository trực tiếp, cấm UseCase pass-through. [ADR-0008](/Users/lucle/code/01-personal/coon/docs/adr/0008-foreground-only.md):3–5 không tạo lý do để kéo Cài đặt sang nền.

### 2.2 Nguồn thật quyết định thứ tự nào có thể xảy ra

- R:114–120 dùng mặc định **một** `newSingleThreadExecutor` và Handler main. Ngôn ngữ (R:144–152), ADB Wi-Fi (R:182–189), ADB USB (R:194–201), load (R:168–177), unlock (R:230–234) đều làm việc trên worker rồi post callback về main. Không cần worker song song để gây ba lỗi.
- [AndroidAdbDataSource](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/datasource/system/AndroidAdbDataSource.kt):9–19 ghi property rồi đọc lại ngay trong cùng công việc; Wi-Fi dùng `persist.adb.tcp.port` và restart `adbd`, USB dùng `persist.sys.adb_enabled` (:23–28). Đây là hai trường state độc lập; không phải cùng một “latest request”.
- [AndroidSystemPropertiesDataSource](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/datasource/system/AndroidSystemPropertiesDataSource.kt):15–30 bọc hidden API, log lỗi ghi; holder vẫn cần nhận actual trả về, kể cả khi khác yêu cầu.
- [AndroidLocaleDataSource](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/datasource/system/AndroidLocaleDataSource.kt):9–19 gọi `LocalePicker.updateLocales`, trả thành công/thất bại. R:149–151 trả `tag` khi lời gọi thành công, chỉ đọc `currentTag()` khi thất bại. Không nên mô tả nhánh thành công là poll/readback bất đồng bộ xác nhận locale đã áp dụng hoàn toàn.
- [CoonSettingsLocalDataSource](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/datasource/local/CoonSettingsLocalDataSource.kt):11–41 đọc prefs và ghi bằng `apply()`. Nhưng **repository setter trả đồng bộ chỉ là giá trị/cache UI**: auto-start enqueue ghi rồi trả `enabled` (R:162–165); Wi-Fi sau boot tương tự (R:92–95); mapping sửa cache rồi enqueue ghi (R:204–220). Không có readback callback của các setter này và không được gọi chúng là synchronous disk writes.
- Load chụp `autoStart`, `wifiBoot`, `slots` trên worker **trước** khi post callback (R:170–176), đồng thời ghi `steeringSlotsCache` (R:175). Unlock thật quét package/dex và có cache riêng tại [AndroidSteeringUnlockDataSource](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/data/datasource/system/AndroidSteeringUnlockDataSource.kt):14–42; nó không dùng chung `operationToken` với các setter.

## 3. Ba nguyên nhân gốc

### 3.1 Một token ghép ba thao tác độc lập — production-reachable, không cần đảo callback

H:34 giữ `operationToken`; H:59,80,88 cùng tăng biến này. Callback ở H:62,82,90 chỉ nhận token mới nhất toàn cục.

Lịch hợp lệ với repository thật:

```text
main:   setAdbWifi(true) -> token 1, enqueue W
main:   setAdbUsb(true)  -> token 2, enqueue U
worker: W ghi/đọc Wi-Fi=true -> post callback W
worker: U ghi/đọc USB=true   -> post callback U
main:   callback W: 1 != 2 -> bỏ
main:   callback U: 2 == 2 -> UI USB=true
```

Kết quả: Wi-Fi thật có thể đã bật nhưng `state.adbWifi` còn false. Nếu main xử lý callback W trước cú chạm U thì không lỗi; lỗi cần hai yêu cầu được gửi trước khi W được giao, không cần callback U vượt W. Hai hàng điều khiển riêng cùng tồn tại ở [SettingsScreen](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/ui/SettingsScreen.kt):241–255, không có guard chặn thao tác thứ hai trong holder.

Ngôn ngữ cũng bị ADB vô hiệu hóa: `setLanguage` publish optimistic trước (H:60), nếu thao tác locale thất bại nhưng người dùng gửi ADB trước callback locale thì actual cũ bị bỏ, ngôn ngữ optimistic có thể không hội tụ cho đến refresh. Refresh về sau có thể tự sửa hiển thị; điều đó không làm guard hiện tại đúng.

### 3.2 `isActive` không cô lập stop/start — thiếu generation, nhưng cần diễn đạt đúng lịch production

C:29–45 tăng `generation` cả start lẫn stop; C:72 đã có `isCurrent(token)`. H:38–40 nhận token nhưng không dùng. H:114–119 chỉ detach/clear event queue; không thay `operationToken` khi stop. Vì vậy callback thao tác vòng trước vẫn qua H:62/82/90 sau restart nếu chưa có setter khác tăng token.

Đây là đường thật: S:20 giữ một holder; S:50–59 start/stop cùng holder. A:208–251 stop khi đổi Rail nhưng giữ session và start lại lúc quay về; A:75–98 làm tương tự khi foreground trở lại. Destroy ở A:100–106 mới hủy session; không phải mọi stop đều destroy. R không hủy callback setter khi holder stop.

**Phân biệt hai điều:**

- Có thể xảy ra: main đang xử lý navigation/foreground, worker chụp actual và post callback cũ trong lúc main chưa rảnh; holder stop/start, `load()` đọc property/locale mới đồng bộ ở H:123–135; sau đó main nhận callback cũ và chấp nhận nó. Nếu nguồn đã đổi ngoài Coon giữa hai lần đọc, callback có thể ghi đè giá trị mới vừa đọc. Hoặc callback chỉ là cùng giá trị, invariant vẫn thiếu nhưng UI không đổi.
- Không được suy diễn: callback worker mới hoàn tất và được giao rồi callback worker cũ mới được giao theo thứ tự đảo tùy ý. Các công việc chuẩn chạy nối tiếp và post ngay; fake tự giữ/đảo callback có thể tạo thứ tự mà đường mặc định không tạo. “Callback cũ đến sau snapshot mới” vẫn có thể đúng nếu snapshot mới là **đọc đồng bộ lúc restart**, không nhất thiết là callback async mới.

`loadToken` và `steeringReadToken` thường tăng ngay trong start mới (H:136,148), nên chúng đã loại kết quả load/unlock vòng trước trong đường không reentrant. Không nên báo rằng mọi callback load/unlock cũ luôn được nhận sau restart; thiếu generation là lỗ hổng chung, nhưng ví dụ trực tiếp mạnh nhất là callback setter dùng `operationToken`.

### 3.3 Load đã chụp trước ghi đồng bộ ở holder vẫn rollback state — production-reachable

H:136–146 chỉ so `loadToken`; setter auto-start/Wi-Fi sau boot (H:68–75) và chọn/reset mapping (H:94–107) không vô hiệu hóa trường tương ứng trong load đang chờ.

Lịch không vi phạm FIFO:

```text
main:   refresh/start -> enqueue load L
worker: L đọc autoStart=true, wifiBoot=false, slots cũ
main:   đang xử lý click -> setAutoStart(false), UI=false, enqueue ghi
worker: L post snapshot cũ (có thể post ngay trước hoặc trong click)
worker: ghi autoStart=false
main:   callback L vẫn có loadToken hiện hành -> UI=true
```

Cửa sổ cần thiết là worker đã đọc snapshot cũ nhưng callback chưa chạy khi main xử lý thao tác. Callback không thể ngắt ngang call stack click đang chạy; FIFO worker chỉ đảm bảo đọc L trước ghi, **không** đảm bảo callback L được main xử lý trước click. Tương tự với Wi-Fi sau boot; mapping có thể bị rollback khi đang unlocked. Sau cùng prefs có thể đã đúng nhưng UI sai cho đến load tiếp theo. Snapshot gộp ba trường cũng có thể chứa một trường cũ và những trường khác hợp lệ; không nên bỏ mọi trường vô điều kiện chỉ vì một lựa chọn đổi.

Lưu ý phụ về mapping: R:175 còn cập nhật cache trên worker, trong khi R:211–219 sửa cache ngay khi setter chạy. Nghiên cứu này không tuyên bố đã tái hiện riêng mọi race cache đó hoặc gộp sửa repository vào c2; guard holder chỉ giải quyết publish snapshot cũ, không phải một bảo đảm tổng quát cho mọi truy cập cache đa luồng.

## 4. Reentrancy: có ở interface, chưa xác nhận là luồng UI sản phẩm

`observeState` gọi listener đồng bộ ngay khi đăng ký (C:21–25); `publish` cũng gọi listener ngay trong cùng stack (C:74–81). Vì vậy holder thực sự cho phép reentrancy, không phải giả thuyết về thread song song:

- H:60 publish ngôn ngữ optimistic rồi mới gọi repository ở :61. Listener có thể stop/destroy hoặc gọi setter ngôn ngữ mới trong publish; lệnh cũ vẫn tiếp tục enqueue sau khi listener trả về. Chỉ guard callback không ngăn side effect cũ được gửi sai thứ tự.
- `load()` publish ở H:129–135 **trước** khi tăng `loadToken`/`steeringReadToken` và đăng ký các callback ở :136–153. Listener có thể gọi refresh hoặc stop/start: frame load cũ tiếp tục sau frame mới, lấy token lớn hơn và làm request mới bị coi là cũ.
- C:77–80 ngừng giao listener còn lại khi generation đổi, nhưng không hủy phần còn lại của hàm `setLanguage`/`load` ở subclass.

Tuy nhiên caller production hiện tại nối state listener với `screen::render` (S:51); render tại [SettingsScreen](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/ui/SettingsScreen.kt):277–297 chỉ cập nhật View. `SettingsSwitch.setValue` tại [SettingsComponents](/Users/lucle/code/01-personal/coon/src/main/java/app/coon/feature/settings/ui/SettingsComponents.kt):79–83 không gọi callback thay đổi. Chưa tìm được đường render hiện tại tự stop/start/refresh hoặc gọi setter. Vì vậy **đánh dấu reentrancy là contract-level regression cần pin**, không quảng cáo như thao tác HU đã tái hiện. Không cần dựa vào reentrancy để chứng minh ba lỗi chính.

## 5. Khoảng trống của test hiện có

- T:188–212 chỉ kiểm từng ADB riêng sau flush, không có hai thao tác độc lập cùng chờ callback.
- T:227–249 kiểm optimistic/fallback locale riêng; T:253–265 flush callback **khi đang stop**, rồi mới start. Test này không kiểm callback cũ được giao **sau** start mới.
- T:164–184 ghi auto-start/Wi-Fi sau khi đã flush load; T:299–315 reload mapping sau ghi. Không có snapshot chụp trước ghi nhưng giao sau ghi.
- Fake tại T:72–74 tạo `SettingsSnapshot(...)` **khi flush**, đọc field lúc callback chạy; repository thật chụp giá trị trước khi post. Vì thế chỉ trì hoãn `flush()` của fake sẵn có không đủ để tái hiện load stale đúng ngữ nghĩa production. Fake callback locale cũng đọc `this.tag` lúc flush (T:54–59); ADB fake mới đổi actual lúc callback (T:82–99), khác thời điểm write/readback thật.
- Trong cây test đã đối chiếu, nhóm data Cài đặt có `WifiBootEnablerTest`; không có test `SettingsSession` hoặc repository scheduling để pin chuỗi worker/main nêu trên. Các test xanh riêng lẻ không bác bỏ bug.

## 6. Đề xuất sửa nhỏ nhất theo c2 — chưa triển khai

Giữ nguyên seam `SettingsRepository`, `WifiBootSettings`, public methods của holder và wiring shell. Locality của validity đặt trong `SettingsStateHolder`, tận dụng `StateHolderCore`, không thêm coordinator/scheduler/UseCase hay thư viện async mới.

1. **Lifecycle:** truyền token start từ `register(token)` vào load; refresh và các setter chụp generation hiện tại. Mọi callback cần `isCurrent(capturedGeneration)` trước publish, không chỉ `isActive`.
2. **Thao tác độc lập:** thay token dùng chung bằng request revision riêng cho language, adbWifi, adbUsb. Callback hợp lệ khi đúng generation **và** đúng revision của chính trường đó. Hai yêu cầu cùng trường giữ latest-wins; khác trường không triệt tiêu nhau. Không tăng mọi token khi chỉ một setting đổi.
3. **Load đối chiếu mutation:** giữ latest-load token, bổ sung revision riêng cho autoStart, wifiBoot, steeringSlots; chụp revision lúc khởi tạo load. Setter tăng revision trường trước khi write/publish; chọn/reset mapping cùng tăng steeringSlots revision. Khi callback về, chỉ merge trường chưa có mutation mới; trường đã đổi giữ state hiện tại. Như vậy vẫn khởi tạo được các trường chưa bị người dùng chạm, không phải bỏ cả snapshot hoặc reload liên tiếp để vá.
4. **Thứ tự để chịu reentrancy:** cấp/capture token và revision trước lần publish đầu; sau publish optimistic hoặc snapshot đồng bộ phải kiểm lại generation/request trước khi enqueue công việc tiếp theo. Một frame load bị refresh mới thay thế không được tiếp tục phát request hoặc tăng token sau frame mới. Callback gọi đồng bộ từ fake cũng phải an toàn; không bắt interface đổi thành async-only.
5. **Đọc đồng bộ khi refresh:** H:123–135 hiện đọc locale/ADB trực tiếp. Vẫn giữ trách nhiệm đọc lại khi foreground; không để việc thêm generation vô tình loại readback của thao tác hiện hành hoặc tạo một latest-wins chung giữa refresh và ba setter. Pin rõ chính sách hội tụ locale đang pending bằng test, không nhân tiện viết lại integration locale.

Chỉ tách token mà bỏ generation sẽ còn nhận callback vòng cũ; chỉ thêm generation sẽ còn mất kết quả giữa hai ADB trong cùng vòng; chỉ tăng `loadToken` mỗi setter sẽ tránh rollback nhưng có thể bỏ khởi tạo các trường không đổi. Ba invariant cần giải quyết cùng nhau bằng state nhỏ, không bằng tầng runtime mới.

### Bộ hồi quy cần thêm khi được phép sửa

- ADB Wi-Fi rồi USB và thứ tự ngược lại, giao callback FIFO; cả hai actual phải hiện. Locale thất bại xen ADB phải hội tụ, không bị ADB nuốt fallback.
- Hai yêu cầu cùng trường: kết quả cũ không thắng mới; có thể đảo callback trong fake để pin contract, nhưng ghi rõ đó không phải bằng chứng production đảo worker FIFO.
- Giữ callback setter qua stop/start; restart đọc nguồn mới đồng bộ, callback cũ không được đổi state. Destroy không được nhận kết quả hoặc gửi thêm side effect.
- Fake tách **worker read/capture** khỏi **main delivery**: chụp load, ghi auto-start/Wi-Fi/mapping/reset, rồi giao load cũ; chỉ trường chưa mutate được merge. Kiểm cả refresh thông thường và start → onResume refresh (A:81–87).
- Listener tái nhập stop/destroy, refresh hoặc cùng setter trong publish; không enqueue frame cũ sau frame mới. Test cả callback inline để không gắn correctness vào giả định fake luôn trì hoãn.
- Sau sửa chạy test mục tiêu và `./gradlew check`; hồi quy Cài đặt/đổi Rail/rời và trở lại Coon trên HU thật là bước riêng còn chờ. Tài liệu này không xác nhận gate đó đã đạt.

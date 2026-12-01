# Kiến trúc Coon

Tài liệu chuẩn code duy nhất của repo: code mới đặt ở đâu, một feature chia thành những file nào, quy tắc nào phải giữ. Viết bằng tiếng Việt; tên file và mã định danh trong code dùng tiếng Anh.

> **Trạng thái triển khai:** source đã cutover sang runtime framework native theo [ADR-0020](adr/0020-native-framework-runtime.md). Nghiệm thu visual, lifecycle và hiệu năng trên HU thật vẫn là điều kiện phát hành, không được suy ra từ build/emulator. ADR-0020 thay ADR-0002/0004 và phần runtime tương ứng của ADR-0006/0007/0009/0011. Đọc [spec migration](../.scratch/native-framework-migration/spec.md) và [báo cáo triển khai](../.scratch/native-framework-migration/implementation-report.md) để kiểm tra bằng chứng và các gate còn chờ; mục 8 định nghĩa điều kiện nghiệm thu.

Thứ tự ưu tiên khi các tài liệu mô tả khác nhau:

1. `docs/adr/` — lý do đằng sau các quyết định lớn; đọc cùng phạm vi thay thế nêu trên.
2. Tài liệu này — quy tắc cho source framework native hiện tại.
3. Skill `android-kotlin` (`.agents/skills/android-kotlin/SKILL.md`) — skill chung của Android; chỉ có giá trị tại chỗ tài liệu này im lặng. Khác biệt với skill chung là cố ý (ADR-0005).

Tài liệu tham chiếu nền tảng: `docs/IHU689G.md` (thông số HU). Khi làm UI, đọc skill `coon-ui-design` (`.agents/skills/coon-ui-design/SKILL.md`) cho màn hình, token, day/night; đổi renderer không phải lý do đổi thiết kế. Với migration, UI và hành vi đang triển khai được chụp/đặc tả trước khi tháo stack cũ là chuẩn hồi quy, không phải cơ hội thiết kế lại.

## 1. Workflow khi thêm code mới

1. Tạo package `app.coon.feature.<tên>` cho feature mới.
2. Chọn building blocks feature thật sự cần (mục 5). Bắt đầu từ bộ nhỏ nhất; thêm block chỉ khi có lý do thật (logic dùng chung, nguồn dữ liệu thứ hai).
3. Viết từng file theo đúng quy ước của block đó (mục 5), giữ runtime framework native thống nhất.
4. Hoàn tất khi `./gradlew check` xanh và các gate liên quan ở mục 8 đạt.

## 2. Nền tảng

| Quyết định | Giá trị | Ghi chú |
|---|---|---|
| Thiết bị target | chỉ IHU689G | Android 9, API 28 — chi tiết ở `docs/IHU689G.md` |
| SDK | `minSdk = targetSdk = 28` | ADR-0001 |
| compileSdk | bản stable mới nhất | version pin trong `gradle/libs.versions.toml`; migration không tạo pin riêng |
| ABI | chỉ `arm64-v8a` | ADR-0001 |
| Version guard | không có | code viết cho đúng một cấu hình này, không nhánh theo API level |

Bốn hệ quả nền tảng mọi quyết định phải tôn trọng (quy tắc cụ thể ở mục 7):

- **JIT off, dex2oat speed-profile** → cold start nhạy với số lượng code chạy lúc khởi động.
- **Dalvik heap growth limit 384MB** → kỷ luật bộ nhớ chặt hơn app điện thoại.
- **Xe tắt nguồn = process death thường xuyên** → ít state nền càng tốt (ADR-0008).
- **Sideload, không qua store** → APK nhỏ là tính năng, không phải chi tiết.

## 3. Stack đích

| Vùng | Công nghệ |
|---|---|
| UI | `android.app.Activity` + XML Views; custom `View` khi cần giữ đúng UI, token theo skill `coon-ui-design` |
| Điều hướng | Route và điều phối shell bằng Kotlin thuần; giữ hợp đồng `coon://` (ADR-0011) |
| DI | Constructor injection thủ công; `AppContainer` sở hữu dependency, tạo bằng `lazy` theo nhu cầu |
| State | `StateHolder` thuần Kotlin, `UiState` immutable, listener và hàng đợi one-shot event |
| Bất đồng bộ | Chạy đồng bộ khi nhẹ; executor cho việc chặn/tốn thời gian, `Handler` để giao kết quả về main thread chỉ khi thực sự cần |
| Lưu trữ | Chưa thêm storage; app settings tương lai dùng framework API sau datasource khi có yêu cầu thật |
| Network | Hub dùng HTTPS `HttpURLConnection` trên executor, tải trực tiếp khi foreground, không resume (ADR-0024) |
| Ảnh | Resource/framework API; chỉ thêm cơ chế tải/decode khi có nhu cầu thực, quản lý vòng đời và bộ nhớ tường minh |
| Test | JUnit4, JVM thuần với fake thủ công; hồi quy trên HU |

Runtime đích **không có AndroidX, cả dependency trực tiếp lẫn bắc cầu**. Không dùng Compose, Material3, Navigation, Hilt, Coil, DataStore, Room hay coroutines/Flow runtime. Build/test tooling không được kéo AndroidX vào APK release; kiểm tra dependency graph runtime và artifact thực, không chỉ danh sách khai báo trực tiếp.

Dependency mới chỉ thêm khi có lý do rõ (mỗi thư viện ảnh hưởng APK và cold start); khai trong `gradle/libs.versions.toml`, không hardcode version trong `build.gradle.kts`. Lab chỉ là tham khảo kỹ thuật; migration không thêm feature sản phẩm, package tích hợp, permission hay đặc quyền hệ thống. Sau migration, [ADR-0021](adr/0021-platform-system-uid.md) cho phép riêng shared UID hệ thống và `NETWORK_SETTINGS`, APK cài đặt phải ký platform bằng `scripts/sign.sh`.

## 4. Cấu trúc repo

Một module `:app`, package-by-feature (ADR-0003); cây dưới đây là vị trí/trách nhiệm đích, không yêu cầu tạo sẵn mọi file:

```
src/main/java/app/coon/
├── CoonApplication.kt            — khởi tạo tối thiểu, sở hữu AppContainer
├── MainActivity.kt               — android.app.Activity duy nhất, lifecycle shell
├── app/                          — AppContainer, route host, CoonStage, CoonRail
├── core/
│   ├── designsystem/             — theme day/night, token, component dùng chung
│   ├── ui/                       — View/helper dùng chung, không mang theme (StateHolderCore, EventQueue)
│   ├── data/                     — AppError, seam dữ liệu dùng chung (SessionRuntime)
│   ├── connectivity/             — trạng thái kết nối dùng chung Home + status bar
│   ├── weather/                  — model thời tiết dùng chung Home + status bar
│   ├── download/                 — seam tải file (chưa chốt impl — mục 10)
│   └── vehicle/                  — một kết nối CarService + worker dùng chung (ADR-0026)
└── feature/
    ├── home/                     — Home và điều khiển hiện có
    ├── apps/                     — quản lý ứng dụng trên HU
    ├── hub/                      — tải app từ remote về cài lên xe
    ├── settings/                 — cài đặt Coon
    ├── wifipanel/                — mở panel WiFi gốc
    └── vehicleinfo/              — thông tin xe
```

Quy tắc cấu trúc:

- `core/` chỉ chứa thứ được **≥2 feature** dùng; một thứ mới cho 1 feature sống trong feature đó.
- Feature không import feature khác; cần mở màn hình của feature khác thì đi qua route/deep link.
- XML ở `src/main/res/layout/`; strings tiếng Việt là default locale trong `values/strings.xml`; mọi chuỗi hiển thị qua resource, không hardcode trong View.
- Icon là VectorDrawable, không dùng PNG hay bitmap cho icon.
- Permission chỉ khai khi feature tương ứng cần thật (QUERY_ALL_PACKAGES cho `apps`, REQUEST_INSTALL_PACKAGES + INTERNET cho `hub`); migration giữ nguyên phạm vi tích hợp/quyền hiện có.

## 5. Building blocks

Một feature là **tổ hợp** của các block dưới đây — không có khuôn loại feature (ADR-0007). Giữ clean-lite (ADR-0005): một integration mỏng như mở panel WiFi có thể chỉ gồm Screen + StateHolder + system datasource.

### Screen — `ui/XScreen.kt`

- View/controller màn hình dựng từ XML hoặc custom View; nhận state và callback, render tường minh, không truy cập container/datasource.
- Shell tạo StateHolder và nối listener/lifecycle; Screen không tự tìm dependency toàn cục.
- Helper private cùng file; View/helper cần dùng chung cho ≥2 feature mới đẩy xuống `core/ui`.
- View có màu theo token tự đăng ký repaint qua `core/designsystem` `ThemeSource` (`observeTheme` khi attach/detach); `MainActivity` chỉ gọi `ThemeSource.bump(...)` trong `onConfigurationChanged`. Không forward `refreshTheme` tay cho view con — bỏ một mắt repaint là lỗi compile, không phải vỡ lặng lẽ trên HU.
- Bám skill `coon-ui-design`: target ≥72dp, chữ ≥20sp, day/night bắt buộc, landscape duy nhất. Giữ chính xác bố cục, typography, icon, màu, phản hồi chạm, animation và hành vi hiện có đã capture.

### StateHolder — `ui/XStateHolder.kt`

- Class Kotlin thuần, constructor nhận dependency và callback/seam cần thiết; không kế thừa AndroidX ViewModel, không tham chiếu Android (`Context`, `View`, `Handler`...).
- Expose snapshot `XUiState` immutable, đăng ký/hủy listener và hàng đợi `XEvent` one-shot theo mục 6.
- `XUiState` và `XEvent` định nghĩa cùng file; tách `XUiState.kt` riêng khi file vượt ~200 dòng.
- Gọi repository/use case; chỉ inject seam thực thi khi có công việc bất đồng bộ thật, không dựng scheduler/executor abstraction dự phòng.
- JVM-testable với fake thủ công, kể cả lifecycle, event và kết quả trả muộn.
- Dựng trên `StateHolderCore` + `EventQueue` trong `core/ui/` (dùng chung khi ≥2 feature cần).

### Repository — `data/XRepository.kt`

- Interface + `XRepositoryImpl` cùng file; container nối interface→impl bằng constructor.
- API Kotlin thường trả feature model/kết quả; callback/listener có đăng ký và hủy rõ ràng khi cần quan sát. Không `suspend`/Flow.
- Mapping model nguồn (DTO, PackageManager, property xe) → feature model nằm ở datasource; repository không lộ class của datasource ra UI.
- Chỉ tạo repository khi feature có dữ liệu/hiệu ứng có nguồn; thao tác 1 nhánh mở một panel không cần repository.

### Datasource — `data/datasource/{local,remote,system}/XDataSource.kt`

- Một class = một nguồn: `local` (framework storage/file khi cần), `remote` (network chưa chốt transport), `system` (PackageManager, CarPropertyManager, PackageInstaller, mở panel/app khác).
- Identity system datasource sống theo process (ADR-0025): `observe()` multicast, cleanup chỉ gỡ listener; tài nguyên chủ động được đóng khi rời foreground. Nguồn xe dùng `VehicleSessionOwner` với gate tường minh từ shell; runtime/link mỗi vòng chỉ tạo khi cần, cleanup xong mới mở vòng mới. Đổi Rail không teardown. Sau stop/start, Trạng thái xe phát `--`, selected theme chưa xác nhận và khóa cycle đến GET/callback mới; không replay snapshot cũ như dữ liệu hiện tại.
- Shell multicast là module dùng chung, không copy: nguồn process-lifetime (connectivity, Tile chiếu, thời tiết) bọc `core/data` `ForegroundSource`, release tập trung qua registry `ForegroundSources` (teardown duyệt một vòng, không liệt kê từng source); nguồn xe (Điều hòa, Điều khiển xe, Giao diện, Trạng thái xe) bọc `core/vehicle` `VehicleForegroundSource`. Nhóm điều khiển ghi Car-property đặt business rule trong `VehiclePropertyPolicy` (mapping, bitmask, status gating) trên máy chung `core/vehicle` `VehiclePropertyMachine` (hợp đồng pending/settle/confirm, ADR-0028). Nguồn mới chỉ thêm policy/spec, không dựng lại lifecycle hay settle.
- Integration hệ thống kiểu mở panel WiFi = một system datasource, không cần repository.
- Nguồn khó dựng thật trong test → viết fake cùng chữ ký ở `src/test`.
- Settings do Coon sở hữu trong tương lai dùng framework API sau datasource; không thêm DataStore/Room hay storage dự phòng. Không tạo preference bền vững mới cho paint/theme; mode thiết bị thuộc hệ thống (mục 6).

### UseCase — `domain/XxxUseCase.kt`

- Class nhận dependency qua constructor, cung cấp `operator fun invoke(...): ...`.
- Chỉ tạo khi đạt ít nhất một: orchestrate ≥2 repository/datasource; business rule có nhánh; logic dùng chung ≥2 feature.
- Pass-through (chỉ gọi thẳng một method repository) bị cấm.
- Single responsibility; tên `GetInstalledAppsUseCase` — động từ + đối tượng + `UseCase`.

### Navigation — `navigation/XNavigation.kt`

- Chứa route Kotlin thuần và mapping deep link `coon://<feature>/<tham-số>`; không cần annotation/serialization runtime để định tuyến.
- Shell ở `app/` sở hữu route host, back stack và vòng đời màn hình; feature cung cấp điểm tạo/nối Screen qua constructor/callback.
- Giữ 5 rail destination và thứ tự Home, Apps, Hub, Settings, Vehicle info; giữ start destination Home, selected/pressed state, reselect, lưu/khôi phục state khi đổi rail, Back và external deep link đúng hành vi đang triển khai đã characterization-test.
- Tham số route là primitive/String; model phức tạp truyền bằng ID rồi đọc lại từ repository. Giữ nguyên hợp đồng URI; chỉ thay cơ chế thực thi Navigation Compose.

### DI — `app/AppContainer.kt`

- Container do application sở hữu, dùng constructor injection và `lazy` cho dependency sống theo app; không eager-init toàn bộ feature lúc launch.
- Factory tạo Screen/StateHolder theo vòng đời màn hình; không giữ Activity/View trong singleton. Khai rõ owner của resource và thao tác release.
- Wiring riêng feature chỉ tách khi thật sự cần; không thay Hilt bằng service locator toàn cục hay framework DI khác.

### File tree ví dụ — feature `apps` (tổ hợp minh họa, không phải khuôn cứng)

```
feature/apps/
├── navigation/
│   └── AppsNavigation.kt                 — AppsRoute + deep link + điểm nối shell
├── ui/
│   ├── AppsScreen.kt                     — View/controller màn hình
│   └── AppsStateHolder.kt                — holder + AppsUiState + AppsEvent
└── data/
    ├── AppsRepository.kt                 — interface + AppsRepositoryImpl
    └── datasource/
        └── system/PackageAppsDataSource.kt
```

## 6. State, event và lifecycle

- `XUiState` immutable; dùng `Loading`, `Content(data: ...)`, `Error(reason)` khi feature cần các trạng thái đó. `Content` là data class, cập nhật bằng `copy()`; không thêm loading/error giả chỉ để đủ khuôn.
- StateHolder phát snapshot qua listener. Render và giao event cho UI trên main thread; hủy listener tường minh để không giữ View/Activity cũ.
- One-shot event (navigate, toast, kết thúc thao tác) nằm trong hàng đợi riêng, tiêu thụ một lần theo thứ tự và acknowledge/remove sau khi xử lý. Trong cùng owner còn sống, stop/start không làm mất event chưa xử lý hay phát lại event đã xử lý; event không được lưu bền qua process death.
- `onStart`: nối listener, render snapshot, đăng ký nguồn cần quan sát và đọc lại trạng thái hệ thống/external có thể đổi khi app vắng mặt. Chỉ drain event khi UI đang active.
- `onStop`: hủy đăng ký callback/observer và listener UI, dừng việc không còn cần; không làm việc nền sau khi Coon rời foreground (ADR-0008), trừ ngoại lệ Phím vô lăng theo process đã ghi tại ADR-0026 và job Wi-Fi opt-in có giới hạn theo tín hiệu phiên HU tại ADR-0008. Owner nguồn xe vô hiệu hóa vòng cũ ngay, cho cleanup hoàn tất trên worker trước shutdown; không chặn main thread. Observer trước `onStart` hoặc sau `onStop` không được tự mở tài nguyên.
- `onDestroy`: release resource và holder thuộc owner, hủy pending task/callback có thể hủy. Guard kết quả trả muộn bằng trạng thái active/released hoặc generation/request token; kết quả của màn hình/request đã hết hiệu lực không được cập nhật UI hay phát event.
- State nhập liệu/tab/query thuộc màn hình được giữ/khôi phục bằng state thuần và framework saved instance state khi cần hành vi hiện có; không tạo durable preference cho state tạm.
- Theme theo cấu hình hệ thống ngay từ lần render đầu. Tile Giao diện đọc/đổi Sáng, Tối, Tự động qua system datasource; hệ thống sở hữu persistence và quyết định Tự động (ADR-0019). Đọc lại khi panel gốc thay đổi và khi trở lại foreground; chỉ render mode đã được hệ thống xác nhận. App chỉ chạy trên một IHU689G: lỗi quyền, mode ngoài contract hoặc thao tác hệ thống không có hiệu lực là lỗi integration, tính năng chưa hoàn thành. Không chuyển lỗi này thành Toast, trạng thái unavailable, giá trị mặc định hay nhánh tương thích thiết bị khác; để lỗi phát lộ, giữ xác minh kết quả và sửa integration. Không giả lập theme riêng, tự đọc sensor/lập lịch hay vượt quyền. Guard vòng đời, giải phóng resource và kiểm tra input bên ngoài vẫn cần giữ.
- Khi đổi Giao diện, datasource khóa thao tác ngay trên main trước enqueue worker và phát snapshot gồm mode đã xác nhận cùng trạng thái đang đổi. Tile disabled đến xác nhận, không xếp hàng lần chạm; đổi Rail không mở khóa. Deadline confirmation 3 giây theo đồng hồ monotonic từ lúc SET thực thi xong, poll tối đa mỗi 100 ms trong hạn; kiểm tra hạn trước/sau GET, không nhận thành công muộn. Deadline không ngắt Binder đang chặn; không thêm worker watchdog hoặc giả thành công khi hết hạn.
- **Tách integration theme khỏi migration:** selected mode và effective theme là hai tầng khác nhau. ADR-0019 đã mở lại theo [nghiên cứu Flyme Auto](research/flyme-auto-theme-integration.md): selected mode dùng vendor Car property, palette dùng cấu hình Android. Đây là bản sửa integration riêng sau migration, không dùng `UiModeManager.nightMode` để suy ra lựa chọn AUTO; kiểm chứng bằng `scripts/theme-integration-test.py --serial "$ANDROID_SERIAL"` trên HU.

### Nhịp đọc trạng thái kết nối

`core/connectivity` sở hữu cả gộp yêu cầu đọc và phát snapshot cho Home/Status bar. `refresh()`/broadcast/đóng session chạy trên main; đọc Wi-Fi và Bluetooth chạy trên worker hiện có. Burst trước khi worker bắt đầu chỉ tạo một lượt đọc, không debounce bằng khoảng chờ. Giữ một lượt pending xuyên suốt từ enqueue đến giao kết quả trên main; nếu có tín hiệu sau lúc bắt đầu đọc hoặc trước lúc giao, bỏ publication đó và enqueue một lượt đọc bù. Chuỗi tín hiệu kéo dài có thể cần nhiều lượt, không giới hạn tổng thành hai lượt. Kết quả đọc thành công vẫn làm đầu vào cho lượt sau dù chưa publish, để mỗi radio giữ riêng giá trị gần nhất khi radio đó lỗi. Đóng session vô hiệu hóa lượt đọc pending và kết quả trả muộn; không đọc bù sau close. Caller không tự điều phối generation và không đổi danh sách broadcast hay lifetime ADR-0025.

### Ngoại lệ phục hồi Wi-Fi theo tín hiệu phiên HU

Theo [ADR-0008](adr/0008-foreground-only.md) đã điều chỉnh ngày 2026-11-15, `BOOT_COMPLETED` trên HU không chứng minh Android cold boot: firmware phát lại broadcast sau suspend/resume dù kernel không reset. Trace HU có uptime 147551 giây (>41 giờ), `boot_count=76`, hai broadcast lúc 15:02:02 và 17:00:09; job Coon `1129271118` kết thúc sau 5–7 ms dù `wifi_boot_enabled=true`. Guard cũ “elapsedRealtime ≤ 300.000 ms từ kernel boot” mâu thuẫn với hành vi firmware này. `com.android.car` còn yêu cầu tắt Wi-Fi lúc 15:02:03.090 và 17:00:10.116, khoảng 0,4 giây sau broadcast theo trace; người dùng bật thủ công sau đó.

Contract mới theo ADR-0008: nhận `BOOT_COMPLETED` qua manifest và cặp protected broadcast IPO `ACTION_BOOT_HU` / `ACTION_SHUTDOWN_HU` qua receiver Application theo process. Firmware gửi IPO với `REGISTERED_ONLY`; không thể dùng manifest để đánh thức process chết. Không giữ app sống, không trigger `SCREEN_ON`/Activity/Wi-Fi-state. Ledger phiên ghi atomic/fsync trên worker trước hiệu ứng, giữ identity, completed và số/thời điểm request qua process death; lỗi ghi chặn radio, lỗi schedule có thể thử lại cùng budget khi có tín hiệu hợp lệ tiếp. Authorization request và invalidation dùng chung khóa worker, không thu hồi Binder đã bay. Gộp start trùng trong cửa sổ 5 phút, giữ mốc khi job đã hoàn tất; shutdown hủy và cho phép phiên mới. Start sau hạn cũ được nhận mới để không bị ledger còn active sau missed-shutdown chặn vô hạn. Chưa có epoch nguồn bền vững nên đây là gộp hữu hạn, không khẳng định exactly-once cho mọi phiên vật lý.

Worker/retry vẫn thuộc JobScheduler, delay yêu cầu 2 giây, tối đa 5 request với backoff 2 / 4,5 / 9 / 18 giây và deadline monotonic 5 phút từ tín hiệu đầu. Xác nhận radio enabled ổn định 10 giây qua mẫu 500 ms, không chỉ Boolean request; request cuối có grace tối đa 15 giây nhưng không vượt deadline chung. Opt-out/shutdown/token cũ chặn request tiếp; thay pending phiên cũ nhưng không reset pending cùng phiên. Stop không reschedule, không persisted/periodic/FGS. Sau thành công hoặc hết hạn không phục hồi thêm cho tới tín hiệu phiên mới, không đợi Internet. Tùy chọn tự mở Coon độc lập, không mở thêm ở IPO wake.

Bằng chứng, artifact và giới hạn tại [nghiệm thu Wi-Fi sau boot](wifi-boot-verification.md): PASS 2/2 trước đây chỉ thuộc artifact boot-only cũ. Bản theo phiên mới cần nghiệm thu riêng; process chết không có boot broadcast không được phủ, không đồng nhất JVM tests với vòng nguồn thật.

## 7. Hiệu năng — quy tắc platform

- **Cold start**: application/container làm tối thiểu; không I/O chặn lúc khởi động, không tạo executor/Handler hay khởi tạo feature chưa dùng theo suy đoán. Tối ưu từ phép đo HU và gate mục 8, không thêm baseline-profile/AndroidX runtime làm bước mặc định.
- **Threading**: việc nhẹ chạy trực tiếp; chỉ chuyển việc chặn/tốn thời gian sang executor khi có nhu cầu thật. Giao kết quả về main thread bằng framework `Handler` nếu cần, với ownership/cancel/late-result guard theo mục 6. Riêng nguồn xe, core/gateway/policy và callback nội bộ cùng worker sở hữu link; GET/SET, registration và cleanup chạy đồng bộ tại đó, chỉ snapshot/lỗi UI về main. Owner vô hiệu hóa vòng trên main và release link trong finalizer worker trước shutdown; không dispatch cleanup lồng sau khi runtime đóng. Phím vô lăng dùng cùng contract nhưng runtime theo process riêng (ADR-0026).
- **Bộ nhớ/render**: UiState không mang bitmap hay list lớn hơn màn hình cần; decode/cache ảnh có giới hạn khi thực sự xuất hiện. Tránh allocation trong `onDraw`, giữ đo/layout/invalidate theo phạm vi thay đổi; animation ≤300ms và dừng hẳn.
- **APK**: R8 bật ở release; mỗi dependency thêm phải trả lời đáng bao nhiêu MB và bao nhiêu ms cold start, đồng thời thỏa runtime boundary ở mục 3.

## 8. Chất lượng, migration và release gate

### Gate thường xuyên

- `./gradlew check` = `ktlintCheck` + `detekt` + `lint` + `test`; phải xanh trước mọi commit (ADR-0010). Gate build này không thay thế gate hồi quy/hiệu năng dưới đây.
- Unit test bắt buộc cho StateHolder (`uiState`, listener, event queue, lifecycle/late result), mapping và business rule; chạy JVM thuần với fake datasource, không cần AndroidX runtime.
- Fake thủ công > mock framework; mock framework chỉ khi cần verify tương tác cụ thể.
- UI/hành vi hệ thống phải hồi quy trên HU thật. Chọn harness không đưa AndroidX runtime vào APK; `connectedAndroidTest` nếu dùng cần HU qua adb.

### Migration một lần, không phát hành mixed stack

1. **Trước khi tháo stack cũ:** capture UI và hành vi source đang triển khai, cả day/night, rail/routes/Back/deep link, lifecycle, tương tác và lỗi hệ thống. Viết **và chạy** characterization tests trên stack cũ; lưu kết quả cùng ảnh/video/kịch bản làm chuẩn so sánh. Không lấy ý định thiết kế hay prototype thay cho baseline hiện tại.
2. Lưu APK release hiện tại và dữ liệu cold-start baseline có thể lặp lại. Sau đó mới thay runtime trong một đợt triển khai riêng, giữ feature packaging/clean-lite, foreground-only, shell, theme ownership và mọi hành vi đã capture. Không bổ sung feature lab, package tích hợp hoặc đặc quyền hệ thống.
3. Chạy lại characterization tests trên stack đích, `./gradlew check`, kiểm tra runtime dependency graph/artifact không còn AndroidX trực tiếp/bắc cầu và các runtime bị loại ở mục 3. Bản phát hành phải chuyển trọn stack; không ship bridge/mixed Compose–Views hay runtime cũ còn sót.
4. Chỉ phát hành khi đối chiếu HU và gate hiệu năng dưới đây đều đạt. Không đổi UI, bỏ dữ liệu, che lỗi, bỏ kiểm tra quyền hay giảm tính đúng đắn để lấy số đo đẹp.

### Gate hiệu năng trên IHU689G

- Dùng release build, so sánh với **APK release hiện tại đã lưu**, cùng điều kiện HU và phương pháp cold launch. Ghi cách reset process, điều kiện máy, raw samples và tiêu chí bắt đầu/kết thúc phép đo để lặp lại được.
- Hai bản giữ cùng package `app.coon`, không cài song song hay đổi package để đo. Theo [protocol trong spec](../.scratch/native-framework-migration/spec.md), update A/B xen kẽ bằng chữ ký tương thích, giữ dữ liệu và cùng chính sách cài/compilation; ghi overhead cài riêng, tách lần mở đầu sau cài khỏi mẫu lặp. Chạy **ít nhất 10 cold launches hợp lệ mỗi bản**; báo median của từng bản và chênh lệch. Median cold start của bản đích phải **≤350ms**.
- Mốc first display phải là frame nội dung có ý nghĩa của màn hình thật, đúng theme/bố cục, không phải cửa sổ trống, splash/placeholder giả để dừng đồng hồ sớm.
- Kiểm chứng frame usability riêng: nội dung hiển thị đúng, chạm/rail/điều khiển phản hồi và không bị công việc hoãn chặn sau frame đầu; xem hồi quy frame/jank trên HU. Số đo first display không chứng minh UI đã dùng được.

## 9. Quy ước đặt tên

| Thứ | Quy ước | Ví dụ |
|---|---|---|
| Package feature | `feature.<tên-ngắn>`, lowercase | `feature.appmanager`, `feature.hub` |
| Màn hình | `<Feature>Screen.kt` | `AppsScreen.kt` |
| StateHolder | `<Feature>StateHolder.kt` | `AppsStateHolder.kt` |
| UiState / Event | `<Feature>UiState`, `<Feature>Event` | `AppsUiState`, `AppsEvent` |
| Repository | `<Miền>Repository` (interface + Impl cùng file) | `InstalledAppsRepository` |
| Datasource | `<Nguồn>DataSource` | `PackageAppsDataSource` |
| UseCase | `<Động từ><Đối tượng>UseCase` | `GetInstalledAppsUseCase` |
| Route | `<Feature>Route` | `AppsRoute` |
| Navigation | `<Feature>Navigation.kt` | `AppsNavigation.kt` |
| Container | `AppContainer` | `app/AppContainer.kt` |

## 10. Quyết định mở

Các seam là ranh giới trách nhiệm; không tạo implementation dự phòng. Chốt lúc làm feature, bằng ADR đánh số tiếp; migration runtime framework native không tự chốt network/transport.

| Chủ đề | Seam | Quyết khi nào |
|---|---|---|
| Nguồn registry + transport của Hub | `feature.hub/data/` | đã chốt ADR-0024: catalog HTTPS theo prototype, framework transport, không thêm thư viện |
| Cơ chế tải file | `feature.hub/data/` | đã chốt ADR-0024: tải in-app foreground, huỷ và xoá file tạm, không resume; chưa đưa xuống core khi chỉ Hub dùng |
| Nguồn `android.car.jar` (pull từ `/system/framework/`) | `core/vehicle/` — seam đã chốt ADR-0026 | Vehicle info chỉ thêm spec vào `observe` |
| Property ID ECARX cho thông tin xe | `core/vehicle/` (spec mới trong `observe`) | khảo sát qua adb lúc làm feature |
| Integration selected mode trên Flyme Auto, tách khỏi effective palette (mục 6) | `core/designsystem/` + `feature/home/data/datasource/system/` | ADR-0019 mở lại: vendor Car property cho selected, cấu hình Android cho palette; hồi quy HU riêng ngoài migration |
| Yêu cầu UX tải | Hub | đã chốt ADR-0024 và `.scratch/hub-catalog/production-spec.md`: progress thật, không lưu dấu hay chạy bù hook sau process death |

## 11. ADR

Các ADR cũ giữ lịch sử quyết định; trạng thái source và gate nghiệm thu được phân biệt ở đầu tài liệu.

| ADR | Quyết định |
|---|---|
| 0001 | Pin build vào IHU689G (minSdk=targetSdk=28, arm64-v8a) |
| 0002 | Compose-only trước migration; đã được ADR-0020 thay thế |
| 0003 | Một module `:app`, package-by-feature |
| 0004 | Hilt trước migration; đã được ADR-0020 thay thế |
| 0005 | Clean-lite: domain layer là tùy chọn |
| 0006 | State/event pragmatic; ADR-0020 thay phần ViewModel/Flow/Channel |
| 0007 | Feature = tổ hợp building block; ADR-0020 cập nhật block runtime |
| 0008 | Coon chỉ làm việc khi foreground; Wi-Fi opt-in hữu hạn theo boot/IPO wake, xác nhận ổn định và gộp phiên 5 phút; IPO registered-only, nghiệm thu bản mới pending |
| 0009 | Storage trước migration; ADR-0020 thay lựa chọn DataStore/Room, giữ storage theo nhu cầu thật |
| 0010 | Gate chất lượng là `./gradlew check` |
| 0011 | Giữ deep link scheme `coon://`; ADR-0020 thay phần thực thi navigation |
| 0012 | Font Lexend; số glance-critical dùng Roboto Mono |
| 0013 | Thiết kế không cho nắng trực tiếp, weight hạ một bậc |
| 0014 | Nền dark midnight blue-tint, cấm Tailwind JIT |
| 0015 | Home control-first, ẩn status bar trên Home |
| 0016 | Accent Flyme Azure h207 |
| 0017 | Side rail trái icon-only |
| 0018 | Home bento 3 cột, ambient status thay status strip |
| 0019 | Theme theo thiết bị, không mặc định hay lưu riêng trong app |
| [0020](adr/0020-native-framework-runtime.md) | Accepted: runtime framework native Activity + Views, manual DI, runtime boundary và migration/release gate; source đã cutover, nghiệm thu HU còn chờ |
| [0021](adr/0021-platform-system-uid.md) | Shared UID hệ thống và `NETWORK_SETTINGS`, APK ký platform; chuyển UID cần cài lại có xác nhận |
| [0022](adr/0022-runtime-permissions-pregranted.md) | Mọi quyền là quyền cấp sẵn của system app; cấm xin quyền runtime, spec tại `.scratch/system-permissions/spec.md` |

| [0024](adr/0024-hub-foreground-package-operations.md) | Hub tải trực tiếp foreground, không resume/lưu dấu; Gỡ cập nhật về firmware hiện tại. Phần "bản vá chỉ cài khi bản gốc tương thích" đã được ADR-0029 thay thế |
| [0025](adr/0025-process-lifetime-datasource-sessions.md) | Identity datasource theo process, tài nguyên theo foreground; Rail attach/detach, stop/start xác minh lại dữ liệu xe và selected theme |
| [0026](adr/0026-core-vehicle-shared-car-link.md) | `core/vehicle`: owner vòng foreground cho một link/worker dùng chung, reconnect/timeout thống nhất; Phím vô lăng là ngoại lệ process riêng |
| [0029](adr/0029-hub-relaxed-factory-compat.md) | Hub cho phép cập nhật app hệ thống trên mọi baseline firmware; catalogue schema v2 `factories` là metadata/backup, không chặn cài |

Thuật ngữ dùng thống nhất trong repo: xem `GLOSSARY.md` ở gốc.

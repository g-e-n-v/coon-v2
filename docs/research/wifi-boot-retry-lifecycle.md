# Vòng đời retry Wi-Fi sau boot trên Android 9

- **Ngày nghiên cứu:** 2026-11-14.
- **Phạm vi:** API 28, opt-in Wi-Fi sau `BOOT_COMPLETED`, tối đa 5 lần tại khoảng 0 / 2 / 6,5 / 15,5 / 33,5 giây; cửa sổ boot 300 giây theo code hiện tại. Không AndroidX/WorkManager, không sửa Kotlin.
- **Cách lấy nguồn:** ưu tiên Context7 trước: runtime báo server `context7` connected nhưng phiên subagent không được cấp hai callable resolve/query; thử resource discovery trả `No resources found`. Không nhận là đã query Context7 thành công. Đường agentic fetch cũng lỗi quota, không dùng kết quả suy đoán. Fallback đọc trực tiếp **nguồn sơ cấp AOSP tag `android-9.0.0_r1`**: bắt đầu URL manifest đã có trong repo, đi theo breadcrumb và link thư mục tới từng file bên dưới; không đoán URL, không dùng blog/search thứ cấp.
- **Giới hạn:** kiểm chứng contract/source AOSP và working tree, không kiểm chứng firmware Flyme/HU, không chạy thử boot, stop job, suspend hoặc cắt nguồn. “Reliable” ở đây là có owner lifecycle và xử lý stop tường minh, không phải bảo đảm Wi-Fi/Internet sẽ bật thành công trước thời điểm tuyệt đối.

## 1. Đề xuất

**Dùng một framework `JobService` one-shot, không persisted, được `BootCompleteReceiver` schedule nhanh; giữ toàn bộ retry ngắn trong một lần thực thi job.** Đây là lựa chọn nhỏ nhất *có ownership và đường stop tường minh*, không phụ thuộc Coon tự mở Activity hay đặc quyền service chưa xác minh của firmware. Giữ thuật toán Kotlin thuần hiện có nhưng bổ sung cancellation/generation và kiểm tra hạn ở từng lượt; không tạo bốn job tương ứng bốn delay. `JobScheduler` giữ wakelock khi job thực thi; không cần foreground notification hoặc tự giữ wakelock chỉ để chạy chuỗi này. [S3][S4]

[ADR-0008] đã được cập nhật ngoại lệ Wi-Fi boot opt-in hữu hạn: một ladder trong 5 phút đầu boot, job không persisted, dừng khi hệ thống yêu cầu và không tự reschedule. Đây không phải quyền cho mọi nguồn foreground chạy nền; ngoại lệ Phím vô lăng giữ độc lập. Không dùng FGS; FGS vẫn cần ADR riêng. Nghiên cứu này chỉ cập nhật tài liệu nghiên cứu, không tự sửa ADR.

Không hứa job bắt đầu ngay khi nhận broadcast hoặc kết thúc đúng 33,5 giây sau broadcast: scheduler có batching/defer; 33,5 giây là **tổng delay yêu cầu khi liên tục được chạy**, chưa tính hàng đợi/executor/Binder. Nếu yêu cầu sản phẩm là deadline thực thi cứng, cả bốn cách không tự bảo đảm điều đó. [S4]

## 2. Snapshot ban đầu và lỗi ownership

Bảng dưới ghi snapshot trước tích hợp JobService, không tuyên bố là trạng thái source sau triển khai. Đã đọc [AGENTS], [Architecture] §2/§3/§5–§8 và [ADR-0008]; native framework, DI thủ công, datasource ở feature settings, cold start/heap và process death là ràng buộc, không thêm runtime dependency.

| Bằng chứng working tree | Ý nghĩa |
|---|---|
| [Receiver]:19–38 gọi `startBootEnable()` rồi `goAsync()` chỉ cho nhánh auto-start; `finish()` khi auto-start tắt hoặc sau delay mở Activity 4 giây | PendingResult **không sở hữu** retry Wi-Fi. Auto-start tắt vẫn phải chạy Wi-Fi opt-in; hiện retry sau đó chỉ còn executor/Handler của process. Không lấy việc Activity có thể mở làm bảo đảm sống. |
| [Repository]:84–102 `AtomicBoolean inFlight`, executor + main Handler | Chặn trùng trong process, không đăng ký component đang chạy với OS; không có callback hoàn tất/cancel public cho component owner. Cần reset cả lỗi executor/Binder và stop, không chỉ happy path. |
| [Enabler]:17 chỉ kiểm tra `elapsedRealtime > BOOT_WINDOW_MS` khi `start()` | Lượt tiếp theo có thể vượt 300 giây; đặc biệt sau pause/stop/restart. Deadline phải kiểm tra lại ngay trước mỗi tác động. |
| [Enabler]:25–34 dừng khi `enableWifi()` true hoặc readback enabled | Seam phải định nghĩa rõ “accepted” hay “đã enabled”; không thay bằng raw setter Boolean rồi vô tình coi request accepted là hoàn tất. |
| [WifiDatasource]:18–19 dùng setter Kotlin rồi đọc `isWifiEnabled` | **Hiện tại không trả raw Boolean `setWifiEnabled`**: return là readback tức thời. Vì Wi-Fi có trạng thái ENABLING, false ở đây chưa chắc là setter thất bại; retry có thể lặp request đang tiến hành. [S8] |

## 3. So sánh bốn cơ chế

| Cơ chế | Contract API 28, ưu/nhược | Kết luận cho Coon |
|---|---|---|
| `BroadcastReceiver.goAsync()` | Giữ broadcast active sau `onReceive`, bắt buộc `finish`; không gỡ timeout. Javadoc nói thường 10 giây, non-foreground khoảng 30 giây hoặc hơn và khuyên chuyển việc dài sang service/job. AOSP 9 thực tế khởi tạo queue foreground **10 giây**, background **60 giây**, chọn theo `FLAG_RECEIVER_FOREGROUND`, không theo Activity của app. [S1][S2] | Không khẳng định sai rằng 33,5 giây luôn vượt timeout API 28: nó có thể lọt queue background 60 giây AOSP. Nhưng queue/firmware/chi phí khác cần xác minh; giữ broadcast vài chục giây chặn broadcast sau, và hiện PendingResult kết thúc quá sớm. Không chọn làm owner retry. UID1000 không phải giấy phép bỏ timeout. |
| Ordinary started `Service` | Component sống độc lập receiver, ít code hơn job/FGS; lifecycle callback vẫn trên main, phải offload việc chặn. Có `START_NOT_STICKY` và `START_REDELIVER_INTENT`, nhưng process vẫn có thể chết; NOT_STICKY không tự retry sau chết, redelivery cần deadline/dedupe và dừng bằng start ID. [S5] Target O+ bị background service check khi UID idle trừ các đường miễn cụ thể. [S2][S6] | **Ứng viên nhỏ nhất nếu HU chứng minh được quyền start/tiếp tục service**, nhưng không lấy “system app/UID1000” làm chứng minh. Tự redelivery/cleanup thêm complexity; không có wakelock chỉ vì là Service. Không phải lựa chọn mặc định đáng tin cậy hơn JobService. |
| Foreground service | Owner rõ, cần notification hợp lệ và promote nhanh sau `startForegroundService`; không phải cách miễn trừ mọi stop/process death/suspend. AOSP 9 `ActiveServices` đặt `SERVICE_START_FOREGROUND_TIMEOUT = 10*1000`, nên không gán máy móc con số 5 giây của hướng dẫn phổ biến thành timer source Android 9. Không trì hoãn promote tới lần retry cuối. [S6] | Quá nặng cho opt-in boot 33,5 giây, thêm notification/channel/permission/lifecycle và trái default ADR-0008; chỉ cân nhắc khi yêu cầu thật đã được ADR riêng chấp thuận. Không áp các lệnh cấm start FGS từ boot của Android đời mới lên API 28. |
| Framework `JobScheduler` + `JobService` | Được thiết kế cho follow-up background sau receiver. `onStartJob` trả true khi còn async work, kết thúc bằng `jobFinished`; hệ thống có thể gọi `onStopJob`, app phải ngừng dù return true/false. Scheduler giữ wakelock khi job chạy; return true từ stop xin reschedule theo policy, không giữ nguyên lần chạy đang bị stop. [S1][S3][S4] | **Chọn**: một job one-shot, retry nội bộ với các delay hiện có, không yêu cầu network/charging/idle. Lifecycle nhiều hơn Handler đơn thuần nhưng giải quyết đúng ownership và stop; không dùng AndroidX. |

### UID1000: không suy rộng từ quyền sang vòng đời

`getAppStartModeLocked` không có nhánh chung “UID == SYSTEM_UID thì luôn allow”. Khi UID idle/không có record, nó đi qua `appServicesRestrictedInBackgroundLocked`: miễn cho package persistent, background whitelist hoặc device-idle whitelist; nếu không, target O+ bị `APP_START_MODE_DELAYED_RIGID`. `mBackgroundAppIdWhitelist` mặc định trong AOSP 9 chỉ có `BLUETOOTH_UID`; cần phân biệt với các whitelist khác và trạng thái UID active dùng chung. Nhánh `UserHandle.isCore` thấy trong check legacy/force-background **không chứng minh miễn cho target 28**. [S2]

Vì Coon dùng shared UID, UID có thể active do thành phần hệ thống khác, hoặc firmware có whitelist riêng; đó là điều kiện runtime cần đo, không là invariant của package Coon. Ký platform, cài `/system/app` và auto-grant permission theo ADR-0021/0022 không tự biến app thành `persistent`, cũng không biến thread trong Application thành job được quản lý. Không đề xuất thêm persistent/whitelist chỉ để chữa retry.

## 4. Contract tích hợp job phải chốt trước khi viết code

1. **Receiver chỉ bàn giao:** giữ guard action; schedule đúng job Wi-Fi, kiểm tra `RESULT_SUCCESS`/failure và log. Nhánh auto-launch 4 giây độc lập, không giữ PendingResult chờ job, không đổi auto-start thành điều kiện Wi-Fi. `JobService` khai manifest với `android.permission.BIND_JOB_SERVICE` để hệ thống bind; đây là permission bảo vệ service, không phải runtime permission dialog. [S3][S4]
2. **Không network constraint:** đang bật Wi-Fi nên không yêu cầu `NETWORK_TYPE_UNMETERED`/Wi-Fi sẵn có để được chạy. Không periodic, không `setPersisted(true)`; boot receiver schedule lại mỗi boot. API 28 `build()` không chấp nhận job hoàn toàn không constraint: có thể dùng `setOverrideDeadline(0)` để yêu cầu eligible sớm, nhưng đó là **scheduling latency**, không phải TTL/hạn dừng hay real-time guarantee. [S7]
3. **Một run async có owner:** `onStartJob` trên main, tạo token/session rồi đưa work sang executor; trả true nếu còn work. Mọi callback mang token của `JobParameters` hiện tại. Chỉ gọi `jobFinished(params, false)` một lần khi vẫn là run hiện hành, trên thành công, opt-out, hết lượt hoặc hết hạn. Không gọi finish muộn cho run đã stop; không dùng một callback singleton vô điều kiện cho mọi lần chạy. [S3]
4. **Stop thật, không chỉ reset cờ:** `onStopJob` invalidate token, hủy Handler callback có thể hủy, và worker kiểm tra token trước khi bật Wi-Fi hoặc enqueue lượt tiếp. **Quyết định chọn: luôn return false**, không tự xin reschedule sau stop, kể cả còn thời gian/lượt; không reset budget thành 5 lần mới để chạy lại sau stop. Chấp nhận ladder có thể kết thúc trước đủ 5 lần khi hệ thống yêu cầu dừng. Hủy không thu hồi được Binder request đã gửi. Cancel/stop phải giải phóng `inFlight`; không để run mới bị chặn bởi cờ từ run cũ, hoặc callback cũ reset cờ của run mới. [S3]
5. **Không tự reschedule; tối đa 5 lần mỗi run:** luôn `jobFinished(params, false)` khi hoàn tất và `onStopJob` return false. `jobFinished(..., true)`/return true từ stop sẽ dùng scheduler backoff (default 30 giây exponential, có clamp minimum), không tái hiện 2 / 4,5 / 9 / 18 giây, nên không dùng. Không chủ động schedule lại sau stop hoặc reset budget nhằm nối lại ladder. Tuy nhiên **không cam kết tổng tối đa 5 lần bền qua process death**: OS có thể redeliver sau process chết đột ngột, không kịp chạy `onStopJob`, và run mới có thể lặp request trong cửa sổ boot. Biến local/AtomicBoolean không phải durable budget. Nếu sản phẩm cần tổng max 5 xuyên mọi lần chết process, phải thêm attempt ledger bền và thiết kế crash consistency riêng; không nằm trong lựa chọn tối thiểu hiện tại. [S3][S7]
6. **Deadline theo boot, không theo lúc schedule:** dùng `SystemClock.elapsedRealtime()` với cutoff tuyệt đối 300.000 ms của boot hiện tại, check ở start, mỗi attempt, callback trước tác động. `setOverrideDeadline(300000)` là 300 giây tính từ schedule, không phải “đừng chạy sau phút thứ 5 của boot”. Job tới trễ phải kết thúc không tác động. Nếu cần đủ chuỗi trong cửa sổ, check remaining budget; không tự gia hạn thêm 5 phút sau mỗi restart. Clock elapsed tính cả deep sleep, còn Handler delay có thể bị kéo dài qua suspend; không suy ra elapsed deadline từ số delay đã cộng. [Enabler][S7]
7. **User disable thắng công việc cũ:** hiện `setEnabled` enqueue ghi preference rồi return ngay; khi executor riêng của job được thêm, phải có thứ tự/cờ cancellation rõ để work không đọc opt-in cũ sau thao tác tắt. Dùng cùng serialized owner hoặc revision/flag hiển thị tức thời cộng ghi bền; recheck ngay trước tác động, cancel job cụ thể và invalidate run. Không chỉ hủy job đang pending rồi để runnable cũ tiếp tục. Tắt “Wi-Fi sau boot” không nhất thiết là lệnh tắt radio Wi-Fi đang bật; phân biệt với người dùng tắt Wi-Fi ở panel hệ thống, không có bằng chứng hiện tại quy định phải liên tục chống lại thao tác đó.
8. **Chung UID, chung namespace job:** AOSP lookup bằng `(uid, jobId)`, schedule cùng ID thay job/có thể stop job đang chạy. Chọn ID riêng ổn định, kiểm tra collision trên HU với component trước schedule/cancel; **không `cancelAll()`** vì nó hủy jobs theo UID, có thể ảnh hưởng package hệ thống khác dùng UID1000. Không giả định hash package đảm bảo không collision. API 28 không có job namespace hiện đại. [S4][S9]
9. **Tiêu chí thành công Wi-Fi:** `setWifiEnabled(true)` true nghĩa đã đúng trạng thái **hoặc đang chuyển tới**, không phải radio enabled, kết nối AP hay Internet. Dùng `getWifiState`/`isWifiEnabled`, có thể kết hợp `WIFI_STATE_CHANGED_ACTION` trong owner ngắn; ENABLING là chờ xác nhận có hạn, không spam request. Nếu phải xác nhận sau lượt thứ 5, chốt thêm thời gian observation trong deadline: “5 request kết thúc 33,5 giây” không đồng nghĩa “xác nhận ENABLED ở 33,5 giây”. Không âm thầm mở rộng thuật toán chỉ vì đổi component. [S8]

## 5. Trạng thái kiểm chứng và phần còn chờ

**Kết quả do luồng điều phối xác nhận, không phải lần chạy độc lập của người viết nghiên cứu:**

- Regression deadline đã được quan sát **đỏ trước khi sửa**, sau đó xanh khi thêm elapsed guard ở từng `attempt()`.
- Lệnh targeted đã chạy **xanh**:

  ```sh
  ./gradlew testDebugUnitTest --tests 'app.coon.feature.settings.data.WifiBoot*'
  ```

- `retryOutlivesReceiver` là kiểm thử JVM bằng fake thuần: chỉ xác nhận thuật toán/lịch giả tiếp tục độc lập với scope receiver được mô phỏng. Nó **không chứng minh** Android giữ process sống, bind `JobService`, giữ wakelock, dispatch callback stop/finish hoặc thực thi retry thật sau receiver trên emulator/HU.
- Luồng điều phối xác nhận gate trước đó `./gradlew check assembleRelease` xanh trong 56 giây; **lần gate mới nhất sau khi nối opt-out đã xanh với `./gradlew check assembleRelease --max-workers=2`**. Lần chạy song song mặc định trước lần mới nhất gặp daemon GC thrash; retry giảm worker đã hoàn tất xanh. Không gán thời gian 56 giây của lần trước cho lần chạy mới nhất.
- **Không có thiết bị ADB kết nối** theo xác nhận của luồng điều phối; chưa chạy kiểm chứng component lifecycle trên thiết bị/emulator trong đợt này. Build release/gate xanh không phải APK đã platform-sign, đã cài hoặc đã nghiệm thu HU.

**Các kiểm chứng bổ sung còn cần làm; không tuyên bố đã đạt:**

- JVM fake clock/scheduler: opt-out trước start/giữa delay/đang queued; check expiry ở từng attempt; stop rồi callback cũ đến; stop rồi start run mới; exception vẫn settle; accepted nhưng còn ENABLING; lần cuối request accepted nhưng chưa ENABLED; scheduler tới sau phút thứ 5; budget sau restart.
- API28 emulator: cold boot với auto-start tắt/opt-in bật, opt-in tắt; job schedule result, callback start/stop/finish và cleanup; process kill/restart; kiểm tra job ID/component, không đụng job UID1000 khác. Đây không thay chứng minh firmware HU.
- HU thật: log broadcast nhận lúc elapsed bao nhiêu; actual Wi-Fi state/request và retry timeline; scheduler dispatch/stop, không tự reschedule; tắt opt-in trong lúc retry; boot chậm >300 giây; permission/start mode và whitelist thực tế nếu vẫn muốn Service thường; không suy từ UID1000 sang bất tử.
- **Sleep/wake ngoài phạm vi chưa có HU:** wake-from-suspend có phát `BOOT_COMPLETED` không, vendor tắt Wi-Fi lúc nào, cấp nguồn/Wi-Fi HAL readiness, deep sleep/cắt điện và trạng thái radio sau wake phải có trace HU. Không thêm SCREEN_ON/alarm/wakelock vĩnh viễn, không gọi sleep/wake là boot mới hay cam kết phục hồi Wi-Fi khi thức dậy từ nghiên cứu AOSP này. Job có wakelock khi chạy không có nghĩa nó tự giải quyết mọi hành vi nguồn OEM. [S3][S4]

## 6. Nguồn và mốc đối chiếu

Các nguồn S là sơ cấp, đọc ngày 2026-11-14; tag AOSP không phải cam kết Flyme dùng source không sửa đổi.

- **[S1] BroadcastReceiver.java**, `onReceive`, `goAsync`, dòng 294–365: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/content/BroadcastReceiver.java>.
- **[S2] ActivityManagerService.java**, timeout 590–592; chọn queue 731–736; `appRestrictedInBackgroundLocked`/`appServicesRestrictedInBackgroundLocked`/`getAppStartModeLocked` 9304–9430; whitelist 924–926, 13092–13102: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/am/ActivityManagerService.java>.
- **[S3] JobService.java**, permission 38–49; jobFinished/start/stop 74–156: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/app/job/JobService.java>.
- **[S4] JobScheduler.java**, batching/wakelock 34–53; schedule replacement/result 70–91: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/app/job/JobScheduler.java>.
- **[S5] Service.java**, started service/start IDs và restart modes 128–138, 369–422: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/app/Service.java>.
- **[S6] ActiveServices.java**, foreground promotion timeout 122; start-mode check 474–476; timeout scheduling 3677–3680: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/am/ActiveServices.java>.
- **[S7] JobInfo.java**, deadline 1411–1422; backoff 1425–1450; persist 1512–1521; build constraint check 1527–1533: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/app/job/JobInfo.java>.
- **[S8] WifiManager.java**, setter/state/readback 1794–1831: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/wifi/java/android/net/wifi/WifiManager.java>.
- **[S9] JobSchedulerService.java**, UID/job ID lookup 841, 1005; Binder UID schedule 2538–2542; cancelAll/cancel 2644–2664: <https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/job/JobSchedulerService.java>.

[AGENTS]: ../../AGENTS.md
[Architecture]: ../architecture.md
[ADR-0008]: ../adr/0008-foreground-only.md
[Receiver]: ../../src/main/java/app/coon/feature/settings/data/datasource/system/BootCompleteReceiver.kt
[Repository]: ../../src/main/java/app/coon/feature/settings/data/SettingsRepository.kt
[Enabler]: ../../src/main/java/app/coon/feature/settings/data/WifiBootEnabler.kt
[WifiDatasource]: ../../src/main/java/app/coon/feature/settings/data/datasource/system/AndroidWifiControllerDataSource.kt

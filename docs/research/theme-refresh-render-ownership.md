# Theme refresh: làm sâu ownership render của modal/control dùng chung

Ngày nghiên cứu: 2026-11-14. Phạm vi: candidate #6 — Android 9 / API 28, framework Views; ghi nhận bằng chứng và đề xuất implementation. Tài liệu này **không phải báo cáo đã triển khai/đã nghiệm thu**. Không sửa Kotlin trong bước nghiên cứu.

## 1. Kết luận

Nên giữ modal đang mở và tô lại tại chỗ qua một đường `refreshTheme()` tường minh. `CoonModalView` sở hữu toàn bộ chrome và footer do chính nó tạo; `SettingsModalView`/`HubModalView` sở hữu nội dung đặc thù. Screen chỉ chuyển tiếp yêu cầu refresh đến modal đang giữ, không đóng/mở lại modal để cập nhật màu.

Đây là làm sâu **module** dùng chung: caller không cần biết panel, divider, icon, ripple và các vai trò nút được tô thế nào. Không tạo global theme bus, base Screen, registry theo process hay thuật toán quét cây View để đoán vai trò màu. `ModalHost` tiếp tục chỉ attach/detach; không trở thành bộ điều phối theme thứ hai.

Giữ nguyên ADR-0019: selected mode thuộc vendor Car property; effective palette chỉ từ Android `Configuration`. Refactor ownership render không được thay đổi integration theme, tạo persistence, đọc cảm biến hoặc tự suy ra AUTO.

## 2. Bằng chứng trong repo

**Bảng này là snapshot source ban đầu, trước implementation song song**, không phải mô tả source sau thay đổi. Các nhận xét như “chưa có refresh”, close/reopen và recreate bên dưới thuộc snapshot trước thay đổi. Trạng thái verification triển khai được ghi riêng tại §8.

Đường dẫn bên dưới tính từ gốc repo; tên hàm là điểm tra cứu ổn định hơn số dòng khi các thay đổi khác đang diễn ra.

| Nguồn | Quan sát trực tiếp | Hệ quả |
|---|---|---|
| `src/main/AndroidManifest.xml`, `.MainActivity` | Khai báo `configChanges` có `uiMode`, `locale`, `layoutDirection` | App đã nhận trách nhiệm cập nhật giao diện thay cho recreation ở các thay đổi này. |
| `src/main/java/app/coon/MainActivity.kt`, `onConfigurationChanged` | Gọi `super`, rồi `stage.refreshTheme()`, Home/Hub/Settings refresh và xử lý locale Settings | Đã có điểm vào tường minh; không cần thêm bus. |
| `src/main/java/app/coon/core/designsystem/CoonTokens.kt`, `coonTokens(context)` | Chọn day/night bằng `resources.configuration.uiMode and UI_MODE_NIGHT_MASK` | Snapshot màu nên được đọc lại khi render, không lưu lựa chọn theme trong modal. |
| `src/main/java/app/coon/core/ui/CoonModalView.kt` | Scrim, panel/stroke, divider, title/subtitle, header icon tint và footer được tô lúc tạo; chưa có refresh | Module chung thiếu ownership cho lần render tiếp theo. Chỉ invalidate sẽ vẽ lại các màu cũ. |
| `src/main/java/app/coon/feature/settings/ui/SettingsModalView.kt` | Tạo option, check, body và ripple bằng token tại thời điểm tạo | Refresh chrome chưa đủ; phải giữ reference và vai trò của nội dung đặc thù. |
| `src/main/java/app/coon/feature/settings/ui/SettingsScreen.kt`, `refreshOpenModal` | Khi night bit đổi, gọi `open.close()`, xóa reference rồi gọi closure `reopen` | Theme đang đi qua đường dismiss/reconstruction thay vì render. |
| `src/main/java/app/coon/feature/hub/ui/HubScreen.kt`, `refreshTheme` | Detach modal cũ, dựng `HubModalView` mới, render operation, thay đích icon bằng `icons.replace`, attach lại | Caller phải biết cả lifecycle overlay lẫn bookkeeping icon chỉ để đổi màu. |
| `src/main/java/app/coon/feature/hub/ui/HubModalView.kt`, `render/rebuild/updateTransfer` | Giữ `previous`; chỉ rebuild khi operation thay đổi ngoài các trường transfer. Có progress/bytes/speed và trạng thái done/active | Không thể chỉ gọi `render(previous)` để refresh: đường so sánh cũ có thể bỏ qua rebuild; cần đường tô màu độc lập. |
| `src/main/java/app/coon/app/CoonStage.kt` và `core/ui/ModalHost.kt` | Overlay là child riêng của stage, không nằm trong screen. `stage.refreshTheme()` chỉ tô nền/rail/status bar | Screen không thể trông chờ refresh nội dung của mình tự chạm overlay; cần gọi modal đang giữ. |
| `src/main/java/app/coon/feature/settings/ui/SettingsComponents.kt`, `SettingsSwitch.refreshTheme` | Đổi `Paint` rồi invalidate; giữ `value` và vị trí knob riêng | Ví dụ sẵn có cho tách render màu khỏi cập nhật state/animation. |
| `src/main/java/app/coon/feature/hub/ui/HubViews.kt`, `hubText/hubButton` | Factory trả widget với màu snapshot; `hubButton` có cả màu tùy biến và vai trò danger | Không nên chuyển nguyên factory thành abstraction chung với mọi tùy chọn; cần semantic role nhỏ, chứng minh dùng chung trước. |

Đã đọc `AGENTS.md`, `docs/architecture.md` (§3–§8), `docs/adr/0019-system-theme-source-of-truth.md`, `docs/adr/0020-native-framework-runtime.md` và các skill `research`, `android-kotlin`, `coon-ui-design`, `codebase-design`. ADR/repo thắng các gợi ý Compose/Hilt/Flow trong skill Android chung. Đặc biệt không thêm AndroidX trực tiếp hoặc bắc cầu.

`.scratch/theme-refresh/spec.md` và các issue 01/02 lưu mô tả/screenshot của lỗi snapshot trước đây. Không coi chẩn đoán lịch sử là source hiện hành: source đọc trong lần nghiên cứu này **đã có** Settings close/reopen và Hub recreate. Không có bằng chứng trong lần nghiên cứu này rằng các screenshot cũ mô tả chính xác binary đang chạy hiện tại.

## 3. Android chính thức nói gì; phần nào áp dụng API 28

Đã dùng Context7 `resolve-library-id` và `query-docs` cho `/websites/developer_android` và `/websites/developer_android_reference`, sau đó đọc trang hướng dẫn configuration changes của Android. Các URL ở mục 7 được công cụ docs trả về hoặc được liên kết trực tiếp từ trang chính thức, không suy đoán URL.

### Configuration không tự cập nhật các giá trị đã gán

- Mặc định thay đổi configuration làm recreate Activity. Khi khai `configChanges`, Activity nhận `onConfigurationChanged`; `Resources` lúc callback đã phản ánh cấu hình mới. App chịu trách nhiệm reset những phần giao diện có alternative tương ứng. Attached Views cũng nhận callback [S1, S2].
- Đó không phải lời hứa rằng mọi `TextView.setTextColor(Int)`, `Paint.color` hay `GradientDrawable.setColor(Int)` đã nhận màu Kotlin tự được tính lại. Chúng là giá trị đã gán; repo phải áp dụng token mới. Kết luận này kết hợp trách nhiệm reset trong [S1] với cách repo đang tạo màu, không phải một cơ chế theme tự động mới của Android.
- Detached screen không nằm trong bảo đảm “attached views” của [S1]. Đường refresh tường minh hiện có trong Activity có lợi cho các screen được cache. Nếu sau này chuyển sang callback View, phải bổ sung refresh khi attach và xử lý cached state; không xóa đường hiện có trước khi kiểm chứng trường hợp này.
- Các caveat API 30–33 về callback cho thay đổi kích thước trên [S1] không phải bằng chứng về lỗi `uiMode` trên API 28. Không thêm version guard để giải quyết vấn đề của nền tảng khác.

### Redraw, drawable và palette là ba việc khác nhau

- `invalidate()` yêu cầu redraw; không tự chọn lại token. `requestLayout()` dành cho thay đổi làm layout không còn hợp lệ. Với đổi màu thuần, cập nhật màu rồi invalidate custom drawing; không ép layout toàn cây. Hướng dẫn custom Views yêu cầu tránh tạo Paint trong `onDraw` [S3, S4].
- `refreshDrawableState()` là cập nhật drawable state (như selected/pressed), không phải lệnh “reload palette” [S4]. Không dùng nó thay cho gán lại màu.
- `GradientDrawable.setColor(Int)` có từ API 1; `applyTheme(Resources.Theme)` có từ API 21. `applyTheme` áp theme resource cho drawable, không biết `CoonTokens` Kotlin và không thể thay thế việc tính lại màu semantic của app [S5].
- Với drawable lấy từ resource, thay đổi màu có thể ảnh hưởng shared state; tài liệu khuyến nghị `mutate()` trước khi sửa. Drawable được tạo riêng bằng constructor không cần giả định rằng tất cả instance khác đang chia sẻ state [S5, S6].
- `applyTheme`, `mutate` và các thao tác nêu trên có trên API 28. Dùng đúng overload tồn tại ở API 28; không suy rằng mọi phương thức trên trang reference hiện đại đều dùng được chỉ vì `compileSdk` mới. Không đưa AppCompat/DayNight, Force Dark Android 10 hay cơ chế theme mới hơn vào giải pháp này. [S7] hữu ích cho ý nghĩa `uiMode`, không phải chỉ dẫn áp dụng nguyên toàn bộ stack dark theme hiện đại vào HU Android 9.

## 4. Implementation đề xuất

### 4.1 Interface nhỏ, ownership rõ

Giữ đường điều phối:

```text
MainActivity.onConfigurationChanged
  → stage.refreshTheme()                      (nền/shell)
  → từng screen đã tạo .refreshTheme()
      → modal đang giữ ?.refreshTheme()        (cùng instance)
          → chrome/footer chung
          → nội dung feature
```

Đề xuất `CoonModalView` có public `refreshTheme()` với implementation chrome tập trung và một hook protected nhận `CoonTokens` cho subclass tô nội dung. Đây là hợp đồng thiết kế, không phải code đã tồn tại. Không cần interface `ThemeAware` cho mọi View hay base Screen khi chỉ có một họ modal thực sự dùng chung.

- Giữ reference panel, divider và các footer control do module tự tạo. Header đã có reference.
- Tô lại scrim, fill/stroke panel, divider, title/subtitle, header tint; mỗi nút giữ role normal/accent/danger thay vì lưu ARGB lấy lúc tạo. Giữ nguyên ưu tiên danger trước accent hiện tại.
- Giữ instance TextView/nút/listener; cập nhật `ColorStateList`, fill, stroke, tint và ripple ở các drawable do module sở hữu. Có thể thay drawable riêng khi cần, nhưng ưu tiên cập nhật instance cho ripple đang hoạt động; thay background có thể reset hiệu ứng chạm. Không rebuild hierarchy để tô màu.
- Không gọi phương thức overridable từ constructor base trước khi subclass khởi tạo xong. Base init áp chrome bằng hàm private; hook chạy sau khi nội dung sẵn sàng hoặc khi refresh tường minh. Control thêm sau lần refresh phải được tô ngay bằng token hiện tại.
- Idempotent về màu và state: gọi refresh hai lần không thêm child/listener, không chạy callback hành động, không đổi enabled/selected, không mở lại modal hoặc khởi động animation giá trị.
- Nếu footer có danh sách binding/reference nội bộ, việc feature xóa/rebuild footer phải đồng thời xóa binding. Bổ sung thao tác clear footer do base quản lý; không để Hub `footer.removeAllViews()` làm giữ reference nút cũ qua nhiều phase. Không tạo registry process/global.

### 4.2 Nội dung vẫn thuộc feature

**Settings:** giữ các reference option label/check/ripple và body cùng role. Hook chỉ tô màu, không gọi callback lựa chọn, không gọi `close()`. `SettingsScreen.refreshTheme()` chuyển tiếp đến modal thay cho nhánh night-bit `refreshOpenModal`. Chỉ xóa `reopenModal`/closure nếu kiểm tra tất cả usage xác nhận chúng chỉ phục vụ theme; không xóa cơ chế phục vụ locale hoặc nghiệp vụ vì trùng tên.

**Hub:** hook tô note thường/cảnh báo, step icon/background, done tick, active status, progress foreground/background, bytes/speed; role/highlight lấy từ state đã render, không từ màu cũ. Giữ `previous` và progress instance. Rebuild nội dung vẫn hợp lệ khi **phase/model nghiệp vụ** đổi; không dùng rebuild chỉ để đổi palette. Khi rebuild thật, bỏ binding cũ và tô control mới ngay.

`HubScreen.refreshTheme()` gọi modal hiện có, bỏ detach/new/attach và `icons.replace` chỉ phục vụ thay instance vì theme. Không bỏ logic tải/hủy/release icon phục vụ lifecycle thật. Async icon trả về sau flip vẫn phải theo đúng target/generation; không tint bitmap app như icon monochrome. Đây là điều kiện cần kiểm tra, chưa được chứng minh bằng chạy thiết bị.

**Control dùng chung:** footer modal là use case thực tế của cả Settings và Hub, nên là bước đầu đủ mạnh cho ≥2 feature. Implementation nên có shared footer button đóng gói **palette riêng của chính nút**, gồm text, fill/tint và ripple theo role normal/accent/danger; base modal sở hữu chrome và gọi refresh các footer button đang sống, không tự phân tán các setter màu của nút ra caller. Interface nhỏ của control nhận role và hành động; không yêu cầu caller truyền từng ARGB/ripple hay biết cấu trúc drawable. Helper private hoặc View nhỏ do module sở hữu là đủ, không nhất thiết tạo interface Kotlin mới.

Không đưa mọi factory button/text của feature xuống core; chỉ tách module công khai ở `core/designsystem` nếu thật sự có hai caller ngoài modal cần cùng hợp đồng. Các control khác đã tự sở hữu `refreshTheme` được giữ nguyên, không viết lại tất cả control để thống nhất hình thức. `SettingsSwitch` vẫn thuộc Settings cho đến khi có reuse thực. Không suy rộng refactor này thành thay toàn bộ widget bằng Canvas.

### 4.3 Không quét cây, không thêm đường phát theme thứ hai

Biết View là TextView không cho biết nó là warning, muted, accent, danger hay nhãn disabled. Quét descendant rồi gán một màu làm mất semantics; đặc biệt Hub có done/active và progress riêng. Reference/binding nội bộ tại chỗ tạo control giữ locality tốt hơn.

Có thể dùng framework `View.onConfigurationChanged` cho module tự refresh trong thiết kế khác, nhưng không đồng thời gọi nó và đường Screen mà không chủ động xử lý trùng lặp. Phương án chọn ở đây là chuyển tiếp tường minh hiện có: ít thay đổi ordering, hỗ trợ screen cache, không yêu cầu bus/subscription/cleanup mới. `ModalHost` không tìm và cast overlay để refresh thêm lần nữa.

## 5. Vì sao không recreate modal chỉ để đổi màu

Source hiện tại đã cho thấy chi phí coupling: Settings đi qua `close()` (có `onDismiss`), Hub phải đổi target icon và attach lại. Đây là lifecycle/side effect không cần thiết cho một thay đổi presentation. Recreate còn buộc caller tái dựng scroll, focus target và nội dung tạm từ model, dễ làm state View không nằm trong model biến mất.

Giữ instance loại bỏ chính thao tác detach/recreate do theme, giảm lượng hierarchy allocation và giữ nguyên identity của control. **Không kết luận nó bảo đảm giữ keyboard focus, accessibility focus, IME hay ripple trong mọi tình huống.** Focus còn phụ thuộc visibility, enabled state, layout, service trợ năng và framework/vendor. Cần đo/quan sát trên HU. Không có benchmark trong nghiên cứu này để định lượng số ms/MB tiết kiệm.

Locale là vấn đề khác: callback hiện tại xử lý cả locale. Refresh màu không dịch lại String đã gán. Nếu dùng recreation cho locale vì nhu cầu rebind text, phải tách nguyên nhân/đường đi rõ ràng; không để sửa theme vô tình thay đổi hành vi chọn ngôn ngữ. Process death và Activity recreation do nguyên nhân khác vẫn cần cơ chế state/lifecycle hiện có [S1].

## 6. Acceptance và giới hạn kiểm thử

### Kiểm tra cấu trúc/source

1. Không có AndroidX/dependency mới, global listener/bus, base Screen hoặc theme tree sweep mới.
2. Theme-only refresh không attach/detach/new modal, không gọi dismiss/confirm/cancel, không gửi command xe, không đọc/ghi repository và không phát event.
3. Toàn bộ màu chrome/footer và nội dung liệt kê ở §4 có owner/reference/role rõ. Không giữ binding của child đã bị xóa. Không tạo Paint/Drawable trong `onDraw`.
4. Caller/test dùng cùng interface refresh của module; không duy trì test chỉ xác nhận thao tác close/reopen cũ khi implementation đã thay.

### JVM/build

- Khi triển khai Kotlin: `./gradlew check` phải xanh; rà `docs/code-review-checklist.md` trước commit. Kiểm tra graph/artifact nếu thay dependency; không thêm AndroidX test runtime vào APK.
- JVM JUnit có thể kiểm tra mapping semantic role → day/night colors và pure state/callback decisions nếu có seam thực. Không tách abstraction chỉ để test vài setter Android.
- JVM thuần không chứng minh màu pixel, View identity, scroll, focus, ripple hoặc callback configuration thật. Bài nghiên cứu này chưa chạy quality gate hay test thiết bị; một thay đổi Markdown không chứng minh implementation đúng.

### API 28 emulator và HU thật

- Chụp baseline day/night, flip cả hai chiều nhiều lần khi Settings mở language picker, action picker, reset confirmation; kiểm scrim/panel/stroke/divider/title/body/check/footer/ripple.
- Hub: CONFIRM thường/destructive, DOWNLOAD có tiến độ, VERIFY, INSTALL, UNINSTALL, DONE, ERROR, REBOOT_CONFIRM; dùng fake chỉ trong test nếu cần dựng phase. Không gỡ/cài/reboot HU thật chỉ để ép phase khi chưa có chấp thuận thao tác.
- Ghi nhận modal/control identity, child count, scroll và input focus trước/sau flip; xác nhận không phát `onDismiss`, không xác nhận/hủy operation và không đăng ký thêm listener. Kiểm Back/scrim/confirm còn đúng quy tắc phase sau flip.
- Với download đang chạy, bytes/speed/progress tiếp tục cập nhật; icon trả muộn vẫn đến đúng modal. Bật/tắt theme lúc đang pressed/ripple, lúc scroll, lúc có accessibility focus; báo quan sát cụ thể, không ghi “focus guaranteed”.
- Đổi Rail rồi quay lại screen cache; foreground → background → hệ thống đổi theme → foreground; đóng rồi mở modal mới sau flip; process death là ca restoration riêng, không yêu cầu giữ instance cũ.
- Tách ca locale-only và locale+theme để phát hiện regressions text/selection. Xác nhận selected mode và effective palette không bị nhập làm một, AUTO vẫn do hệ thống quyết định.
- Emulator API 28 xác minh cơ chế Android và visual sơ bộ; không xác minh vendor property/Flyme accessibility/hiệu năng HU. HU thật cần so sánh visual cả day/night ở brightness 10/255, lifecycle và hành vi. Mốc cold start release ≤350 ms vẫn theo protocol kiến trúc; không tuyên bố đạt từ nghiên cứu này.
- Footer chung hiện cao 64 và một số control Hub thấp hơn mức 72dp của skill. Ghi nhận debt cần review nhưng không tự nới kích thước trong refactor ownership vì sẽ đổi parity/layout ngoài mục tiêu. Không coi parity là bằng chứng đã thỏa chuẩn target ≥72dp.

## 7. Nguồn sơ cấp

- **[S1] Android Developers — Handle configuration changes (views)**: <https://developer.android.com/topic/architecture/views/resources/runtime-changes-views>. Đọc nội dung trực tiếp; trang ghi cập nhật 2026-09-01. Các mục “React to configuration changes”, “Retain state”, caveat size/API 30–33. Context7 cũng trả đúng trang này.
- **[S2] Android Developers — `<activity>`, `android:configChanges`**: <https://developer.android.com/guide/topics/manifest/activity-element>. Context7 trả trích đoạn hợp đồng giữ Activity và callback.
- **[S3] Android Developers — Custom drawing**: <https://developer.android.com/develop/ui/views/layout/custom-views/custom-drawing>. Context7 trả hướng dẫn tạo Paint trước, không trong `onDraw`.
- **[S4] Android Developers — View reference**: <https://developer.android.com/reference/android/view/View>. URL được Context7 trả cho `requestLayout`; định nghĩa `invalidate`/`refreshDrawableState` cũng được Context7 trả qua reference widget kế thừa View. Không coi reference widget API mới là lý do dùng widget đó trên API 28.
- **[S5] Android Developers — GradientDrawable reference**: <https://developer.android.com/reference/android/graphics/drawable/GradientDrawable>. Context7 trả `setColor(Int)` (API 1), `applyTheme` (API 21), cảnh báo shared drawable state khi thay màu/stroke.
- **[S6] Android Developers — StateListDrawable reference, `mutate()`**: <https://developer.android.com/reference/android/graphics/drawable/StateListDrawable>. Context7 trả hợp đồng isolate shared state, API 3. Áp dụng nguyên tắc cho drawable resource, không đề xuất thêm StateListDrawable nếu chưa cần.
- **[S7] Android Developers — Dark theme, Configuration changes**: <https://developer.android.com/develop/ui/views/theming/darktheme>. Context7 trả `uiMode`/manifest callback; các giải pháp AppCompat và tính năng Android mới hơn trên trang không thuộc runtime đã chốt của Coon.

Giới hạn nguồn: không kiểm tra source AOSP tag Android 9 hoặc implementation framework của Flyme trong lần này; không suy diễn thứ tự callback chi tiết của firmware từ tài liệu hiện đại. Đề xuất tránh phụ thuộc thứ tự callback View tự động bằng đường ownership tường minh đã có trong repo, nhưng tính đúng trên HU vẫn là acceptance bắt buộc.

## 8. Verification implementation — cập nhật sau nghiên cứu ban đầu

Bảng §2 mô tả **trước thay đổi**; không dùng các nhận xét đó để kết luận source triển khai vẫn thiếu refresh. Source `CoonModalView` đã được đọc lại trong bước cập nhật này: có `open fun refreshTheme()`, hàm private `repaintChrome()`, `FooterButton` tự sở hữu palette và `clearFooterButtons()` xóa cả child lẫn reference. Implementation chọn override `refreshTheme()` thay vì protected hook đề xuất ở §4: đây là lựa chọn chủ động giữ interface đơn giản cho họ modal hiện tại; subclass phải gọi `super.refreshTheme()` để không bỏ qua chrome/footer. Base constructor gọi hàm private, không dispatch phương thức overridable vào subclass chưa khởi tạo xong.

Kết quả bên dưới **do agent triển khai chính báo lại**, không phải các lệnh được agent viết tài liệu chạy lại:

| Kiểm tra | Kết quả được báo | Giới hạn |
|---|---|---|
| `./gradlew check` | PASS | Xác minh build/static checks/JVM tại thời điểm chạy, không phải visual nghiệm thu. |
| `./gradlew testDebugUnitTest --rerun-tasks assembleRelease` | PASS; 71 tasks executed | Có chạy lại task; không chỉ dựa vào baseline test cached. Không suy ra APK đã ký/cài lên HU. |
| Báo cáo JVM | 260 tests / 34 suites; 0 failures, 0 errors | JVM không chứng minh rendering, View identity, focus, ripple hoặc callback framework trên thiết bị. |
| `adb devices` | Không có thiết bị kết nối | Không có thực thi UI/visual trên emulator hoặc HU trong đợt này; không có AndroidTest infrastructure để thay thế. |

Sau các tinh chỉnh cuối của private `FooterButton` và Settings `OptionRow`, agent triển khai chính báo gate tích hợp `./gradlew check assembleRelease` **PASS: 85 tasks, 18 executed**; `git diff --check` cũng **PASS**. Kết quả tích hợp này thay trạng thái chờ rerun sau tinh chỉnh, nhưng không phải xác nhận đã tạo final commit hoặc device acceptance hoàn tất. Thiết bị vẫn **NOT RUN**; ma trận kiểm tra thủ công ở §6 và bên dưới chưa thực hiện. Không ghi nhận “visual verified” hay “focus preserved” từ kết quả Gradle/JVM.

### Ma trận nghiệm thu thủ công bắt buộc — toàn bộ đang chờ thiết bị

Mỗi hàng chạy chuỗi **day → night → day ít nhất ba vòng** khi modal còn mở; sau đó đóng/mở lại ở cả hai palette. Với mỗi flip, kiểm chrome/footer và nội dung trong cột sau, giữ modal/control identity, scroll và selection. Quan sát input/accessibility focus riêng, không giả định được bảo đảm. Dùng log/counter hoặc harness phù hợp để kiểm **0 callback hành động do flip**, **0 request replay** (confirm/cancel/install/download/reboot hoặc ghi settings); tiến trình tự nhiên của operation không phải replay do theme.

| Ca đang mở | Nội dung bắt buộc kiểm sau mỗi flip | Hành vi sau flip |
|---|---|---|
| Settings — Ngôn ngữ | Label option, body nếu có, check selected, option ripple; lựa chọn không đổi do theme | Chọn một ngôn ngữ chỉ gửi thao tác một lần; Back/scrim đóng đúng. Phân biệt rebind locale với palette. |
| Settings — Action phím vô lăng | Tất cả action label/check/ripple, option selected, scroll | Chọn action chỉ ghi một lần; không reset lựa chọn khi flip. |
| Settings — Xác nhận reset | Body/cảnh báo, footer normal và accent/danger theo role thực tế | Flip không reset; Cancel/confirm chỉ chạy khi chủ động bấm, đúng một lần. |
| Hub — CONFIRM thường và destructive | Warning/note, icon, footer normal/accent/danger và ripple | Không tự confirm/cancel; bấm nút sau flip thực hiện đúng action. |
| Hub — DOWNLOAD | Step active/done/inactive, warning, bytes/speed, progress fill/track, footer cancel khi được phép | Tiến độ tiếp tục trên operation cũ; không tải lại; cancel đúng policy. |
| Hub — VERIFY | Step/status active, done tick, warning/note, footer hiện đúng policy | Không verify lại do flip; Back/scrim giữ quy tắc không hủy khi không được phép. |
| Hub — INSTALL và UNINSTALL | Step/status hoặc committed note, warning, footer đúng phase | Không install/uninstall replay; không xuất hiện cancel trái policy. |
| Hub — ERROR | Error note/warning, message thường, icon, footer close | Không retry tự động; đóng đúng một lần khi bấm. |
| Hub — DONE | Completion note, done tick nếu đang có, icon, footer accent | Không phát lại completion/event; đóng đúng khi bấm. |
| Hub — REBOOT_CONFIRM | Title/warning, icon, footer later/reboot | Không reboot do flip; kiểm callback bằng harness, không reboot HU thật nếu chưa được phép. |
| Hub — icon pending | Flip khi icon request chưa trả; kiểm fallback trước kết quả và icon sau kết quả | Kết quả muộn đến đúng target hiện tại, không request lại vì theme, không tint sai bitmap app. |

Chạy thêm cùng các ca đại diện sau background/foreground, đổi Rail/quay lại và locale+theme. Chưa có thiết bị kết nối nên **mọi hàng đều NOT RUN**, không phải PASS. Source inspection và 260 JVM tests không thay thế ma trận này.

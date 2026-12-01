# Flyme Auto — nguồn chọn chế độ giao diện và đường tích hợp cho Coon

Câu hỏi nghiên cứu: vì sao panel gốc đang chọn **Tự động** nhưng tile Giao diện của Coon đọc **Tối**, vì sao nhấn tile không đổi chế độ, và app cài thông thường có đường đọc/ghi đúng lựa chọn của Flyme Auto hay không?

**Trạng thái:** chỉ điều tra, **chưa triển khai fix trong Coon**. Kết luận dựa trên kết quả live ADB/probe trên HU do agent điều tra chính cung cấp và đối chiếu trực tiếp source decompile của chính firmware đó. Không dùng hành vi Android/AAOS chung để suy ra quyền của mọi firmware.

**Cập nhật chính sách:** theo ADR-0019 hiện tại, app chỉ chạy trên một IHU689G; lỗi integration phải phát lộ, không đổi thành Toast hoặc trạng thái unavailable/rejected. Luồng fallback cũ đã được xoá, chưa sửa đường tích hợp `UiModeManager`. Mô tả source, số dòng và kết quả probe dưới đây là snapshot lịch sử của phiên điều tra, không phải xác nhận code hiện tại hay bằng chứng tính năng đã hoàn thành.

## Kết quả chính

- **Selected mode khác effective theme.** Panel gốc chọn qua Car property `SETTING_FUNC_DAYMODE_SETTING = 538247424`, không lấy lựa chọn từ `UiModeManager.nightMode`. Khi chọn AUTO và lịch đang là ban đêm, Android có thể báo `mNightMode=2` trong khi AUTO vẫn `selected=true`. Coon đang đọc nhầm tầng nên hiển thị Tối thay cho Tự động. [L1, C1, F1–F4]
- **Đường ghi hiện tại bị khóa.** Nhấn tile Coon gọi `UiModeManager.setNightMode`, nhưng log hệ thống báo `Night mode locked, requires MODIFY_DAY_NIGHT_MODE permission`. Trên HU được đo, permission này là `signature|privileged`; Coon UID `10032` không có, panel gốc UID `1000` có. Thêm một permission thường vào manifest không mở khóa đường `UiModeManager`. [L1–L2, C1]
- **Đã kiểm chứng một đường ghi khác bằng app UID thường.** APK debug riêng `app.coon.themeprobe`, UID `10039`, chỉ khai báo permission `normal` `android.car.permission.CAR_EXTERIOR_ENVIRONMENT`, đọc và đặt đủ ba mode qua public vendor `android.car` API; cả ba trả `PASS`. Không root, không shared UID, không chữ ký platform, không `pm grant`. Đây là kết quả chạy thật, không còn chỉ là giả thuyết từ decompile. [L4, P1–P2]
- **Giá trị API là enum, không phải raw VHAL.** `getIntProperty(538247424, 0)` trả `538247425` / `538247426` / `538247429`; `setIntProperty` nhận các enum tương ứng. Vendor `android.car.jar` tự adapt xuống raw `1` / `2` / `0`. Không dùng raw `0/1/2` làm contract đầu ra của API này. [L4, F2, F6]

## Nguồn và giới hạn bằng chứng

| Nhãn | Nguồn primary | Điều đã xác nhận |
|---|---|---|
| L1 | Kết quả live ADB, hierarchy panel gốc, `dumpsys uimode` và thao tác tile do agent điều tra chính cung cấp | AUTO `selected=true`, Android `mNightMode=2`, trạng thái lock của `ui_mode` là `true`; nhấn tile không đổi lựa chọn và có log từ chối quyền. |
| L2 | Kết quả kiểm tra package/permission live do agent điều tra chính cung cấp | Coon UID `10032` thiếu `MODIFY_DAY_NIGHT_MODE`; panel gốc UID `1000` có; protection level là `signature\|privileged`. `android.car.permission.CAR_EXTERIOR_ENVIRONMENT` được firmware khai báo `normal`. |
| L3 | Probe đổi lần lượt ba mode từ panel gốc, đọc settings/system properties/VHAL do agent điều tra chính cung cấp | `persist.sys.ui_mode` theo selected mode; `persist.sys.avm.DAY_NIGHT_MODE` theo sáng/tối có hiệu lực; `newNightMode` vẫn là `2` trong cả ba lần chọn. Panel hiển thị lịch `07:00` / `18:00`. |
| L4 | Kết quả cài/chạy/gỡ APK debug `app.coon.themeprobe` do agent điều tra chính cung cấp | UID thường `10039`, chỉ permission normal nêu trên; read và write ba enum đều thành công; raw VHAL, property lưu lựa chọn và Android được đối chiếu như bảng bên dưới; sau probe đã trả AUTO, mở Coon và gỡ app probe. `android.car.jar` có trên `BOOTCLASSPATH`. |
| C1–C3 | Source Coon đang có trong working tree | Đường đọc/ghi hiện tại, palette và ADR; vị trí chính xác ở mục tham chiếu. |
| F1–F7, P1–P2 | File firmware và harness cục bộ, đọc trực tiếp khi viết tài liệu | Chuỗi gọi, mapping permission, implementation helper kiểm tra quyền và cách probe; SHA-256 ở cuối tài liệu. |

L1–L4 là kết quả phiên live được chuyển giao, không phải các lệnh ADB được chạy lại trong bước viết tài liệu này. Các cây source decompile là nguồn kiểm tra implementation, không bảo đảm mọi nhánh dịch ngược đều chính xác; vì vậy kết luận về khả năng truy cập thực tế lấy probe UID thường làm bằng chứng quyết định. Không có phép đo đủ dài để xác nhận tự chuyển lịch ở đúng `07:00`/`18:00`, qua reboot, hoặc hành vi trên bản firmware khác.

## 1. Hai trạng thái đang bị gộp làm một

**Selected mode** là Sáng / Tối / Tự động mà người dùng chọn trên panel gốc. **Effective theme** chỉ là sáng hoặc tối đang dùng để vẽ giao diện. AUTO có thể cho effective sáng hoặc tối; không thể khôi phục lựa chọn AUTO chỉ từ màu đang có hiệu lực.

Trong Coon, `AndroidSystemThemeDataSource` hiện:

- Đọc `themeModeFromSystem(uiModeManager.nightMode)` ở dòng `41`.
- Theo dõi secure setting `ui_night_mode` ở dòng `61`; callback cấu hình cũng chỉ gọi lại cùng hàm đọc này ở dòng `54`.
- Đọc và ghi `UiModeManager` ở dòng `81–82` khi cycle mode.
- Sau ghi, kiểm tra `read() == target` **ngay lập tức** ở dòng `109–110`. [C1]

Phép đo phân biệt hai tầng rất rõ: AUTO của panel gốc vẫn `selected=true`, nhưng `mNightMode=2` vì hệ thống đang áp dụng giao diện tối. `themeModeFromSystem(2)` hiện trả `ThemeMode.DARK`; do đó observer hoạt động đúng cũng không sửa được việc chọn sai nguồn dữ liệu. [L1, C1]

Không dùng `ui_night_mode` hay `newNightMode` làm selected source. Riêng `newNightMode` luôn là `2` khi probe chọn đủ ba mode từ panel gốc; việc đọc giá trị đó không phân biệt được Sáng / Tối / Tự động trong phiên đo. Điều này **không** có nghĩa Android `mNightMode` luôn bằng `2`: probe Car property bên dưới đã đo Android `1/2/2`. [L3–L4]

Palette của Coon là vấn đề riêng: `CoonTheme` đang gọi `isSystemInDarkTheme()` ở dòng `58`, rồi chọn tokens/color scheme ở dòng `59–61`. Hướng tiếp theo vẫn để palette theo effective configuration (`resources.configuration.uiMode`), không ép màu chỉ vì selected mode là AUTO, LIGHT hay DARK. [C2; khuyến nghị]

## 2. Vì sao đường ghi `UiModeManager` không chạy được

Tín hiệu thất bại khi nhấn tile hiện tại là lựa chọn không đổi, cùng log chính xác:

```text
UiModeManager: Night mode locked, requires MODIFY_DAY_NIGHT_MODE permission
```

Trên firmware được điều tra:

| Đối tượng | UID | `android.permission.MODIFY_DAY_NIGHT_MODE` |
|---|---:|---|
| Coon | `10032` | Không có |
| Panel gốc Flyme Auto | `1000` | Có |
| Khai báo permission của hệ thống | — | `signature\|privileged` |

Đây là lời từ chối tại đường `UiModeManager`, không phải bằng chứng rằng mọi đường đổi theme đều cần system UID. Không đề xuất root, cấp quyền vượt protection level, dùng shared UID hay sửa firmware để làm cho tile hoạt động. Đường Car property được kiểm chứng riêng ở mục 5. [L1–L2, L4]

## 3. Panel gốc thực sự đọc/ghi gì

Chuỗi được chứng thực từ source:

```text
DisplayViewModel.dayNightMode
  = EnumFuncLiveData(SETTING_FUNC_DAYMODE_SETTING = 538247424)
        ↓ đọc enum / cập nhật giá trị / nhận change event
DisplayModule: function 538247424 ↔ raw NIGHT_MODE 557875221 (0x21408015)
        ↓
CarPropertyService → Property HAL / VHAL
        ↓ property event
CarNightService → quyết định effective sáng/tối → UiModeManager
```

- `DisplayViewModel.java:56` tạo `EnumFuncLiveData`; `AutoFuncId.java:399–403` định nghĩa function và các enum. `EnumFuncLiveData.java:45–47,70–73` đọc enum và adapt change event. Binding panel so giá trị với ba enum tại `FragmentDisplayBindingImpl.java:638–655`, thay vì đọc `UiModeManager`. [F1]
- Khi click AUTO, `DisplayViewModel.java:245–249` **remap** `DAYMODE_SETTING_AUTO = 538247427` thành `DAYMODE_SETTING_SUNRISE_AND_SUNSET = 538247429`; phần ghi ở `160–163` gọi `dayNightMode.updateFuncValueForce(...)`. Không nhầm enum AUTO cũ `538247427` với enum thực sự được panel này gửi. [F1]
- `DisplayModule.java:368–370,429–431` map function ↔ raw ID. Mapping giá trị ghi ở `522–533`, đọc ở `683–693`: light `538247425 ↔ 1`, dark `538247426 ↔ 2`, auto sunrise/sunset `538247429 ↔ 0`. Area `0` là area đã được probe đọc/ghi thành công; không suy rộng area của mọi lời gọi nội bộ CarService. [F2, L4]

### Lịch và hai system properties

`CarNightService` sở hữu việc tính effective mode. Nó nhận raw `NIGHT_MODE`: raw `0` kích hoạt tính lại sunrise/sunset, các mode khác áp dụng sáng/tối tại `128–146`. `setNightMode` ghi `persist.sys.avm.DAY_NIGHT_MODE` thành `1` hoặc `2`, rồi áp dụng `UiModeManager` tại `189–207`. [F3]

Selected mode được lưu ở `persist.sys.ui_mode`: `CarPropertyService.java:346–353` ghi raw lựa chọn khi set `NIGHT_MODE`; `CarNightService.java:343–349` đọc lại khi init. Vì vậy `persist.sys.ui_mode=0` có nghĩa selected AUTO, không có nghĩa palette đang sáng. `persist.sys.avm.DAY_NIGHT_MODE` phản ánh effective sáng/tối, không thay thế selected source. Hai property này là dấu vết chẩn đoán; hướng tích hợp app là Car API, không trực tiếp ghi system properties. [F3–F4, L3]

Panel trong phiên live hiển thị lịch **`07:00` / `18:00`**. Source dịch ngược cho thấy `ManuallyDarkLight` đọc `control_board_manu_holo_start_time` và `control_board_manu_dark_start_time`, so với thời gian hiện tại rồi chỉ áp dụng khi raw selected mode bằng `0` (`CarNightService.java:639–742`). **Không hiểu `07:00` là hardcode của firmware**: fallback trong source là `06:00` / `18:00`; `07:00` là cấu hình được quan sát trên HU. Việc enum mang tên sunrise/sunset cũng không có nghĩa Coon cần tự tính thiên văn hay đọc light sensor. [L3, F3]

## 4. Permission của Car property trên firmware này

Các nơi gọi helper kiểm tra và mapping permission trong source:

- `CarPropertyService.java:319`: `assertPermission(... getReadPermission(prop))`.
- `CarPropertyService.java:360`: `assertPermission(... getWritePermission(propId))`.
- `PropertyHalServiceIds.java:95`: raw `VehicleProperty.NIGHT_MODE` dùng **`android.car.permission.CAR_EXTERIOR_ENVIRONMENT` cho cả đọc lẫn ghi**, không phải `CAR_VENDOR_EXTENSION`. [F4–F5]

**Không suy ra enforcement từ các lời gọi trên:** trong firmware đã pull, `ICarImpl.java:349–353` có `assertPermission(...)` body rỗng (no-op), còn `hasPermission(...)` luôn trả `true`. Source này khớp với kết quả đối chiếu smali do agent điều tra chính cung cấp. Vì vậy chỉ kết luận `CarPropertyService` **gọi helper** và mapping khai báo permission như trên, không khẳng định các lời gọi đó thực thi kiểm tra quyền. Probe xác nhận permission normal đã được request và granted, không chứng minh permission là điều kiện bắt buộc được enforcement trên firmware này; không mở rộng kết luận sang firmware khác. [F4, L4]

Kiểm tra trực tiếp manifest nhị phân của `CarService.apk` bằng `aapt dump xmltree` cho thấy declaration permission tại dòng XML gốc `116`:

```text
android:name="android.car.permission.CAR_EXTERIOR_ENVIRONMENT"
android:protectionLevel=(type 0x11)0x0
```

Kết quả này khớp với kiểm tra live rằng protection level là **`normal`**, và với app probe cài thường nhận được quyền qua khai báo manifest. Không lấy prefix vendor/raw ID để đoán rằng phải có `CAR_VENDOR_EXTENSION`; không lấy tài liệu permission của Android/AAOS khác để ghi đè mapping của firmware này. [F7, L2, L4]

## 5. Đã kiểm chứng bằng APK debug độc lập

Harness cục bộ là `ThemeProbeActivity.java` và `AndroidManifest.xml` trong thư mục điều tra. Manifest chỉ yêu cầu `android.car.permission.CAR_EXTERIOR_ENVIRONMENT`; không có `sharedUserId`. Activity dùng reflection trên các method **public của vendor runtime**, không truy cập private field/method và không gọi `setAccessible`. [P1–P2]

Pseudocode của chuỗi public API đã được probe bằng reflection từ UID `10039`:

```java
Car car = Car.createCar(context);
CarPropertyManager manager = (CarPropertyManager) car.getCarManager("property");
int selected = manager.getIntProperty(538247424, 0);
manager.setIntProperty(538247424, 0, targetEnum);
```

Đây không phải patch sẵn để copy vào Coon: lời gọi, lifecycle và classpath phải được bọc theo đúng platform khi triển khai. API overload `Car.createCar(Context)` hiện diện tại `Car.java:263–305`; probe gọi trên thread riêng và disconnect trong `finally`. [F6, P1]

### Bảng kết quả ba mode

| Selected mode / target | Enum truyền vào `setIntProperty` và nhận từ `getIntProperty` | Raw VHAL `NIGHT_MODE`, area `0` | `persist.sys.ui_mode` | Android `mNightMode` sau hội tụ | Probe |
| --- | ---: | ---: | ---: | ---: | --- |
| Sáng | `538247425` | `1` | `1` | `1` | `PASS` |
| Tối | `538247426` | `2` | `2` | `2` | `PASS` |
| Tự động, sunrise/sunset | `538247429` | `0` | `0` | `2` | `PASS` |

Nguồn: L4, đối chiếu mapping F2. Android `2` ở hàng AUTO là effective tối **tại thời điểm thử**, không phải contract rằng AUTO luôn tối. Log probe có `permission=0` nghĩa là permission được cấp, không phải raw AUTO; tham số `target=0/1/2` của harness chỉ là cách chọn ca thử và đã đổi sang enum trước khi gọi API (`ThemeProbeActivity.java:29–37`). [P1, L4]

**Điểm dễ triển khai sai:** vendor `android.car.jar` nằm trên `BOOTCLASSPATH` và `CarPropertyManager` không phải wrapper truyền raw đơn thuần. `getProperty` đổi ID và gọi `mAPICar.getAdaptValue(...)` trước khi trả về (`720–760`); `setProperty` gọi `getProperId(...)` và `getProperValue(...)` trước khi gửi service (`813–829`). `getIntProperty` / `setIntProperty` đi qua đúng hai đường đó (`555–560`, `844–845`). [L4, F6]

Probe còn đọc bằng raw ID `557875221` khi AUTO và vẫn nhận **enum `538247429`**, không phải raw `0`. Vì thế không được nhìn `dumpsys` VHAL thấy `0/1/2` rồi viết mapper nhận `0/1/2` cho đầu ra `getIntProperty`; cũng không adapt giá trị thêm lần nữa ở phía Coon. [L4, F2, F6]

Phạm vi đã chứng minh: app riêng cài thông thường có thể đọc/ghi ba lựa chọn trên HU/firmware này, không root, không shared UID, không ký platform, không `pm grant`, không sửa firmware. **Chưa chứng minh fix Coon hoạt động**, chưa thử callback end-to-end từ Coon, chưa thử mất/kết nối lại CarService hoặc race khi thao tác nhanh. Harness chỉ ngủ một giây rồi đọc lại, không phải thiết kế xác nhận async cho sản phẩm.

Sau thử nghiệm, agent điều tra chính đã trả **AUTO**, mở lại **Coon**, rồi gỡ `app.coon.themeprobe`. Không cấp thêm quyền cho Coon và không đổi code Coon trong probe. [L4]

## 6. Hướng sửa tiếp theo — đề xuất, chưa triển khai

1. **Tách selected và effective.** Đọc/ghi selected qua Car property function `538247424`, area `0`, với enum `538247425/538247426/538247429`. Palette vẫn theo `resources.configuration.uiMode`/effective configuration; không tạo preference theme hay scheduler riêng của Coon. [L4, F2, C2–C3]
2. **Quan sát bằng callback Car property, đọc lại khi foreground.** Vendor client có `registerCallback` / `registerListener` và adapt callback event (`CarPropertyManager.java:204–225,261–325`). Đề xuất dùng callback change/error, đọc initial state, đọc lại khi trở về từ panel gốc và khi reconnect; unregister/disconnect đúng lifecycle. Callback mới được kiểm tra ở source, **chưa live-probe contract callback**. [F6]
3. **Chờ xác nhận bất đồng bộ.** Không thay `write(); read() == target` bằng một immediate read tương tự trên Car API. Giữ trạng thái đang chờ; chỉ báo thành công/chuyển selected UI khi callback hoặc readback có giới hạn thời gian xác nhận target. Có timeout, từ chối quyền, unavailable, disconnect và serialize thao tác nhanh; không optimistic giả lập theme nếu hệ thống từ chối. Delay một giây của harness chỉ phục vụ phép đo, không nên trở thành sleep cố định trong app. [C1, P1; khuyến nghị]
4. **Khai báo permission normal đã đo được.** Khi triển khai, thêm `android.car.permission.CAR_EXTERIOR_ENVIRONMENT` vào manifest. Không xin `MODIFY_DAY_NIGHT_MODE`, `CAR_VENDOR_EXTENSION`, chữ ký platform hay shared UID để giải quyết lỗi này. Theo chính sách một IHU689G trong ADR-0019 hiện tại, thiếu quyền hoặc thay đổi contract là lỗi integration cần sửa, không thêm nhánh unavailable/rejected cho firmware khác và không mặc định có quyền. [L2, L4, F5, F7]
5. **Đặt vendor API sau boundary platform.** Dùng stub khớp firmware ở cấu hình `compileOnly`, hoặc reflection có kiểm tra khả dụng như probe; không đóng gói bản implementation `android.car.jar`/adapter để che runtime đã có trên `BOOTCLASSPATH`. Chọn cách cụ thể khi triển khai, kiểm tra overload và lifecycle trên HU, không coi SDK Android chung là contract đủ cho jar vendor này. [L4, F6, P1; khuyến nghị]
6. **Đưa bằng chứng qua quy trình ADR.** [ADR-0019](../adr/0019-system-theme-source-of-truth.md) hiện chỉ định tile đọc/ghi `UiModeManager` và ghi rõ Flyme Auto cần kiểm chứng. Đường selected Car property đề xuất **mâu thuẫn với phần chỉ định API đó**; khi triển khai phải mở lại/cập nhật hoặc thay thế quyết định theo quy trình ADR, không âm thầm đổi code và bỏ qua ADR. Giữ nguyên các nguyên tắc còn phù hợp: hệ thống là nguồn chuẩn, không lưu lựa chọn riêng, không đổi selected trước xác nhận và không vượt quyền. Tài liệu điều tra này không tự thay thế ADR. [C3]

### Tiêu chí hồi quy cho lần triển khai

- AUTO được chọn trên panel gốc vẫn hiện Tự động trong Coon dù effective palette đang tối; kiểm tra cả effective sáng khi có điều kiện.
- Cycle Sáng → Tối → Tự động → Sáng làm panel gốc, enum API và raw VHAL thống nhất; không có log `Night mode locked` từ đường ghi của Coon.
- Đổi mode bên ngoài trong lúc Coon foreground và khi mở lại Coon đều cập nhật selected; palette tiếp tục theo cấu hình hệ thống.
- Callback/readback đến muộn, timeout, error, mất service và nhấn liên tiếp không tạo thành công giả hoặc treo trạng thái chờ.
- Kiểm tra cài mới chỉ với permission normal, không `pm grant`; xác nhận callback, unregister và reconnect trên đúng HU. Ba dòng `PASS` của APK probe không thay cho bộ kiểm tra này.

## 7. Lệnh ADB chỉ đọc để đối chiếu

Các lệnh dưới đây là gợi ý tái kiểm tra **read-only**, không phải bản ghi rằng chúng đã được chạy lại khi viết tài liệu. `$ANDROID_SERIAL` được cấu hình bên ngoài; không ghi địa chỉ kết nối, serial thiết bị hay dump đầy đủ có thông tin riêng tư vào repo.

```sh
adb -s "$ANDROID_SERIAL" shell dumpsys uimode
adb -s "$ANDROID_SERIAL" shell settings get secure ui_night_mode
adb -s "$ANDROID_SERIAL" shell settings get system newNightMode
adb -s "$ANDROID_SERIAL" shell getprop persist.sys.ui_mode
adb -s "$ANDROID_SERIAL" shell getprop persist.sys.avm.DAY_NIGHT_MODE
adb -s "$ANDROID_SERIAL" shell settings get system control_board_manu_holo_start_time
adb -s "$ANDROID_SERIAL" shell settings get system control_board_manu_dark_start_time
adb -s "$ANDROID_SERIAL" shell dumpsys package app.coon
adb -s "$ANDROID_SERIAL" shell dumpsys car_service
adb -s "$ANDROID_SERIAL" logcat -d -v brief -s UiModeManager CoonThemeProbe CAR.SENSOR
```

Chỉ trích dòng mang tín hiệu cần thiết và che dữ liệu nhạy cảm trước khi lưu. Không kèm lệnh set property, cấp quyền, cài APK hay gọi write API trong recipe chỉ đọc này.

## Tham chiếu source cục bộ

### Coon

- **C1:** [SystemThemeDataSource.kt](../../src/main/java/app/coon/feature/home/data/datasource/system/SystemThemeDataSource.kt), dòng `34–82` (manager, read, observer, write), `86–113` (mapping và immediate readback).
- **C2:** [CoonTheme.kt](../../src/main/java/app/coon/core/designsystem/CoonTheme.kt), dòng `56–64` (palette theo effective system theme).
- **C3:** [ADR-0019](../adr/0019-system-theme-source-of-truth.md), dòng `3–5` (nguồn chuẩn, API đang chỉ định, xác nhận trước đổi UI và giới hạn quyền).

### Firmware và harness

Đường dẫn là bản trích xuất cục bộ của phiên điều tra, không phải file được commit; thư mục `/tmp` có thể được dọn sau phiên. Dòng được ghi theo source dịch ngược tại thời điểm đọc.

- **F1:** `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/fragment/display/DisplayViewModel.java:56,160–163,245–249`; `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/AutoFuncId.java:399–403`; `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/data/EnumFuncLiveData.java:45–47,70–73`; `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/databinding/FragmentDisplayBindingImpl.java:638–655`.
- **F2:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/DisplayModule.java:368–370,429–431,522–533,683–693`.
- **F3:** `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/CarNightService.java:43–52,128–146,189–207,343–358,639–742`.
- **F4:** `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/CarPropertyService.java:306–326,329–361`; `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/ICarImpl.java:349–353` (helper `assertPermission` no-op, `hasPermission` luôn `true`).
- **F5:** `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/hal/PropertyHalServiceIds.java:95`; `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/android/hardware/automotive/vehicle/V2_0/VehicleProperty.java:1309` (raw `NIGHT_MODE = 557875221`).
- **F6:** `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/Car.java:263–305,564,605`; `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/hardware/property/CarPropertyManager.java:204–225,261–325,555–560,720–760,813–845`.
- **F7:** Manifest nhị phân trong `/tmp/coon-flyme-theme.O9Jaoy/CarService.apk`, declaration permission ở dòng XML gốc `116`, đọc bằng `/Users/lucle/Library/Android/sdk/build-tools/36.0.0/aapt dump xmltree` (không phải số dòng của source Java).
- **P1:** `/tmp/coon-flyme-theme.O9Jaoy/ThemeProbeActivity.java:20–50` (reflection, enum target, delay/readback, cleanup).
- **P2:** `/tmp/coon-flyme-theme.O9Jaoy/AndroidManifest.xml:1–7` (package riêng, chỉ permission normal nêu trên, không shared UID).

### SHA-256 của artifact firmware

Tự tính bằng `shasum -a 256` trên các file đã đọc; đây là hash **artifact trích xuất**, không phải hash toàn bộ image firmware.

| Artifact trong `/tmp/coon-flyme-theme.O9Jaoy/` | SHA-256 |
|---|---|
| `GeelyAutoSettings.apk` | `caf7ff47872cc1f047974009f2b936ec6a96779e730fea65b9b112e34cdb8261` |
| `AdapterAPI.jar` | `426fb0cda31130718adfd8537801fd4cf307fab733648fc62fbaeb177ef702eb` |
| `AdapterAPIImpl.jar` | `f8c04cf192d0e3bed28a76bdde3ff513a44b89f9b09deb177b7340311ea5bc8e` |
| `CarService.apk` | `28741f93a979ae80d8e1c3a663c58a84f4358afe4658df2183a7271fecce45d3` |
| `android.car.jar` | `b9a8ca5682e735e31d337e94b2d8b20c0b5f099bed7f83e827b97ea035397919` |

## Phạm vi thay đổi và kiểm thử của tài liệu

Chỉ tạo tài liệu research này; không sửa code, manifest, Gradle, test hay ADR. Working tree đã có sẵn thay đổi ở `build.gradle.kts` (`useLibrary("android.car")`) và unit test `SystemThemeDataSourceTest.kt` dùng enum, cùng các thay đổi khác ngoài phạm vi. Chúng không thuộc công việc viết tài liệu này, không được sửa và không được xem là bằng chứng fix đã triển khai.

**Chưa chạy Gradle**, chưa build/test Coon trong bước tài liệu. Kiểm chứng runtime ở đây là APK probe độc lập do agent điều tra chính chạy. Kiểm tra tài liệu đã qua: code fence khép kín, số cột bảng, whitespace, bốn liên kết file nội bộ và năm SHA-256 artifact; hash của bảy file có thay đổi sẵn vẫn giữ nguyên. Các kiểm tra tài liệu này không xác nhận tính đúng đắn của bản sửa Coon tương lai.

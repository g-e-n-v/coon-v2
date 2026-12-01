# Nghiên cứu API Điều hòa IHU689G — chỉ đọc

Thời điểm nghiên cứu: 2026-11-14 (ngày máy làm việc; không lấy timestamp HAL làm ngày hiện tại).

## Kết luận quan trọng

- API mà **APK Điều hòa của xe đang cài** gọi là `android.car.hardware.property.CarPropertyManager`, lấy bằng `android.car.Car.getCarManager("property")`. OEM dùng ID phía ứng dụng dạng `VehiclePropertyIds`, **không thể đánh đồng chúng với ID/raw value trong dump HAL**.
- `android.car.jar` vừa pull từ HU có lớp adapter `IProperWrapper`: GET, SET, config và callback đều có bước đổi ID/area/value. Chỉ dùng hằng AOSP hoặc đọc dump rồi truyền nguyên ID/value sang app sẽ có nguy cơ sai.
- Gió mặt và Gió chân **không có hai cấp tốc độ riêng**. OEM dùng một `HVAC_FAN_SPEED`, một `HVAC_FAN_DIRECTION` biểu diễn tổ hợp mặt/chân/kính. Có thể cùng bật mặt + chân; không độc lập về cấp gió. Đây là bằng chứng tĩnh từ app OEM, chưa phải thử vận hành.
- Làm mát ghế tài/phụ là hai area riêng `1`/`4`; app dùng `356517139`, HAL có `624955434` với range config `0..3`. Chu kỳ OEM `0 → 3 → 2 → 1 → 0` (tắt → cao → vừa → thấp → tắt).
- **Không thử ghi bất kỳ property nào.** `access=3` chỉ chứng minh config quảng bá read/write, không chứng minh lệnh ghi được chấp nhận, tác động vật lý, quyền của Coon hay tương tác AUTO.
- Kết nối HU chuyển sang `closed`, rồi `offline` khi pull AdapterAPIImpl; không reconnect/reboot hay thay đổi cài đặt. Vì vậy mapping triển khai trong AdapterAPIImpl dùng bản có sẵn ở sibling, **chưa xác minh hash bằng bản hiện đang trên HU**. Những hàng có mapping đó được ghi rõ là static, không nâng thành runtime verified.

## Phương pháp và giới hạn an toàn

Đã đọc `/Users/lucle/code/01-personal/coon/AGENTS.md`, `/Users/lucle/code/01-personal/coon/GLOSSARY.md`, `/Users/lucle/code/01-personal/coon/docs/agents/domain.md`, ADR-0026. Skill research đọc từ `/Users/lucle/code/02-opensource/cursor-kit/templates/skills/research/SKILL.md` (không tìm thấy bản trong `.agents` repo); ưu tiên artifact firmware thực hơn tài liệu Internet; đường dẫn báo cáo theo yêu cầu thay vì đường dẫn mặc định của skill.

Lệnh trên HU chỉ gồm `getprop`, `dumpsys car_service`, `pm list packages`, `pm path`, `adb pull`. Không `setprop`, service call, broadcast, launch, install, reboot, root, đổi cài đặt hay điều khiển xe. Không chạy app probe; không gọi getter chủ động ngoài dump được phép. Mọi setter dưới đây là **đọc mã**, không thực thi.

Artifact decompile tạm đặt ngoài repo tại `/tmp/coon-climate-research/`; chỉ tạo báo cáo này trong cây nguồn. Công cụ hệ thống có sẵn `/opt/homebrew/bin/jadx`, phiên bản `1.5.6`. JADX báo 298 lỗi trên APK, 2 lỗi trên adapter; các phương thức được trích ở đây có body đọc được, nhưng không coi toàn bộ decompile là hoàn hảo.

## Nguồn và cách tái kiểm tra

### S1 — HU hiện tại, config + lịch sử event

```sh
adb -s 10.134.10.218:5555 shell getprop ro.product.model
adb -s 10.134.10.218:5555 shell getprop ro.build.display.id
adb -s 10.134.10.218:5555 shell getprop ro.build.version.incremental
adb -s 10.134.10.218:5555 shell dumpsys car_service
adb -s 10.134.10.218:5555 shell pm list packages
adb -s 10.134.10.218:5555 shell pm path com.flyme.auto.hvac
adb -s 10.134.10.218:5555 shell pm path com.android.car
```

Model `IHU689G`, display build `PQ2A.190405.003 test-keys`, incremental `20`. Không đủ để fingerprint toàn bộ vendor firmware. Package HVAC `com.flyme.auto.hvac`, APK `/system/app/GeelyAutoClimate/GeelyAutoClimate.apk`; CarService `/system/priv-app/CarService/CarService.apk`.

Dump có `CarPropertyConfig`, danh sách raw HAL config, lịch sử `lastEvent`. Mục cuối `ALL PropertyValues` **thất bại** tại `0x2840b03d`, area `0xffffffff`: không được coi dump là snapshot đầy đủ/current GET thành công của mọi property. Không đưa dump đầy đủ vào báo cáo vì có thông tin hệ thống không liên quan.

### S2 — APK OEM vừa pull

```sh
adb -s 10.134.10.218:5555 pull /system/app/GeelyAutoClimate/GeelyAutoClimate.apk /tmp/coon-climate-research/GeelyAutoClimate.apk
jadx -d /tmp/coon-climate-research/hvac /tmp/coon-climate-research/GeelyAutoClimate.apk
```

SHA-256 APK: `396c90111abfe9c9a3480ad39636e1d538521a26c24809a5be71f9114ed4768c`.
Manifest `/tmp/coon-climate-research/hvac/resources/AndroidManifest.xml`: versionName `flyme.beta.(AutoClimate)(null)(26020314)(7be0830e9)`; khai báo `android.car.permission.CONTROL_CAR_CLIMATE`, `android.car.permission.CAR_VENDOR_EXTENSION`. Đây là bằng chứng quyền OEM yêu cầu, chưa phải audit quyền thực thi của CarService.

Các nguồn bên dưới đều dưới `/tmp/coon-climate-research/hvac/sources/`:

- `com/flyme/auto/base/car/CarControlManager.java`: `initCar`/`onLifecycleChanged` dòng 103–155; `setValue` 219–242 gọi typed setter thật; `getValue` 245–271 gọi typed getter thật.
- `com/flyme/auto/base/car/PropertyIds.java`: `createPropertyInfo` 51–85 đặt tên, kiểu và ID app; `queryAreaConfig` 158–164 có fallback `{0}` khi không có config — **không lấy fallback này làm area thật**.
- `com/flyme/auto/base/bean/FCarPropertyValues.java`: `setPropertyInner`, `setWithoutCheckProperty`, `setValue` và lambda dòng 1112 đều đi về `CarControlManager.setValue`; `updatePropertyValues` phục vụ đọc lại/đồng bộ.
- `com/flyme/auto/hvac/home/viewmodel/HvacTabViewModel.java`: annotation area/property dòng 68–150; `setFanSpeed` 857; `setPowerSwitch` 876; `setRow1LeftVehicleTemp` 1076, `setRow1RightVehicleTemp` 861; `setClimateAuto` 1080; `setClimateAcSwitch` 1114; các handler gió 1006–1073.
- `com/flyme/auto/hvac/home/viewmodel/SeatTabViewModel.java`: annotation ghế 74–106; `switchVentilationLevel(boolean,int)` 851–884 và `switchVentilationLevel(boolean)` 887–927.
- Ngoài lớp cũ còn có `com/flyme/auto/hvac/car_api/CarMgrImp.java`: `connectCarService`/`getCarManager("property")`, typed getters/setters. APK chứa nhiều nhánh/đời xe; tồn tại mã không tự chứng minh nhánh đó đang được hiển thị hay feature đó được lắp trên xe.

### S3 — framework vừa pull từ HU

```sh
adb -s 10.134.10.218:5555 pull /system/framework/android.car.jar /tmp/coon-climate-research/android.car.jar
jadx -d /tmp/coon-climate-research/car /tmp/coon-climate-research/android.car.jar
```

`/tmp/coon-climate-research/car/sources/android/car/hardware/property/CarPropertyManager.java`: constructor tạo `com.ecarx.xui.adaptapi.car.Car.createProperWrapper`; `getProperty` dòng 723–753 đổi qua `getProperId`, rồi `getFunctionId`/`getAdaptValue`; `setProperty` 813–830 đổi qua `getProperId`/`getProperValue` trước `mService.setProperty`. Callback cũng đổi ID/value. Vì thế không suy area API trực tiếp từ area HAL.

### S4 — adapter có sẵn, chưa chứng minh trùng firmware hiện tại

Input `/Users/lucle/code/01-personal/coolray-lab/extracts/apks/AdapterAPIImpl.jar`, SHA-256 `f8c04cf192d0e3bed28a76bdde3ff513a44b89f9b09deb177b7340311ea5bc8e`.

```sh
jadx -d /tmp/coon-climate-research/adapter /Users/lucle/code/01-personal/coolray-lab/extracts/apks/AdapterAPIImpl.jar
```

Nguồn `/tmp/coon-climate-research/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/NativeModule.java`: mapping ID dòng 498–547; `convertFunctionValueToPropValue` 736 trở đi; `convertPropValueToFunctionValue` nhánh direction 935–955; `covertPropValueToFunctionValue` boolean 1020–1028; `convertToFloatValue`/`convertToIntValue` 1052–1070. `VehicleModules.java` cùng thư mục: `getProperId`, `getAdaptValue`, `getProperValue`; `VehicleModule.java`: typed conversion.

Pull `/system/framework/AdapterAPIImpl.jar` đã thử hai lần nhưng lỗi `connect failed: closed` rồi `device offline`; không có artifact hiện tại để đối chiếu. S4 hữu ích vì raw IDs tồn tại trong S1 và S3 chứng minh cơ chế adapter, nhưng **không đủ để đóng mọi chi tiết area/value hiện tại**.

## Bảng API OEM và config thực đo

Tất cả config S1 được liệt kê dưới đây có `access=3` (read/write quảng bá), `changeMode=1` (on-change), sample min/max `0`. `null`/`0..0` của range không phải domain enum chỉ có 0. “Area OEM” là annotation/call-site trong APK S2; “config HAL” là kết quả dump S1, không phải runtime query qua lớp wrapper trong app.

| Chức năng | ID app OEM (hex / decimal), kiểu | Area OEM | Config thực thấy ở S1 | Mapping S4 tới raw HAL |
|---|---|---|---|---|
| Cấp gió | `0x15400500` / `356517120`, Integer | Tra config khi tích hợp; HVAC dùng `mAirVolume` | Cùng ID: area `117` (`0x75`), **1..7** | `0x2140101f` / `557846559`, Integer; global config không liệt kê area |
| Hướng gió | `0x15400501` / `356517121`, Integer | `1` | Cùng ID: area `117`, 0..0 (không mô tả enum) | `0x21401020` / `557846560`, Integer, global |
| Làm mát ghế | `0x15400513` / `356517139`, Integer | tài `1`, phụ `4` | Không thấy ID app trong config; raw `624955434`: area `1`, `4`, **0..3** | `0x2540102a` / `624955434`, giữ area ghế |
| Power | `0x15200510` / `354419984`, Boolean | `5` (`mPowerSwitch`) | Không thấy ID app; raw `557884965` global Integer. Ngoài ra có **`557846574` / `0x2140102e`** Integer, config liên kết fan speed/direction và area 117; không được nhầm hai ID này | `0x2140a625` / `557884965`, không phải `0x2140102e` |
| Nhiệt độ đặt | `0x15600503` / `358614275`, Float | tài/trái `1`, phụ/phải `4` | Cùng ID: area `49` (`0x31`), `68` (`0x44`), **16..32 °C**; raw `624955446`: area 1/4, Integer, range 0..0 | `0x25401036` / `624955446`, area 1/4 |
| AUTO | `0x1520050a` / `354419978`, Boolean | `1` | Cùng ID: Boolean area `117`; raw global Integer | `0x21401027` / `557846567` |
| A/C | `0x15200505` / `354419973`, Boolean | `117` | Cùng ID: Boolean area `117`; raw global Integer | `0x21401023` / `557846563` |
| Lấy gió trong | `0x15200508` / `354419976`, Boolean | `117` | Cùng ID: Boolean area `117`; raw global Integer | `0x21401026` / `557846566` |
| Khử mờ kính trước tối đa | `0x15200507` / `354419975`, Boolean | `1` | Cùng ID: Boolean area `117`; raw `591400996` Integer, window area `1`, `2` | `0x23401024` / `591400996`, area `1` |
| Sấy kính sau điện | `0x15200514` / `354419988`, Boolean | `2` | Không thấy ID app; raw `591400996` như trên | `0x23401024` / `591400996`, area `2` |

`HVAC_TEMPERATURE_CURRENT` app `358614274` (Float) có trong danh mục OEM nhưng không thấy config tương ứng trong dump chọn lọc. App dùng thêm sensor `ISensor.SENSOR_INNER_TEMP` qua wrapper cho nhiệt độ trong xe; chưa xác minh ID raw cụ thể trong lượt nghiên cứu này. Không lấy nhiệt độ đặt làm nhiệt độ hiện tại.

**Bất nhất cần giữ nguyên trong tài liệu:** area OEM `1/4/5/117` khác config HAL `49/68/117`; wrapper là chỗ giải quyết, không tự “sửa” call-site thành bitmask HAL. Cần query `getCarPropertyConfig` qua framework thật khi có một phiên đọc ứng dụng được cho phép ở đợt sau; lượt này không chạy probe.

## Semantics và bằng chứng setter/getter

### Hướng gió: tổ hợp, không phải cấp bậc độc lập

`HvacTabViewModel.isBlowOn` dòng 967–999 xác định:

| Value phía app | Ý nghĩa | Raw S4 |
|---|---|---|
| 0 | Không bit hướng nào; OEM không cho nút mặt/chân bật từ 0 trong handler đã xem | 7 |
| 1 | Mặt | 0 |
| 2 | Chân | 2 |
| 3 | Mặt + chân | 1 |
| 4 | Kính | 4 |
| 5 | Mặt + kính (logic hiển thị nhận biết) | 5 |
| 6 | Chân + kính | 3 |
| 7 | Mặt + chân + kính (logic hiển thị nhận biết) | 6 |

Đây là bitmask **ở API app**: mặt=1, chân=2, kính=4; raw enum **không phải cùng bitmask**. Không suy mọi tổ hợp đều được xe chấp nhận chỉ vì logic hiển thị hỗ trợ.

Các chuyển trạng thái thật trong mã OEM:

- `onClickFanFaceSwitchMode`: chân `2→3`, mặt+chân `3→2`, kính `4→1`, chân+kính `6→1`.
- `onClickFanLegSwitchMode`: mặt `1→3`, mặt+chân `3→1`, chân+kính `6→4`, kính `4→6`.
- `onClickFanWindowSwitchMode`: mặt `1→4`, chân `2→6`, mặt+chân `3→4`, chân+kính `6→2`.

Do đó không nên thiết kế “gió chân mức 1–7” và “gió mặt mức 1–7” như hai actuator riêng. Nút có thể bật/tắt một tổ hợp có ràng buộc; cấp 1–7 thuộc quạt chung. OEM không đơn thuần XOR mọi bit. `getCurrentBlowMode` chọn `autoFanDirection` khi AUTO bật, còn setter ghi `mFanDirection`; cần giữ phân biệt manual setpoint và hướng AUTO thực tế. Chưa xác minh property raw của `autoFanDirection`, cũng chưa biết đổi hướng có làm AUTO tắt trên xe hay không.

### Làm mát ghế

`SeatTabViewModel`: tài `@PropertyInject(areaId=1, propertyId=356517139)`, phụ area `4`; cùng class có callback cập nhật giá trị từng ghế và setter riêng. `switchVentilationLevel(boolean)` dùng chu kỳ `0→3→2→1→0`; icon `_00`, `_01`, `_02`, `_03` đi theo value. Domain thấp/vừa/cao phù hợp thứ tự tăng 1/2/3 và chu kỳ OEM. Raw config chứng minh hai area độc lập, chưa chứng minh phần cứng làm việc ở tất cả mức.

APK còn có nhánh `switchVentilationLevel2`/icon AUTO value 4 cho cấu hình xe khác. **Không đưa mức 4 vào IHU này:** config đọc được chỉ 0..3. Không nhầm với sưởi ghế `356517131` hay với chức năng auto seat ventilation khác.

### Power / nhiệt độ / quạt / AUTO / A/C / recirc / defrost

- `CarControlManager.setValue` chọn `setFloatProperty`, `setIntProperty`, `setBooleanProperty` theo kiểu; `getValue` dùng các getter cùng kiểu. `FCarPropertyValues` không chỉ là state UI: nó thực sự đi tới manager này.
- Power `setPowerSwitch` ghi `mPowerSwitch`; S4 đổi Boolean true/false thành raw `1/2`. Chưa xác minh lựa chọn giữa raw `0x2140a625` và `0x2140102e` ở bản adapter hiện tại; ưu tiên API OEM, không chọn theo tên raw `HVAC_POWER_ON` đơn thuần.
- Nhiệt độ: setter trái/phải dùng Float. Config S1 16..32, nhưng S4 có **offset 17** và bước 0,5: raw=`(int)((°C−17)*2)`, đọc=`raw*0,5+17`. Đây là bất nhất quan trọng với min config 16; chưa xác nhận LO/HI, 16°C có mã đặc biệt hay mapping đã đổi ở firmware mới. Không khẳng định range hợp lệ để ghi là 16..32 chỉ từ config.
- Quạt: `setFanSpeed(int)` ghi `mAirVolume`; range config 1..7. Không coi 0 là power-off hợp lệ; power là property riêng. AUTO có thể chi phối tốc độ thực.
- AUTO: `setClimateAuto(boolean)` có logic riêng, nếu getter hiện là true thì nhánh đã decompile ghi lại true; **không diễn dịch tên method thành toggle tắt được**. Cần xem thêm nhánh `FanLevel` để biết thao tác thoát AUTO. Property Boolean không đồng nghĩa mọi UX cho phép cả hai chiều.
- A/C: `setClimateAcSwitch` kiểm tra showroom/park constraint và `CarUtils.isFuncActive` trước ghi. Recirc `mAirRecircSwitch` Boolean chỉ gió trong/ngoài; APK còn chức năng recirc AUTO riêng (`IHvac.HVAC_RECIRC_ON_AUTO`), không gộp thành cùng Boolean.
- Defrost trước `HVAC_MAX_DEFROST_ON` khác bit kính trong hướng gió; sau là `HVAC_ELECTRIC_DEFROSTER_ON`. Raw S4 chung `0x23401024`, khác window area 1/2. Không dùng area seat `117` của config app cho raw window.
- S4 xác định raw Boolean read là `value==1`; raw false thường qua conversion mặc định 0, **power false riêng 2**. Vì S4 chưa đối chiếu HU, không cung cấp lệnh ghi raw thực thi.

## Quan sát runtime có sẵn trong dump

Đây là **lastEvent trong lịch sử HAL**, không phải giá trị đọc tức thời, không phải kết quả tác động do nghiên cứu:

| Raw property | Area event | Last event value | Diễn giải có điều kiện theo S4 |
|---|---|---|---|
| `0x2140101f` | 0 | 2 | Cấp quạt 2 |
| `0x21401020` | 0 | 1 | API app 3 = mặt+chân |
| `0x21401023` | 0 | 1 | A/C true |
| `0x21401026` | 0 | 1 | Gió trong true |
| `0x21401027` | 0 | 2 | AUTO false nếu quy tắc `==1` đúng |
| `0x2140a625` | 0 | 1 | Power true |
| `0x23401024` | 2 | 0 | Sấy kính sau false |
| `0x2540102a` | 4 | 0 | Làm mát ghế phụ tắt |
| `0x25401036` | 4 | 10 | 22°C nếu công thức offset17 của S4 đúng |

Event cuối của property theo toàn ID chỉ cho thấy một area; ví dụ ghế phụ không suy ra ghế tài cũng tắt. Không công bố timestamp/định danh cá nhân hay dữ liệu xe không liên quan.

## Bảng confidence

| Nhận định | Mức | Cơ sở / giới hạn |
|---|---|---|
| OEM dùng `CarPropertyManager`, typed setters/getters và wrapper đổi ID/value | Cao | S2 APK hiện tại + S3 JAR hiện tại; static verified |
| Raw IDs, types, access, areas và ranges nêu trong bảng | Cao cho **config** | S1 trực tiếp; không phải thử GET/SET từng property |
| Mặt/chân cùng bật được ở mô hình OEM, chung cấp quạt; app bitmask 1/2/4 | Cao cho semantics mã | `isBlowOn` và handlers của S2; chưa thử phần cứng |
| Ghế tài/phụ area 1/4, range0..3, chu kỳ0→3→2→1→0 | Cao cho config + mã | S1 + S2; chưa write tested |
| Mappings raw direction/Boolean/power/temp | Trung bình | S4 có sẵn, khớp IDs S1 nhưng chưa hash-match firmware |
| Nhiệt độ min16, bước0,5, offset17 là contract hoàn chỉnh | Chưa chốt | Config16..32 khác offset17 ở S4; LO/HI chưa rõ |
| Coon đã có thể ghi mọi chức năng, quyền đủ, xe nhận lệnh | **Chưa xác minh** | Không thực hiện bất kỳ write/test app nào |
| Mọi hướng0..7 / AUTO ghế4 đều được hỗ trợ vật lý | **Không có bằng chứng** | Logic generic APK không thay config/vehicle validation |

## Hướng áp dụng và câu hỏi còn mở

1. Giữ chung link/worker `core/vehicle` theo ADR-0026; thiết kế datasource có typed Float/Boolean khi triển khai, vì interface `readInt/writeInt` hiện có không đủ mô tả toàn bộ API OEM. Báo cáo này không sửa code.
2. Không thiết kế bốn actuator cấp bậc ngang nhau: hai ghế có cấp riêng, mặt/chân là state hướng của cùng quạt. Nếu sản phẩm muốn hai nút cấp gió riêng cần làm rõ UX thay vì giả tạo hai range.
3. Khi HU online trở lại, chỉ cần pull AdapterAPIImpl về và hash/decompile để đóng mapping hiện tại; không cần tác động xe. Chưa rõ module/vendor signal nào được chọn có override `NativeModule` hay không.
4. Cần đối chiếu `getCarPropertyConfig` qua wrapper ở đợt đọc app được chủ xe cho phép để chốt area app hợp lệ và support status; lượt này chỉ `dumpsys`, không launch/probe.
5. Chưa chốt contract nhiệt độ LO/HI, offset17 vs min16, bước điều chỉnh thực tế, đồng bộ trái/phải và việc xe có thật hai zone độc lập hay app chỉ generic.
6. Chưa chốt hướng AUTO property, tốc độ feedback vs setpoint, đổi hướng/cấp quạt có thoát AUTO hay bật power không; không suy tác dụng phụ từ tên setter.
7. Chưa audit permission checks CarService/HAL đối với UID Coon và raw vendor IDs; manifest OEM chỉ là đầu mối. Không có tuyên bố write tested.
8. Chưa xác nhận state/fault/availability khi ACC thay đổi, giữ/restore sau power-off, timeout event hay actuator vật lý. Mọi xác nhận ghi xe phải là một công việc riêng với quyền rõ ràng, không thuộc nghiên cứu này.

## Cập nhật nghiệm thu runtime — 17/11/2026

Đã xác minh trên HU thật (10.21.234.218) qua card Điều hòa của Coon:

- Hướng gió app `356517121` dùng **area `1`** (không phải 117 như config CarService liệt kê). Callback đổi giá trị trả đúng app ID + area 1, giá trị bitmask app (3 = mặt+chân, 2 = chân) khớp bảng `isBlowOn`.
- GET làm mát ghế `356517139` area 1/4 xác nhận hoạt động; trạng thái đo được 0 (tắt).
- SET `356517121` area 1 được xe chấp nhận: 3→2→3 qua callback trong ~0,2 s, GUI Flyme phản ánh cùng giá trị; cấu hình gốc đã trả về 3.
- SET làm mát ghế và mọi tổ hợp khác vẫn chưa nghiệm thu tác động vật lý; cấp quạt, nhiệt độ, AUTO, power chưa được chạm tới.

# Vehicle status card — API thực trên IHU689G

## Phạm vi và mức chắc chắn

Khảo sát ngày 2026-11-09, chỉ đọc qua ADB trên IHU689G đang kết nối. Không cài/chạy probe mới, không gọi setter, không đổi trạng thái xe, không root/remount/cấp quyền. Chỉ file tài liệu này được tạo; không sửa runtime, driving modes hoặc GLOSSARY.

**Kết luận quan trọng:** firmware có đủ *candidate API* cho bốn bánh, range, fuel percentage, odometer và average fuel. Nhưng **chưa chứng minh Coon UID đọc được toàn bộ**, chưa xác nhận fuel percentage đúng với bình nhiên liệu xe này, và chưa có số đọc live average/odometer/fuel trong các event được dump. Không biến “property được khai báo” thành “đã đọc thành công”. Đặc biệt `android.car` ở đây có adapter vendor: ID/type/value ở app không giống raw VHAL. [D1–D4, F1–F6]

Nguồn chính là firmware đang cài, không phải SDK AAOS mới. Các cây decompile có sẵn từ khảo sát theme được tái sử dụng **sau khi đối chiếu SHA-256 trực tiếp với device**. Decompile là bằng chứng implementation, không thay kiểm thử end-to-end. không sử dụng documentation MCP trong phiên khảo sát con; đã thử đọc trang official Android `https://developer.android.com/reference/android/car/VehiclePropertyIds#TIRE_PRESSURE`, nhưng nội dung trả về không có phần contract cần thiết, nên không dùng làm bằng chứng cho đơn vị/permission firmware.

## 1. Contract ứng viên — phân biệt app API và raw

| Chỉ số | ID app/vendor đề xuất khảo sát | Raw VHAL thực | Area | Type và conversion đã thấy trong source |
|---|---|---|---|---|
| Áp suất bốn bánh | `392168201` (`0x17600309`, `TIRE_PRESSURE`) | **Không phải chỉ property chuẩn cùng ID**: adapter intercept và đọc `557884502/503/504/505` (`0x2140a456/457/458/459`) | App `1=FL`, `2=FR`, `4=RL`, `8=RR`; từng raw signal area `0` | Raw `Integer`; adapter `Float = raw * 1.373f`. Đây là giá trị ứng viên kPa, cần đối chiếu panel trước nghiệm thu. [D1,D2,F2,F5] |
| Range | `291504904` (`VehiclePropertyIds.RANGE_REMAINING`) | `289407752` / `0x11400308` | `0` | Raw `Integer`, app `Float = raw * 1.0f`, ứng viên km; không chia 1000 theo API Android hiện đại. [D1,D2,F2] |
| Odometer | `291504644` (`VehiclePropertyIds.PERF_ODOMETER`) | `289407492` / `0x11400204` | `0` | Raw `Integer`, app `Float = raw * 0.1f`, ứng viên km. Raw `16777215` được adapter biến thành `1.0E-5f`, không phải một odometer hợp lệ. [D1,F2] |
| Fuel percentage | `4211968` (`IVirtualSensor.TYPE_FUEL_PERCENTAGE`) | `557885166` / `0x2140a6ee` (`ED_FUEL_PERCENTAGE`) | `0` | Raw `Integer`; **app Integer**, `int(((raw * 0.5f) / 60.0f) * 100.0f)`, clamp 0..100; raw `255` → 0. Contract hardcode dung tích 60 L, **chưa xác nhận đúng Coolray này**. [D1,F3,F4] |
| Average fuel | `4194560` (`IVirtualSensor.TYPE_AVG_FUEL_CONSUMPTION`) | `658548325` / `0x2740a665` | **`1` hoặc `2`, không mặc định `0`** | Raw `Integer`, app `Float = raw * 0.1f`; raw >=200 → -1 hoặc 0 theo platform feature. Cần chốt trip/average nào và đơn vị hiện hành trước ghi nhãn L/100km. [D1,F6,F7] |

Các nhãn km/kPa ở trên là contract ứng viên từ tên sensor, hệ số adapter và cấu hình min/max; **chưa đối chiếu số hiển thị trên panel hoặc tài liệu tín hiệu CAN** trong phiên này. Không double-convert đầu ra app đã adapt. Ví dụ áp suất raw 187 → khoảng 256.751, không nhân 1.373 lần nữa sau `CarPropertyManager`.

### Bẫy quan trọng: tire API bị intercept

`NativeModule.isIntercept` trả true cho `392168201`; `getProperty` đổi area bánh thành một trong bốn signal riêng rồi đọc thông qua `VehicleSignalManager`. `CarPropertyManager.getProperty` có nhánh trả adapter trực tiếp khi intercept; không thể suy ra contract app chỉ từ config raw `392168201`. Config chuẩn vẫn xuất hiện trên device với Float, bốn area và min/max 100..300, nhưng **đường client vendor thực đi qua signal `TPMSPRESSURE_*`**. [F1:720–750; F2:179–184,315–342,555–570; D1]

### Fuel: không dùng FUEL_LEVEL như phần trăm

Device cũng khai báo `291504903` (`0x11600307`, `FUEL_LEVEL`) Float/global/read-only. Không có bằng chứng trong phiên này rằng giá trị đó là phần trăm. Không lấy field này làm `%`, không tính theo dung tích phỏng đoán. Candidate `TYPE_FUEL_PERCENTAGE` có adapter explicit nhưng công thức 60 L và invalid→0 là một prerequisite cần xác minh, không phải lý do để chấp nhận 0 như “hết xăng”. [D1,F3,F4]

### Average: chọn area và đơn vị

Firmware config average có hai area `1,2`; adapter giữ mapping area và scale 0.1. Integration Settings có `thisTripConsume(...,2)` và `subTripConsume(...,1)`: bằng chứng tốt rằng 2 là chuyến hiện tại, 1 là subtotal, **không phải vị trí bánh dù raw ID dùng area-type wheel**. Coon cần quyết định muốn số nào; không tự chọn area 0. [F6:265–277,373–382; F7:77–82]

`IUnits.FUNC_UNIT_AVG_FUEL=620822784`, `UNIT_AVG_FUEL_L_100KM=620822785`, `KM_L=620822786`, `US_MPG=620822787`, `UK_MPG=620822788`; `DisplayModule` map enum ↔ raw unit values `1,2,4,3`. Device có `AVERAGE_FUEL_CONSUMPTION_UNIT=557885030` (`0x2140a666`) Integer/global. **Chưa xác nhận mapping ID function→raw unit trong adapter**, chưa có current unit read, và chưa biết ECU đổi giá trị hay chỉ đổi hiển thị khi unit khác. Vì vậy không khẳng định raw×0.1 luôn là L/100km. Không đổi setting đơn vị xe để kiểm thử. [D1,F8]

## 2. Bằng chứng live đã thu được

### D1 — bounded/filter `dumpsys car_service`

Lệnh `adb shell dumpsys car_service --help` trả `Commands not supported in user`; không thử command ghi hay service transaction. Dùng dump mặc định và lọc ngay trên host, giới hạn số dòng; không lưu dump đầy đủ/identifier.

Config đã quan sát:

- `392168201`: access=1, changeMode=1, areaType=6, Float, areas 1/2/4/8, min/max 100.0/300.0, sample min/max 1/2.
- `557884502..505`: access=3, changeMode=1, areaType=0, Integer, sample min/max 0/0.
- `289407752`: access=3, changeMode=1, global Integer, sample min/max 1/2.
- `289407492`: access=1, changeMode=1, global Integer, sample min/max 0/10.
- `291504903`: access=1, changeMode=1, global Float, sample min/max 0/100.
- `557885166`, `557885030`: access=3, changeMode=1, global Integer, sample min/max 0/0.
- `658548325`: access=3, changeMode=1, areaType=6, Integer, areas 1/2, sample min/max 0/0.

Access=3 chỉ là capability firmware, **không phải đề nghị ghi**. Tất cả integration nghiên cứu ở đây chỉ GET/observe.

### D2 — cached last events, không phải fresh GET

Dump có tên và last event:

```text
0x2140a456 TPMSPRESSURE_FL area=0 int32=[187]
0x2140a457 TPMSPRESSURE_FR area=0 int32=[194]
0x2140a458 TPMSPRESSURE_RL area=0 int32=[182]
0x2140a459 TPMSPRESSURE_RR area=0 int32=[193]
0x11400308 RANGE_REMAINING area=0 int32=[563] (lần sau [562])
```

Đây là cache event của service, có thể cũ; không dùng nó chứng minh data freshness, xe đang chạy hay pressure đang được Coon đọc. Candidate pressure sau scale: FL≈256.751, FR≈266.362, RL≈249.886, RR≈264.989 kPa. **Không thấy last event tương ứng fuel percentage/average/odometer/unit trong output đã lọc**; không có nghĩa các property đó không hoạt động.

### D3 — service và artifact

`dumpsys -l` có `car_service`, `ecarx_core`, `ecarxappservice`. `/system/framework` có `android.car.jar`, `AdapterAPI.jar`, `AdapterAPIImpl.jar`, `car-frameworks-service.jar`, `services.ecarx.jar`.

`pm path` xác nhận service APK:

- `com.ecarx.eas.carservice` → `/system/app/GeelyXSFCarService/GeelyXSFCarService.apk`
- `com.ecarx.sdk.openapi` → `/system/app/XSFEASCoreService/XSFEASCoreService.apk`
- `ecarx.automotive.openapi` → `/system/app/DimService/DimService.apk`

Không decompile thêm các APK service này: client jar và CarService hiện có đã cho mapping cụ thể; các service khác chưa được chứng minh cần cho read path.

SHA-256 live bằng `adb shell sha256sum ...`, so với `shasum -a 256` các bản local: **khớp cả bốn**:

| Artifact | SHA-256 |
|---|---|
| `/system/framework/android.car.jar` | `b9a8ca5682e735e31d337e94b2d8b20c0b5f099bed7f83e827b97ea035397919` |
| `/system/framework/AdapterAPI.jar` | `426fb0cda31130718adfd8537801fd4cf307fab733648fc62fbaeb177ef702eb` |
| `/system/framework/AdapterAPIImpl.jar` | `f8c04cf192d0e3bed28a76bdde3ff513a44b89f9b09deb177b7340311ea5bc8e` |
| `/system/priv-app/CarService/CarService.apk` | `28741f93a979ae80d8e1c3a663c58a84f4358afe4658df2183a7271fecce45d3` |

### D4 — permission và app.coon

`dumpsys package app.coon` cho thấy requested/granted `CAR_EXTERIOR_ENVIRONMENT`; không có `CAR_TIRES`, `CAR_MILEAGE`, `CAR_ENERGY`, `CAR_VENDOR_EXTENSION` trong requested permissions. Không thay đổi grant.

Live package declaration của `com.android.car`: `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION` = `signature|privileged`; `CAR_ENERGY` = `dangerous`.

CarService source map raw odometer→CAR_MILEAGE; raw range và FUEL_LEVEL→CAR_ENERGY; raw chuẩn TIRE_PRESSURE→CAR_TIRES. `insertVendorProperty` mặc định thêm CAR_VENDOR_EXTENSION cho các vendor/system group chưa có mapping (bao gồm candidate signal riêng nếu không có override). [F9:75,82,88–89,112–132]

**Không kết luận “Coon bị chặn” hoặc “Coon chắc chắn đọc được” chỉ từ declaration.** Trong đúng CarService APK đã hash, `ICarImpl.assertPermission(Context,String)` body rỗng, `hasPermission` trả true; tài liệu theme trước đó cũng lưu ý khác biệt này. Đây là quan sát source firmware, không phải hướng dẫn bypass. Không dựa vào thiếu enforcement làm thiết kế quyền, không gọi private API/binder để vượt kiểm tra; cần chủ thiết bị/OEM xác nhận con đường SDK được hỗ trợ và kiểm tra GET/callback dưới UID Coon. Không có app-UID test nào được chạy trong nhiệm vụ read-only này. [F10:349–353; D4]

## 3. Read/callback lifecycle — source verified, chưa live verify

Candidate public surface của đúng vendor runtime:

```java
Car car = Car.createCar(context); // hoặc overload async đúng jar
CarPropertyManager manager = (CarPropertyManager) car.getCarManager("property");
// GET ứng viên, chưa được chạy dưới app.coon trong khảo sát này:
manager.getProperty(Float.class, 291504904, 0); // range, adapted
manager.getProperty(Float.class, 291504644, 0); // odo, adapted
manager.getProperty(Float.class, 392168201, wheelArea); // intercept tire
manager.getProperty(Integer.class, 4211968, 0); // fuel percentage
manager.getProperty(Float.class, 4194560, tripArea); // 1 hoặc 2
manager.registerCallback(callback, functionId, 0f);
// owner teardown:
manager.unregisterCallback(callback);
car.disconnect();
```

Đây là mô tả API nghiên cứu, **không phải code đã đủ điều kiện đưa vào sản phẩm**. Dùng `getProperty` thay convenience `getFloatProperty` khi cần giữ status/timestamp/null: convenience getter trả 0 khi không có `CarPropertyValue`, có thể che dữ liệu không hợp lệ. `CarPropertyValue` phải được kiểm tra status và tuổi dữ liệu; các sentinel đã bị vendor biến đổi cần quy tắc được xác nhận riêng. [F1:550–552,720–764]

- `registerCallback(CarPropertyEventCallback,int,float)` và `unregisterCallback(callback)`/`unregisterCallback(callback,int)` có thật; callback có change/error. Đăng ký dùng function ID; manager tự map sang raw, callback tự adapt ID/area/value. **Không lọc event bằng raw ID khi đã đăng ký function ID.** [F1:204–238,291–325,362–395]
- Tire intercept đăng ký bốn raw signals một lần và remap về `392168201` với area bánh. Cần kiểm tra unregister của nhánh intercept và không bị nhân listener qua start/stop; chưa đo leak/callback thực. [F2:193–212,660–674]
- Đề xuất theo architecture Coon: tạo/kết nối nguồn khi foreground và service ready; register rồi initial GET có guard race; onStop unregister; onDestroy/release disconnect; reconnect phải re-register và re-read; marshal UI về main, generation guard bỏ event muộn. Không polling nền. Đây là **yêu cầu thiết kế**, không phải behavior đã test của SDK.
- Không bundle implementation jar vào APK; nếu triển khai, xác minh compile-only stubs hoặc public reflection và classpath đúng device. Tài liệu theme đã có evidence runtime jar trên bootclasspath; lệnh `printenv BOOTCLASSPATH` của phiên này không trả bằng chứng bổ sung.

## 4. Prerequisite còn thiếu trước runtime implementation

1. Xác nhận đường SDK public và quyền được OEM/chủ thiết bị cho phép; GET + callback đúng UID `app.coon` cần được kiểm thử trong một nhiệm vụ được phép cài/chạy build. Không dùng shell UID làm bằng chứng thay app UID; không thử bypass permission.
2. Đối chiếu bốn pressure/odo/range với panel xe, giữ đơn vị kPa/km đúng; xác nhận invalid TPMS (mất sensor/chưa thu được data) không hiển thị như pressure hợp lệ.
3. Xác minh `TYPE_FUEL_PERCENTAGE` thật sự có data trên xe xăng này; công thức 60 L có đúng model/config hay không; phân biệt raw invalid 255 với 0% sau adapter. Không có đủ evidence để chọn nguồn fuel cuối cùng.
4. Chốt average trip area 1 hay 2 theo UX; đọc current unit, xác minh ID mapping unit và L/100km hay conversion cần thiết; xác minh sentinel >=200 không được coi là consumption 0.
5. Test initial callback, external changes tự nhiên, start/stop nhiều lần, disconnect/reconnect và late result. Không đổi xe/setting chỉ để tạo event trong khảo sát read-only.

## 5. Lệnh tái kiểm tra read-only, có giới hạn output

Trong phiên này chỉ có một device ADB; lệnh đã dùng `adb shell`. Khi chạy lại dùng `adb -s "$ANDROID_SERIAL"` nếu có nhiều device. Không ghi serial/IP/VIN vào evidence.

```sh
adb shell 'dumpsys -l | toybox grep -E "car|ecarx"'
adb shell 'ls /system/framework | toybox grep -Ei "car|adapter|geely"'
adb shell 'dumpsys car_service --help'
# Config + signal/event đã chọn, không lưu dump thô:
adb shell dumpsys car_service | python3 -c '
import re,sys
p=r"mPropertyId=(392168201|289407492|289407752|658548325|557885030|557885166|291504903|55788450[2-5])|0x(2140a45[6-9]|2740a665|2140a666|2140a6ee|11400204|11400308|11600307|17600309)"
n=0
for line in sys.stdin:
 if re.search(p,line,re.I):
  print(line.rstrip()); n+=1
  if n>=100: break'
adb shell 'dumpsys package app.coon' | sed -n '/requested permissions:/,/User 0:/p' | sed -n '1,65p'
# Chỉ declaration cần thiết, không dump cả package vào repo:
adb shell 'dumpsys package com.android.car' | python3 -c '
import re,sys
n=0
for l in sys.stdin:
 if re.search(r"CAR_(TIRES|MILEAGE|ENERGY|VENDOR_EXTENSION).*prot=",l):
  print(l.rstrip()); n+=1
  if n>=12: break'
```

## 6. Evidence source index (absolute local paths)

Các source là bản JADX có sẵn, không được commit vào repo. Prefix `B = /tmp/coon-flyme-theme.O9Jaoy`. Hash artifact đã xác nhận ở D3; line references để tái kiểm tra, không phải nguồn Internet bền vững.

- **F1:** `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/hardware/property/CarPropertyManager.java` — get/adapt, callbacks, unregister.
- **F2:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/NativeModule.java` — tire intercept 179–212, get 315–342, function→raw 477–488/555–570, raw→function 586–591/660–674, scales/sentinels 997–1040.
- **F3:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/PHEVModule.java` — fuel helper 915–921, mapping 967–969/1315–1317.
- **F4:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/vehicle/VehicleHelper.java:245–256` — percentage formula.
- **F5:** `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/VehicleAreaWheel.java` — FL/FR/RL/RR bit constants 1/2/4/8.
- **F6:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/TripModule.java:265–277,373–382,452–487` — average mapping/scale.
- **F7:** `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/dialog/trip/TripStatisticsViewModel.java:77–82`; `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/AutoFuncId.java:524–528` — existing Flyme integration. Settings APK hash was **not** reverified live in this task; use as supporting evidence, not dispositive device behavior.
- **F8:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/vehicle/IUnits.java`; `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/DisplayModule.java:576–587,725–736` — fuel units values only, ID mapping unresolved.
- **F9:** `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/hal/PropertyHalServiceIds.java` — permission mapping/default insertion.
- **F10:** `/tmp/coon-flyme-theme.O9Jaoy/carservice/sources/com/android/car/ICarImpl.java:349–353` — helper behavior, not authorization to circumvent permissions.
- Context read first: `/Users/lucle/code/01-personal/coon/docs/architecture.md`, `/Users/lucle/code/01-personal/coon/docs/IHU689G.md`, `/Users/lucle/code/01-personal/coon/docs/research/flyme-auto-theme-integration.md`; skills `/Users/lucle/code/01-personal/coon/.agents/skills/research/SKILL.md` và `/Users/lucle/code/01-personal/coon/.agents/skills/android-kotlin/SKILL.md`.


## Kiểm chứng trong app Coon, 2026-11-09

Sau khảo sát, bản debug đã được cài và chạy trên HU, với các permission khai báo trong manifest. `CAR_INFO` được cấp lúc cài; `CAR_ENERGY` được cấp qua hộp thoại runtime chuẩn của hệ thống. Không dùng root, cấp quyền đặc quyền hoặc bỏ kiểm tra quyền.

Log `CoonVehicleStatus` từ process `app.coon` xác nhận:

- `291504904` (range), area 0: GET và callback trả `status=0`, timestamp `133878256720316`, Float `546.0`. Đường đọc và callback dưới UID app hoạt động. Đã xác minh đơn vị km qua đúng Settings APK hash ở D5: `AutoFuncId.java:527`, `MyCarViewModel.java:36–37` đọc cùng ID; `FragmentMyCarBindingImpl.java:2397` đưa Float thẳng vào `BinderAdapter.setFloat2IntText` (`BinderAdapter.java:198–205`, chỉ cast int, không đổi đơn vị). Layout `res/qZ.xml` của APK đặt range cạnh string `0x7f1102af` (`km_other`) có giá trị `km`, xác minh bằng `aapt2 dump resources` và `aapt2 dump xmltree`. Gate range km đã bật; không chia 1000.
- `291504903` (fuel level) và `291504388` (capacity), area 0: `status=3`, timestamp `0`, Float `15000.0`. Đây không phải dữ liệu hợp lệ; không lấy 15000 làm dung tích hoặc nhiên liệu.
- `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION` không được cấp cho bản cài hiện tại. Datasource chặn trước GET và ghi rõ lỗi quyền; chưa kiểm chứng giá trị của lốp, ODO, fuel percentage hay average dưới UID app.
- Thẻ C2 đã render trên HU với `--` cho dữ liệu chưa xác minh hoặc thiếu quyền. Chưa nghiệm thu tích hợp đầy đủ dữ liệu thật.

Lệnh tái kiểm tra: `adb shell dumpsys package app.coon` (chỉ phần permission), `adb logcat -v brief -s CoonVehicleStatus:*`, cùng build debug đang chạy. Timestamp là timestamp property, không phải thời điểm nhận callback; callback lặp cùng timestamp không chứng minh tín hiệu mới.

## 7. Khảo sát bổ sung read-only: Settings đúng firmware, fuel và units

Phần này bổ sung/thu hẹp các candidate ở trên, không tuyên bố đã chạy GET dưới UID app. Không cài APK, không mở panel, không đổi setting hay vehicle property. Không sử dụng documentation MCP trong phiên khảo sát con; behavior vendor lấy từ firmware.

### 7.1 Xác minh Settings APK và flavor

**D5:** `adb shell pm path com.flyme.auto.settings` trả `/system/app/GeelyAutoSettings/GeelyAutoSettings.apk`. `adb shell sha256sum` file đó và `shasum -a 256 /tmp/coon-flyme-theme.O9Jaoy/GeelyAutoSettings.apk` cùng trả:

```text
caf7ff47872cc1f047974009f2b936ec6a96779e730fea65b9b112e34cdb8261
```

Như vậy giới hạn “Settings hash chưa xác minh” ở F7 đã được giải quyết. `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/BuildConfig.java:43` và `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/BuildConfig.java:8` ghi `FLAVOR="sx11a5lv"`. `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/utils/CommonUtils.java:86–94` so `inFlavor` với literal này.

### 7.2 Module tên PHEV không đồng nghĩa chỉ chọn cho xe PHEV

**F11:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/VehicleModules.java:84–129,144–150` khởi tạo danh sách module cố định, bao gồm Native rồi PHEV, Sensor, Display và Trip. `getVehicleModule(function)` chọn **module đầu tiên có `validFunctionId(function)`**, không có điều kiện vehicle fuel type trong đoạn chọn này. Native/ADAS đứng trước không khai báo `4211968`; PHEV khai báo nó và raw `557885166`. Vì vậy trên implementation này, tên `PHEVModule` **không đủ để loại bỏ** `TYPE_FUEL_PERCENTAGE` cho xe xăng. Đồng thời routing đó **không chứng minh tín hiệu có dữ liệu/đúng dung tích**.

`/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/VehicleSignalManager.java:136–139` trực tiếp dùng `new VehicleHelper()`, không chọn helper riêng theo petrol/PHEV tại đây. Công thức 60 L đã ghi ở F4 là helper thực được tạo trong jar này, không phải một helper PHEV khác được suy đoán.

### 7.3 Nguồn fuel ICE và capacity thực sự expose được

**D6:** dump được lọc lại chỉ cho config/property fuel và capacity xác nhận:

```text
INFO_FUEL_CAPACITY 291504388 / 0x11600104
  Float, area 0, access 1, changeMode 0 (static)
FUEL_LEVEL 291504903 / 0x11600307
  Float, area 0, access 1, changeMode 1
ED_FUEL_PERCENTAGE 557885166 / 0x2140a6ee
  Integer, area 0 (config đã có ở D1)
```

**F12:** `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/CarInfoManager.java:50–53` có public `getFuelCapacity()` gọi `getProperty(Float.class,291504388,0)`. Mapping permission là CAR_INFO (normal theo declaration đã khảo sát), không phải CAR_VENDOR_EXTENSION. `/tmp/coon-flyme-theme.O9Jaoy/car-client/sources/android/car/hardware/CarSensorEvent.java:199–218` có `FuelLevelData.level`; nó lấy float nguyên trạng từ sensor `291504903`, chỉ đổi negative/null thành -1, **không ghi đơn vị hay đổi thành percentage** trong method này.

Tìm references trong toàn bộ cây source client/adapter/CarService không thấy conversion riêng cho `291504903` hoặc conversion capacity; `VehicleModules.java:459–466,491–525` giữ ID/value nếu không có module xử lý. Do đó có **native candidate fuel level + capacity public**, nhưng **chưa có bằng chứng giá trị/đơn vị thực trên HU** để cho phép phép chia level/capacity tạo `%`. Không tìm thấy fuel-level/percentage consumer trong source `com.flyme.auto` của Settings; Settings có trip fuel consumption và fuel-door control, không thể dùng nó để xác nhận gauge fuel percentage.

Không thấy last event cho fuel level, fuel percentage hoặc capacity trong lần dump lọc; static capacity không có event là điều không bất thường, nhưng giá trị capacity **vẫn chưa biết**, không lấy số 60 từ helper làm kết quả GET. Không khẳng định bình xe 60 L. Nếu cả hai public candidates trả dữ liệu hợp lệ, vẫn cần đối chiếu đơn vị/giá trị với nguồn xe trước chọn công thức. **Fuel source cuối cùng chưa được chốt.**

### 7.4 Average units: đã tìm thấy một API mapping thiếu, không thể gọi function ID như raw unit

**F13:** `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/DisplayModule.java:354–415` không có case `620822784` trong `convertFunctionIDToPropID`; `/tmp/coon-flyme-theme.O9Jaoy/adapter/sources/com/ecarx/xui/adaptapi/car/impl/vehicle/VehicleModule.java:607–619` fallback thành `[function,zone]` khi mapping rỗng. `VehicleHelper.handlerFeatureId` cũng không bắt unit function này. Vì vậy dù module có enum value-conversion, **`getProperty(Integer.class,620822784,0)` không được source này map sang `557885030`**; không đề xuất call đó như API unit hoạt động. Không thấy reverse raw-unit mapping trong DisplayModule; đọc raw unit `557885030` nếu được hỗ trợ sẽ cần xác minh ý nghĩa raw độc lập, không mặc nhiên nhận enum `620822785`.

**D7:** `dumpsys car_service` xác nhận `557885030/0x2140a666` tồn tại, nhưng không có `lastEvent` cho nó trong output lọc; **không lấy được current cached unit**. Bounded `logcat -d -t 1200 -v brief -s AutoFuncImpl:I TireValueTextView:I TirePressureWidget:I VehicleModules:D TripModule:D NativeModule:D`, lọc fuel/unit/tire value, cũng không có dòng liên quan. Không dùng arbitrary binder transaction hoặc VHAL debug option để cố lấy giá trị.

**F14, bằng chứng consumer đúng APK:** `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/dialog/trip/TripStatisticsViewModel.java:77–82` trên flavor `sx11a5lv` chọn `AutoFuncId.TRIP_DI_FUEL_CONSUMPTION`, không chọn nhánh flavor SX21A2/FX11A2E02. Cả hai enum mang numeric ID `4194560` nhưng `idType` khác (`2` so với `3`, xem AutoFuncId:524–525), nên không gọi chúng là hoàn toàn đồng nghĩa ở wrapper Settings. Consumer thực dùng wrapper `getWrappedPropertyId(idType,id)`; raw mapping cuối cùng của wrapper Settings chưa được lần ra bằng source đang có. `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/databinding/LayoutDialogTripStatisticsBindingImpl.java:1289–1309,1334,1350,1362` **hardcode nhãn `L/100km`**, không đọc unit function tại các nhánh render đó. `TripStatisticsViewModel.java:119–121` format `Locale.US,"%.1f"`; unavailable render `-- L/100km`.

Điều đã giải quyết: **UI Settings của đúng firmware dùng L/100km, một chữ số thập phân cho average trip**. Điều chưa giải quyết: current raw unit, semantics ECU có phụ thuộc unit hay không, wrapper cuối cùng cho idType 2. Không biến nhãn UI hardcode thành bằng chứng ECU không đổi đơn vị.

### 7.5 TPMS invalid và formatting gốc đã rõ hơn

**F15:** `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/widget/TireValueTextView.java:64–103` (RightView cùng logic):

- Float `<0` hoặc `>350` → chuỗi `R.string.none`.
- Unit kPa → `DecimalFormat("#")`, HALF_UP; unit không kPa → `String.format("%.1f",f)`.
- Nhãn unit là `bar` khi enum BAR, còn lại `kpa`.
- `TIRE_PRESSURE_NUMERICAL_STATE` unusual chỉ đổi màu đỏ; không tự xóa số.

`/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/settings/receiver/TirePressureWidget.java:124–159` khác nhẹ: **floor giá trị trước format**, ngoài 0..350 → `--`. Coon cần chọn quy tắc rounding sản phẩm, không nói hai consumer gốc hoàn toàn nhất quán.

`/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/AutoFuncId.java:424–426` định nghĩa tire unit bằng **placeholder ID `999999999`, idType=5**, kPa enum `112`, bar `114`. `/tmp/coon-flyme-theme.O9Jaoy/settings/sources/com/flyme/auto/api/ECarXAdaptApi/AutoFuncImpl.java:344–380,424–427,614–625` đưa idType=5 thẳng vào property ID và trả default khi GET fail/null; tire consumer truyền default kPa. Vì vậy không lấy default kPa của Settings làm current VHAL unit read. Tuy nhiên formatter gốc trực tiếp gắn kPa vào float, củng cố interpretation rằng output tire Float adapter là kPa; không thấy Settings chia 100 để tạo bar trong các formatter này.

**Raw invalid:** F2 `NativeModule.java:1035–1040` nhân mọi raw TPMS Integer với 1.373, **không có sentinel branch** ở conversion này. Ví dụ raw 255 về số học là 350.115, bị filter `>350` của Settings che; đây là hệ quả source, **không phải bằng chứng spec rằng 255 là invalid duy nhất**. Raw 0 vẫn hiển thị 0; không tự coi 0 là valid pressure hoặc invalid sentinel khi chưa có contract. State `5260288` có nguồn cảnh báo riêng, không thay thế freshness/status của pressure. Chưa có sensor fault thực được quan sát, không tạo fault để thử.

### 7.6 Phân loại việc còn lại

**Cần app-UID read-only probe được phép (không thực hiện ở đây):** GET status/type/timestamp và callback cho tire/range/odo; GET native fuel level `291504903`, static capacity `291504388`, adapted fuel percentage `4211968`; GET average areas 1/2 và raw unit `557885030`; xác nhận wrapper Settings idType 2 nếu cần bám hoàn toàn API của panel; test cleanup/reconnect. Probe trả giá trị chưa tự chứng minh fuel unit/capacity đúng xe: vẫn cần đối chiếu panel hoặc tài liệu OEM, không suy đoán.

**Quyết định sản phẩm:** average subtotal (area 1 theo consumer Settings) hay current trip (area 2); cách round pressure (màn Settings HALF_UP so với widget floor); hiển thị dữ liệu stale/invalid rõ ràng. Không phải quyết định sản phẩm: tự chọn 60 L, tự đoán fuel level unit, coi missing unit là L/100km, hoặc bỏ kiểm tra quyền.

**Commands bổ sung đã chạy, read-only:** `pm path`, SHA-256 hai phía như D5; `dumpsys car_service` được host-filter theo `291504388|0x11600104|FUEL|0x2140a666|0x2140a6ee|0x2740a665|0x11600307`, tối đa 65 dòng; kiểm tra tên file trong `/vendor/etc` và `/system/etc` theo car/vehicle/vhal; grep có giới hạn fuel/oil/capacity/tpms/consumption trong `/system/etc/ecarx_local_config_file` không có output; `lshal` lọc automotive.vehicle xác nhận IVehicle/default. Không có giá trị fuel/capacity/unit được bịa thêm từ các lệnh không trả data.

## 8. Cập nhật có giới hạn — 2026-11-10

### 8.1 Trạng thái hiện tại thay cho snapshot denied cũ

Coon hiện là **system app ký platform, shared UID `android.uid.system/1000`**; `CAR_TIRES`, `CAR_MILEAGE`, `CAR_VENDOR_EXTENSION`, `CAR_INFO`, `CAR_ENERGY` đều đã granted. Nguồn nghiệm thu cài đặt: `/Users/lucle/code/01-personal/coon/docs/platform-install-verification.md`, mục “Trạng thái cuối” và “Cài đặt và quyền thực tế”. Các kết luận thiếu quyền/denied ngày 2026-11-09 ở trên và trong audit signing là **lịch sử của bản cũ**, không còn mô tả bản hiện tại; granted vẫn không tự chứng minh contract dữ liệu.

Kết quả live được bàn giao cho cập nhật ngày 2026-11-10:

| Chỉ số | Kết quả Coon / quyết định hiển thị |
|---|---|
| Lốp FL/FR/RL/RR | `249 / 258 / 245 / 251 kPa` |
| ODO | `5649.9 km`; UI làm tròn thành `5650 km` |
| Average tích lũy | Function `4194560`, **area 1**, `9.0 L/100km`; không chọn area 2 (trip `10.7`) |
| Range | `444 km` |
| Fuel | Giữ **`--`**, chưa có hiệu chuẩn vật lý |

Bằng chứng UI **lịch sử** là ảnh Coon thực `/tmp/coon-vehicle-fixed.jpg`, đã được đối chiếu trực quan theo báo cáo bàn giao. **Khi cập nhật tài liệu, file ảnh này không có trên host nên không tái kiểm chứng trực quan độc lập**; các số live ở đây được ghi theo báo cáo bàn giao, không phải một lần GET/ADB mới của người sửa tài liệu. Báo cáo bổ sung xác định `/tmp/coon-fuel-current.jpg` là navigation foreground ở `20 km/h`, **không phải Coon và không xác minh UI Coon hiện tại**. Chọn average area 1 không giải quyết toàn bộ câu hỏi raw unit/sentinel trong mục 7.

### 8.2 Fuel raw đã đọc được, chưa có đơn vị vật lý

Nguồn `557884777` / `0x2140a569`, tên `REMAINING_OIL`: **Integer, area 0, on-change**. Theo báo cáo live bàn giao, GET và callback ngay trong Coon trả `status=0`, timestamp `>0`, giá trị lần lượt **`59` rồi `56`**. Đây là bằng chứng đường đọc hoạt động, **không phải bằng chứng `56%` hoặc `56 L`**; timestamp dương cũng không tự bảo đảm freshness hiện tại.

**N1 — native đúng đường publish:** `/tmp/coon-vehicle-hal` là ELF AArch64 có sẵn từ vendor vehicle service, đã kiểm tra file tồn tại và đọc disassembly trong lần cập nhật này; không đưa binary vào repo.

- `Appl_MMI_26D_PreCopy`, `0x593978–0x594138`: nhánh `0x5939e8–0x593a44` lấy **byte 1 unsigned** (`lsr #8`, `and #0xff`), so với dữ liệu trước và khi đổi gọi `__commInt32Data(0x2140a569, raw)` trực tiếp. Theo summary native bàn giao, đây là `IPK_FuelLevelSts` trong `MMI_Rx_26D`, frame CAN `0x26D`; symbol `MMI_Rx_26D` cũng có trong ELF.
- `__commInt32Data(int,int)` tại `0x573d88` (kết thúc `0x5742b4`) đưa int32 nguyên trạng vào value, area 0, gắn `elapsedRealtimeNano`, đặt **AVAILABLE/status 0** rồi publish/cache. Không có scale hoặc kiểm tra sentinel cho nguồn này trên đường đã đọc; status 0 vì thế không xác nhận giá trị vật lý hợp lệ.
- `0..255` chỉ là **miền biểu diễn unsigned 8-bit**, không phải valid physical range. Chưa biết contract `%`/L, hệ số, offset, sentinel hay dung tích; không đổi raw `56` thành `56%`, không suy từ tên `REMAINING_OIL` ra đơn vị.

### 8.3 Nguồn công khai chỉ củng cố tên/layout, không hiệu chuẩn

Đã đọc trực tiếp source tại các commit cố định bằng `gh api`:

- **P1:** [Timoteohss/roadcast — data/dbc.json:1387–1403](https://github.com/Timoteohss/roadcast/blob/22153ec9cb93e79adca3b5161cd3c609c222f543/data/dbc.json#L1387-L1403): `IPK_FuelLevelSts`, CAN ID `26D`, width 8, unsigned, `scale=1.0`, offset 0, **unit rỗng, `calibrated=false`**. Scale 1 không chứng minh đơn vị hoặc phần trăm; quy ước `parts.off=16` của catalog không được dùng để thay thế byte extraction đã thấy trong native.
- **P2:** [Cùng commit — data/README.md](https://github.com/Timoteohss/roadcast/blob/22153ec9cb93e79adca3b5161cd3c609c222f543/data/README.md): provenance là bit layout trích từ **DWARF của OEM VHAL**, kèm một calibration overlay nhỏ; không phải contract vật lý OEM cho signal chưa calibrated này, cũng chưa đối chiếu hash binary của repo với HU.
- **P3:** [DezzK/status-widget — EcarxMetricSpec.java:62–63](https://github.com/DezzK/status-widget/blob/51339e0400ad94844fcb854ff25d78a803c2b1b6/app/src/geely/java/dezz/status/widget/car/EcarxMetricSpec.java#L62-L63) gọi `REMAINING_OIL` là percent nhưng dùng **ID khác `0x28700207`, byte[]**. Không dùng comment đó chứng minh contract của `0x2140a569` Integer trên HU này.

Theo báo cáo bổ sung, một lượt tìm kiếm web agentic độc lập cũng chưa tìm thấy contract vật lý OEM cho đúng signal; đây không phải bằng chứng contract không tồn tại. Báo cáo cùng phiên ghi targeted `VehicleStatusTest` đạt trong `3 s`; người sửa tài liệu không chạy lại test, và unit test không thay thế hiệu chuẩn vật lý hay nghiệm thu UI trên HU.

**Gate tại thời điểm khảo sát:** fuel UI vẫn `--` cho tới khi có đối chiếu vật lý/contract đáng tin cho đúng signal và xe; chưa chốt công thức quy đổi, không đổi fuel mapping. Lần cập nhật khảo sát này chỉ đọc file/source và bổ sung tài liệu, không setter, root/remount, cấp quyền, cài build hoặc sửa Kotlin; không thêm IP/serial/private key/firmware binary.

### 8.4 Hiển thị phần trăm theo giả định người dùng chấp thuận

Sau khảo sát, người dùng yêu cầu dùng trực tiếp raw làm `%` vì giá trị có vẻ khớp. Mapping hiện nhận Integer `0..100` của `557884777`, area 0, status 0 và timestamp dương không ở tương lai; ví dụ raw `56` hiển thị `56%`, thanh dùng cùng phần trăm. Giá trị sai kiểu, ngoài khoảng hoặc unavailable vẫn là `--`, không clamp thành mức nhiên liệu có vẻ hợp lệ. Không dùng fuel/capacity tiêu chuẩn đang invalid làm fallback.

Đây là **giả định hiển thị được người dùng chấp thuận, chưa phải hiệu chuẩn OEM**. Bộ lọc `0..100` là quy tắc hiển thị của app, không khẳng định valid range hay sentinel của CAN; các giới hạn bằng chứng ở 8.2 và 8.3 vẫn còn. Kiểm thử mapping bao gồm raw 0/56/59/100, ngoài khoảng, sai kiểu/area/status/timestamp và nguồn fallback invalid.

Đã chạy test đỏ trước mapping, sau đó `VehicleStatusTest`, `check` và `assembleRelease` đạt; ký platform và `adb install -r` thành công, không uninstall. Trước cài, property tốc độ `0x11600207` báo `0.0`. Ảnh HU `/tmp/coon-fuel-percent.jpg` xác nhận Coon hiển thị **46%** với thanh tương ứng; cùng ảnh có range `340 km`, lốp `248/249/241/248 kPa`, ODO `5.722 km`, average `8,6 L/100km`. Log Coon GET/callback raw `46`, status 0; cũng quan sát một callback raw `0` rồi về `46`, chưa biết nguyên nhân vật lý, không tự lọc số 0 bằng suy đoán.

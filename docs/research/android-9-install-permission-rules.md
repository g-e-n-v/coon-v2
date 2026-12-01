# Android 9: vị trí cài APK, chữ ký, UID và quyền

- **Ngày nghiên cứu:** 2026-11-09.
- **Phạm vi đã kiểm chứng:** AOSP **Android 9 / API 28**, đối chiếu mã nguồn cố định ở tag `android-9.0.0_r1`, Android 9 CDD và tài liệu chính thức hiện hành. Không coi nhánh Android mới nhất là bằng chứng cho hành vi Android 9.
- **Phương pháp:** đã gọi documentation MCP **Context7** (`resolve-library-id`, rồi `query-docs` cho Android Developers và Android Core); theo các URL nguồn được trả về/tìm kiếm và liên kết Gitiles để đọc nguồn gốc. Tài liệu hiện hành chỉ dùng khi phù hợp phiên bản; những khác biệt quan trọng được ghi riêng bên dưới.
- **Giới hạn:** đây là nghiên cứu tài liệu/mã nguồn, **không phải kết quả kiểm tra firmware IHU689G/Flyme/vendor**. Không cài APK, đổi permission, remount, sửa property, thay policy hay thao tác thiết bị; không đọc hoặc chép nội dung private key.

## 1. Kết luận nhanh: sáu trục không đồng nghĩa

**Vị trí APK ≠ chữ ký platform ≠ shared UID ≠ quyền được cấp ≠ quyền gọi hidden API ≠ SELinux domain.** Android 9 có các nhánh kiểm tra khác nhau cho từng trục. Kết quả của một nhánh không chứng minh các nhánh còn lại đều cho phép. [S1][S2][S3][S6][S9][S10]

| Trường hợp, giả định không có quan hệ cập nhật/shared UID đặc biệt | Trạng thái AOSP Android 9 | Không tự suy ra |
|---|---|---|
| APK cài thông thường trong `/data/app` | App không thuộc system image; PackageManager có thư mục cài app tại data/app. [S1] | Không tự thành system/privileged, không tự có UID system. [S1][S3] |
| APK trong `/system/app` | Quét với `SCAN_AS_SYSTEM`, không kèm `SCAN_AS_PRIVILEGED`. [S1] | Không đủ điều kiện lấy quyền chỉ nhờ nhánh privileged. [S2] |
| APK trong `/system/priv-app` | Quét với cả `SCAN_AS_SYSTEM` và `SCAN_AS_PRIVILEGED`. [S1] | Không bắt buộc là platform-signed; không tự gia nhập `android.uid.system`; không tự được mọi permission. [S2][S3] |
| APK platform-signed trong `/data/app` | Có thể đi theo nhánh chữ ký của permission mà không cần ở system image. [S2][S13] | Không tự trở thành privileged/system, không tự dùng UID 1000. [S1][S3] |
| APK cập nhật system app hợp lệ, bản đang chạy trong `/data/app` | Có thể vẫn là updated system app và giữ phân loại system/privileged từ bản gốc. [S1] | Không thể chỉ nhìn `codePath` rồi kết luận đây là app thường. [S1][S2] |

Đây là bảng về **phân loại và điều kiện**, không phải bảo đảm một APK cụ thể sẽ cài được hay gọi được dịch vụ vendor. Điều kiện cập nhật, chữ ký, allowlist và kiểm tra ở dịch vụ đích vẫn phải xét riêng. [S1][S2][S3]

## 2. `/data/app`, `/system/app`, `/system/priv-app`

### Quy tắc đọc từ mã Android 9

- Trong `PackageManagerService`, `sAppInstallDir` là `new File(Environment.getDataDirectory(), "app")` (dòng 669–671); khi khởi động, thư mục này được quét sau các thư mục system (khoảng dòng 2856). `/system/app` và `/system/priv-app` được quét riêng với bộ cờ khác nhau (dòng 2636–2653). Vì vậy **tên package hoặc manifest tự khai không thay thế được trạng thái scan**. [S1]
- Một APK ở `/system/app` vẫn có thể nhận quyền qua **chữ ký phù hợp**, nhưng không thể lấy một quyền `signature|privileged` chỉ bằng lập luận “đây là system app”. Nhánh privileged kiểm tra `pkg.isPrivileged()`, không chỉ `pkg.isSystem()`. [S2]
- AOSP còn quét `priv-app` trên vendor, ODM và product; `/odm` được xử lý như một partition vendor trong đoạn scan. Không nên suy rộng “privileged chỉ có trên `/system`”, cũng không nên đem bố cục partition Android đời mới áp ngược cho Android 9. [S1][S6]
- “Đưa vào `priv-app`” không phải thao tác tương đương `adb install`: đó là tích hợp vào system image được PackageManager nhận diện. Android 9 CDD §9.1 yêu cầu nhánh privileged chỉ cấp cho app cài sẵn trong privileged path và trong tập quyền được allowlist cho app. [S1][S7]

### Ngoại lệ phải giữ: updated system app

`adjustScanFlags()` (dòng 10035 trở đi) thêm lại `SCAN_AS_SYSTEM` và, nếu bản gốc có, `SCAN_AS_PRIVILEGED`/vendor/product từ `disabledPkgSetting`. Khi có bản system gốc bị thay thế, PackageManager cũng gắn `FLAG_UPDATED_SYSTEM_APP` (khoảng dòng 10567). Do đó **APK đang nằm trong `/data/app` vẫn có thể là bản cập nhật của app privileged có sẵn trong image**. [S1]

Quyền privileged của bản cập nhật không phải một tấm vé xin thêm mọi quyền: `grantSignaturePermission()` có nhánh riêng kiểm tra quyền đã được bản gốc cấp, hoặc được bản gốc yêu cầu và đủ điều kiện; có thêm trường hợp parent/child package trong nguồn. Nếu không đi được nhánh chữ ký, chỉ thêm `<uses-permission>` vào APK cập nhật là chưa đủ. Nếu bản gốc biến mất qua OTA, PackageManager còn có nhánh thu hồi trạng thái system của bản cập nhật. [S2][S1]

## 3. Platform signing không phải vị trí cài, cũng không phải shared UID

### Chữ ký platform là gì?

“Platform-signed” nói về certificate của APK có quan hệ phù hợp với package nền tảng **`android`**, không nói về đường dẫn chứa APK. Tài liệu AOSP xác nhận có cả platform-signed **system app** và **nonsystem app**. Trong Android 9, nhánh cấp signature permission so quan hệ signing details với package khai báo permission **hoặc** system package. [S13][S2]

Vì vậy:

1. **Platform-signed APK trong `/data/app` có thể được cấp platform signature permission** nếu đã yêu cầu quyền và thỏa các điều kiện tương ứng. Không cần chuyển vào `/system/priv-app` chỉ để đi theo nhánh chữ ký. [S2]
2. **APK không platform-signed trong `/system/priv-app` có thể được cấp `signature|privileged`** qua nhánh privileged + allowlist; nhưng không lấy được quyền `signature` thuần chỉ nhờ vị trí. Đây là hai con đường khác nhau, không phải điều kiện “phải vừa platform-signed vừa privileged” cho mọi quyền. [S2]
3. Không được suy ra một certificate debug/test hay một bộ key mang tên “platform” là certificate phù hợp với firmware đang chạy. Điều cần chứng minh là quan hệ certificate/signing details mà PackageManager thực sự so sánh, không phải tên tệp key. [S2][S3]

**Chi tiết phiên bản:** Android 9 đã có xử lý signing lineage/certificate rotation trong các nhánh `PERMISSION`, `INSTALLED_DATA`, `ROLLBACK`, `SHARED_USER_ID`. “Chữ ký phải khớp” bên dưới bao gồm quan hệ tương thích mà nguồn chấp nhận, không khẳng định luôn phải cùng một certificate byte-for-byte trong mọi trường hợp. Cũng không suy ra mọi nhánh khác, ví dụ nhận diện platform key để miễn hidden API, đều dùng cùng thuật toán tương thích. [S2][S3][S1]

### `android:sharedUserId="android.uid.system"`

- Package nền tảng `android` khai báo shared UID này trong manifest. PackageManager đăng ký `android.uid.system` với `Process.SYSTEM_UID`; hằng `SYSTEM_UID` là **1000**. Đây là UID hệ thống, **không phải root UID 0**. [S14][S1][S15]
- Muốn gia nhập shared UID phải khai báo shared UID tương ứng **và** vượt kiểm tra chữ ký của nhóm. `verifySignatures()` kiểm tra capability `SHARED_USER_ID`; không phù hợp sẽ ném `INSTALL_FAILED_SHARED_USER_INCOMPATIBLE`. Chỉ thêm manifest, chỉ platform-sign nhưng không khai shared UID, hoặc chỉ đặt APK vào privileged path không phải các thao tác tương đương. [S3][S1]
- Với AOSP Android 9, không có điều kiện chung bắt buộc APK phải ở `/system/priv-app` mới được gia nhập shared UID platform: điều cốt lõi của nhánh kiểm tra này là shared UID và chữ ký tương thích. Điều này **không bảo đảm** APK cụ thể trên firmware vendor cài thành công. [S3][S1]
- Cấp/đổi runtime permission không thay UID của process. Shared UID được xử lý ở quá trình scan/install, còn `pm grant` đi vào nhánh cấp permission; hai cơ chế khác nhau. [S1][S4][S5]

## 4. Các loại permission: đừng dùng từ “quyền hệ thống” như một loại duy nhất

Ứng dụng yêu cầu quyền bằng manifest; loại bảo vệ thuộc **khai báo permission của bên sở hữu quyền**. Cần xem tên quyền, package khai báo và `protectionLevel` thực tế, không đoán từ tên quyền hoặc việc app kia là app cài sẵn. [S8][S2][S5]

| Loại | Quy tắc liên quan Android 9 | Những điều không đúng |
|---|---|---|
| `normal` | Quyền rủi ro thấp; tự cấp lúc cài nếu app yêu cầu. [S8] | Không cần platform signing hoặc privileged path chỉ vì là permission Android. [S8] |
| `dangerous` | Runtime permission; app có `targetSdkVersion > 22` xin ở runtime. Quyền vẫn có thể được người dùng quản lý; CDD giới hạn việc pregrant cho app cài sẵn. [S7][S8] | System app/platform-signed không mặc nhiên được mọi dangerous permission. [S7] |
| `signature` | Nhánh chữ ký kiểm tra certificate/signing lineage; AOSP Android 9 còn xét quan hệ với system package. [S2][S8] | Không thể lấy quyền signature thuần bằng privileged path hoặc `pm grant` tùy ý. [S2][S5] |
| `signature\|privileged` | `signature` là loại cơ sở; `privileged` là cờ cho thêm đường cấp qua app privileged, chịu allowlist và điều kiện tương ứng. Nhánh chữ ký và privileged là các đường khác nhau. [S2] | Không có quy tắc “mọi app `/system/app` đều được”; cũng không phải “có allowlist là app thường trong `/data/app` được nâng quyền”. [S1][S2] |

`signatureOrSystem` là tên cũ của `signature|privileged`, deprecated từ API 23. Không nên diễn giải chữ “System” trong tên cũ thành toàn bộ app ở `/system/app`. Ngoài các loại trên còn có các cờ/trường hợp riêng như `development`, `pre23`, installer…; bảng không thay thế việc đọc khai báo quyền và nhánh grant thực tế. [S8][S2][S5]

**Hai lưu ý dễ bỏ sót khi đọc nguồn Android 9:**

- `grantSignaturePermission()` có kiểm tra quan hệ với system package ngay cả khi permission được package khác khai báo. Vì thế mô tả tài liệu API “cùng certificate với bên khai báo” là mô hình thông thường, không phải mô tả đầy đủ mọi ngoại lệ của AOSP PackageManager. [S2][S8]
- Đối với APK **đã privileged** đang xin permission privileged do `android` khai báo, kiểm tra privapp allowlist nằm **trước** tính toán nhánh chữ ký trong tag này. Không được khẳng định “đã platform-sign thì mọi privapp allowlist đều vô nghĩa”. Trường hợp platform-signed app thường trong `/data/app` lại không thỏa điều kiện `pkg.isPrivileged()` của cổng kiểm tra ấy. [S2]

## 5. Privapp allowlist: đúng package, đúng nhóm partition, đúng chế độ

### Quy tắc và định dạng

Tài liệu AOSP yêu cầu allowlist ở `partition/etc/permissions/`, dùng `<privapp-permissions package="…">` cùng `<permission name="…"/>` để cho phép và `<deny-permission name="…"/>` để từ chối rõ ràng. Allowlist không tự tạo permission mới và không tự biến nonsystem APK thành privileged APK: nhánh grant vẫn kiểm tra loại quyền và trạng thái app. [S12][S6][S2]

Ví dụ **minh họa định dạng, không phải cấu hình đề xuất cho thiết bị**:

```xml
<permissions>
    <privapp-permissions package="com.example.preinstalled">
        <permission name="android.permission.BACKUP" />
        <deny-permission name="android.permission.INTERACT_ACROSS_USERS" />
    </privapp-permissions>
</permissions>
```

Định dạng và các tên quyền minh họa lấy từ ví dụ AOSP; cần thay bằng đúng package/quyền thực tế sau khi kiểm tra firmware. [S12]

### Phạm vi partition trên Android 9

- Quy tắc tài liệu: XML chỉ cho phép/từ chối cho privileged app trên partition tương ứng; ví dụ app `/product/priv-app` không dùng XML ở `/system/etc/permissions`. Với trường hợp chính của nghiên cứu, app `/system/priv-app` dùng cấu hình system, không chuyển XML sang vendor để mong cấp chéo. [S12]
- Chi tiết chính xác của **tag Android 9 đã đọc**: `SystemConfig` tách map system, vendor và product; file từ **`/vendor` và `/odm` cùng vào map vendor**. `PermissionManagerService.hasPrivappWhitelistEntry()` chọn map theo `pkg.isVendor()`/`pkg.isProduct()`/system. Vì vậy không nên khẳng định Android 9 có map allowlist độc lập cho từng partition đời mới hoặc cho ODM riêng. [S6][S2]
- Nhánh privileged dành cho vendor chỉ cấp permission có thêm cờ **`vendorPrivileged`**; đừng coi việc chép APK/XML vào vendor là đường lấy toàn bộ quyền privileged của platform. Trong nguồn, giới hạn này nằm trong nhánh fallback privileged/OEM khi nhánh chữ ký chưa cho phép. [S2][S12]
- Ở Android 9, cổng privapp allowlist trong nguồn được giới hạn bởi `platformPermission`, tức package khai báo là **`android`**. Permission privileged do nhà sản xuất khai báo không đi qua cổng allowlist platform này, nhưng vẫn phải qua các điều kiện grant khác. **Không áp ngược chi tiết `CarService` updatable trên tài liệu hiện hành cho Android 9.** [S2][S12]

### `ro.control_privapp_permissions`

- Tài liệu AOSP chỉ dẫn `log` để tìm permission còn thiếu trong giai đoạn tích hợp, rồi **`enforce`** để bật cưỡng chế. `log` không phải bằng chứng thiết bị đang tuân thủ chính sách production; không coi lời khuyên tắt enforce là cách cấp quyền hợp lệ. [S12][S7]
- Ở tag đã đọc, khi `enforce`, quyền thiếu allowlist bị từ chối; vi phạm của app trong image trong giai đoạn trước `systemReady` được gom vào `mPrivappPermissionsViolations`. `systemReady()` ném `IllegalStateException` nếu còn vi phạm, có thể chặn khởi động. Permission có `deny-permission` được xử lý là từ chối rõ ràng thay vì một mục còn thiếu. [S2]
- Vì vậy câu “Android 9 thiếu privapp allowlist thì không boot” cần đủ điều kiện: **enforcement đang bật và là vi phạm thuộc phạm vi được kiểm tra**; không phải mọi permission mới trong mọi APK ở `/data/app` đều làm máy không boot. Nguồn còn loại updated system app khỏi nhánh ghi nhận vi phạm boot này. Không suy đoán giá trị property trên firmware vendor nếu chưa quan sát. [S2][S12]

## 6. Cập nhật APK và chữ ký: `/data/app` không bỏ qua xác thực

`PackageManagerServiceUtils.verifySignatures()` kiểm tra chữ ký bản mới với package đã tồn tại. Mặc định là chữ ký phù hợp; Android 9 có các đường tương thích/rotation/recovery được kiểm soát. Không phù hợp sẽ nhận `INSTALL_FAILED_UPDATE_INCOMPATIBLE` (“signatures do not match previously installed version”). Shared UID còn có kiểm tra riêng và lỗi riêng. [S3]

Do đó cùng `packageName` **không đủ** để thay thế APK system có sẵn bằng APK ký tùy ý. Đổi sang certificate khác không được chấp nhận đơn thuần vì bản mới đang cài vào `/data/app`, đang dùng lệnh cài từ shell, hay tự khai `android.uid.system`. Quan hệ chữ ký được chấp nhận và các điều kiện cài đặt khác vẫn cần thỏa; nghiên cứu không kiểm chứng APK/vendor key cụ thể. [S3][S1]

Cần phân biệt hai câu hỏi:

1. **APK mới có được chấp nhận là bản cập nhật của package cũ không?** Xem xác thực chữ ký và package state. [S3]
2. **Sau khi cập nhật hợp lệ, nó được cấp những quyền nào?** Xem trạng thái system/privileged thừa kế, allowlist và nhánh permission của bản system gốc. Không suy ra mọi quyền mới đều được cấp từ việc cập nhật thành công. [S1][S2]

## 7. Giới hạn thật của `pm grant`

Trên Android 9, `PackageManagerShellCommand.runGrantRevokePermission()` gọi `grantRuntimePermission()`/`revokeRuntimePermission()`. Bên service gọi `BasePermission.enforceDeclaredUsedAndRuntimeOrDevelopment()`; hàm này bắt buộc app **đã request quyền** và permission là **runtime hoặc development**, nếu không ném `SecurityException` với “is not a changeable permission type”. [S4][S5][S2]

Hệ quả:

- `pm grant` **không phải cách cấp tùy ý mọi `signature`/`signature|privileged` permission** cho app thường. Không thay chữ ký, không thêm app vào privileged scan path, không thay shared UID, không thay SELinux policy. [S4][S5][S1][S3][S10]
- Không nên nói tuyệt đối “chỉ dangerous”: có ngoại lệ **`development`** được nguồn hỗ trợ và xử lý như install permission. Phải đọc đúng `protectionLevel` của quyền đang hỏi. [S5][S2]
- Còn các giới hạn caller/user và cờ permission: service yêu cầu `GRANT_RUNTIME_PERMISSIONS`, kiểm tra cross-user; từ chối grant khi `SYSTEM_FIXED`, hoặc khi `POLICY_FIXED` mà không có override tương ứng. Với legacy app và chế độ permission review còn có nhánh đặc biệt. Quyền có tên trong manifest chưa đủ để bảo đảm grant thành công. [S2]

**Bẫy tài liệu hiện hành:** trang ADB ghi tóm tắt rằng trên API 23+ có thể grant permission khai báo trong manifest. Không đọc câu này thành khả năng vượt mọi protection level: mã Android 9 phía service giới hạn rõ runtime/development như trên. Khi chẩn đoán Android 9, ưu tiên nhánh thực thi được ghim phiên bản. [S11][S4][S5][S2]

## 8. Hidden API và SELinux: hai hàng rào khác với permission

### Hidden/non-SDK API

Trong `ApplicationInfo` Android 9, `isAllowedToUseHiddenApis()` trả về:

```java
return isSignedWithPlatformKey()
    || (isPackageWhitelistedForHiddenApis() && (isSystemApp() || isUpdatedSystemApp()));
```

Nếu đúng, `getHiddenApiEnforcementPolicy()` trả `HIDDEN_API_ENFORCEMENT_NONE`; nếu không, policy mặc định còn tùy target SDK (blacklist hoặc dark-grey + blacklist). Đây là allowlist hidden API riêng, được `SystemConfig` đọc từ tag `hidden-api-whitelisted-app`, **không phải** `privapp-permissions`. [S9][S6]

Vì vậy **chỉ cài vào `/system/priv-app` không tự đủ để được miễn hidden API** trong tag này; và được miễn hidden API không tự cấp permission của lời gọi. Đây là kết luận từ việc nguồn kiểm tra hai điều kiện độc lập. Ngoài ra miễn hạn chế truy cập không chứng minh API vendor tồn tại hoặc có hành vi giống AOSP. [S9][S2]

### SELinux

SELinux áp dụng mandatory access control cho **mọi process, kể cả root/superuser**; ở enforcing mode, việc không được policy cho phép vẫn bị chặn. Vì vậy platform signing, UID 1000 hoặc grant permission Android không có nghĩa “bỏ qua SELinux”. [S10]

Nguồn policy Android 9 còn cho thấy các domain khác nhau, ví dụ:

```text
user=system seinfo=platform domain=system_app type=system_app_data_file
user=_app seinfo=platform domain=platform_app type=app_data_file levelFrom=user
user=_app isPrivApp=true domain=priv_app type=app_data_file levelFrom=user
```

Đây là **các rule có selector và thứ tự ưu tiên**, không phải mapping chỉ dựa trên tên thư mục. `mac_permissions.xml` ánh xạ signer/package sang `seinfo`; `seapp_contexts` dùng các selector như user, seinfo, isPrivApp và target SDK để chọn context. `system_app`, `platform_app`, `priv_app`, `system_server` không phải các tên thay thế cho nhau. Firmware vendor có thể bổ sung policy, nên không gán domain thực tế cho Coon chỉ từ bảng này. [S16][S17]

## 9. Ranh giới phiên bản và điều chưa xác minh trên firmware vendor

**Không áp ngược Android 15:** tài liệu hiện hành về allowlist platform-signed shared UID và allowlist platform signature permission ghi rõ chúng bắt đầu từ **Android 15**. Đây không phải cùng cơ chế với privapp allowlist Android 9. Không yêu cầu các XML allowlist mới đó như điều kiện mặc định của AOSP Android 9. [S18][S13][S2][S3]

Những mục dưới đây **chưa được kiểm chứng cho IHU689G/Flyme/vendor trong nghiên cứu này**:

- Build thực chạy và các sửa đổi PackageManager, permission service, hidden API policy so với tag AOSP.
- APK đang chạy là app cài mới hay updated system app; system/privileged flags, shared UID và chữ ký/lineage thực tế của từng package.
- Package nào khai báo permission vendor, protection level thực, quyền nào được request/grant và policy riêng của dịch vụ đích.
- Nội dung allowlist đúng partition, giá trị `ro.control_privapp_permissions`, trạng thái SELinux/domain thực tế.
- Certificate nào được firmware xem là platform và APK đang nghiên cứu có quan hệ chữ ký phù hợp hay không.

Để kết luận một đường triển khai khả thi cần bằng chứng đọc-only về các mục trên và kiểm tra cụ thể của API/dịch vụ đích. **Không thể kết luận “chỉ cần platform-sign”, “chỉ cần priv-app”, “chỉ cần UID system” hoặc “chỉ cần `pm grant`” từ việc một ứng dụng vendor khác làm được tính năng đó.** Đây là giới hạn suy luận của nghiên cứu, không phải khẳng định đã phát hiện firmware vi phạm AOSP. [S1][S2][S3][S9][S10]

## 10. Nguồn sơ cấp và điểm neo để kiểm tra lại

Các liên kết mã đều ghim `android-9.0.0_r1`; số dòng/method dưới đây giúp tìm lại mà không phải phụ thuộc nhánh mới nhất.

[S1]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/pm/PackageManagerService.java
[S2]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/pm/permission/PermissionManagerService.java
[S3]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/pm/PackageManagerServiceUtils.java
[S4]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/pm/PackageManagerShellCommand.java
[S5]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/services/core/java/com/android/server/pm/permission/BasePermission.java
[S6]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/com/android/server/SystemConfig.java
[S7]: https://source.android.com/docs/compatibility/9/android-9-cdd
[S8]: https://developer.android.com/guide/topics/manifest/permission-element
[S9]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/content/pm/ApplicationInfo.java
[S10]: https://source.android.com/docs/security/features/selinux
[S11]: https://developer.android.com/tools/adb
[S12]: https://source.android.com/docs/core/permissions/perms-allowlist
[S13]: https://source.android.com/docs/core/permissions/signature-permission-allowlist
[S14]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/res/AndroidManifest.xml
[S15]: https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/os/Process.java
[S16]: https://android.googlesource.com/platform/system/sepolicy/+/android-9.0.0_r1/private/seapp_contexts
[S17]: https://android.googlesource.com/platform/system/sepolicy/+/android-9.0.0_r1/private/mac_permissions.xml
[S18]: https://source.android.com/docs/core/permissions/platform-signed-shared-uid-allowlist

| Mã | Nguồn / điểm neo đã đối chiếu |
|---|---|
| [S1] | `PackageManagerService`: `sAppInstallDir` 669–671; đăng ký shared UID 2441; scan system/priv-app 2636–2653; `adjustScanFlags` 10035; `FLAG_UPDATED_SYSTEM_APP` 10567; nhận diện platform certificate khoảng 10898. |
| [S2] | `PermissionManagerService`: `hasPrivappWhitelistEntry` 1019; `grantSignaturePermission` 1037–1186; `grantRuntimePermission` 1372–1445; `systemReady` 2002–2006. |
| [S3] | `PackageManagerServiceUtils.verifySignatures` 552–635: update và shared UID, các signing capabilities. |
| [S4] | `PackageManagerShellCommand.runGrantRevokePermission` 1708 trở đi. |
| [S5] | `BasePermission.enforceDeclaredUsedAndRuntimeOrDevelopment` 376–385. |
| [S6] | `SystemConfig`: đọc partition config 289–328; chọn map privapp khoảng 657–680; hidden API tag 684; parser privapp 784 trở đi. |
| [S7] | Android 9 CDD §9.1 Permissions, §9.7 Kernel Security Features. |
| [S8] | Android Developers, `<permission>`: `normal`, `dangerous`, `signature`, `signatureOrSystem`. Tài liệu hiện hành có thêm loại mới, không mặc định áp dụng tất cả cho API 28. |
| [S9] | `ApplicationInfo.isAllowedToUseHiddenApis` 1682; `getHiddenApiEnforcementPolicy` 1690. |
| [S10] | AOSP SELinux: MAC cho mọi process, enforcing/default denial. |
| [S11] | Android Debug Bridge: mô tả lệnh `pm grant`; đối chiếu thêm mã Android 9 thay vì đọc mô tả rút gọn như đặc quyền tuyệt đối. |
| [S12] | AOSP Privileged permission allowlist: partition, XML allow/deny, log/enforce. Nội dung hiện hành có chi tiết mới hơn Android 9. |
| [S13], [S18] | AOSP: định nghĩa platform-signed và hai allowlist mới bắt đầu Android 15; chỉ dùng để chặn nhầm lẫn phiên bản. |
| [S14], [S15] | Manifest nền tảng `android.uid.system`; `Process.SYSTEM_UID = 1000`. |
| [S16], [S17] | Policy Android 9: selector/domain trong `seapp_contexts`, signer/package → `seinfo` trong `mac_permissions.xml`. |

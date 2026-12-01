# Spec: Tile chiếu Android Auto & Apple CarPlay trên Home

Status: ready-for-agent

## Mục tiêu

Hai tile chiếu trên Home (`ProjectionTile` hiện có, đang render boolean demo) hiển thị đúng trạng thái kết nối điện thoại của Android Auto / CarPlay và mở phiên chiếu khi chạm — hành vi y hệt 2 widget trên home Flyme Auto. Kiểm chứng trực tiếp trên HU thật, không chạy emulator.

## Ground truth Flyme Auto (đo trên HU IHU689G 10.134.10.218, 2026-11-11)

### Hệ thống

- Stack chiếu vendor NJDA "Dadao" 1.4.8 (không có Google gearhead trên máy):
  - Android Auto receiver: `com.njda.aauto`
  - CarPlay receiver: `com.njda.carplay`
  - Hub kết nối + widget: `com.njda.adapter`
- 2 widget home Flyme là AppWidget của `com.njda.adapter` (`view.AutoWidget`, `view.CarplayWidget`), do launcher `com.flyme.auto.launcher` host. Launcher/systemui/keyserver bind connection service của adapter để lấy trạng thái.

### Hiển thị widget (uiautomator + screencap)

- Nhãn: `Android Auto` và `Apple CarPlay`; dòng trạng thái nhỏ (id `tx_ConnectState`): `Connected` / `Disconnected` (English).
- Icon: màu khi connected, grayscale khi disconnected. Không badge khác. Status bar hệ thống hiện icon AA nhỏ khi AA connected.
- Coon phải hiển thị: cùng ngữ nghĩa trạng thái, icon màu/xám, nhưng **tiếng Việt** ("Đã kết nối"/"Chưa kết nối" — strings connectivity sẵn có) và nhãn `Apple CarPlay` (sửa "Carplay" p thường hiện tại).

### Ma trận hành vi click (đã tap thật bằng adb)

| Trạng thái | Hành vi |
|---|---|
| Connected + tap | mở activity `com.njda.adapter/.view.AutoMainActivity` → chiếu AA toàn màn (Maps + media). |
| Disconnected + tap | không mở gì; toast *"Please connect your phone to the vehicle using a USB data cable and try again"*. |

- Launch thẳng `AutoMainActivity` khi disconnected: activity tự finish và hiện toast sai ngữ nghĩa ("Apple CarPlay is not connected...") → KHÔNG dùng; Coon tự branch theo trạng thái (Q10).

### Nguồn trạng thái (logcat lúc rút/cắm cáp)

- Biến đổi: `com.njda.aauto` notify → adapter bắn **`com.njda.aauto.widget.broadcast`** với string extra **`notification` = `connected` | `disconnected`** (đã thấy cả 2 giá trị). CP twin: `com.njda.carplay.widget.broadcast` (chưa thấy live vì chưa cắm iPhone).
- Trạng thái hiện tại: AIDL `com.njda.adapter.androidauto.connection.IConnectionManager.isAndroidAutoConnected` (no-arg, boolean) qua action `androidauto.connection.service` → `com.njda.adapter/.androidauto.connection.AutoConnectionService`; CarPlay twin `isCarplayConnected` qua `carplay.connection.service` → `.carplay.connection.CarplayConnectionService`. Launcher/systemui poll y chang this (proxy log `DADAO_AAutoConnectionProxy`). Service nhận client uid thường → uid 1000 của Coon bind được.
- **Transaction codes (dex `ConnAdaptor.apk`, static `TRANSACTION_*` của `$Stub`)**: mã là vị trí khai báo trong .aidl gốc vendor — AA: 1 registerSessionListener, 2 registerControlListener, **3 isAndroidAutoConnected**, 4 responseAndroidAutoConnect, 5 requestAAForeground. CP: 1–2 giống, **3 isCarplayConnected**, 4 requestCpForeground, 5 requestCpBackground, 6 responseCarplayConnect, 7 whetherInSearchingCarplayPage. Stub AIDL của Coon phải giữ đúng thứ tự này; gọi sai code → server ném NPE (`registerSessionListener` đọc listener null).
- CP service có bug vendor: `isCarplayConnected` ném NPE về caller trong một số trạng thái — phải try/catch và degrade về trạng thái trước (đã xử lý).
- Timing: cắm cáp → connected trong ~1,5 s (state 1 connecting → state 2 connected). Rút cáp → disconnected gần tức thì.
- Phụ (out of scope): rút cáp AA đang chiếu → Flyme media recovery tự mở app media cuối (thấy YouTube ReVanced chiếm foreground).

## Các quyết định đã chốt (grill 2026-11-11)

1. Tile thứ hai là **Apple CarPlay**, không phải Carpla.vn. Thuật ngữ docs: "CarPlay".
2. Scope: chốt logic → **implement trong app.coon (Kotlin)**; test chỉ trên HU thật (không chạy emulator, không làm fake projection datasource — khi thiếu stack NJDA datasource degrade về disconnected).
3. Flyme là chuẩn tham chiếu 100% hành vi quan sát được; lệch chỉ khi bất khả thi.
4. Trạng thái: chỉ Connected/Disconnected (không có state "đang chiếu" — widget Flyme cũng không phân biệt).
5. Trạng thái hiển thị **tiếng Việt**; nhãn tile `Apple CarPlay`.
6. Tap khi connected → mở `AutoMainActivity`/`CarplayMainActivity`; khi disconnected → **Coon tự hiện toast** tiếng Việt nội dung tương đương Flyme, không launch.

## Kiến trúc dự kiến (theo docs/architecture.md)

- `feature/home/data/datasource/system/ProjectionDataSource.kt`: interface + Android impl (pattern giống ConnectivityDataSource: `observe(listener): () -> Unit`). Impl: runtime receiver cho 2 action `*.widget.broadcast` (map extra `notification` → trạng thái) + bind AIDL đọc trạng thái lần đầu + poll an toàn ~5s khi active + receiver USB detach để poll ngay.
- `feature/home/domain/Projection.kt`: `ProjectionStatus { DISCONNECTED, CONNECTED }` + `ProjectionState(status)`; mapping extra → status nằm ở datasource.
- `HomeUiState.Content` thêm 2 trường projection; `HomeStateHolder` observe datasource; rule click nằm ở StateHolder: connected → `HomeEvent.OpenProjection(target)`; disconnected → `HomeEvent.ProjectionNeedsCable`.
- `MainActivity` handle event: `OpenProjection` → explicit component `com.njda.adapter/.view.AutoMainActivity` hoặc `CarplayMainActivity` (+FLAG_ACTIVITY_NEW_TASK); `ProjectionNeedsCable` → Toast string `projection_prompt_usb`.
- `ProjectionTile.kt`: bỏ `render(!connected)` demo; nhận state từ `HomeScreen.render`; strings: dùng `projection_carplay` sửa thành "Apple CarPlay", thêm `projection_prompt_usb` = "Vui lòng kết nối điện thoại với xe bằng cáp USB và thử lại".
- AppContainer: nối `AndroidProjectionDataSource`, chỉ dùng nguồn thật của HU.

## Kiểm chứng trên HU

1. `sh scripts/build.sh release` + `adb install -r -g` + launch.
2. Tile AA = "Đã kết nối" khi điện thoại đang cắm; rút cáp → "Chưa kết nối" tức thì; cắm lại → "Đã kết nối" sau ~2 s.
3. Tap tile AA khi connected → chiếu AA mở; tap khi disconnected → toast nhắc cắm cáp, không mở gì.
4. CarPlay tile luôn "Chưa kết nối" khi chưa có iPhone; sau này cắm iPhone → xác nhận nốt `CarplayMainActivity` (đối xứng, chưa quan sát được).
5. `./gradlew check` xanh; review diff theo `docs/code-review-checklist.md` trước commit.

## Mở

- Đồng bộ prototype `projection-tile.tsx`: đổi nhãn "Carplay" → "Apple CarPlay" (state toggle demo giữ nguyên — prototype không có nguồn thật).
- Lịch sử thiết kế: ADR-0023; thuật ngữ: GLOSSARY ("Tile chiếu", "Android Auto", "CarPlay").

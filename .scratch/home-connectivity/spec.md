# Tile Wi-Fi và Bluetooth trên Home

Status: đã triển khai, build/check và smoke test HU hoàn tất.

## Kết quả triển khai

- Framework Views với icon vector, day/night token, trạng thái độc lập với theme loading, callback foreground và cleanup khi stop. Không sửa prototype, không đổi UID.
- `./gradlew check assembleDebug assembleRelease` thành công; 50 JVM tests, không failure/error. Có regression test theme trả muộn và refresh chồng lấn khi lần đọc sau thất bại.
- Đã cài APK debug cuối lên HU bằng update giữ dữ liệu.
- HU: fallback khi từ chối quyền, IPv4 khớp interface, tên Bluetooth, tên SSID thật sau cấp quyền, hai panel gốc (mỗi tile hai lượt), Back, đổi rail và foreground refresh đều đạt. Tab Bluetooth kiểm tra qua screenshot vì native hierarchy không idle.
- Quyền vị trí sau test được phục hồi về denied + USER_SET; không toggle radio hoặc Location. Prompt OEM đã được kiểm tra Decline trong smoke trước; build cuối không xin lại vì chính sách hỏi một lần.
- Các nhánh radio tắt/bật và kết nối/ngắt có unit test mapping/lifecycle; chưa chủ động đổi radio trên HU trong đợt test này, vì ADB qua Wi-Fi. Chưa nghiệm thu trực tiếp màu day/night ở mọi mức sáng.
- Bằng chứng: `evidence/final-harness/results.json`, `evidence/final-harness/manual-review.json` và screenshot cùng thư mục. APK ở `build/outputs/apk/debug/coon-debug.apk` và `build/outputs/apk/release/coon-release.apk`.


## Phạm vi đã chốt

- Triển khai trong `src`, không sửa prototype.
- Tile chỉ đọc trạng thái và mở panel gốc tương ứng khi bấm. Không bật/tắt radio, không reconnect, không thêm boot flow.
- Nghe sự kiện bật, tắt, kết nối và ngắt kết nối để cập nhật trạng thái thực tế.
- Giữ bố cục prototype, không sáng tạo thêm UI.

## Hiển thị đã chốt

| Trạng thái | Icon | Text | Dòng phụ |
| --- | --- | --- | --- |
| Tắt | Muted; Wi-Fi dùng icon off riêng | `Đã tắt`, muted | Không |
| Bật, chưa kết nối | Có màu | `Chưa kết nối`, muted | Không |
| Bật, đã kết nối | Có màu | Tên Wi-Fi hoặc thiết bị | Wi-Fi hiện IP bên dưới; Bluetooth không có dòng phụ |

## Ràng buộc hiện có

- ADR-0018: hai tile riêng ở đáy cột trái, bấm mở panel gốc.
- ADR-0020: framework Views, state bất biến và callback, observer theo lifecycle foreground; không thêm Flow/coroutines/AndroidX runtime.
- Tài liệu đính kèm có giả định UID hệ thống; không áp dụng mặc nhiên cho app hiện tại.

## Kiểm chứng HU

- ADB đã kết nối HU IHU689G thật.
- `dumpsys package app.coon`: UID 10032, min/target SDK 28; hiện chỉ có quyền `CAR_EXTERIOR_ENVIRONMENT`, không phải UID hệ thống.
- Bluetooth đang bật. HU báo một thiết bị kết nối HFP và PBAP trong khi A2DP Sink chưa kết nối; không được dùng riêng A2DP để kết luận Bluetooth chưa kết nối.
- Probe riêng chạy UID thường 10043, target SDK 28: `BLUETOOTH` đủ để đọc radio, bonded names và gọi reflection `BluetoothDevice.isConnected()`; một thiết bị trả true, ba thiết bị còn lại false. Không cần UID hệ thống hay `BLUETOOTH_ADMIN` trên firmware đã kiểm tra.
- `ACCESS_WIFI_STATE` đọc được radio và IPv4; thiếu quyền vị trí thì SSID là `<unknown ssid>`. Sau khi cấp runtime `ACCESS_COARSE_LOCATION` cho probe, đọc được SSID thật. Location của HU hiện bật; chưa thử khi location tắt.
- `ACCESS_NETWORK_STATE` cần nếu dùng `ConnectivityManager.getActiveNetworkInfo()`, không cần cho riêng các phép đọc WifiManager đã kiểm tra.
- Cả `android.settings.WIFI_SETTINGS` và `android.settings.BLUETOOTH_SETTINGS` resolve tới `com.flyme.auto.connectivitysettings/com.flyme.auto.connectivitysettings.ui.ConnectSettingsActivity`, exported, enabled, không yêu cầu quyền activity.
- Đã launch hai action bằng ADB: Wi-Fi mở đúng tab (UI hierarchy), tiếp đó Bluetooth chuyển đúng tab trên cùng instance (screenshot mới). Đã phục hồi activity/task ban đầu. Chưa kiểm chứng launch trực tiếp từ UID Coon, Bluetooth cold start hoặc chiều chuyển ngược.
- Chưa kiểm chứng broadcast chuyển trạng thái, radio tắt hoặc mất kết nối; không toggle radio vì ADB đang qua Wi-Fi.
- Probe đã gỡ khỏi HU, không thay quyền app Coon hoặc global settings. Bằng chứng: `hu-probe/results.log` và mã probe cùng thư mục.

## Đối chiếu Coon lab

- Source tham khảo: `/Users/lucle/code/01-personal/coolray-lab/projects/coon`.
- Manifest của lab khai báo `sharedUserId="android.uid.system"`, `NETWORK_SETTINGS` và `ACCESS_WIFI_STATE`, không khai báo quyền vị trí. `DefaultWifiSsidDataSource.kt:11-15` đọc trực tiếp `wifiManager.connectionInfo?.ssid`, không có đường xin quyền vị trí tại datasource.
- `scripts/sign.sh` ký APK bằng platform key; không phải mô hình app thường của `app.coon` hiện tại.
- Đã đối chiếu HU bằng `dumpsys package vn.coon.app`: lab thực sự chạy UID 1000, shared user `android.uid.system`, có `NETWORK_SETTINGS` granted. Shared UID có cả `ACCESS_FINE_LOCATION` và `ACCESS_COARSE_LOCATION` granted với flags `SYSTEM_FIXED GRANTED_BY_DEFAULT`.
- Vì vậy không hiện hộp thoại xin vị trí không có nghĩa lab không có quyền hiệu lực: quyền thuộc shared UID đã được cấp sẵn. Chưa cô lập nhánh nào của firmware cho phép đọc SSID (quyền mạng hệ thống hay quyền vị trí sẵn có); không gán nguyên nhân duy nhất khi chưa kiểm chứng.
- Không tự chuyển `app.coon` sang UID hệ thống hoặc thay chính sách quyền đã chốt trong ADR-0020.

## Tình huống biên đã chốt

- Bluetooth có kết nối thiết bị là đủ để hiển thị đã kết nối, không bắt buộc A2DP hoặc đang phát âm thanh (Q4).
- Đã kết nối nhưng không đọc được tên: hiển thị `Wi-Fi` hoặc `Bluetooth`. Wi-Fi chưa có IP thì ẩn dòng IP. Tên dài cắt cuối theo prototype (Q5).

## Chính sách triển khai

- Giữ UID thường theo ADR-0020. Xin quyền vị trí gần đúng qua hộp thoại hệ thống để đọc SSID; nếu bị từ chối hoặc Location tắt thì vẫn hiển thị trạng thái/IP và fallback `Wi-Fi`, không tự bật Location. Đây là lựa chọn triển khai theo đề xuất Q6 khi người dùng yêu cầu tiếp tục implement/test, không phải yêu cầu đổi sang UID của lab.
- Không thêm UI ngoài prototype. Lỗi tích hợp phải có log để chẩn đoán, không tự nâng quyền hoặc giả lập trạng thái kết nối.
- Nghiệm thu: unit test mapping/lifecycle và build/check; trên HU kiểm tra trạng thái thực, permission fallback, tên/IP và bấm tile mở đúng panel. Không tắt Wi-Fi khi ADB đang dùng Wi-Fi nếu chưa có đường khôi phục an toàn.

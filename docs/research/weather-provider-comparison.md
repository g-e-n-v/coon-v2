# So sánh API thời tiết — mưa phùn nhưng ứng dụng báo quang

Ngày kiểm tra: **13/11/2026**, khoảng **15:15–15:21 UTC / 22:15–22:21 giờ Việt Nam (UTC+7)**; đồng hồ môi trường được kiểm tra lúc `2026-11-13T15:21:06Z`. Điểm yêu cầu: `15.843052,108.322187`, khu vực Quảng Nam cũ theo người dùng. Đây là một lượt lấy mẫu trực tiếp, không phải kiểm định độ chính xác dài hạn. Không sửa mã ứng dụng.

## Kết luận ngắn

**Chưa có bằng chứng đổi API sẽ giải quyết mưa phùn tại điểm này.** Trong lượt kiểm tra, Open-Meteo không dự báo mưa; MET Norway cũng không dự báo mưa trong giờ gần nhất; wttr.in trả “Cloudy”, không phải mưa phùn. Quan sát mưa phùn do người dùng cung cấp là bằng chứng tại chỗ, nhưng chưa có giờ quan sát cụ thể để ghép đồng thời với mẫu API. Không được diễn giải các lượng mưa dự báo dưới đây thành lượng mưa đo ngoài trời.

Nên giữ Open-Meteo làm baseline, thử WeatherAPI và OpenWeather song song khi có khóa, ghi nhật ký đối chiếu nhiều đợt mưa thực tế rồi mới đổi nhà cung cấp. MET Norway hữu ích để đối chiếu không cần khóa; wttr.in phù hợp kiểm tra thủ công hơn là mặc định thay thế production.

## Bằng chứng lấy trực tiếp

Các liên kết truy vấn chứa tọa độ chỉ là **yêu cầu API**, không phải truy vấn công cụ tìm kiếm. Số liệu dưới đây là trích yếu response nhận trong lượt kiểm tra; gọi lại liên kết sẽ trả dữ liệu mới.

| Nguồn và truy vấn | Timestamp thực sự trong response | Kết quả | Diễn giải đúng |
|---|---|---|---|
| [Open-Meteo — current](https://api.open-meteo.com/v1/forecast?latitude=15.843052&longitude=108.322187&current=temperature_2m,relative_humidity_2m,precipitation,rain,showers,weather_code,cloud_cover&timezone=Asia%2FHo_Chi_Minh&forecast_days=1) | `current.time=2026-11-13T22:15`, `timezone=Asia/Ho_Chi_Minh`, offset `25200`; tức **15:15 UTC**, interval **900 giây** | 24,3°C; RH 96%; mây 32%; `weather_code=1`; precipitation/rain/showers đều `0.00 mm` | Giá trị mô hình tại thời điểm current, không phải trạm đo GPS. Response không có giờ khởi tạo mô hình. Tọa độ ô trả về `15.852372,108.35694`, khác GPS yêu cầu. |
| [MET Norway — compact](https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=15.8431&lon=108.3222) | `meta.updated_at=2026-11-13T13:20:19Z` = **20:20:19 VN**; điểm gần nhất `time=2026-11-13T15:00:00Z` = **22:00 VN** | Instant: 23,9°C; RH 97,4%; mây 64,1%. `next_1_hours`: `partlycloudy_night`, `precipitation_amount=0.0 mm` | Lượng mưa là **dự báo 22:00–23:00 VN**, không phải mưa đã đo lúc 22:00. `updated_at` khác thời gian có hiệu lực. Tọa độ làm tròn 4 chữ số thập phân. |
| [wttr.in — JSON](https://wttr.in/15.843052,108.322187?format=j1) | `current_condition.observation_time="03:20 PM"`; ngày forecast đầu `2026-11-13` | 24°C; RH 91%; mây 72%; code `119`, `Cloudy`; `precipMM=0.0`; nearest area `Ap Mot`, `15.833,108.317` | Response này **không kèm ngày/offset cho observation_time**; không tự coi 15:20 là giờ Việt Nam hay timestamp UTC đã xác thực. Tên trường “observation” không chứng minh có trạm đo tại GPS. |

wttr.in còn có forecast ngày 13/11 lúc `2100`: `Patchy rain nearby`, `precipMM=0.0`, `chanceofrain=29`. Đây là **forecast**, không phải chứng cứ đã mưa lúc lấy mẫu; không dùng mục ngày 14/11 có “Patchy light drizzle” để xác nhận mưa hiện tại. Lần mở trang wttr.in không tọa độ tự nhận vị trí Quảng Ngãi nên **đã loại kết quả đó khỏi so sánh GPS**.

## So sánh nguồn, quyền truy cập và giới hạn

| Nhà cung cấp | Cần credentials? | Nguồn/tính chất đã xác minh và hệ quả tại Việt Nam |
|---|---|---|
| **Open-Meteo** | Không cho API miễn phí phi thương mại; phải xem điều kiện thương mại riêng | [Trang chính thức](https://open-meteo.com/) mô tả tổng hợp hơn 30 mô hình, `best_match` chọn mô hình độ phân giải cao nhất tại vị trí; mô hình toàn cầu thường cập nhật mỗi 6 giờ. Dữ liệu 15 phút ngoài Trung Âu/Bắc Mỹ được nội suy từ dữ liệu giờ: **15 phút không đồng nghĩa quan trắc mỗi 15 phút**. [API docs](https://open-meteo.com/en/docs), [pricing](https://open-meteo.com/en/pricing). |
| **MET Norway Locationforecast** | Không khóa, nhưng cần User-Agent định danh hợp lệ; thiếu/sai có thể 403 | [Tài liệu chính thức](https://api.met.no/weatherapi/locationforecast/2.0/documentation): forecast toàn cầu, ngoài Nordic cập nhật mỗi 6 giờ; không lặp truy vấn giống nhau thường hơn mỗi 3 giờ. Không mặc định refresh mỗi vài phút để mong dữ liệu mới. [Trang sản phẩm](https://api.met.no/) giới hạn Nowcast/radar ở Nordic: **không áp dụng khả năng nowcast đó cho Quảng Nam**. Dữ liệu cho phép thương mại theo giấy phép và điều kiện dịch vụ liên kết trên trang chính. |
| **wttr.in** | Yêu cầu thử nghiệm không cần khóa | [Help chính thức](https://wttr.in/:help) xác nhận truy vấn GPS; JSON trả về có liên kết/icon WorldWeatherOnline và vị trí gần nhất. Không xác minh được trạm gốc, chu kỳ cập nhật, SLA hay quyền tích hợp thương mại chỉ từ các trang đã đọc. Không coi nó là mạng trạm độc lập hoặc mặc định ổn định hơn Open-Meteo. |
| **WeatherAPI.com** | **Có**, đăng ký để nhận API key; có gói miễn phí | [Trang chính thức](https://www.weatherapi.com/) công bố pha trộn mô hình toàn cầu/độ phân giải cao với quan trắc như METAR, và mẫu `current.json?key=YOUR_KEY&q=...`; [docs được trang chính liên kết](https://www.weatherapi.com/docs/). Đây là ứng viên A/B đáng thử cho current, **không bảo đảm đo tại GPS**. Trang chính ghi radar ở Mỹ/châu Âu; minutely ở nơi khác dùng mô hình, vì vậy không coi minutely tại Việt Nam là radar tại chỗ. Chưa gọi live vì không có key. |
| **OpenWeather** | **Có**, `appid` bắt buộc | [Current Weather chính thức](https://openweathermap.org/current): `/data/2.5/weather?lat={lat}&lon={lon}&appid={API key}`; tổng hợp mô hình, vệ tinh, radar, trạm. `dt` là thời gian tính dữ liệu Unix UTC; không phải mặc nhiên thời gian đo trạm tại tọa độ. Chưa gọi live vì không có key. |
| **AccuWeather** | **Có**, tài khoản/API key; trang hiện hành quảng bá trial 14 ngày | [Developer chính thức](https://developer.accuweather.com/) hiện dùng ví dụ `Authorization: Bearer ${API_KEY}`; liên kết [Current Conditions](https://developer.accuweather.com/core-weather/location-key-currentconditions), [Geoposition lookup](https://developer.accuweather.com/core-weather/geoposition-locations), [Quick start](https://developer.accuweather.com/documentation/core-weather-quick-start). Luồng location key cần lookup theo GPS. Chưa gọi live; chưa xác minh độ phủ/độ chính xác MinuteCast ở điểm này, không suy từ quảng cáo toàn cầu thành bằng chứng mưa phùn tại chỗ. |

Giá/gói có thể đổi; không chép giả khóa, không dùng khóa demo/trích xuất từ ứng dụng khác. Không kết luận WeatherAPI, OpenWeather hoặc AccuWeather chính xác hơn khi chưa có response cùng giờ và ground truth.

## Vì sao có thể mưa phùn nhưng báo quang?

- **Khác đại lượng:** mô hình tính trạng thái đại diện ô lưới và khoảng thời gian, không nhìn trực tiếp kính xe. Một vùng mưa nhỏ/nhẹ có thể không được biểu diễn đúng. Đây là khả năng giải thích, chưa xác định được nguyên nhân ca người dùng.
- **Khác vị trí/thời gian:** ô Open-Meteo trả về khác GPS; MET dùng khung giờ tương lai; wttr dùng nearest area và timestamp thiếu offset. Không so sánh icon mà bỏ qua các khác biệt này.
- **Khác mã/ánh xạ:** mẫu Open-Meteo nhận `1`, không phải `0`. Cần kiểm tra riêng cách ứng dụng gom mã “mainly clear” thành “quang”, mã mưa phùn 51/53/55, cache, GPS và timezone trước khi quy hết cho nhà cung cấp. Lượt nghiên cứu này **chưa kiểm tra mã ứng dụng**, nên không khẳng định có lỗi mapping.
- **RH cao không chứng minh mưa:** các mẫu RH 91–97,4% không đủ để tự ghi đè trạng thái thành “mưa phùn”. Tương tự `0.00 mm` từ mô hình không bác bỏ quan sát của người đứng tại chỗ.

## Khuyến nghị cho Coon

1. **Trước mắt:** giữ nguồn baseline; UI nên ghi nguồn và thời gian dữ liệu, phân biệt dữ liệu cũ/không có mạng, tránh ngôn ngữ khẳng định “không mưa tại đây”. Tách thời gian fetch, thời gian hiệu lực và thời gian cập nhật mô hình; chuyển UTC sang **Asia/Ho_Chi_Minh**, không dựa timezone hệ thống HU.
2. **Đánh giá có kiểm soát:** có sự đồng ý chia sẻ vị trí thì ghi trong 1–2 tuần GPS, timestamp UTC, nguồn, current code, mưa, mây, tuổi dữ liệu và ghi nhận tại chỗ có giờ/ảnh (mưa phùn/mưa/không mưa). So sánh Open-Meteo với WeatherAPI/OpenWeather; MET đối chiếu theo giới hạn cache. Đo tỷ lệ bỏ sót mưa và báo mưa sai, không chỉ đếm số lần đồng ý với một ca.
3. **Chọn nguồn sau bằng chứng địa phương:** ưu tiên nguồn có current hợp quan sát thường xuyên hơn, timestamp rõ, giấy phép phù hợp và chi phí vận hành chấp nhận được. Nếu cần mưa theo phút, phải xác minh độ phủ radar/nowcast Việt Nam và trạm đại diện; endpoint tên “minutely” không đủ.
4. **Không dùng bỏ phiếu đa số thay ground truth:** nhiều nhà cung cấp có thể chia sẻ đầu vào mô hình. Không cộng/trộn lượng mưa khác cửa sổ thời gian, không lấy forecast ngày mai làm thời tiết hiện tại.

## Giới hạn nghiên cứu

Công cụ tìm kiếm web đã được thử với từ khóa tài liệu nhà cung cấp, **không chứa tọa độ**, nhưng bị chặn do hết hạn mức (`Weekly/Monthly Limit Exhausted`). Không có MCP tài liệu khả dụng trong bộ công cụ phiên này. Thay thế bằng đọc trực tiếp website chính thức và lần theo các liên kết docs/API mà website cung cấp; không trình bày như đã có kết quả tìm kiếm thành công. Các API keyless đã trả response trực tiếp như bảng trên; chưa có quan trắc trạm độc lập hoặc timestamp ca mưa người dùng, nên không thể kết luận API nào đúng tại thời điểm người dùng thấy mưa.

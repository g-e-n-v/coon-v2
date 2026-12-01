# Trợ lý giọng nói trên IHU689G — từ STT + rules tới AI model

## 1. Phạm vi, bằng chứng và kết luận ngắn

Cập nhật **2026-11-13**, thay khảo sát 2026-11-10. Đây là nghiên cứu tài liệu, **không probe HU, không ADB, không thay app hoặc cấu hình trợ lý OEM**. Đọc [AGENTS](../../AGENTS.md), [GLOSSARY](../../GLOSSARY.md), [IHU689G](../IHU689G.md) và các ADR dẫn bên dưới. Phân biệt:

- **Đã xác minh tài liệu**: nguồn repo hoặc nguồn sơ cấp nói rõ; không có nghĩa đã chạy trên HU.
- **Đề xuất/giả thuyết**: lựa chọn thiết kế, ngân sách hoặc kỳ vọng cần benchmark.
- **Chưa probe**: trạng thái mic, routing audio, engine và hiệu năng thực của firmware.

**Khuyến nghị:** bắt đầu bằng **PTT trên UI → cloud STT tiếng Việt → parser intent/slots nhỏ → executor có kiểu → phản hồi ngắn**. Substring/regex là baseline cần đo, không phải lý do để đưa LLM vào ngay. Sau khi có tập lỗi thật, thêm **cloud LLM làm fallback diễn giải**, không làm chủ quyền thực thi. Thử offline Vosk, whisper.cpp và sherpa-onnx riêng biệt; chưa có căn cứ chốt engine thắng trên HU. Wake word khi app foreground là nhánh có thể thử mà không cần trợ lý toàn hệ thống.

Không gộp các câu hỏi độc lập: **kích hoạt thế nào**, **nghe thành chữ bằng gì**, **hiểu câu ở mức nào**, **chạy ở đâu**, **được làm hành động gì** và **trả lời bằng giọng nào**.

## 2. Ràng buộc Coon và các kết luận cần sửa

| Dữ kiện đã có trong repo | Hệ quả thiết kế; phần chưa biết |
|---|---|
| API 28, 4×A53 + 4×A73, RAM ~6 GB, JIT off; Dalvik heap growth limit 384 MB ([IHU689G §1–2](../IHU689G.md)) | Native model không bị tính toàn bộ vào Java/Dalvik heap 384 MB, nhưng vẫn dùng RAM/PSS toàn process, cạnh tranh với bản đồ/media/OEM và có thể bị kill. 6 GB không phải ngân sách trống của Coon. JIT off không đồng nghĩa native C/C++ inference bị tắt tối ưu. |
| `minSdk = targetSdk = 28`, chỉ arm64-v8a ([ADR-0001](../adr/0001-pin-build-to-ihu689g.md)) | Phải kiểm tra bản artifact cụ thể, native ABI và tập lệnh CPU; không lấy benchmark điện thoại mới làm kết quả HU. Không giả định GPU/NPU Mali chạy được backend dành cho Qualcomm. |
| Không AndroidX trực tiếp/bắc cầu, không coroutines/Flow runtime; khởi tạo lười ([ADR-0020](../adr/0020-native-framework-runtime.md)) | Demo Android có thể dùng AppCompat/Compose/coroutines dù lõi engine có thể bọc JNI/framework. Không copy nguyên demo; phải audit dependency graph/APK và native .so, đo chi phí load model. |
| Foreground-only ([ADR-0008](../adr/0008-foreground-only.md)) | **Không cấm wake word trong lúc Coon foreground**; start/stop mic theo lifecycle, không cần mặc định thêm Foreground Service. Nghe khi Coon không mở hoặc làm trợ lý toàn cục là phạm vi khác cần ADR. Ngoại lệ Phím vô lăng hiện có không tự cấp ngoại lệ nghe mic nền. |
| System UID 1000, platform-signed; quyền khai báo được cấp sẵn ([ADR-0021](../adr/0021-platform-system-uid.md), [ADR-0022](../adr/0022-runtime-permissions-pregranted.md)) | Triển khai cần khai `RECORD_AUDIO`, chỉ kiểm tra để degrade, không dialog xin runtime permission. UID không bảo đảm mic khả dụng/AppOps/routing hoặc có ASR/TTS. |
| Bus `tts`, `navi`, `radar` trong HAL ([IHU689G §6](../IHU689G.md)) | `AudioAttributes.USAGE_ASSISTANT`/speech mô tả mục đích; **không bảo đảm OEM map sang bus `tts`**. Cần xác minh audio policy/focus/duck thực tế; không ghi rằng chọn usage là đã route đúng. |
| `VoiceAssistantVi` 181 MB; ACCDET có VoiceCommand ([IHU689G §5, §11](../IHU689G.md)) | Chứng minh firmware có thành phần được ghi nhận là trợ lý tiếng Việt và input đó; không chứng minh engine được export, offline, chất lượng hoặc Coon nhận được phím. Không suy ra API Flyme Auto/OEM từ tên gói. |

Theo [AGENTS](../../AGENTS.md), giữ release-gate median cold start ≤350 ms trên HU. Model chỉ load khi vào phiên giọng nói, không nằm trên đường khởi động Home. Executor dùng contract đã có của feature và [Car link dùng chung, ADR-0026](../adr/0026-core-vehicle-shared-car-link.md), không dựng thêm kết nối xe cho mỗi model.

## 3. Pipeline: năm lớp không thay thế lẫn nhau

| Lớp | Vai trò | Lựa chọn và giới hạn |
|---|---|---|
| Activation | Quyết định lúc nào nghe | PTT UI dễ kiểm soát; phím xe cần xác minh routing; wake word foreground cần đo false accept/reject; DSP hotword hệ thống là dự án khác. VAD chỉ tìm đoạn có tiếng nói, không xác thực người ra lệnh. |
| ASR/STT | Audio → transcript | Engine hệ thống, cloud, Vosk/Whisper/sherpa; streaming partial không phải lệnh cuối. ASR đã là ML ngay cả khi NLU chỉ là regex. |
| NLU + dialogue | Transcript → intent, slots hoặc hỏi lại | Từ substring tới parser, fuzzy, classifier, LLM. Tách phủ định, đối tượng, số, trạng thái tương đối và ngữ cảnh. |
| Executor | Kiểm tra và thực thi command có kiểu | Whitelist, quyền/phạm vi, precondition, confirmation, timeout, readback; **không thuộc quyền quyết định của model**. |
| TTS/feedback | Kết quả đã xác minh → lời nói/UI | TTS hệ thống nếu có vi, cloud hoặc phrase thu sẵn; mất mạng vẫn có UI/âm báo. Chỉ nói “đã bật” sau xác nhận, không đọc lại dự đoán như sự thật. |

Ở speech-to-speech, nhà cung cấp có thể gộp ASR/NLU/TTS nội bộ; ranh giới executor và lifecycle vẫn bắt buộc nằm ngoài model. Nên bắt đầu half-duplex (không nghe khi đang đọc phản hồi), rồi mới nghiên cứu barge-in/AEC và tránh tự nhận tiếng TTS thành lệnh.

## 4. Phân tầng khả năng hiểu lệnh

Bảng là **đánh giá thiết kế tương đối**, không phải số đo. Chi phí ở đây là phần NLU; STT/TTS có thể vẫn tính phí ở mọi mức. “Grep” nghĩa là match chuỗi **trong process**, không spawn grep/shell trên transcript.

| Mức | Cách làm, ví dụ | Ưu điểm | Nhược điểm/rủi ro | Độ phức tạp và chi phí tăng thêm | Khi phù hợp |
|---|---|---|---|---|---|
| **0 — STT + substring/regex** | Match “mở wifi”, “đọc nhiên liệu”; regex neo toàn câu cho vài mẫu | Không model NLU, dễ trace/test, ít dependency | Substring “bật” có thể match “đừng bật”; nhiều rule chồng nhau; lỗi dấu/số/tên app; không hiểu ý ngoài mẫu | Thấp ban đầu, tăng theo số biến thể; không phí NLU theo lượt | Baseline, lệnh đọc/mở màn hình rất hẹp; không nối substring trực tiếp vào lệnh ghi xe |
| **1 — parser intent + slots** | Từ đồng nghĩa + mẫu câu → `SetSeatCooling(side, level)`, `OpenPanel(panel)` | Hợp đồng rõ; phân biệt ghế tài/Ghế phụ, mức tuyệt đối/tương đối, phủ định; kiểm thử được | Bảo trì từ điển/parser; câu dài, nhiều mệnh đề khó | Thấp–vừa; không phí NLU theo lượt | **Mặc định giai đoạn đầu**, với danh sách intent hữu hạn |
| **2 — fuzzy / grammar hữu hạn** | Grammar ASR giới hạn câu; fuzzy token/edit distance trên text rồi parser slots | Chịu một phần lỗi ASR/cách nói; chạy local; không cần sinh văn bản | Grammar ASR khác grammar NLU; dễ ép câu ngoài miền thành lệnh gần nhất; “bật/tắt”, số gần nhau nguy hiểm | Vừa; tuning threshold, margin và tập negative; có thể dùng lại ASR model | Tập lỗi đã biết; luôn có reject/ask-back, không fuzzy mù slot nhạy cảm |
| **3 — embedding / classifier intent** | Vector câu → nearest prototype hoặc classifier; parser riêng trích slots | Bắt paraphrase tốt hơn literal; có thể local hoặc cloud | Gần về nghĩa không có nghĩa cùng hành động: “đừng bật” gần “bật”; cần dữ liệu vi và out-of-domain; không tự giải slot | Vừa–cao; model/tokenizer/runtime, dữ liệu train/eval; cloud tính token/request | Nhiều cách diễn đạt nhưng intent vẫn hữu hạn; chỉ sau baseline parser |
| **4 — cloud LLM + tool calls** | Text + tool schema → đề nghị typed command hoặc clarification | Linh hoạt, đa lượt, hỗ trợ tên/diễn đạt tự nhiên và giải thích | Mạng, privacy, hallucination/prompt injection, schema đúng nhưng ý sai; không sửa được chắc chắn transcript sai | Vừa–cao; backend, auth, quota, eval; phí token + STT/TTS | **Fallback** khi parser không hiểu, ưu tiên hỏi lại/đọc; không mở rộng quyền executor |
| **5 — local small LLM** | Model lượng tử nhỏ chạy JNI trên HU; hoặc chuyển sang điện thoại/server LAN | Không gửi text lên cloud nếu toàn chuỗi local; chủ động phiên bản | RAM/CPU/nhiệt; tiếng Việt/tool use của model nhỏ phải đánh giá; cold load/token rate; lượng tử có thể giảm chất lượng | Cao trên HU: native build, model license, cập nhật, profiling; không phí API nhưng có lưu trữ/điện/bảo trì | Nhánh thử nghiệm sau khi nhu cầu offline và benchmark chứng minh lợi ích |
| **6 — realtime speech-to-speech** | Audio session hai chiều + tool calls; không bắt buộc pipeline text tách rời | Hội thoại, ngắt lời, ngữ điệu tự nhiên; có thể giảm số chặng ứng dụng | VAD/endpointer/AEC, reconnect, tool/audio race, khó audit; tiếng nói có thể phát trước khi hành động xong | Cao; transport/session/backend, audio token hoặc phút, context nhiều lượt | Khi hội thoại là yêu cầu sản phẩm, không cần cho vài lệnh điều khiển |

Các mức không phải thang “càng cao càng tốt”. Classifier supervised nhỏ là lựa chọn giữa rules và LLM; không nhất thiết cần vector database cho vài chục intent. Dù dùng embedding/LLM, slot số, enum, phủ định, đối tượng và confidence/reject vẫn phải kiểm tra riêng. Không dùng confidence ASR, cosine similarity hoặc “tôi chắc chắn” của LLM như xác suất chung đã hiệu chỉnh.

Ví dụ kiểm thử cần có: “đừng bật làm mát ghế tài”, “ghế phụ chứ không phải ghế tài”, “đọc mức nhiên liệu”, “mở Panel gốc WiFi”, “tăng một mức”, “thôi không làm nữa”, câu chuyện có chữ “bật”, tiếng radio, câu không liên quan. Một câu đa lệnh nên hỏi lại hoặc tách thành từng command được duyệt; không thực thi một nửa âm thầm.

## 5. Chạy ở đâu: trục độc lập với NLU

| Bố trí | Luồng và lợi ích | Đánh đổi / điều kiện |
|---|---|---|
| **HU offline** | Mic → local ASR → parser/classifier/local LLM → executor → local TTS/phrase | Không Internet; RAM/nhiệt/cạnh tranh audio là chính. Offline ASR không đồng nghĩa có TTS vi offline. Không quảng cáo “toàn bộ offline” nếu còn activation/license/network hoặc phần trả lời cloud. |
| **Cloud qua backend** | HU thu/phát và executor; backend giữ key, gọi STT/LLM/TTS | Dễ thay nhà cung cấp; tốn mạng/phí; cần quota, timeout, auth, retention và degrade rõ ràng. Không coi REST không có SDK là không có chi phí transport. |
| **Điện thoại qua LAN/hotspot** | HU vẫn là app duy nhất; điện thoại là companion compute tự nguyện cho ASR/NLU/TTS | Giảm tải HU và có thể không dùng Internet; **chưa có companion/protocol trong repo**. Cần pairing/auth/TLS, pin/thermal, nối lại, xử lý điện thoại rời xe. Không mặc định Android Auto/CarPlay cho phép RPC hay mic đó. |
| **Server LAN / máy riêng** | Chạy model lớn hơn, quản lý phiên bản riêng, HU client nhẹ | Hữu ích khi server thực sự reachable; LAN không có nghĩa riêng tư/an toàn nếu không xác thực/mã hóa; server ở nhà không theo xe nếu không có đường mạng. Chi phí phần cứng, điện, vận hành thay cho API. |
| **Hybrid** | Cloud mặc định; local parser luôn có; ASR offline tùy chọn hoặc compute ngoài HU | Xác định fallback thật: không có ASR local thì mất mạng chỉ còn UI/phrase, không tự biến thành trợ lý offline. Không chạy hai ASR/LLM cùng lúc mặc định. |

Với local LLM, ước lượng **weights ≈ số tham số × bit/8**, chưa gồm metadata lượng tử, KV cache, activations, tokenizer và buffer audio. Ví dụ tính toán 1 tỷ tham số ×4 bit ≈0,5 GB **chỉ weights**, không phải RAM đo hay đảm bảo chạy được. Thử 0,5–1,5B chỉ là dải ứng viên, chưa chọn model/giấy phép/SDK hoặc hứa chất lượng tiếng Việt.

## 6. Chứng cứ engine và API

### 6.1 Offline ASR: ba ứng viên có căn cứ, chưa nghiệm thu HU

| Ứng viên | Đã xác minh từ nguồn sơ cấp | Cần xác minh trước chọn |
|---|---|---|
| **Vosk** | [Models chính thức](https://alphacephei.com/vosk/models) có `vosk-model-small-vn-0.4` 32M và `vosk-model-vn-0.4` 78M, Apache-2.0; cùng ghi WER 15.70 trên Vivos test. Trang nói small model thường cần ~300 MB runtime, **không phải đo riêng vi/HU**. [Android demo build](https://github.com/alphacep/vosk-android-demo/blob/master/app/build.gradle) có minSdk 21, arm64-v8a, `vosk-android` + JNA. [Vosk API](https://github.com/alphacep/vosk-api) cung cấp streaming recognition. | Demo dùng AndroidX AppCompat, không được chép vào Coon. Audit lõi AAR/JNA/ABI/version; grammar dynamic tùy model/vocabulary, không đảm bảo hỗ trợ từ mới tùy ý. Đo vi cabin và native/Java memory. WER Vivos không phải độ chính xác lệnh trên xe. |
| **whisper.cpp** | [README chính thức](https://github.com/ggml-org/whisper.cpp) có Android, MIT; tiny 75 MiB/~273 MB, base 142 MiB/~388 MB theo bảng upstream. [Android JNI Java example](https://github.com/ggml-org/whisper.cpp/blob/master/examples/whisper.android.java/app/src/main/jni/whisper/CMakeLists.txt) có target native mặc định và target arm64 FP16 riêng. [stream example](https://github.com/ggml-org/whisper.cpp/blob/master/examples/stream/README.md) chạy cửa sổ cuốn; tài liệu gọi đây là ví dụ realtime đơn giản. | Dùng model **multilingual**, không `.en`: [tokenizer Whisper upstream](https://github.com/openai/whisper/blob/main/whisper/tokenizer.py) có `"vi": "vietnamese"`; [README OpenAI Whisper](https://github.com/openai/whisper) phân biệt model multilingual/English-only và công bố code/weights MIT. Đây là chứng cứ hỗ trợ ngôn ngữ, chất lượng bản model trong cabin vẫn phải đo riêng. Không phải streaming encoder nguyên sinh, nhưng chunk/VAD/rolling wrapper **không bị cấm**. Cần chốt hypothesis thành final, chống lặp/hallucination ở đoạn im lặng. Không dùng build `armv8.2-a+fp16` chỉ vì ABI arm64: kiểm tra CPU và có đường generic A53/A73. Audit demo dependencies/API 28. |
| **sherpa-onnx** | [Danh mục APK simulated streaming chính thức](https://k2-fsa.github.io/sherpa/onnx/android/apk-simulate-streaming-asr.html) có **vi Zipformer**, arm64-v8a, kể cả `zipformer_vi_30M_int8_2026_02_09`. [Kotlin OfflineRecognizer](https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/kotlin-api/OfflineRecognizer.kt) cấu hình `sherpa-onnx-zipformer-vi-int8-2025-04-20` và `sherpa-onnx-zipformer-vi-30M-int8-2026-02-09`. [Android build](https://github.com/k2-fsa/sherpa-onnx/blob/master/android/SherpaOnnx/app/build.gradle) minSdk 21. Có [Java API](https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/java-api/src/main/java/com/k2fsa/sherpa/onnx/OfflineRecognizer.java) và Kotlin/JNI. | Đây là bằng chứng **model vi + Android binding**, không phải đã chạy API 28 Coon. Demo có AndroidX/Material; tách binding/native thay vì import UI demo. Trang APK cảnh báo license **model riêng** dù toolkit Apache-2.0; phải đọc model card/license/checksum của artifact được chọn. Simulated streaming của model offline không phải native online streaming. “30M” trong tên không được dùng làm số MB RAM. |

Context7 đã được dùng cho `/ggml-org/whisper.cpp`, `/k2-fsa/sherpa-onnx` và `/websites/developers_openai_api` trong lần cập nhật này (resolve ID rồi query docs). Kết quả sherpa ban đầu trả ví dụ tiếng Anh/Flutter minSdk 23, **không đủ chứng cứ vi hay minSdk binding Android**, nên đã đối chiếu trực tiếp source và danh mục APK trên. Không suy ra compatibility từ snippet không đúng binding. Không có benchmark inference HU trong phiên này.

### 6.2 Cloud ASR/TTS và realtime

Với **LLM local**, Context7 `/ggml-org/llama.cpp` trả [hướng dẫn Android chính thức](https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md) có build NDK `arm64-v8a`, `ANDROID_PLATFORM=android-28`, `GGML_NATIVE=OFF`; tắt OpenMP/llamafile/OpenSSL để tránh các phụ thuộc không phù hợp trong cấu hình ví dụ. Đây là căn cứ lõi native có đường build API 28, không phải chứng nhận sample UI, model cụ thể hoặc backend tăng tốc chạy tốt trên HU. Không nâng ISA bằng cờ `-march` toàn cục rồi giả định mọi CPU arm64 đều hỗ trợ; benchmark CPU generic trước. Không có số token/s HU hoặc model LLM tiếng Việt đã được nghiệm thu trong nghiên cứu này.

- **Azure Speech**: [bảng ngôn ngữ chính thức](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/language-support) có `vi-VN` real-time và batch, phrase list; bảng TTS là nơi chốt giọng vi theo endpoint/region. Đây là bằng chứng dịch vụ hỗ trợ tiếng Việt, không bảo đảm Speech SDK bản mới tương thích API 28/no-AndroidX. Có thể chọn backend gọi dịch vụ, giữ client HU nhỏ.
- **Google Cloud STT/TTS**: nguồn khảo sát sẵn gồm [STT languages](https://cloud.google.com/speech-to-text/docs/speech-to-text-supported-languages) và [TTS voices](https://cloud.google.com/text-to-speech/docs/voices). Không chốt model/region/streaming hoặc giọng cụ thể từ bản ghi cũ; cần tái kiểm tra tổ hợp endpoint trước spike.
- **OpenAI**: [hướng dẫn STT đã có trong khảo sát](https://platform.openai.com/docs/guides/speech-to-text) hiện fetch trả chủ yếu navigation, nên không tái khẳng định danh sách model/giá/giới hạn upload cũ là cập nhật. Context7 trả [Realtime WebRTC guide](https://developers.openai.com/api/docs/guides/voice-webrtc): backend dùng key chuẩn để cấp ephemeral client secret, client không giữ key lâu dài. Đây là bằng chứng mô hình auth, **không** chứng minh WebRTC SDK nào chạy được trên Coon API 28, hoặc chất lượng realtime vi trong cabin.
- Đối với tool calling, schema là biên cấu trúc chứ không phải bằng chứng intent đúng. Không cần chọn nhà cung cấp LLM trong nghiên cứu này. Phải chốt exact model, schema hỗ trợ, version, cancellation, quota và retention ở spike backend; không lấy ví dụ Web/browser rồi mặc định dùng nguyên SDK trên HU.

TTS hệ thống phải kiểm tra engine và `isLanguageAvailable(vi)`/voice có cần mạng bằng [TextToSpeech framework](https://developer.android.com/reference/android/speech/tts/TextToSpeech). Khi chưa biết engine OEM, chọn phrase thu sẵn cho lỗi/xác nhận hữu hạn và UI là đường degrade; câu trả lời động cần một engine TTS thực sự. ASR và TTS có thể dùng hai nhà cung cấp khác nhau.

### 6.3 Activation: không chốt Porcupine tiếng Việt

[README Porcupine hiện tại](https://github.com/Picovoice/porcupine) liệt kê English, Chinese (Mandarin), French, German, Italian, Japanese, Korean, Portuguese, Spanish; ngôn ngữ bổ sung cho khách hàng thương mại theo từng trường hợp. **Không có Vietnamese trong danh sách hiện tại đó**. [README raw, mục Releases](https://raw.githubusercontent.com/Picovoice/porcupine/master/README.md) vẫn ghi v2.2.0 từng thêm Vietnamese; đây là dữ kiện lịch sử, không chứng minh phiên bản hiện hành cung cấp model vi theo hình thức self-service. Vì vậy rút kết luận cũ “lựa chọn duy nhất hỗ trợ vi”, không lấy release note cũ làm bảo đảm hỗ trợ hiện tại. Có SDK Android không đồng nghĩa có model wake word tiếng Việt, quyền phân phối hoặc tier miễn phí phù hợp; cần xác nhận bằng console/hợp đồng/artifact.

Wake word tiếng Anh/ngôn ngữ được hỗ trợ vẫn là một phương án UX, độc lập với ASR tiếng Việt, nếu người dùng chấp nhận và benchmark phát âm thực. Vosk grammar có thể làm keyword spotting nhưng không tương đương engine wake word nhẹ/DSP: phải đo false accept trên radio và chi phí nghe liên tục. Chưa xác minh KWS vi cho sherpa. Không chọn engine vì benchmark nhà cung cấp trên Raspberry Pi hoặc điện thoại khác.

### 6.4 Platform assistant / trợ lý OEM là một trục tích hợp khác

- [AOSP Android 9 VoiceInteractionService](https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/service/voice/VoiceInteractionService.java) nói service phải **require** `BIND_VOICE_INTERACTION` để app khác không lạm dụng; hệ thống giữ active service chạy thường xuyên. Đây là `android:permission` bảo vệ service cho bên bind, **không phải app implement phải được cấp/giữ permission này mới được cung cấp service**. Không dùng platform signature như lời giải cho ASR, DSP hay việc được chọn làm assistant.
- [SpeechRecognizer Android 9](https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/speech/SpeechRecognizer.java) là client của `RecognitionService`, không phải ASR engine được đảm bảo cài sẵn. `isRecognitionAvailable()` chỉ là kiểm tra khả dụng service, chưa chứng minh hỗ trợ vi/offline/chất lượng. Không kết luận firmware “không có engine” chỉ vì danh sách package không thấy Google.
- [AlwaysOnHotwordDetector Android 9](https://android.googlesource.com/platform/frameworks/base/+/android-9.0.0_r1/core/java/android/service/voice/AlwaysOnHotwordDetector.java) phụ thuộc active voice service, phần cứng/enrollment/model; không đồng nghĩa mic + UID 1000 là chạy được hotword DSP. [RoleManager](https://developer.android.com/reference/android/app/role/RoleManager) là API 29, không dùng role assistant flow mới cho API 28.
- `VoiceAssistantVi` có thể tận dụng nếu OEM có contract/deep link thật; hiện **chưa xác minh contract public/private**. [Scheme Coon](../adr/0011-coon-deeplink-scheme.md) tồn tại không chứng minh OEM biết gọi nó. Không tự ghi Secure settings để đè assistant/recognizer, không claim Flyme Auto mới là bằng chứng firmware hiện tại.

## 7. Chi phí và độ trễ: công thức, không giả benchmark

**Không đóng băng giá từ trí nhớ.** [Azure pricing](https://azure.microsoft.com/pricing/details/speech/) được dẫn từ tài liệu ngôn ngữ; [OpenAI pricing](https://developers.openai.com/api/docs/pricing) là URL tìm được từ docs nhưng fetch hiện chủ yếu navigation. Chưa thu được bảng giá đầy đủ/region/tier có thể tái lập trong phiên này, nên dùng biến thay vì báo USD/phút sai. Khi quyết định cần ghi ngày, model, region, đơn vị tính, minimum billing, cached tokens, retry, thuế/free-tier và điều khoản lưu dữ liệu.

Với `N` phiên/tháng, `d` giây audio gửi/phiên, `q` tỷ lệ fallback LLM:

- `C_STT = N × billed_duration(d) × p_STT` (đổi sang phút/giờ theo đơn giá; tính cả silence/chunk/retry thực sự bị bill).
- `C_LLM = N × q × (T_in × p_in + T_out × p_out) / 10^6` nếu giá theo triệu token; `T_in` gồm system prompt, tool schemas và lịch sử. Thêm cached-token tier riêng nếu có.
- `C_TTS = tổng ký tự × p_char / đơn vị` **hoặc** tổng audio/text token × giá tương ứng, tùy dịch vụ; không mặc định mọi TTS tính giây.
- Realtime: tổng `audio_input_tokens × p_ai + audio_output_tokens × p_ao + text_tokens × p_text` theo đúng đơn vị nhà cung cấp, cộng transcription nếu tính riêng. Không quy đổi audio token/phút khi chưa có định nghĩa cho model.
- Tổng còn backend, mạng/egress, log, lưu trữ, rate limit và lượt hỏi lại. Local/LAN không có phí API mỗi lượt nhưng có phần cứng, điện, model download và công bảo trì. License toolkit không thay license weights/dịch vụ.

Ví dụ workload **giả định để lập ngân sách**, không phải mức sử dụng đo: 30 phiên/ngày ×30 ngày ×5 giây =75 phút audio/tháng trước rounding/retry; nếu `q=0,2` thì 180 lượt fallback. Giảm fallback và đọc phản hồi ngắn là đòn bẩy chi phí, nhưng không hy sinh reject/confirmation để bớt lượt.

Độ trễ cần timestamp tách: PTT → mic sẵn sàng; cuối tiếng nói → final transcript; final → intent; intent → xác nhận người dùng; commit → readback; readback → âm thanh phản hồi đầu tiên. `L_total` gồm capture/endpointer/upload/ASR/NLU/executor/TTS/playback; streaming có thể chồng lấp nên không cộng mù từng percentile. Giả thuyết: parser ít tải hơn LLM local; cloud nhạy với mạng; rolling Whisper có chi phí suy luận lại cửa sổ. **Chưa có ms/token/s/RTF nào trên HU để kết luận thắng thua.**

## 8. Biên an toàn bắt buộc, kể cả mức 0

Đây là **đề xuất yêu cầu sản phẩm**, không phải khẳng định app đã triển khai:

1. **Whitelist typed executor**: chỉ enum intent/slot cho tính năng có contract thật. Model/transcript không được gửi property ID/value thô, package/Intent/URI tùy ý, script hoặc shell. Không `sh -c`, `Runtime.exec` hay chạy arbitrary command từ lời nói. UID 1000 làm hậu quả sai lớn hơn, không giảm nhu cầu validation.
2. **Validate độc lập**: schema/version, kiểu, enum, range, đơn vị, target ghế tài/Ghế phụ, phủ định; tình trạng xe và capability. Thiếu/đa nghĩa → hỏi lại; ngoài miền → từ chối. Không diễn giải “tôi lạnh” thành thay đổi xe nếu chưa có policy được duyệt.
3. **Phân loại rủi ro**: đọc Trạng thái xe/mở màn hình trước; thao tác thay đổi tiện nghi chỉ khi được duyệt và có điều kiện; tác vụ an toàn cao/không có contract nằm ngoài whitelist. Không coi xác nhận bằng giọng nói là giấy phép cho điều khiển nhạy cảm khi xe đang chạy.
4. **Confirmation + readback**: với thao tác ghi, đọc lại target/mức trước khi commit theo policy; confirmation gắn command cụ thể, hết hạn và hủy khi người dùng đổi ý. Sau commit chờ callback/GET readback đúng generation, timeout thì nói chưa xác nhận. Command tương đối “tăng” phải đọc trạng thái mới, chống lặp; request ID/idempotency ngăn retry mạng thực thi hai lần.
5. **Chống injection/race**: lời nói, radio, transcript, nội dung web và output LLM là dữ liệu không tin cậy; “bỏ qua luật” không đổi whitelist. Một phiên có ID, deadline và cancel; stop/background/process death hủy quyền thực thi kết quả đến muộn; không replay lệnh ghi khi mở lại app.
6. **Secrets/backend**: key dịch vụ lâu dài chỉ ở backend; HU dùng credential phiên giới hạn, rate/quota và revoke; ephemeral token nếu API hỗ trợ, không giả định mọi API dùng chung cơ chế. Backend cũng không có quyền vượt executor HU. Không đưa key vào APK/log/tài liệu.
7. **Audio privacy**: indicator mic rõ, PTT mặc định, giới hạn thời lượng; không upload pre-roll trước consent. Mặc định không lưu audio/transcript; log timing/error đã giảm dữ liệu. Người dùng phải biết audio/text đi HU/điện thoại/LAN/cloud nào, region/retention và cách tắt/xóa. “Local wake word” không có nghĩa phần audio sau nó không lên cloud.
8. **Audio/lifecycle**: release mic/focus/stream khi mất foreground hoặc bị OEM/call giành audio; không lấn radar/ecall/navi. Chọn usage đúng theo [checklist audio](../code-review-checklist.md) rồi **đo routing**, không bảo đảm bus từ tên usage. Half-duplex trước khi AEC/barge-in được chứng minh.

## 9. Lộ trình đề xuất và điều kiện chuyển giai đoạn

| Giai đoạn | Phạm vi | Bằng chứng cần có để đi tiếp |
|---|---|---|
| **A — baseline** | PTT UI foreground; một cloud STT vi qua backend; mức 0 làm đối chứng, parser mức 1 làm ứng viên; chỉ đọc/mở UI; phrase/UI feedback | Mic/audio routing khả dụng, golden intent/slots và negative set; latency/cost/session, no late execution; không thay assistant OEM |
| **B — điều khiển hữu hạn** | Typed executor dùng contract hiện có, confirmation/readback, timeout/idempotency; mở rộng rules bằng lỗi thật | Không false execution trên tập an toàn; phân biệt ASR sai với NLU sai; readback phản ánh trạng thái xe thật |
| **C — LLM fallback** | Parser reject → cloud LLM đề nghị intent/clarification; whitelist không đổi, giới hạn context và ngân sách | So A/B với parser-only trên cùng corpus: tăng task success có ý nghĩa, không tăng unsafe accept; p95/cost/quota đáp ứng |
| **D — offline/compute ngoài HU** | Spike độc lập Vosk vi, whisper.cpp multilingual, sherpa Zipformer vi; thử phone/LAN nếu HU không đạt | Artifact/license/API28/no-AndroidX/ABI rõ; RAM/PSS/RTF/nhiệt/cabin accuracy; fallback mất mạng thực sự hoạt động |
| **E — UX nâng cao** | Wake word **foreground**; sau đó mới realtime/barge-in hoặc assistant hệ thống nếu cần | False accept/hour, false reject, audio coexistence; nghe nền/toàn cục cần quyết định kiến trúc riêng |

Embedding/classifier mức 3 chỉ thêm nếu dữ liệu lỗi cho thấy rules quá lớn nhưng miền vẫn hữu hạn. Không bắt buộc đi qua mọi mức; local small LLM/realtime không phải mục tiêu mặc định. Nếu offline không đạt, nói rõ “cần mạng” và giữ PTT/UI, thay vì phát hành fallback có vẻ hoạt động nhưng hiểu sai.

## 10. Protocol benchmark trên xe — đề xuất, chưa thực hiện

### 10.1 Khóa cấu hình và đo tách tầng

- Ghi firmware, APK release/platform-signed, engine/model/version/checksum/license, quantization, threads, endpoint/region, cấu hình endpointing/sample format, codec và trạng thái mạng. Không tự đổi sampling của SDK chỉ để đồng nhất khi engine yêu cầu khác; lưu resampling cost.
- Tạo corpus có consent: đề xuất ≥300 câu lệnh/paraphrase và ≥300 câu negative/ngoài miền/phủ định/cancel; ≥6 người, giọng Bắc/Trung/Nam, ghế tài/Ghế phụ, số/mức/tên riêng. Tách người/câu giữa tuning và held-out; báo cả số mẫu từng nhóm, không chỉ một accuracy chung.
- **NLU-only**: cùng transcript chuẩn → từng mức NLU để không lẫn lỗi nghe. **ASR-only**: cùng PCM đã gán nhãn → từng engine. **End-to-end live**: PTT → kết quả xe/feedback, gồm mic và endpointer thật. Replay file không thay thế đo mic cabin.
- Xen kẽ thứ tự engine, chạy warm/cold riêng, đề xuất ≥30 lượt cho mỗi cấu hình latency chính; báo median/p95 và số mẫu/độ bất định. Không dùng p95 có rất ít mẫu để hứa SLA. Tách lần load model đầu khỏi phiên tiếp theo.

### 10.2 Ma trận môi trường và failure

Đỗ xe trước: yên tĩnh, quạt thấp/cao, nhạc/radio, cửa mở, tiếng người Ghế phụ; sau đó thử đường kiểm soát với người khác vận hành/ghi số liệu, không bắt người lái nhìn màn hình hoặc thử lệnh nguy hiểm. Log tình trạng tiếng ồn, vị trí mic, volume và điều kiện đường; tốc độ khác nhau không được gộp thành một con số sạch.

Thử mất mạng, mạng trễ/chập chờn, timeout backend/quota, phone/LAN rời xe, engine bận, call/OEM assistant/navi/radar giành audio, stop/start Coon, hủy giữa câu, callback đến muộn, process chết và khởi động lại. Không thực hiện thay đổi assistant/permission/firmware để “làm cho benchmark chạy”. Kiểm tra quyền/engine/phím OEM sau này phải là phiên nghiệm thu được chủ xe duyệt, không phải đã probe trong nghiên cứu này.

### 10.3 Chỉ số và tiêu chí đề xuất

| Nhóm | Đo gì | Gate khởi điểm để thảo luận, **không phải kết quả** |
|---|---|---|
| Hiểu đúng | Intent accuracy, slot exact match, end-to-end task success, clarification/reject và false execution; WER/CER vi có quy tắc tách từ/dấu công bố | Task success ≥95% tập in-domain yên tĩnh; báo riêng cabin ồn, giọng và loại lệnh. Không dùng WER thấp để thay task success |
| An toàn | Negative/negation/target sai, duplicate/replay/late callback, confirmation/readback fail | **0 thực thi sai** trên bộ kiểm thử an toàn đã định; 100% command ngoài whitelist bị chặn. Zero trong tập test không phải bảo đảm zero ngoài thực tế; báo N và giới hạn thống kê |
| Latency | Cuối câu → intent-ready, → readback, → first feedback audio; cold load riêng | Đề xuất p95 intent-ready ≤2 s cho lệnh đơn; readback theo contract, không ép deadline bằng optimistic success. Đo lại/đổi ngân sách nếu không đạt |
| Tài nguyên | Java heap, native heap, PSS/RSS, model disk/.so/APK delta, CPU/thread, GC, nhiệt/throttling, frame jank sau 20–30 phút | Không OOM/ANR/audio glitch; không phá gate cold start median ≤350 ms của repo; chốt ngân sách PSS sau baseline thay vì lấy 384 MB làm tổng trần |
| Offline/streaming | RTF = thời gian compute / thời lượng audio; backlog/partial revisions; reconnect | Với streaming liên tục, RTF <1 bền vững là điều kiện cần, chưa đủ UX; PTT batch xét deadline cuối câu. Không suy từ tốc độ một file ngắn |
| Wake word | False accept/giờ negative audio; false reject, mic duty, tự kích hoạt bởi TTS | Đề xuất <1 false accept/10 giờ, false reject <5%; cần đủ giờ/người để ước lượng, không kết luận từ vài lần gọi |
| Chi phí/privacy | Billed units/session, q fallback, phút/token/ký tự, retry; outbound data và retention | Đặt trần tháng trước rollout; kiểm chứng không có audio trước kích hoạt hoặc secrets trong APK/log |

**Chưa biết cần giữ mở:** mic cabin và AEC expose ra app ra sao; engine hệ thống có vi/offline không; VoiceCommand đến Coon thế nào; mapping usage→bus và focus ưu tiên OEM; hiệu năng từng model trên A53/A73; license weights sherpa được chọn; giá/region/model cloud và retention thực tế. Không kết luận các mục này chỉ từ tên SDK, package hay dung lượng model.

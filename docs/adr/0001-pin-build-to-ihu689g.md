# Pin toàn bộ build vào IHU689G

Coon chỉ chạy trên đúng một thiết bị: head unit IHU689G, Android 9 (API 28), arm64-v8a, không đổi về sau. Vì thế `minSdk = targetSdk = 28`, compileSdk là bản stable mới nhất, `abiFilters` chỉ `arm64-v8a`, và code không viết guard theo API level. `targetSdk = 28` giữ hành vi cũ (không scoped storage, không background restriction mới) — những restriction đó không có nghĩa trên thiết bị này.

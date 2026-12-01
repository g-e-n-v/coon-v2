# Hub cho phép cập nhật app hệ thống trên mọi baseline firmware

Catalog schema v2 (repo `coon-hub`) thay `factory` — một baseline bắt buộc khớp versionCode + sha256 với APK gốc trên xe — bằng `factories`: mảng baseline firmware mà bản vá đã kiểm thử, chỉ là metadata ghi nhận và backup APK gốc; Coon không đối chiếu và không chặn cài theo field này. Lý do: cùng một app hệ thống tồn tại ở nhiều firmware khác nhau, khoá cứng một baseline khiến mọi xe khác bị "Không khả dụng" và danh sách phải đuổi kịp từng xe.

Rủi ro cài lệch base được chấp nhận có kiểm soát: APK vá vẫn phải ký platform key đúng thì PMS mới nhận là update của system app, `NEWER` vẫn chặn việc Hub tự downgrade, và rollback vẫn qua "Gỡ cập nhật" về bản `/system` thật của firmware hiện tại. Coon chưa release nên schema đổi breaking cùng lúc cả hai repo, không cần đọc schema v1.

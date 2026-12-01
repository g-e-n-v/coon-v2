# Hub tải trực tiếp khi foreground, không tiếp tục tác vụ sau process death

Hub dùng catalog HTTPS như prototype và transport framework `HttpURLConnection` trên executor, không thêm thư viện network hay Foreground Service; tải vào file tạm, kiểm tra kích thước, SHA-256 và APK trước khi giao cho PackageInstaller. Không chọn DownloadManager khi chưa có bằng chứng provider hoạt động trên HU và yêu cầu sản phẩm là huỷ/xoá tải dở khi rời foreground, không resume.

Người dùng chủ động chọn không lưu dấu tác vụ: huỷ được trong tải/xác minh, sau khi commit cài/gỡ thì không huỷ; lần mở Hub tiếp theo dọn file mồ côi và đọc lại PackageManager, không tiếp tục cài hoặc chạy bù hook. Cài/gỡ app cùng UID có thể giết Coon và làm mất hook, giới hạn này được chấp nhận; reboot luôn cần xác nhận riêng.

Hub chọn release có versionCode cao nhất kể cả beta nhưng không tự downgrade. Bản vá hệ thống chỉ được cài khi bản gốc tương thích, còn Gỡ cập nhật đưa về bản `/system` thực tế của firmware hiện tại, không tải APK factory để ghi đè và không xoá app hệ thống. UI theo source prototype mới; an toàn thao tác thật được ưu tiên hơn thứ tự xác minh mô phỏng.

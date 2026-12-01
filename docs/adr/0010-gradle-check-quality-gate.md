# Gate chất lượng duy nhất là `./gradlew check`

`./gradlew check` chạy ktlint + detekt + Android Lint + unit test và phải xanh trước mọi commit. Solo dev, chưa có CI riêng: gate cục bộ là ranh giới chất lượng; cấu hình detekt/ktlint giữ ở mức mặc định nhẹ để gate được chạy thường xuyên thay vì bị bỏ qua vì chậm.

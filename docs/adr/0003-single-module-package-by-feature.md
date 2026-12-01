# Một module `:app`, tổ chức package-by-feature

Solo dev với một thiết bị: multi-module Gradle không mua isolation hay build time đáng kể, chỉ thêm ceremony. Toàn bộ code nằm trong một module, phân package theo feature (`app.coon.feature.*`) và vùng dùng chung (`app.coon.core.*`); ranh giới feature được giữ bằng quy ước import, không bằng Gradle.

_Considered options_: multi-module `:feature:*` (theo gợi ý skill `android-kotlin` chung) — bị loại vì chi phí cấu hình vượt lợi ích ở quy mô hiện tại; tái considerar khi số feature hoặc số dev tăng.

# MVVM pragmatic thay vì MVI

Status: partially superseded by [ADR-0020](0020-native-framework-runtime.md).

StateHolder thuần, listener và event một lần thay ViewModel/StateFlow/Channel. Giữ state bất biến, tách UI khỏi logic và không áp full MVI. Đoạn dưới là implementation lịch sử.

ViewModel expose `StateFlow<UiState>` bất biến (Loading/Content/Error) và one-shot event qua `Channel`; không dùng reducer/intent đầy đủ. Giá trị MVI mang lại (traceability, reducer thuần) không đáng bằng ceremony boilerplate cho app một người trên một thiết bị.

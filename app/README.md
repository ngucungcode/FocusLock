# Module `:app` — FocusLock (`com.focuslock.fl`)

Mô-đun ứng dụng chính của **FocusLock (`FL`)**, hỗ trợ Android 9.0+ (`minSdk = 28`, `targetSdk = 35`) và `Direct Boot`.

## Các gói thành phần (`com.focuslock.fl`)

- **`data/`**: Cơ sở dữ liệu `Room` (`FocusLockDatabase`) và `ActiveSessionStore` hoạt động trên `DeviceProtectedStorageContext`, lưu Hồ sơ Whitelist, Lịch khoá tự động (đóng băng 15 phút trước giờ học), Ghi chú nhanh, Thông báo bị chặn, Thống kê tích luỹ và bộ đếm thời gian đơn điệu.
- **`domain/`**: `SystemAllowlistEvaluator` xác định danh sách an toàn lõi hệ thống (SystemUI, bàn phím hiện hành, cuộc gọi SIM đến, bảng Wi-Fi/Âm lượng an toàn) và danh sách gói có thể đóng băng qua Shizuku.
- **`enforcement/`**:
  - `FocusSessionService`: Dịch vụ tiền cảnh điều phối bộ đếm thời gian, chu kỳ Pomodoro và Vé khẩn cấp 3 phút.
  - `ShizukuSuspender`: Thực thi đóng băng/mở băng gói ứng dụng theo lô qua Shizuku Binder.
  - `FocusAccessibilityService` & `FloatingCountdownOverlay`: Canh gác cửa sổ tiền cảnh, phủ màn chắn tức thì và hiển thị đồng hồ nổi.
  - `ScheduleCoordinator` & `ScheduleAlarmReceiver`: Lập lịch nhắc trước 5 phút và tự động kích hoạt phiên khoá.
  - `DirectBootReceiver`, `FocusDeviceAdminReceiver`, `QuickLockTileService`.
- **`notifications/`**: `FocusNotificationListener` chặn thông báo ngoài Whitelist và lưu vào Hộp thư tổng kết sau giờ học.
- **`audio/`**: `ProceduralNoiseEngine` tổng hợp âm thanh PCM 16-bit thời gian thực (`Brown Noise`, `White Noise`, `Tiếng mưa rơi êm`).
- **`browser/`**: `StudyBrowserActivity` kiểm duyệt tên miền ở tầng `WebViewClient`.
- **`ui/`**: Giao diện `Jetpack Compose` nền đen OLED (`FocusSpaceActivity`, `MainActivity`, `EmergencyChallengeModal`, `SafeQuickSettingsSheet`, `ProfilesScreen`, `SchedulesScreen`, `ReviewAndStatsScreen`, `PermissionsSetupSection`).

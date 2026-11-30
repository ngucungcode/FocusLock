# FocusLock (`FL`)

Ứng dụng Native Android (`Kotlin` + `Jetpack Compose`) giúp khoá chặt điện thoại trong thời gian học tập/làm việc đã đặt trước, chỉ cho phép truy cập các ứng dụng và trang web học tập trong **Whitelist**.

## Điểm nổi bật

- **Khoá đa tầng chống kẽ hở**:
  - **Shizuku (`cmd package suspend`)**: Đóng băng ứng dụng ngoài Whitelist ở cấp hệ điều hành (tắt thông báo gốc, chặn cửa sổ nổi và chia đôi màn hình mà không cần xoá tài khoản Google).
  - **Accessibility + Lớp phủ tức thì (`Overlay`)**: Chuyển hướng dưới 40ms về Màn hình Tập trung Tối giản; khoá ứng dụng Cài đặt gốc, trình quản lý Shizuku và trình gỡ cài đặt trong suốt phiên học.
  - **Direct Boot + Đồng hồ đơn điệu (`SystemClock.elapsedRealtime()`)**: Khôi phục khoá ngay từ màn hình khởi động khi tắt nguồn bật lại; miễn nhiễm với thao tác chỉnh nhanh ngày giờ hệ thống.
- **Kỷ luật thông minh & Vé khẩn cấp 3 phút**:
  - Không có nút huỷ phiên học.
  - Mặc định trang bị **Vé khẩn cấp mở tạm 3 phút** (phải giữ sáng màn hình chờ liên tục 180 giây + gõ chuỗi ký tự ngẫu nhiên không cho phép dán -> mở tạm 3 phút rồi tự động khoá lại).
  - Hỗ trợ **Chế độ Tử Chiến** tắt hoàn toàn cả Vé khẩn cấp cho đến khi đồng hồ về `00:00`.
- **Giao diện Tập trung Tối giản (Dumbphone OLED)**:
  - Vòng cung thời gian trực quan + rung nhẹ báo mốc 50% và 5 phút cuối.
  - Mỏ neo 1 mục tiêu chính + 3 bước nhỏ (`Micro-tasks`).
  - Hộp cất ý nghĩ nhanh (`Quick Capture`) & Hộp thư tóm tắt thông báo sau giờ học.
  - Bộ phát âm thanh nền tổng hợp PCM offline (`Brown Noise`, `White Noise`, `Tiếng mưa rơi êm`).
  - **Trình duyệt Học tập Nội bộ** chỉ tải các tên miền học tập được duyệt, chặn sạch mạng xã hội/video giải trí.
  - **Bảng Cài đặt Nhanh An toàn** (Wi-Fi Panel, Âm lượng, Độ sáng, Đèn pin) mà không lộ quyền Cài đặt hệ thống.

## Cách đóng gói APK & Cài đặt

### Cách 1: Tự động biên dịch APK qua GitHub Actions (Không cần máy tính)
1. Đẩy thư mục `FocusLock` lên một kho lưu trữ GitHub cá nhân (có thể để chế độ `Private`).
2. Vào thẻ **Actions** -> workflow **Build FocusLock APK** sẽ tự động chạy và xuất ra 2 tệp:
   - `FocusLock-FL-Debug-APK`
   - `FocusLock-FL-Release-APK`
3. Tải tệp `.apk` về điện thoại để cài đặt trực tiếp.

### Cách 2: Cài đặt siêu tốc và tự cấp quyền bằng Shizuku (`rish`)
Sau khi có tệp `.apk`, chạy lệnh:
```bash
bash scripts/install-via-shizuku.sh /đường/dẫn/tới/app-release.apk
```
Script sẽ tự cài đặt `com.focuslock.fl`, cấp sẵn quyền Lớp phủ (`SYSTEM_ALERT_WINDOW`), Ghi cài đặt (`WRITE_SETTINGS`), Thông báo, miễn trừ tiết kiệm pin và mở ứng dụng.

### Cách 3: Build cục bộ bằng Gradle (JDK 17 + Android SDK 35)
```bash
gradle assembleRelease
```

## Cấu trúc mô-đun
- [`app/`](app/README.md): Mã nguồn ứng dụng Android `com.focuslock.fl`.
- `.github/workflows/build-apk.yml`: Quy trình CI đóng gói APK tự động.
- `scripts/install-via-shizuku.sh`: Công cụ cài đặt & cấp quyền tự động qua Shizuku.

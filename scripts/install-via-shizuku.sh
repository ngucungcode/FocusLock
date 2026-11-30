#!/usr/bin/env bash
set -euo pipefail

APK_PATH="${1:-app/build/outputs/apk/release/app-release.apk}"

if [ ! -f "$APK_PATH" ]; then
  ALT_DEBUG="app/build/outputs/apk/debug/app-debug.apk"
  if [ -f "$ALT_DEBUG" ]; then
    APK_PATH="$ALT_DEBUG"
  else
    echo "Không tìm thấy tệp APK tại: $APK_PATH"
    echo "Cách dùng: bash scripts/install-via-shizuku.sh /đường/dẫn/FocusLock.apk"
    exit 1
  fi
fi

if ! command -v rish >/dev/null 2>&1; then
  echo "Không tìm thấy công cụ rish (Shizuku)."
  exit 1
fi

echo "==> Đang sao chép APK vào /data/local/tmp/focuslock_fl.apk và cài đặt qua Shizuku..."
cat "$APK_PATH" | rish -c "cat > /data/local/tmp/focuslock_fl.apk && pm install -r /data/local/tmp/focuslock_fl.apk && rm -f /data/local/tmp/focuslock_fl.apk"

echo "==> Đang tự động cấp các quyền hệ thống cơ bản cho com.focuslock.fl..."
rish -c "appops set com.focuslock.fl SYSTEM_ALERT_WINDOW allow || true"
rish -c "appops set com.focuslock.fl WRITE_SETTINGS allow || true"
rish -c "pm grant com.focuslock.fl android.permission.POST_NOTIFICATIONS || true"
rish -c "pm grant com.focuslock.fl android.permission.READ_PHONE_STATE || true"
rish -c "dumpsys deviceidle whitelist +com.focuslock.fl || true"

echo "==> Hoàn tất! Đang mở FocusLock (FL)..."
rish -c "am start -n com.focuslock.fl/.ui.MainActivity"

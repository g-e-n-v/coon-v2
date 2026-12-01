#!/bin/sh
set -eu

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Library/Android/sdk"}}
adb=$sdk/platform-tools/adb
activity=app.coon/.MainActivity
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
emulator=${COON_EMULATOR_HOME:-"$HOME/code/IHU689G-emulator"}
target=127.0.0.1:5555
timeout=${COON_BOOT_TIMEOUT:-300}

fail() {
  printf 'Lỗi: %s\n' "$*" >&2
  exit 1
}

[ -x "$adb" ] || fail "Thiếu adb tại $adb."
[ -f "$emulator/run.sh" ] || fail "Thiếu repo emulator tại $emulator (override bằng COON_EMULATOR_HOME)."
case "$timeout" in ''|*[!0-9]*|0) fail 'COON_BOOT_TIMEOUT phải là số nguyên dương (giây).' ;; esac

export PATH="$sdk/platform-tools:$PATH"

online() {
  "$adb" devices 2>/dev/null | grep -q "^$target[[:space:]]\{1,\}device\$"
}

ready() {
  [ "$("$adb" -s "$target" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] \
    && "$adb" -s "$target" shell cmd package path android 2>/dev/null | grep -q '^package:'
}

connect() {
  "$adb" connect "$target" >/dev/null 2>&1 || true
}

online || connect

if ! online; then
  printf 'Emulator chưa online, khởi động %s...\n' "$emulator"
  log=${TMPDIR:-/tmp}/ihu-emulator-$$.log
  nohup bash "$emulator/run.sh" --no-open >"$log" 2>&1 &
  printf 'Log emulator: %s\n' "$log"
fi

printf 'Chờ emulator boot và dịch vụ package sẵn sàng...\n'
deadline=$(( $(date +%s) + timeout ))
while :; do
  online || connect
  ready && break
  [ "$(date +%s)" -lt "$deadline" ] || fail "Emulator chưa boot xong sau $timeout giây; xem /tmp/ihu-run-serial.log hoặc khởi động lại từ $emulator/run.sh."
  sleep 3
done

export ANDROID_HOME=$sdk
printf 'Build release + ký platform + cài app...\n'
sh "$root/scripts/build.sh" release
"$adb" -s "$target" install -r -g "$root/build/outputs/apk/platform/release/Coon.apk"

printf 'Mở app...\n'
output=$("$adb" -s "$target" shell am start -n "$activity" 2>&1) || fail 'am start thất bại.'
printf '%s\n' "$output"
case "$output" in *Error:*|*Exception*) fail 'Emulator từ chối mở app; xem output ở trên.' ;; esac
printf 'Xong: đã mở app.coon trên %s.\n' "$target"

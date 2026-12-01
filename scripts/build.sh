#!/bin/sh
set -eu

fail() {
    printf 'Lỗi: %s\n' "$*" >&2
    exit 1
}

[ "$#" -le 1 ] || fail 'Usage: build.sh [release|debug]'
VARIANT="${1-release}"
case "$VARIANT" in
    release) TASK=assembleRelease ;;
    debug) TASK=assembleDebug ;;
    *) fail 'Usage: build.sh [release|debug]' ;;
esac

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"
./gradlew "$TASK"
sh "$ROOT/scripts/sign.sh" "$VARIANT"
APK_SIZE="$(wc -c < "$ROOT/build/outputs/apk/platform/$VARIANT/Coon.apk")"
awk -v size="$APK_SIZE" 'BEGIN { printf "Kích thước APK: %.2f MiB (%d byte)\n", size / 1048576, size }'

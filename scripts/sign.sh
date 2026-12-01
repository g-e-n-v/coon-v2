#!/bin/sh
set -eu

fail() {
    printf '%s\n' "$*" >&2
    exit 1
}

[ "$#" -le 1 ] || fail 'Usage: sign.sh [release|debug]'
VARIANT="${1-release}"
case "$VARIANT" in
    release|debug) ;;
    *) fail 'Usage: sign.sh [release|debug]' ;;
esac

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[ -n "$SDK" ] || fail 'Set ANDROID_HOME or ANDROID_SDK_ROOT to the Android SDK directory.'
[ -d "$SDK/build-tools" ] || fail "Missing Android SDK build-tools: $SDK/build-tools"
VERSION="$(for directory in "$SDK"/build-tools/*; do
    [ ! -d "$directory" ] || printf '%s\n' "${directory##*/}"
done | sort -t. -k1,1n -k2,2n -k3,3n | tail -n 1)"
[ -n "$VERSION" ] || fail "No Android SDK build-tools installed: $SDK/build-tools"
APKSIGNER="$SDK/build-tools/$VERSION/apksigner"
ZIPALIGN="$SDK/build-tools/$VERSION/zipalign"
[ -x "$APKSIGNER" ] || fail "Missing executable: $APKSIGNER"
[ -x "$ZIPALIGN" ] || fail "Missing executable: $ZIPALIGN"
command -v openssl >/dev/null 2>&1 || fail 'Missing tool: openssl'

KEYS="${COON_PLATFORM_KEYS_DIR:-$ROOT/../coolray-lab/projects/usb-upgrade/keys}"
KEY="$KEYS/platform.pk8"
CERT="$KEYS/aosp_platform.x509.pem"
[ -f "$KEY" ] || fail "Missing platform key: $KEY"
[ -f "$CERT" ] || fail "Missing platform certificate: $CERT"
APK="$ROOT/build/outputs/apk/$VARIANT/coon-$VARIANT.apk"
UNSIGNED="$ROOT/build/outputs/apk/$VARIANT/coon-$VARIANT-unsigned.apk"
if [ "$VARIANT" = release ] && [ -f "$UNSIGNED" ]; then
    APK="$UNSIGNED"
fi
[ -f "$APK" ] || APK="$UNSIGNED"
[ -f "$APK" ] || fail "Missing APK: $APK; build the $VARIANT variant first."

FINGERPRINT="$(openssl x509 -in "$CERT" -noout -fingerprint -sha256)"
EXPECTED="$(printf '%s\n' "$FINGERPRINT" | sed 's/^[^=]*=//' | tr -d ':[:space:]' | tr '[:upper:]' '[:lower:]')"
[ "${#EXPECTED}" -eq 64 ] || fail 'Invalid platform certificate SHA-256 fingerprint.'
case "$EXPECTED" in
    *[!0-9a-f]*) fail 'Invalid platform certificate SHA-256 fingerprint.' ;;
esac

OUTPUT_DIR="$ROOT/build/outputs/apk/platform/$VARIANT"
OUT="$OUTPUT_DIR/Coon.apk"
mkdir -p "$OUTPUT_DIR"
WORK="$(mktemp -d "$OUTPUT_DIR/.sign.XXXXXX")"
trap 'rm -rf "$WORK"' 0
trap 'exit 1' HUP INT TERM
if ! "$ZIPALIGN" -c -p 4 "$APK"; then
    "$ZIPALIGN" -f -p 4 "$APK" "$WORK/aligned.apk"
    APK="$WORK/aligned.apk"
fi
"$APKSIGNER" sign \
    --key "$KEY" \
    --cert "$CERT" \
    --v1-signing-enabled false \
    --v2-signing-enabled true \
    --v3-signing-enabled false \
    --v4-signing-enabled false \
    --out "$WORK/Coon.apk" \
    "$APK"
VERIFICATION="$("$APKSIGNER" verify --print-certs "$WORK/Coon.apk")"
printf '%s\n' "$VERIFICATION"
ACTUAL="$(printf '%s\n' "$VERIFICATION" | awk '/^(Signer #[0-9]+|V2 Signer:) certificate SHA-256 digest:/ { print $NF }' | tr -d ':' | tr '[:upper:]' '[:lower:]')"
[ "$ACTUAL" = "$EXPECTED" ] || fail 'Signed APK certificate does not match the supplied platform certificate.'
mv -f "$WORK/Coon.apk" "$OUT"
printf 'Platform-signed APK: %s\n' "$OUT"

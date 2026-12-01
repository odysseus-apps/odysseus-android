#!/usr/bin/env bash
# Fails if a built APK requests any network permission. Usage: tools/verify_offline.sh <apk>
set -euo pipefail
apk="${1:?apk path}"
aapt2="$(ls -d "${ANDROID_HOME:-$HOME/Android/Sdk}"/build-tools/*/aapt2 | sort -V | tail -1)"
perms="$("$aapt2" dump permissions "$apk")"
if grep -E "android.permission.(INTERNET|ACCESS_NETWORK_STATE|ACCESS_WIFI_STATE|CHANGE_NETWORK_STATE)" <<<"$perms"; then
  echo "FAIL: network permission found in $apk" >&2; exit 1
fi
echo "OK: $apk requests no network permission"

#!/usr/bin/env bash
# Checks an AAB before it goes to Google Play: structure, application id, version, API levels and permissions.
set -euo pipefail
aab="$1"
tool="${RUNNER_TEMP:-/tmp}/bundletool-1.18.1.jar"
if [ ! -s "$tool" ]; then
  curl -fsSL -o "$tool" https://github.com/google/bundletool/releases/download/1.18.1/bundletool-all-1.18.1.jar
fi
echo "675786493983787ffa11550bdb7c0715679a44e1643f3ff980a529e9c822595c  $tool" | sha256sum -c - > /dev/null

java -jar "$tool" validate --bundle "$aab" > /dev/null
manifest() { java -jar "$tool" dump manifest --bundle "$aab" --xpath "$1"; }
gradle() { grep -oP "$1"' = "?\K[^"]+' app/build.gradle.kts; }
expect() {
  if [ "$2" != "$3" ]; then echo "::error::$1: expected '$3', found '$2'"; exit 1; fi
  echo "OK | $1 | $2"
}
expect "applicationId" "$(manifest /manifest/@package)" com.pt2vhf.sondefinder
expect "targetSdkVersion" "$(manifest /manifest/uses-sdk/@android:targetSdkVersion)" 36
expect "minSdkVersion" "$(manifest /manifest/uses-sdk/@android:minSdkVersion)" 26
expect "versionName" "$(manifest /manifest/@android:versionName)" "$(gradle versionName)"
expect "versionCode" "$(manifest /manifest/@android:versionCode)" "$(gradle versionCode)"
# REQUEST_INSTALL_PACKAGES belongs to the site APK only: Play does not allow updates from outside the store.
expect "permissions" "$(manifest /manifest/uses-permission/@android:name | LC_ALL=C sort | xargs)" \
  "android.permission.ACCESS_COARSE_LOCATION android.permission.ACCESS_FINE_LOCATION android.permission.ACCESS_NETWORK_STATE android.permission.ACCESS_WIFI_STATE android.permission.INTERNET android.permission.VIBRATE com.pt2vhf.sondefinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
if [ -n "$(manifest /manifest/application/@android:debuggable)" ]; then
  echo "::error::The AAB is marked as debuggable."; exit 1
fi

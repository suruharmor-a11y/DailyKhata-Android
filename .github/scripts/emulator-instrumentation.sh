#!/usr/bin/env bash
set -euo pipefail

ADB_BIN="${ANDROID_HOME}/platform-tools/adb"
ADB=("$ADB_BIN" -s emulator-5554)
APK="app/build/outputs/apk/debug/app-debug.apk"
DIAG_DIR="app/build/reports/emulator-diagnostics"
mkdir -p "$DIAG_DIR"

"$ADB_BIN" start-server
"$ADB_BIN" wait-for-device

wait_for_framework() {
  local attempt boot stable
  stable=0
  for attempt in $(seq 1 120); do
    boot="$(timeout 10s "${ADB[@]}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    if [[ "$boot" == "1" ]] && timeout 15s "${ADB[@]}" shell cmd package list packages >/dev/null 2>&1; then
      stable=$((stable + 1))
      if [[ "$stable" -ge 3 ]]; then
        echo "Android framework and Package Manager are stable (attempt $attempt)."
        return 0
      fi
    else
      stable=0
    fi
    echo "Emulator not ready (attempt $attempt/120): boot=$boot stable=$stable/3"
    sleep 3
  done
  return 1
}

echo "Waiting for Android framework and Package Manager..."
if ! wait_for_framework; then
  echo "Framework readiness timed out; rebooting once and checking again."
  "${ADB[@]}" logcat -d -t 4000 > "$DIAG_DIR/logcat-before-reboot.txt" || true
  "${ADB[@]}" shell service list > "$DIAG_DIR/services-before-reboot.txt" 2>&1 || true
  "${ADB[@]}" reboot
  "$ADB_BIN" wait-for-device
  if ! wait_for_framework; then
    "${ADB[@]}" get-state > "$DIAG_DIR/adb-state.txt" 2>&1 || true
    "${ADB[@]}" shell getprop > "$DIAG_DIR/getprop.txt" 2>&1 || true
    "${ADB[@]}" shell service list > "$DIAG_DIR/services.txt" 2>&1 || true
    "${ADB[@]}" logcat -d -t 6000 > "$DIAG_DIR/logcat.txt" 2>&1 || true
    echo "Package Manager did not become stable; refusing to install or report success."
    exit 1
  fi
fi

"${ADB[@]}" shell getprop ro.build.version.sdk | tee "$DIAG_DIR/android-sdk.txt"
"$ADB_BIN" devices -l | tee "$DIAG_DIR/adb-devices.txt"
test -s "$APK"

install_ok=0
for attempt in 1 2; do
  if "${ADB[@]}" install --no-streaming -r "$APK" 2>&1 | tee "$DIAG_DIR/install-attempt-$attempt.txt"; then
    install_ok=1
    break
  fi
  echo "APK install attempt $attempt failed; rechecking Package Manager."
  if [[ "$attempt" == "1" ]]; then
    "${ADB[@]}" logcat -d -t 3000 > "$DIAG_DIR/logcat-install-failure.txt" 2>&1 || true
    "${ADB[@]}" reboot
    "$ADB_BIN" wait-for-device
    wait_for_framework || exit 1
  fi
done
if [[ "$install_ok" != "1" ]]; then
  "${ADB[@]}" shell service list > "$DIAG_DIR/services-install-failure.txt" 2>&1 || true
  "${ADB[@]}" logcat -d -t 6000 > "$DIAG_DIR/logcat-install-failure-final.txt" 2>&1 || true
  echo "APK installation failed after a clean boot and retry."
  exit 1
fi

APP_ID="com.dailykhata.app.enterprise"
"${ADB[@]}" shell am force-stop "$APP_ID"
# Resolve launcher from installed manifest: Kotlin namespace differs from applicationId.
"${ADB[@]}" shell cmd package resolve-activity --brief "$APP_ID" | tee "$DIAG_DIR/launcher-activity.txt"
"${ADB[@]}" shell monkey -p "$APP_ID" 1 | tee "$DIAG_DIR/launch.txt"
sleep 8
"${ADB[@]}" shell dumpsys activity activities > "$DIAG_DIR/activities.txt"
"${ADB[@]}" shell dumpsys package "$APP_ID" > "$DIAG_DIR/package.txt"
grep -q "$APP_ID" "$DIAG_DIR/package.txt"
APP_PID="$("${ADB[@]}" shell pidof "$APP_ID" | tr -d '\\r' || true)"
if [[ -z "$APP_PID" ]]; then
  "${ADB[@]}" logcat -d -t 6000 > "$DIAG_DIR/logcat-launch-failure.txt" 2>&1 || true
  echo "Launcher activity did not remain running after launch."
  exit 1
fi
echo "Debug APK installed and launcher started (pid=$APP_PID)."
./gradlew --no-daemon :app:connectedDebugAndroidTest

# When a persistent release key is configured, verify the signed release can be
# installed and launched on this isolated, freshly wiped emulator after debug tests.
if [[ -n "${DAILYKHATA_RELEASE_APK:-}" && -s "$DAILYKHATA_RELEASE_APK" ]]; then
  echo "Installing signed production candidate on the isolated emulator..."
  "${ADB[@]}" shell am force-stop com.dailykhata.app.enterprise || true
  "${ADB[@]}" uninstall com.dailykhata.app.enterprise
  "${ADB[@]}" install --no-streaming "$DAILYKHATA_RELEASE_APK" | tee "$DIAG_DIR/release-install.txt"
  "${ADB[@]}" shell monkey -p com.dailykhata.app.enterprise 1 | tee "$DIAG_DIR/release-launch.txt"
  sleep 5
  RELEASE_PID="$("${ADB[@]}" shell pidof com.dailykhata.app.enterprise | tr -d '\r' || true)"
  test -n "$RELEASE_PID"
  "${ADB[@]}" shell dumpsys activity activities > "$DIAG_DIR/release-activities.txt"
  "${ADB[@]}" shell dumpsys package com.dailykhata.app.enterprise > "$DIAG_DIR/release-package.txt"
  grep -q "com.dailykhata.app.enterprise" "$DIAG_DIR/release-package.txt"
  echo "Signed release APK installed and launched successfully (pid=$RELEASE_PID)."
else
  echo "Release APK install/launch check not run: persistent signing secrets are not configured."
fi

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
  local attempt boot bootanim package_service settings_service activity_service pm_path stable
  stable=0
  for attempt in $(seq 1 120); do
    boot="$(\"${ADB[@]}\" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
    bootanim="$(\"${ADB[@]}\" shell getprop init.svc.bootanim 2>/dev/null | tr -d '\r' || true)"
    package_service="$(\"${ADB[@]}\" shell service check package 2>/dev/null | tr -d '\r' || true)"
    settings_service="$(\"${ADB[@]}\" shell service check settings 2>/dev/null | tr -d '\r' || true)"
    activity_service="$(\"${ADB[@]}\" shell service check activity 2>/dev/null | tr -d '\r' || true)"
    pm_path="$(\"${ADB[@]}\" shell pm path android 2>/dev/null | tr -d '\r' || true)"
    if [[ "$boot" == "1" && "$bootanim" == "stopped" && "$package_service" == *"found"* && "$settings_service" == *"found"* && "$activity_service" == *"found"* && "$pm_path" == package:* ]] && "${ADB[@]}" shell cmd package list packages >/dev/null 2>&1; then
      stable=$((stable + 1))
      if [[ "$stable" -ge 3 ]]; then
        echo "Android framework, Settings, Activity Manager and Package Manager are stable (attempt $attempt)."
        return 0
      fi
    else
      stable=0
    fi
    echo "Emulator not ready (attempt $attempt/120): boot=$boot bootanim=$bootanim package=$package_service settings=$settings_service activity=$activity_service pm_path=$pm_path stable=$stable/3"
    sleep 5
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

"${ADB[@]}" shell am force-stop com.dailykhata.app
"${ADB[@]}" shell am start -n com.dailykhata.app/.MainActivity
sleep 5
"${ADB[@]}" shell dumpsys activity activities > "$DIAG_DIR/activities.txt"
"${ADB[@]}" shell dumpsys package com.dailykhata.app > "$DIAG_DIR/package.txt"
grep -q "com.dailykhata.app" "$DIAG_DIR/package.txt"
./gradlew --no-daemon :app:connectedDebugAndroidTest

#!/usr/bin/env bash
set -euo pipefail

ADB_BIN="${ANDROID_HOME}/platform-tools/adb"
ADB=("$ADB_BIN" -s emulator-5554)

"$ADB_BIN" start-server
"${ADB[@]}" wait-for-device

echo "Waiting for Android framework and Package Manager..."
ready=0
for attempt in $(seq 1 90); do
  boot="$("${ADB[@]}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  bootanim="$("${ADB[@]}" shell getprop init.svc.bootanim 2>/dev/null | tr -d '\r' || true)"
  service="$("${ADB[@]}" shell service check package 2>/dev/null | tr -d '\r' || true)"
  pm_path="$("${ADB[@]}" shell pm path android 2>/dev/null | tr -d '\r' || true)"
  if [[ "$boot" == "1" && "$bootanim" == "stopped" && "$service" == *"found"* && "$pm_path" == package:* ]]; then
    ready=1
    break
  fi
  echo "Emulator not ready (attempt $attempt/90): boot=$boot bootanim=$bootanim package_service=$service pm_path=$pm_path"
  sleep 5
done

if [[ "$ready" != "1" ]]; then
  echo "Package Manager did not become ready before timeout."
  "${ADB[@]}" shell getprop || true
  "${ADB[@]}" shell service list || true
  "${ADB[@]}" logcat -d -t 3000 || true
  exit 1
fi

"${ADB[@]}" shell getprop ro.build.version.sdk
"$ADB_BIN" devices -l
"${ADB[@]}" install -r app/build/outputs/apk/debug/app-debug.apk
"${ADB[@]}" shell am force-stop com.dailykhata.app
"${ADB[@]}" shell monkey -p com.dailykhata.app 1
sleep 5
"${ADB[@]}" shell dumpsys package com.dailykhata.app
./gradlew --no-daemon :app:connectedDebugAndroidTest

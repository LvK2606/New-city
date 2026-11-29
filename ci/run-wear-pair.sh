#!/usr/bin/env bash
set -Eeuo pipefail
out="$PWD/pair-evidence"
mkdir -p "$out"
# Force the same AVD directory for Java avdmanager and the emulator binary.
export ANDROID_USER_HOME="$RUNNER_TEMP/ridenav-android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME" "$ANDROID_USER_HOME"
# Avoid legacy overrides pointing to a different SDK/user directory.
unset ANDROID_SDK_HOME
phone_pid="" watch_pid=""
stage=prepare
cleanup() {
  status=$?
  set +e
  printf '%s\n' "$stage" > "$out/last-stage.txt"
  printf '%s\n' "$status" > "$out/exit-code.txt"
  adb devices -l > "$out/adb-final.txt" 2>&1
  emulator -list-avds > "$out/avds-final.txt" 2>&1
  for name in qa-phone qa-watch; do
    if [[ -f "$ANDROID_AVD_HOME/$name.ini" ]]; then cp "$ANDROID_AVD_HOME/$name.ini" "$out/$name.ini"; fi
  done
  for name in phone watch; do
    if [[ -f "$out/$name-boot.log" ]]; then
      echo "=== $name emulator tail ==="; tail -n 60 "$out/$name-boot.log"
    fi
  done
  adb -s emulator-5556 emu kill >/dev/null 2>&1 || true
  adb -s emulator-5554 emu kill >/dev/null 2>&1 || true
  [[ -z "$watch_pid" ]] || kill "$watch_pid" 2>/dev/null || true
  [[ -z "$phone_pid" ]] || kill "$phone_pid" 2>/dev/null || true
  exit "$status"
}
trap cleanup EXIT
{
  printf 'ANDROID_HOME=%s\nANDROID_USER_HOME=%s\nANDROID_AVD_HOME=%s\nHOME=%s\n' "$ANDROID_HOME" "$ANDROID_USER_HOME" "$ANDROID_AVD_HOME" "$HOME"
  command -v avdmanager emulator adb
  emulator -version
  emulator -accel-check
  free -m
  df -h "$ANDROID_AVD_HOME"
} > "$out/environment.txt" 2>&1
cat "$out/environment.txt"
stage=create-avds
create_avd() {
  local name="$1" image="$2" device="$3"
  printf 'no\n' | avdmanager create avd --force -n "$name" -k "$image" -d "$device" -p "$ANDROID_AVD_HOME/$name.avd" 2>&1 | tee "$out/$name-create.log"
  # avdmanager normally creates the index automatically. If a tools version writes
  # only the requested data directory, reconstruct the index from its actual config.
  test -s "$ANDROID_AVD_HOME/$name.avd/config.ini"
  if [[ ! -s "$ANDROID_AVD_HOME/$name.ini" ]]; then
    printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=%s\n' "$ANDROID_AVD_HOME/$name.avd" "$(printf '%s' "$image" | cut -d';' -f2)" > "$ANDROID_AVD_HOME/$name.ini"
  fi
  grep -Fx "path=$ANDROID_AVD_HOME/$name.avd" "$ANDROID_AVD_HOME/$name.ini"
  emulator -list-avds | grep -Fx "$name"
  echo "PASS AVD index and emulator discovery: $name"
}
create_avd qa-phone 'system-images;android-33;google_apis_playstore;x86_64' pixel_6
create_avd qa-watch 'system-images;android-34;android-wear;x86_64' wearos_large_round
emulator -list-avds | tee "$out/avds.txt"
adb start-server
wait_boot() {
  local serial="$1" pid="$2" log="$3" deadline=$((SECONDS+600))
  until [[ "$(adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "Emulator process exited before boot: $serial" >&2
      cat "$log" >&2
      return 1
    fi
    if (( SECONDS >= deadline )); then echo "Boot timeout: $serial" >&2; return 124; fi
    sleep 5
  done
  adb -s "$serial" shell getprop ro.build.version.sdk
  echo "PASS boot $serial"
}
stage=boot-phone
emulator -avd qa-phone -port 5554 -no-window -noaudio -gpu swiftshader_indirect -no-snapshot -no-boot-anim -memory 2048 -cores 2 > "$out/phone-boot.log" 2>&1 &
phone_pid=$!
wait_boot emulator-5554 "$phone_pid" "$out/phone-boot.log"
stage=boot-watch
emulator -avd qa-watch -port 5556 -no-window -noaudio -gpu swiftshader_indirect -no-snapshot -no-boot-anim -memory 1536 -cores 2 > "$out/watch-boot.log" 2>&1 &
watch_pid=$!
wait_boot emulator-5556 "$watch_pid" "$out/watch-boot.log"
adb devices -l | tee "$out/adb-pair.txt"
stage=pair-probe
python3 ci/wear_pair.py --phone-apk phone/build/outputs/apk/debug/phone-debug.apk --watch-apk watch/build/outputs/apk/debug/watch-debug.apk --out "$out" --navigation-e2e
stage=complete

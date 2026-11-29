# Emulator acceptance (added to Android and Wear OS workflow)

After both APKs build and their signing certificates match, three independent KVM jobs download the exact APK artifact and boot Android API 33, Android API 35, and a round Wear OS API 34 emulator. No user account or physical device required. Uses ReactiveCircus android-emulator-runner and ADB with Python stdlib.

The jobs fail on installation/launch errors, missing controls, failed UI actions or crash evidence. They upload PNG screenshots, accessibility hierarchy XML, device properties, JSON check results, logcat and activity state, including on test failure whenever the emulator started. A successful screenshot capture is not a subjective visual-quality approval. Review actual image evidence separately.

Phone: verify initial controls, choose travel mode, send synthetic GPS console input, open/close settings, home/reopen, crash buffer. Watch: verify watch hardware feature, disconnected initial UI and disabled stop button, home/reopen, crash buffer.

Not tested by these smoke jobs: GPS fix consumption by the app, live routing, GPS trace navigation, screen-off foreground service, network loss, Data Layer pairing and sync, physical Bluetooth, battery/heat or pixel-perfect visual parity. Watch is intentionally unpaired in this first stage. Expand to deterministic route fixtures and paired devices later. No external route provider used in smoke checks.

Run manually via Actions > Android and Wear OS > Run workflow, or push main. Download each emulator-* artifact from the run. All three jobs must pass before claiming emulator smoke acceptance. Existing unit tests and paired APK verification remain mandatory.

References:
- https://github.com/ReactiveCircus/android-emulator-runner
- https://developer.android.com/training/wearables/get-started/emulator

## Navigation integration tests
Phone matrix runs ci/navigation_e2e.py after smoke. The local Valhalla-shaped HTTP fixture (host 127.0.0.1:8765, emulator 10.0.2.2) provides deterministic synthetic HCMC coordinates. Only the debug build allows that exact non-TLS route URL; release still uses HTTPS. The actual Android app handles GPS, HTTP, route parsing, service, UI and reroute. No public routing quota is consumed. The test requires airplane-equivalent no active default network after disabling Wi-Fi/data, initial route rejection, restored route, GPS maneuvers, HTTP 503 reroute outage, automatic retry, background navigation and arrival. These are separate network-loss and endpoint-outage cases, not proof of an offline route engine. Failure is explicit; screenshots and JSON retained.

## Real phone/watch pairing gate
Google documents interactive pairing through Android Studio Device Manager / Pair Wearable:
https://developer.android.com/training/wearables/get-started/connect-phone
A fresh hosted AVD with only Google APIs does not establish a real Wear OS pairing merely by starting two emulators or forwarding ports. No supported unattended pairing command verified for the current images. Do not claim paired PASS based on independent smoke tests. Do not attach a persistent self-hosted runner to this public repository.

On a trusted workstation with Android Studio, create a phone AVD with Google Play and Wear OS round AVD. Start both, use Device Manager > Pair Wearable and follow companion app instructions. Confirm pairing, then obtain both serials with adb devices. Download both matching debug APKs from the same CI run and extract the zip. Run from the repo:
```
python3 ci/navigation_e2e.py --phone-serial emulator-5554 --watch-serial emulator-5556 --phone-apk phone-debug.apk --watch-apk watch-debug.apk --out paired-evidence
```
Use actual serials/paths. Pair acceptance requires actual connected node, watch instruction and arrival received via real Wearable Data Layer, and watch remote stop acknowledged in phone and watch UI. It deliberately fails if not connected. The same script runs independent navigation in hosted CI; the pair test requires this prepaired local environment and has not been executed yet.

First emulator evidence showed uppercase Android button labels (TÌM ĐƯỜNG) and Wear OS charging UI in front of the activity. Smoke now uses Unicode casefold and simulates unplugged watch battery plus extended display timeout. Added active-route offline and off-route offline tests before separate HTTP 503 recovery. These changes remain unverified until the next run.

## Shell runner correction
Run 46191800176 passed all three independent smoke sequences but failed when the emulator action executed the multiline shell if/fi as separate commands. The action now invokes a single Bash script ci/run-emulator-tests.sh, retaining all existing tests and nonzero exit codes. GPS/navigation and offline acceptance still require an actual passing run.

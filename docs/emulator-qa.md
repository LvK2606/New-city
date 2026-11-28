# Emulator acceptance (added to Android and Wear OS workflow)

After both APKs build and their signing certificates match, three independent KVM jobs download the exact APK artifact and boot Android API 33, Android API 35, and a round Wear OS API 34 emulator. No user account or physical device required. Uses ReactiveCircus android-emulator-runner and ADB with Python stdlib.

The jobs fail on installation/launch errors, missing controls, failed UI actions or crash evidence. They upload PNG screenshots, accessibility hierarchy XML, device properties, JSON check results, logcat and activity state, including on test failure whenever the emulator started. A successful screenshot capture is not a subjective visual-quality approval. Review actual image evidence separately.

Phone: verify initial controls, choose travel mode, send synthetic GPS console input, open/close settings, home/reopen, crash buffer. Watch: verify watch hardware feature, disconnected initial UI and disabled stop button, home/reopen, crash buffer.

Not tested by these smoke jobs: GPS fix consumption by the app, live routing, GPS trace navigation, screen-off foreground service, network loss, Data Layer pairing and sync, physical Bluetooth, battery/heat or pixel-perfect visual parity. Watch is intentionally unpaired in this first stage. Expand to deterministic route fixtures and paired devices later. No external route provider used in smoke checks.

Run manually via Actions > Android and Wear OS > Run workflow, or push main. Download each emulator-* artifact from the run. All three jobs must pass before claiming emulator smoke acceptance. Existing unit tests and paired APK verification remain mandatory.

References:
- https://github.com/ReactiveCircus/android-emulator-runner
- https://developer.android.com/training/wearables/get-started/emulator

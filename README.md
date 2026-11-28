# RideNav (0.2.1 prototype)
Independent Android + Wear OS navigation project, inspired by publicly documented functionality of G Navigation. Not affiliated with it. No original APK, assets or proprietary code are used.

## Build
JDK 17, Android SDK 35, Gradle 8.9. Run `gradle :phone:testDebugUnitTest :phone:assembleDebug :watch:assembleDebug`. CI builds both debug APKs. Install each on the corresponding device (same application ID and signing certificate required for Wear Data Layer; use APKs from the same CI run). Pair the watch via Galaxy Wearable; open both apps. Allow precise location and notifications on the phone. Plan a route while stationary, then start. Long-press the map to select a destination.

## Prototype capabilities
- Map via osmdroid and OSM tiles with attribution, explicit destination search via Nominatim or coordinates; Valhalla routing for motorcycle, car, cycling, pedestrian.
- GPS foreground service, segment-projected route progress, rough remaining time, speed, instruction text, TTS when Vietnamese voice installed, experimental off-route recalculation.
- Wear OS companion synchronizes next instruction, distance, ETA and a route sketch (not a street map), vibration when instruction changes, stale-data warning, and remote stop.
- Optional, explicitly enabled Google Maps navigation notification relay; may not work if notification format/category changes. Does not read or transmit unrelated notifications.
- CI and geometry unit tests; no physical device or live endpoint tests yet.

## Limitations / safety
Public Nominatim, OSM tiles and Valhalla demo endpoints are for low-volume evaluation subject to their respective usage policies. No SLA; use a compliant hosted or self-hosted service before public deployment. Search currently returns one Vietnam result; only search on explicit user action; coordinate input avoids geocoder. Location and destination are sent to chosen routing/search services. No persistent user account or tracking backend. Navigation is experimental and must not be relied upon for riding safety. Obey traffic signs; do not interact while moving.
Not implemented: real watch basemap, background watch notification service, road-network map matching and traffic ETA, route alternatives, waypoints, offline routing, Huawei/Xiaomi/Amazfit/iOS, call integration, custom themes, localization beyond current labels, traffic/camera alerts, ESP32.
No claim of feature parity, compilation success or actual watch compatibility until verification.

## Sources
- https://play.google.com/store/apps/details?id=com.gnavigation.mobile
- https://apps.apple.com/vn/app/g-navigation/id6814844336
- https://g-navigation-phone-privacy.gg-huawei.workers.dev/en/
- https://operations.osmfoundation.org/policies/tiles/
- https://operations.osmfoundation.org/policies/nominatim/

Wire protocol v3 uses validated byte arrays for route coordinates; install both APKs from the same build. Older wire versions retain textual guidance only on the new watch.

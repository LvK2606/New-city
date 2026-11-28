# Acceptance gates
1. CI green for both APKs and geometry unit tests.
2. Real OPPO Reno6: GPS, permissions, search, four route modes, navigation after display-off for 30 minutes, recovery after network loss and battery saver.
3. Real Galaxy Watch4: same signing key, pair and reinstall, sync latency, stale state, route sketch legibility, vibration, disconnect and reconnect, stop session.
4. Verify wrong turn and recalculation, GPS uncertainty, arrival; record route, timestamps and expected/actual data. Validate motorcycle routing and road restrictions against local signs.
5. Production provider agreement/quotas, privacy disclosure, data retention, secure signing, release policy.
6. Expand parity: real map on watch, multi-stop, localization, accessible UI, background watch guidance, optional call metadata with consent, Google Maps relay compatibility, then additional watch ecosystems.
Every gate starts NOT VERIFIED; source code alone is not evidence of a passing gate.

## v0.2 changes (not yet verified)
- Explicit SDK installation in CI, paired APK certificate verification.
- Motorcycle costing motor_scooter, HTTPS-only routing, bounded segment projection, route distance/speed telemetry, GPS quality handling, remote watch stop.
- Unit fixtures for sparse segments, repeated vertices, off-route projection and forward-jump limits.
- Still need device tests, real watch basemap, offline maps, route alternatives, waypoints, traffic and cross-vendor adapters. Debug signing is not persistent across CI runs unless configured separately; install matching APKs from one run.

## v0.2.1 compilation fix
Wear DataMap does not expose double-array methods. Both modules use PathCodec (bounded big-endian IEEE-754 pairs via putByteArray/getByteArray). Ten codec tests cover exact round trip, byte order and malformed payloads. Device transmission remains unverified until paired tests.

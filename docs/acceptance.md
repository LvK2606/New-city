# Acceptance gates
1. CI green for both APKs and geometry unit tests.
2. Real OPPO Reno6: GPS, permissions, search, four route modes, navigation after display-off for 30 minutes, recovery after network loss and battery saver.
3. Real Galaxy Watch4: same signing key, pair and reinstall, sync latency, stale state, route sketch legibility, vibration, disconnect and reconnect, stop session.
4. Verify wrong turn and recalculation, GPS uncertainty, arrival; record route, timestamps and expected/actual data. Validate motorcycle routing and road restrictions against local signs.
5. Production provider agreement/quotas, privacy disclosure, data retention, secure signing, release policy.
6. Expand parity: real map on watch, multi-stop, localization, accessible UI, background watch guidance, optional call metadata with consent, Google Maps relay compatibility, then additional watch ecosystems.
Every gate starts NOT VERIFIED; source code alone is not evidence of a passing gate.

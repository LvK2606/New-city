#!/usr/bin/env bash
set -euo pipefail
module="${1:?module required}"
case "$module" in phone|watch) ;; *) echo "Unsupported module: $module" >&2; exit 2;; esac
apk="apks/$module/build/outputs/apk/debug/$module-debug.apk"
python3 ci/emulator_smoke.py "$module" "$apk" evidence
if [[ "$module" == phone ]]; then
  python3 ci/navigation_e2e.py --phone-apk "$apk" --out evidence/navigation
fi

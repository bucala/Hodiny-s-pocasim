#!/usr/bin/env bash
# Lokálne zostavenie APK.  Použitie:  tools/build_apk.sh [debug|release]
# Release s vlastným podpisom: nastav SIGNING_KEYSTORE_FILE, SIGNING_STORE_PASSWORD,
# SIGNING_KEY_ALIAS, SIGNING_KEY_PASSWORD (inak sa podpíše debug kľúčom).
set -euo pipefail
cd "$(dirname "$0")/.."
type="${1:-release}"
case "$type" in
  debug) task=assembleDebug ;;
  release) task=assembleRelease ;;
  *) echo "Použitie: $0 [debug|release]" >&2; exit 2 ;;
esac
./gradlew ":app:test${type^}UnitTest" ":app:$task"
echo
echo "Hotovo:"
ls -1 "app/build/outputs/apk/$type/"*.apk

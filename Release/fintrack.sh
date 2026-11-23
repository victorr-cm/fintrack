#!/bin/sh
# FinTrack launcher (macOS / Linux). Runs from this folder, so samples/ and fintrack-data/ are next to the jar.
cd "$(dirname "$0")" || exit 1
command -v java >/dev/null 2>&1 || { echo "Java 17 or later is required: https://adoptium.net"; exit 1; }
exec java -jar FinTrack.jar "$@"

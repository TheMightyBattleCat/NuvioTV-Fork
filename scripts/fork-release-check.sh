#!/usr/bin/env bash
# Checks an APK is one the installed app will accept as an update.
# Usage: fork-release-check.sh <apk> <package> <version code> <version name> <build-tools dir> <abi>
set -euo pipefail

apk="$1" package="$2" code="$3" name="$4" tools="$5" abi="$6"
# Certificate of the installed app. Android refuses updates signed with any other key.
expected_signer="802b88c90cf533a69598be5fc1cd78aec1a8ec9bd16dbe3329772b74478694f1"

badging="$("$tools/aapt2" dump badging "$apk")"
signers="$("$tools/apksigner" verify --print-certs "$apk" | sed -nE 's/^.*certificate SHA-256 digest: ([0-9a-f]+)$/\1/p' | sort -u)"

if ! grep -qF "package: name='${package}' versionCode='${code}' versionName='${name}'" <<< "$badging"; then
    echo "::error::${apk} has the wrong package or version: $(head -n 1 <<< "$badging")"
    exit 1
fi
if [[ "$signers" != "$expected_signer" ]]; then
    echo "::error::${apk} is signed with a different key: ${signers}"
    exit 1
fi
# Upstream's check still asks for libass.so, which is now built into libasskt.so.
PYTHONPATH="$(dirname "$0")" python3 - "$apk" "$abi" <<'PY'
import sys
from pathlib import Path
import verify_native_apk
verify_native_apk.REQUIRED.discard("libass.so")
try:
    verify_native_apk.verify(Path(sys.argv[1]), sys.argv[2])
except ValueError as error:
    sys.exit(f"::error::{sys.argv[1]}: {error}")
PY
echo "OK ${apk}: ${package} ${name} (${code})"

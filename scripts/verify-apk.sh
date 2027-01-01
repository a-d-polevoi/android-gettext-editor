#!/usr/bin/env bash
# Compare a signed GitHub APK with an independent unsigned build, as F-Droid does.
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Usage: $0 SIGNED.apk REBUILT-UNSIGNED.apk" >&2
    exit 2
fi
signed=$1
rebuilt=$2
# SHA-256 of the signing certificate in the published v0.4.0 APK.
expected=8f0535a7cee89f87aa159547c4b4c930d098d98faa4221c2fc92a2a9203bdd0b
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT

apksigner verify --verbose --print-certs "$signed" | tee "$tmp/certificates"
grep -Fxq 'Number of signers: 1' "$tmp/certificates"
grep -Fxq "Signer #1 certificate SHA-256 digest: $expected" "$tmp/certificates" || {
    echo 'Signing certificate differs from v0.4.0' >&2
    exit 1
}
apksigcopier copy "$signed" "$rebuilt" "$tmp/reconstructed.apk"
apksigner verify "$tmp/reconstructed.apk"
cmp "$signed" "$tmp/reconstructed.apk"
sha256sum "$signed" "$tmp/reconstructed.apk"

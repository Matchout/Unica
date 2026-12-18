#!/usr/bin/env bash
set -euo pipefail
mkdir -p output
mapfile -t apks < <(find androidApp/build/outputs/apk/release -maxdepth 1 -name '*.apk' -type f)
if [ "${#apks[@]}" -ne 1 ]; then
  echo 'Expected exactly one APK' >&2
  exit 1
fi
cp "${apks[0]}" output/Unica.apk
aapt2=$(find "$ANDROID_HOME/build-tools" -name aapt2 -type f | sort -V | tail -n 1)
test -n "$aapt2"
apksigner="$(dirname "$aapt2")/apksigner"
test -x "$apksigner"
# Never silently downgrade a partially configured private signing key.
configured=0
for value in "$UNICA_KEYSTORE_BASE64" "$UNICA_STORE_PASSWORD" "$UNICA_KEY_ALIAS" "$UNICA_KEY_PASSWORD"; do
  if [ -n "$value" ]; then configured=$((configured + 1)); fi
done
unset value
if [ "$configured" -eq 4 ]; then
  umask 077
  keydir=$(mktemp -d "$RUNNER_TEMP/unica-signing.XXXXXX")
  trap 'rm -rf -- "$keydir"' EXIT
  printf '%s' "$UNICA_KEYSTORE_BASE64" | base64 --decode > "$keydir/unica.keystore"
  test -s "$keydir/unica.keystore"
  "$apksigner" sign --ks "$keydir/unica.keystore" \
    --ks-key-alias "$UNICA_KEY_ALIAS" \
    --ks-pass env:UNICA_STORE_PASSWORD --key-pass env:UNICA_KEY_PASSWORD \
    --v4-signing-enabled false --out "$keydir/Unica.apk" output/Unica.apk
  mv "$keydir/Unica.apk" output/Unica.apk
  rm -rf -- "$keydir"
  trap - EXIT
  printf '%s\n' 'Fixed private signing key' > output/signing.txt
elif [ "$configured" -ne 0 ] || [ "${REQUIRE_FIXED_SIGNATURE:-false}" = true ]; then
  echo '::error::Fixed signing requires all four Unica signing secrets.'
  exit 1
else
  echo '::warning::Temporary test signature; future APKs may require uninstall/reinstall.'
  printf '%s\n' 'Temporary test signature (not suitable for distribution)' > output/signing.txt
fi
unset UNICA_KEYSTORE_BASE64 UNICA_STORE_PASSWORD UNICA_KEY_ALIAS UNICA_KEY_PASSWORD
"$aapt2" dump permissions output/Unica.apk | tee output/permissions.txt
if grep -Eq "android\.permission\.INTERNET([']|$)" output/permissions.txt; then
  echo 'Unexpected INTERNET permission in APK' >&2
  exit 1
fi
"$aapt2" dump badging output/Unica.apk > output/badging.txt
grep -q "package: name='io.github.unicantalite.app'" output/badging.txt
grep -Fxq "application-label:'Unica'" output/badging.txt
"$apksigner" verify --verbose --print-certs output/Unica.apk | tee output/signing-certificate.txt
python3 - <<'PY'
from pathlib import Path
import zipfile
apk = Path('output/Unica.apk')
with zipfile.ZipFile(apk) as archive:
    dex = [entry for entry in archive.infolist() if entry.filename.endswith('.dex')]
    report = (
        f'APK: {apk.stat().st_size:,} bytes ({apk.stat().st_size / 1024**2:.2f} MiB)\n'
        f'DEX files: {len(dex)}\n'
        f'DEX stored bytes: {sum(entry.compress_size for entry in dex):,}\n'
    )
print(report, end='')
Path('output/size.txt').write_text(report, encoding='utf-8')
PY
(cd output && sha256sum Unica.apk > SHA256SUMS.txt)

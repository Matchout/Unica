#!/usr/bin/env bash
set -euo pipefail
sdk=$(sed -n 's/^android-compileSdk = "\([0-9][0-9]*\)".*/\1/p' gradle/libs.versions.toml)
test -n "$sdk"
sdk_root="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$sdk_root" ]; then
  echo '::error::Android SDK root is missing after setup-android'
  exit 1
fi
manager=$(command -v sdkmanager || true)
if [ -z "$manager" ]; then
  manager=$(find "$sdk_root/cmdline-tools" -type f -name sdkmanager -print | sort -V | tail -n 1)
fi
if [ -z "$manager" ] || [ ! -x "$manager" ]; then
  echo '::error::Android SDK command-line tools are missing'
  exit 1
fi
echo "Android SDK root: $sdk_root"
echo "Required compile SDK: $sdk"
echo "SDK manager: $manager"
"$manager" --sdk_root="$sdk_root" --version
# API 37+ may use a major.minor package ID, e.g. android-37.0.
# Keep the requested API level and never silently downgrade it.
platforms="$sdk_root/platforms"
legacy="$platforms/android-$sdk"
minor="$platforms/android-$sdk.0"
if [ ! -s "$legacy/android.jar" ] && [ ! -s "$minor/android.jar" ]; then
  # Prefer the actual package name for new Android SDKs.
  if [ "$sdk" -ge 37 ]; then
    candidates=("platforms;android-$sdk.0" "platforms;android-$sdk")
  else
    candidates=("platforms;android-$sdk" "platforms;android-$sdk.0")
  fi
  for channel in 0 3; do
    for package in "${candidates[@]}"; do
      echo "Trying SDK package: $package (channel $channel)"
      if "$manager" --sdk_root="$sdk_root" --channel="$channel" --install "$package"; then
        if [ -s "$legacy/android.jar" ] || [ -s "$minor/android.jar" ]; then
          break 2
        fi
      fi
    done
  done
fi
if [ ! -s "$legacy/android.jar" ] && [ -s "$minor/android.jar" ]; then
  # Some AGP versions still resolve the integer API directory.
  # Do not rename or modify the official installed SDK package.
  if [ ! -e "$legacy" ] && [ ! -L "$legacy" ]; then
    ln -s "android-$sdk.0" "$legacy"
    echo "Created SDK compatibility alias: $legacy -> android-$sdk.0"
  else
    echo "::error::Invalid existing SDK path: $legacy"
    exit 1
  fi
fi
if [ ! -s "$legacy/android.jar" ]; then
  echo "::error::Could not install Android API $sdk (tried both package names)"
  "$manager" --sdk_root="$sdk_root" --list --channel=3 || true
  exit 1
fi
echo "SDK platform ready: $(readlink -f "$legacy")"
ls -l "$legacy/android.jar"
chmod +x gradlew

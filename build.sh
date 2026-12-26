#!/bin/bash
# Build BodySlide LE Standalone APK from source.
# Requires: JDK 17 (JAVA_HOME), Android SDK (ANDROID_SDK_ROOT) with
# platform 34, build-tools 35, NDK and CMake. nifly is vendored in-tree.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
[ -n "$SDK" ] || { echo "Set ANDROID_SDK_ROOT to your Android SDK path."; exit 1; }
[ -n "${JAVA_HOME:-}" ] || { echo "Set JAVA_HOME to a JDK 17 path."; exit 1; }
BT="$SDK/build-tools/35.0.0"
AJ="$SDK/platforms/android-34/android.jar"
NDK="${ANDROID_NDK_ROOT:-$(ls -d "$SDK"/ndk/* 2>/dev/null | sort -V | tail -1)}"
[ -n "$NDK" ] || { echo "NDK not found under $SDK/ndk (or set ANDROID_NDK_ROOT)."; exit 1; }
[ -f app/src/main/cpp/third_party/nifly/CMakeLists.txt ] || {
  echo "vendored nifly sources missing"; exit 1; }

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/native"

# 1. Native core (GPL-3.0, from TweakerZ/skyrim-body-tool — see CREDITS.md)
cmake -S app/src/main/cpp -B "$OUT/native" \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 \
  -DCMAKE_BUILD_TYPE=Release
cmake --build "$OUT/native" -j"$(nproc)"

# 2. Java UI
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 -cp "$AJ" \
  -d "$OUT/classes" $(find app/src/main/java -name '*.java')
"$BT/d8" --lib "$AJ" --min-api 28 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

# 3. Resources + package
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/compiled.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$AJ" \
  --manifest app/src/main/AndroidManifest.xml "$OUT/compiled.zip"
python3 - <<'PY'
import zipfile
with zipfile.ZipFile('build/unsigned.apk', 'a') as z:
    z.write('build/dex/classes.dex', 'classes.dex', zipfile.ZIP_DEFLATED)
    z.write('build/native/libbodyslidecore.so',
            'lib/arm64-v8a/libbodyslidecore.so', zipfile.ZIP_DEFLATED)
PY
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

# 4. Sign only if credentials are provided via environment (never commit them)
if [ -n "${KEYSTORE:-}" ]; then
  "$BT/apksigner" sign --ks "$KEYSTORE" \
    --ks-pass "pass:${KEYSTORE_PASS:?set KEYSTORE_PASS}" \
    --ks-key-alias "${KEY_ALIAS:?set KEY_ALIAS}" \
    --key-pass "pass:${KEY_PASS:?set KEY_PASS}" \
    --out "$OUT/bodyslide-le-standalone.apk" "$OUT/aligned.apk"
  echo "OK signed: $OUT/bodyslide-le-standalone.apk"
else
  cp "$OUT/aligned.apk" "$OUT/bodyslide-le-standalone-unsigned.apk"
  echo "OK unsigned: $OUT/bodyslide-le-standalone-unsigned.apk"
  echo "Set KEYSTORE/KEYSTORE_PASS/KEY_ALIAS/KEY_PASS to sign."
fi

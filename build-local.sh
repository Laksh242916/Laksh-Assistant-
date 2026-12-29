#!/usr/bin/env bash
# Minimal reproducible native Android build. For a normal IDE use the Gradle project.
set -euo pipefail
cd "$(dirname "$0")"
SDK_JAR="${SDK_JAR:-$PWD/toolchain/android-35/android.jar}"
BUILD_TOOLS="${BUILD_TOOLS:-$PWD/toolchain/android-15}"
ECJ="${ECJ:-$PWD/toolchain/ecj.jar}"
OUT="$PWD/build-local"
mkdir -p "$OUT/classes" "$OUT/dex"
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$OUT/resources.zip"
"$BUILD_TOOLS/aapt2" link -I "$SDK_JAR" --manifest app/src/main/AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 35 --version-code 3 --version-name 0.3.0 \
  -o "$OUT/resources.apk" "$OUT/resources.zip"
find app/src/main/java -name '*.java' > "$OUT/sources.txt"
java -jar "$ECJ" -source 1.8 -target 1.8 -bootclasspath "$SDK_JAR:$BUILD_TOOLS/core-lambda-stubs.jar" -encoding UTF-8 \
  -d "$OUT/classes" @"$OUT/sources.txt"
(cd "$OUT/classes" && zip -q -r "$OUT/classes.jar" .)
"$BUILD_TOOLS/d8" --min-api 24 --lib "$SDK_JAR" --output "$OUT/dex" "$OUT/classes.jar"
cp "$OUT/resources.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -0 "$OUT/unsigned.apk" classes*.dex)
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KEYSTORE="${JARVIS_KEYSTORE:-$PWD/.jarvis-dev.jks}"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -alias jarvisdev -keyalg RSA -keysize 2048 -validity 10000 \
    -keystore "$KEYSTORE" -storepass android -keypass android \
    -dname "CN=JARVIS Development,O=Personal Assistant,C=IN" -noprompt
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias jarvisdev --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/JARVIS-Personal-Assistant-v0.3.apk" "$OUT/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose --print-certs "$OUT/JARVIS-Personal-Assistant-v0.3.apk"
"$BUILD_TOOLS/aapt2" dump badging "$OUT/JARVIS-Personal-Assistant-v0.3.apk"
sha256sum "$OUT/JARVIS-Personal-Assistant-v0.3.apk"

#!/usr/bin/env bash
# Builds the APK with the Android SDK command-line tools (no Gradle needed).
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Android SDK not found}}"
TOOLS="$SDK/build-tools/$(ls "$SDK/build-tools" | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -n 1)"
JAR="$SDK/platforms/$(ls "$SDK/platforms" | grep -E '^android-[0-9]+$' | sort -V | tail -n 1)/android.jar"
echo "Build tools: $TOOLS"
echo "Platform:    $JAR"

rm -rf build
mkdir -p build/classes build/dex

"$TOOLS/aapt2" compile --dir res -o build/res.zip
"$TOOLS/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o build/app.apk build/res.zip

find src -name '*.java' -print0 | xargs -0 javac -encoding UTF-8 -source 8 -target 8 \
    -Xlint:-options -classpath "$JAR" -d build/classes
find build/classes -name '*.class' -print0 | xargs -0 "$TOOLS/d8" --release --min-api 24 \
    --lib "$JAR" --output build/dex
(cd build/dex && zip -q -X ../app.apk classes.dex)

"$TOOLS/zipalign" -f -p 4 build/app.apk build/aligned.apk
keytool -genkeypair -keystore build/app.jks -alias app -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass android -keypass android -dname "CN=Multiple Intelligences World"
"$TOOLS/apksigner" sign --ks build/app.jks --ks-pass pass:android --key-pass pass:android \
    --out build/alam-al-zakaat.apk build/aligned.apk

"$TOOLS/apksigner" verify --verbose build/alam-al-zakaat.apk
"$TOOLS/aapt2" dump badging build/alam-al-zakaat.apk | sed -n 1,12p
ls -l build/alam-al-zakaat.apk

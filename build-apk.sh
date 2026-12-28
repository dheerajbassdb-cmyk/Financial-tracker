#!/usr/bin/env bash
# Builds FinancialTracker.apk: WebView wrapper around web/index.html.
# Requires Temurin JDK 17 (~/workspace/jdk) + Android SDK 34 (~/workspace/android-sdk).
set -euo pipefail
if [ -x "$HOME/workspace/jdk/bin/java" ]; then
  export JAVA_HOME="$HOME/workspace/jdk"; export PATH="$JAVA_HOME/bin:$PATH"
fi
export TMPDIR="$HOME/workspace/.android-scratch"; mkdir -p "$TMPDIR"
PROJ="$(cd "$(dirname "$0")" && pwd)"; AND="$PROJ/android"
SDK="$HOME/workspace/android-sdk"; BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
OUT_DIR="$HOME/workspace/your_files/financial-tracker"; BUILD="$PROJ/build-android"

rm -rf "$AND/assets"; mkdir -p "$AND/assets"
cp "$PROJ/web/index.html" "$PROJ/web/logo.png" "$AND/assets/"
rm -rf "$BUILD"; mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$OUT_DIR"

"$BT/aapt2" compile --dir "$AND/res" -o "$BUILD/res.zip"
"$BT/aapt2" link -o "$BUILD/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$AND/AndroidManifest.xml" -A "$AND/assets" --java "$BUILD/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 8 --version-name 2.1 "$BUILD/res.zip"
find "$AND/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" \
  "$BUILD"/classes/com/financialtracker/app/*.class
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
KEYSTORE="$AND/debug.keystore"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT_DIR/FinancialTracker.apk" "$BUILD/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$OUT_DIR/FinancialTracker.apk"
"$BT/zipalign" -c -p 4 "$OUT_DIR/FinancialTracker.apk" && echo "zipalign OK"
"$BT/aapt2" dump badging "$OUT_DIR/FinancialTracker.apk"
"$BT/aapt2" dump permissions "$OUT_DIR/FinancialTracker.apk" || true
mkdir -p "$BUILD/unzip" && (cd "$BUILD/unzip" && unzip -oq "$OUT_DIR/FinancialTracker.apk" 'assets/*')
for f in index.html logo.png; do cmp "$PROJ/web/$f" "$BUILD/unzip/assets/$f" && echo "assets/$f matches source"; done
ls -lh "$OUT_DIR/FinancialTracker.apk"; sha256sum "$OUT_DIR/FinancialTracker.apk"
echo "APK: $OUT_DIR/FinancialTracker.apk"

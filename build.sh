#!/bin/bash
# Dawaya build script - no Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
# Usage: bash build.sh [versionCode] [versionName]
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
# Toolchain locations. Override with env vars if the box changes.
SDK="${DAWAYA_SDK:-/opt/android-sdk}"
JDK="${DAWAYA_JDK:-/usr/lib/jvm/java-21-openjdk-amd64}"
if [ -d "$SDK/build-tools/35.0.0" ]; then
  BT="$SDK/build-tools/35.0.0"
elif [ -d "$SDK/build-tools/34.0.0" ]; then
  BT="$SDK/build-tools/34.0.0"
else
  BT="$SDK/build-tools/android-14"
fi
AJ="$SDK/platforms/android-34/android.jar"

APP="$ROOT/app"
OUT="$ROOT/out"
KS="$ROOT/keystore-plus.jks"
KSPASS_FILE="$ROOT/keystore-plus.pass"
VER_CODE="${1:-1}"
VER_NAME="${2:-1.0}"

export PATH="$JDK/bin:$PATH"
LIBS=$(ls "$ROOT"/libs/*-classes.jar 2>/dev/null | tr '\n' ':')

[ -f "$KSPASS_FILE" ] || { echo "missing $KSPASS_FILE"; exit 1; }
KSPASS=$(cat "$KSPASS_FILE")

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT/pkg"

echo "== aapt2 compile"
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/app-res.zip"

echo "== aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" \
  -I "$AJ" \
  --manifest "$APP/AndroidManifest.xml" \
  -A "$APP/assets" \
  --java "$OUT/gen" \
  --min-sdk-version 24 --target-sdk-version 34 \
  --version-code "$VER_CODE" --version-name "$VER_NAME" \
  "$OUT/app-res.zip"

echo "== javac"
find "$APP/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JDK/bin/javac" -encoding UTF-8 --release 8 -nowarn -classpath "$AJ:$LIBS" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== jar"
"$JDK/bin/jar" cf "$OUT/app.jar" -C "$OUT/classes" .

echo "== d8"
"$JDK/bin/java" -Xmx1024m -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
  --release --min-api 24 --lib "$AJ" --output "$OUT/dex" "$OUT/app.jar" "$ROOT"/libs/*-classes.jar

echo "== package (classes.dex added to the aapt2 apk so resources.arsc stays stored)"
cd "$OUT/pkg"
rm -rf ./*
cp "$OUT/dex/classes.dex" .
cp "$OUT/base.apk" "$OUT/unsigned.apk"
zip -q -X "$OUT/unsigned.apk" classes.dex
"$BT/aapt2" dump resources "$OUT/unsigned.apk" >/dev/null

echo "== align + sign"
cd "$OUT"
"$BT/zipalign" -f -p 4 unsigned.apk aligned.apk
if [ ! -f "$KS" ]; then
  "$JDK/bin/keytool" -genkeypair -keystore "$KS" -storepass "$KSPASS" \
    -keypass "$KSPASS" -alias dawayaplus -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=DawayaPlus, O=DawayaPlus, C=EG" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:"$KSPASS" \
  --key-pass pass:"$KSPASS" --ks-key-alias dawayaplus --min-sdk-version 24 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/DawayaPlus-$VER_NAME.apk" aligned.apk
"$BT/apksigner" verify --print-certs "$OUT/DawayaPlus-$VER_NAME.apk" | head -4
ls -lh "$OUT/DawayaPlus-$VER_NAME.apk"

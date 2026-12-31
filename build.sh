#!/bin/sh
set -eu
ROOT=$(cd "$(dirname "$0")" && pwd)
ANDROID_JAR=${ANDROID_JAR:-/data/user/0/ai.antigem/files/usr/tmp/android-api35.jar}
BUILD="$ROOT/build"
OUT="$ROOT/app/build/mute-float.apk"
KS="$ROOT/mute-float.keystore"

if [ ! -f "$ANDROID_JAR" ]; then
  echo "Missing Android platform jar: $ANDROID_JAR" >&2
  echo "Set ANDROID_JAR to android-35 android.jar" >&2
  exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen" "$ROOT/app/build"

aapt2 compile --dir "$ROOT/app/src/main/res" -o "$BUILD/res.zip"
aapt2 link -o "$BUILD/resources.apk" -I "$ANDROID_JAR" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 23 --target-sdk-version 35 \
  "$BUILD/res.zip"

javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d "$BUILD/classes" \
  $(find "$ROOT/app/src/main/java" "$BUILD/gen" -name '*.java')

d8 --lib "$ANDROID_JAR" --min-api 23 --output "$BUILD/dex" \
  $(find "$BUILD/classes" -name '*.class')

cp "$BUILD/resources.apk" "$BUILD/unsigned.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes.dex)
zipalign -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias mutefloat \
    -storepass mutefloat -keypass mutefloat \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Floating Mute, O=AntiGem, C=IN" >/dev/null 2>&1
fi

apksigner sign --ks "$KS" --ks-key-alias mutefloat \
  --ks-pass pass:mutefloat --key-pass pass:mutefloat \
  --out "$OUT" "$BUILD/aligned.apk"
cp "$OUT" "$ROOT/mute-float.apk"
apksigner verify --verbose "$OUT" | head -5
ls -l "$OUT"

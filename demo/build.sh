#!/bin/bash
set -e
D="$(cd "$(dirname "$0")" && pwd)"
SDK=/home/user/build_tmp
BT=$SDK/android-13
JAR=$SDK/android-12/android.jar
JAVAC=${JAVAC:-javac}
OUT="锁机防护-演示版.apk"

cd "$D"
rm -rf build
mkdir -p build/res build/classes build/dex build/gen

echo "[1/6] aapt2 compile"
$BT/aapt2 compile --dir res -o build/res.zip

echo "[2/6] aapt2 link"
$BT/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml \
  --auto-add-overlay --java build/gen build/res.zip || \
$BT/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml \
  --auto-add-overlay --java build/gen build/res.zip

echo "[3/6] javac"
$JAVAC -source 8 -target 8 -nowarn -classpath $JAR -d build/classes \
  $(find src build/gen -name "*.java")

echo "[4/6] d8"
$BT/d8 --lib $JAR --min-api 21 --output build/dex $(find build/classes -name "*.class")

echo "[5/6] package"
cp build/base.apk build/unsigned.apk
cd build
cp dex/classes.dex classes.dex
zip -q -u unsigned.apk classes.dex
$BT/zipalign -f 4 unsigned.apk aligned.apk
cd ..

echo "[6/6] sign"
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey --out "$OUT" build/aligned.apk

ls -lh "$OUT"
echo "OK -> $OUT"

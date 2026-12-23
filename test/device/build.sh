#!/bin/bash
# Usage: test/device/build.sh ANDROID_JAR KEYSTORE   (run ./build.sh first)
set -euo pipefail
cd "$(dirname "$0")/../.."; JAR=$1; KEY=$2; T=build/device; rm -rf $T; mkdir -p $T/c
javac -nowarn --release 8 -cp "$JAR:build/classes" -d $T/c test/device/src/*.java
aapt package -f -M test/device/AndroidManifest.xml -I "$JAR" -F $T/a.apk
dalvik-exchange --dex --min-sdk-version=26 --output=$T/classes.dex $T/c
(cd $T && aapt add a.apk classes.dex >/dev/null); zipalign -f 4 $T/a.apk $T/b.apk
apksigner sign --ks "$KEY" --ks-pass pass:android --min-sdk-version 26 --out $T/test.apk $T/b.apk

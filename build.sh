#!/bin/bash
# Usage: ./build.sh ANDROID_JAR KEYSTORE   (needs javac, aapt, dalvik-exchange, zipalign, apksigner)
# Uses plain Java 8 with no lambdas, because dalvik-exchange cannot convert them.
set -euo pipefail
cd "$(dirname "$0")"; JAR=$1; KEY=$2; rm -rf build; mkdir -p build/classes
mkdir -p build/gen; aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A assets -I "$JAR"
javac -nowarn --release 8 -cp "$JAR" -d build/classes $(find src build/gen -name '*.java') 2>&1 | grep -vE "JAVA_TOOL|warning|^Note" || true
test -f build/classes/app/rideswitch/trial/MainActivity.class
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$JAR" -F build/a.apk
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && aapt add a.apk classes.dex >/dev/null)
zipalign -f 4 build/a.apk build/b.apk
apksigner sign --ks "$KEY" --ks-pass pass:android --min-sdk-version 26 --out RideSwitch-test.apk build/b.apk
apksigner verify --min-sdk-version 26 --print-certs RideSwitch-test.apk | grep -i "SHA-256" | head -1

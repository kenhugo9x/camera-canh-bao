#!/usr/bin/env bash
# Tạo APK chưa ký bằng Android SDK có sẵn trên GitHub Actions
set -euo pipefail
cd "$(dirname "$0")"
BT="$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)"; echo "build-tools $BT"; JAR="$ANDROID_HOME/platforms/android-34/android.jar"
rm -rf out && mkdir -p out/assets out/res/drawable out/classes out/dex
cp ../index.html ../core.js ../app.js android.js out/assets/
sed -i 's#<script src="app.js"></script>#&<script src="android.js"></script>#' out/assets/index.html
grep -q android.js out/assets/index.html
cp ../icon.png out/res/drawable/
"$BT/aapt2" compile --dir out/res -o out/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 1 --version-name 1.0 -A out/assets -o out/base.apk out/res.zip
javac -encoding utf-8 --release 11 -classpath "$JAR" -d out/classes src/vn/canhbao/camera/*.java
"$BT/d8" --min-api 26 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
(cd out/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f 4 out/base.apk out/unsigned.apk

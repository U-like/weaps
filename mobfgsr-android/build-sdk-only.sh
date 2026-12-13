#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
bt="$sdk/build-tools/36.0.0"
jar="$sdk/platforms/android-36/android.jar"
out="$PWD/build/sdk-only"
mkdir -p "$out/classes" "$out/dex" "$PWD/app/build/outputs/apk/debug"
sed 's/<manifest xmlns:android=/<manifest package="dev.mobfgsr.mobile" xmlns:android=/' app/src/main/AndroidManifest.xml > "$out/AndroidManifest.xml"
find app/src/main/java -name '*.java' -print > "$out/sources.txt"
javac -encoding UTF-8 -source 17 -target 17 -classpath "$jar" -d "$out/classes" @"$out/sources.txt"
jar cf "$out/classes.jar" -C "$out/classes" .
"$bt/d8" --lib "$jar" --min-api 24 --output "$out/dex" "$out/classes.jar"
"$bt/aapt2" link -I "$jar" --manifest "$out/AndroidManifest.xml" --min-sdk-version 24 --target-sdk-version 36 --version-code 22 --version-name 0.20.1-native --debug-mode -o "$out/unsigned.apk"
(cd "$out/dex"; zip -j "$out/unsigned.apk" classes*.dex)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key="$out/debug.keystore"
if [ ! -f "$key" ]; then
  keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias androiddebugkey -dname 'CN=Android Debug,O=Android,C=US' -keyalg RSA -keysize 2048 -validity 10000
fi
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out "$PWD/app/build/outputs/apk/debug/app-debug.apk" "$out/aligned.apk"
"$bt/apksigner" verify --verbose "$PWD/app/build/outputs/apk/debug/app-debug.apk"
"$bt/aapt2" dump badging "$PWD/app/build/outputs/apk/debug/app-debug.apk"

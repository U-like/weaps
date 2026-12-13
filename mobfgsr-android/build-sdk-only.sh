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
"$bt/aapt2" link -I "$jar" --manifest "$out/AndroidManifest.xml" --min-sdk-version 24 --target-sdk-version 36 --version-code 29 --version-name 0.27-native --debug-mode -o "$out/unsigned.apk"
(cd "$out/dex"; zip -j "$out/unsigned.apk" classes*.dex)
# Compile JNI module using runner-installed NDK.
ndk="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [ ! -x "$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/clang++" ]; then
  ndk="$(find "$sdk/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
fi
test -x "$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/clang++"
for pair in 'arm64-v8a:aarch64-linux-android24' 'armeabi-v7a:armv7a-linux-androideabi24' 'x86_64:x86_64-linux-android24'; do
  abi="${pair%%:*}"; target="${pair#*:}"
  mkdir -p "$out/lib/$abi"
  "$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/${target}-clang++" -std=c++17 -O2 -fPIC -shared -static-libstdc++ app/src/main/cpp/present.cpp -lEGL -o "$out/lib/$abi/libmobpresent.so"
done
(cd "$out"; zip -r unsigned.apk lib)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key="$out/debug.keystore"
if [ ! -f "$key" ]; then
  keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias androiddebugkey -dname 'CN=Android Debug,O=Android,C=US' -keyalg RSA -keysize 2048 -validity 10000
fi
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out "$PWD/app/build/outputs/apk/debug/app-debug.apk" "$out/aligned.apk"
"$bt/apksigner" verify --verbose "$PWD/app/build/outputs/apk/debug/app-debug.apk"
"$bt/aapt2" dump badging "$PWD/app/build/outputs/apk/debug/app-debug.apk"

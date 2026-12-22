#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
root=$PWD
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"
export ANDROID_NDK="${ANDROID_NDK:-$ANDROID_HOME/ndk/29.0.14206865}"
export PATH="$ANDROID_HOME/cmake/4.1.2/bin:$PATH"
export CMAKE_BUILD_PARALLEL_LEVEL="${CMAKE_BUILD_PARALLEL_LEVEL:-2}"
test -f "$ANDROID_NDK/build/cmake/android.toolchain.cmake" || { echo "Missing NDK at $ANDROID_NDK"; exit 1; }
for tool in git cmake ninja pkg-config perl make python3 keytool; do command -v "$tool" >/dev/null; done
if [[ ! -f debug.keystore ]]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US'
fi
pin=e6bf43edd6922adcaf33fe6af553bf57d7b84900
base="$root/.gradle/docklink-rdp"
mkdir -p "$base"
tmp=$(mktemp -d "$base/build.XXXXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
git init -q "$tmp/src"
git -C "$tmp/src" fetch --depth=1 https://github.com/FreeRDP/FreeRDP.git "$pin"
git -C "$tmp/src" checkout -q --detach FETCH_HEAD
test "$(git -C "$tmp/src" rev-parse HEAD)" = "$pin"
module="$tmp/src/client/Android/Studio/freeRDPCore/src/main"
python3 tools/rdp/prepare.py "$module/cpp"
abi=${1:-arm64-v8a}
case "$abi" in
  arm64-v8a) triple=aarch64-linux-android ;;
  x86_64) triple=x86_64-linux-android ;;
  *) echo "Expected arm64-v8a or x86_64"; exit 2 ;;
esac
cmake -S "$module/cpp" -B "$tmp/native" -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-24 -DANDROID_STL=c++_shared \
  -DCMAKE_BUILD_TYPE=Release -DWITH_OPENSSL=ON -DWITH_CJSON=ON \
  -DWITH_FFMPEG=OFF -DWITH_OPENH264=OFF -DWITH_WEBP=OFF -DWITH_PNG=OFF \
  -DWITH_OPUS=OFF -DWITH_JPEG=OFF
cmake --build "$tmp/native"
dir="$tmp/jniLibs/$abi"
mkdir -p "$dir"
cp -L "$module/jniLibs/$abi/lib/"lib*.so "$dir/"
cp "$tmp/native/libfreerdp-android.so" "$dir/"
llvm="$ANDROID_NDK/toolchains/llvm/prebuilt/linux-x86_64"
cp "$llvm/sysroot/usr/lib/$triple/libc++_shared.so" "$dir/"
"$llvm/bin/llvm-strip" --strip-unneeded "$dir/"*.so
python3 tools/rdp/check.py "$dir" "$llvm" "$triple"
# Only replace generated files belonging to this helper.
rm -rf -- "$base/jniLibs"
mv "$tmp/jniLibs" "$base/jniLibs"
bash gradlew --no-configuration-cache :core-remote:assembleDebug :app:assembleDebug
python3 tools/rdp/check.py "$base/jniLibs/$abi" "$llvm" "$triple" \
  core-remote/build/outputs/aar/core-remote-debug.aar app/build/outputs/apk/debug/app-debug.apk

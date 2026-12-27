#!/bin/sh
# Builds the APK and copies it to dist/.
#
#   ./build.sh             release APK, plus unit tests and lint
#   ./build.sh debug       debug APK only
#   ./build.sh install     release APK, then installs it over adb
#   ./build.sh bundle      signed app bundle (.aab) for Google Play, needs your own key
#
# Needs a JDK (17 or newer) and the Android SDK in ANDROID_HOME.
# Set THPRNT_KEYSTORE, THPRNT_KEYSTORE_PASSWORD and THPRNT_KEY_ALIAS to sign with your own key.
set -eu
cd "$(dirname "$0")"

mode=${1:-release}
case $mode in
    release | install) type=release; tasks=":app:testDebugUnitTest :app:lintRelease :app:assembleRelease" ;;
    bundle)
        [ -n "${THPRNT_KEYSTORE:-}" ] || { echo "Google Play needs your own key. Set THPRNT_KEYSTORE." >&2; exit 1; }
        type=release; tasks=":app:testDebugUnitTest :app:lintRelease :app:bundleRelease" ;;
    debug) type=debug; tasks=":app:assembleDebug" ;;
    *) sed -n '2,10s/^# \{0,1\}//p' "$0"; exit 2 ;;
esac

if [ -z "${ANDROID_HOME:-}" ] && [ ! -f local.properties ]; then
    for dir in "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do
        if [ -n "$dir" ] && [ -d "$dir" ]; then ANDROID_HOME=$dir; break; fi
    done
    [ -n "${ANDROID_HOME:-}" ] || { echo "Android SDK not found. Set ANDROID_HOME." >&2; exit 1; }
    export ANDROID_HOME
fi

[ -n "${THPRNT_KEYSTORE:-}" ] || export THPRNT_DEBUG_SIGN=1

# shellcheck disable=SC2086
./gradlew $tasks

mkdir -p dist
if [ "$mode" = bundle ]; then
    cp app/build/outputs/bundle/release/app-release.aab dist/thprnt-android-release.aab
    echo "Built dist/thprnt-android-release.aab"
    exit 0
fi
apk=dist/thprnt-android-$type.apk
cp "app/build/outputs/apk/$type/app-$type.apk" "$apk"
echo "Built $apk"

[ "$mode" != install ] || adb install -r "$apk"

#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
MODULE_DIR="$ROOT/module"
SRC_DIR="$ROOT/src"
BUILD_DIR="$ROOT/build"
KEYS_DIR="$BUILD_DIR/keys"
KEYSTORE="${KEYSTORE:-$KEYS_DIR/release.jks}"
KEY_ALIAS="${KEY_ALIAS:-btmod}"
KEY_PASS="${KEY_PASS:-android}"

# Locate Android SDK build-tools
if [ -z "${BUILD_TOOLS:-}" ]; then
  SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
  if [ -d "$SDK_ROOT/build-tools" ]; then
    latest="$(find "$SDK_ROOT/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
    if [ -n "$latest" ]; then
      BUILD_TOOLS="$latest"
    fi
  fi
fi

if [ -n "${BUILD_TOOLS:-}" ]; then
  AAPT2="$BUILD_TOOLS/aapt2"
  D8="$BUILD_TOOLS/d8"
  ZIPALIGN="$BUILD_TOOLS/zipalign"
  APKSIGNER="$BUILD_TOOLS/apksigner"
else
  AAPT2="$(command -v aapt2)"
  D8="$(command -v d8)"
  ZIPALIGN="$(command -v zipalign)"
  APKSIGNER="$(command -v apksigner)"
fi

for tool in "$AAPT2" "$D8" "$ZIPALIGN" "$APKSIGNER" javac keytool zip; do
  if [ ! -x "$tool" ] && ! command -v "$tool" >/dev/null 2>&1; then
    echo "ERROR: Required tool not found: $tool" >&2
    exit 1
  fi
done

# Locate android.jar / framework-res.apk (used by aapt2 link -I)
FRAMEWORK_RES="${FRAMEWORK_RES:-}"
TMP_DIR=""
cleanup() {
  if [ -n "$TMP_DIR" ] && [ -d "$TMP_DIR" ]; then
    rm -rf "$TMP_DIR"
  fi
}
trap cleanup EXIT

if [ -z "$FRAMEWORK_RES" ]; then
  for candidate in \
    "${ANDROID_HOME:-}/platforms/android-30/android.jar" \
    "${ANDROID_SDK_ROOT:-}/platforms/android-30/android.jar" \
    "/opt/android-sdk/platforms/android-30/android.jar"; do
    if [ -n "$candidate" ] && [ -f "$candidate" ]; then
      FRAMEWORK_RES="$candidate"
      break
    fi
  done
fi

if [ -z "$FRAMEWORK_RES" ]; then
  TMP_DIR="$(mktemp -d)"
  FRAMEWORK_RES="$TMP_DIR/framework-res.apk"
  ADB_ARGS=()
  if [ -n "${ADB_SERIAL:-}" ]; then
    ADB_ARGS+=(-s "$ADB_SERIAL")
  fi
  echo "Pulling /system/framework/framework-res.apk via adb..."
  adb "${ADB_ARGS[@]}" pull /system/framework/framework-res.apk "$FRAMEWORK_RES" >/dev/null
fi

if [ ! -f "$FRAMEWORK_RES" ]; then
  echo "ERROR: framework-res.apk not found at $FRAMEWORK_RES" >&2
  exit 1
fi

# Create a local signing keystore if one does not exist
if [ ! -f "$KEYSTORE" ]; then
  mkdir -p "$(dirname "$KEYSTORE")"
  echo "Generating signing keystore at $KEYSTORE..."
  keytool -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEY_PASS" -keypass "$KEY_PASS" \
    -dname "CN=FireTVNormalBT,O=Local,C=US" >/dev/null 2>&1
fi

# 1. Build static RRO overlay APK (BtProfilesOverlay.apk)
echo "Building BtProfilesOverlay.apk..."
OVERLAY_BUILD="$BUILD_DIR/overlay"
rm -rf "$OVERLAY_BUILD"
mkdir -p "$OVERLAY_BUILD"
"$AAPT2" compile --dir "$SRC_DIR/overlay/res" -o "$OVERLAY_BUILD/res.zip"
"$AAPT2" link -o "$OVERLAY_BUILD/unsigned.apk" \
  -I "$FRAMEWORK_RES" \
  --manifest "$SRC_DIR/overlay/AndroidManifest.xml" \
  "$OVERLAY_BUILD/res.zip" \
  --min-sdk-version 30 --target-sdk-version 30
"$ZIPALIGN" -f -p 4 "$OVERLAY_BUILD/unsigned.apk" "$OVERLAY_BUILD/aligned.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$OVERLAY_BUILD/BtProfilesOverlay.apk" \
  "$OVERLAY_BUILD/aligned.apk"

# 2. Build privileged settings/picker APK (BtNormalSettings.apk)
echo "Building BtNormalSettings.apk..."
APP_BUILD="$BUILD_DIR/app"
rm -rf "$APP_BUILD"
mkdir -p "$APP_BUILD/classes" "$APP_BUILD/dex"
"$AAPT2" compile --dir "$SRC_DIR/app/res" -o "$APP_BUILD/res.zip"
"$AAPT2" link -o "$APP_BUILD/base.apk" \
  -I "$FRAMEWORK_RES" \
  --manifest "$SRC_DIR/app/AndroidManifest.xml" \
  "$APP_BUILD/res.zip" \
  --min-sdk-version 30 --target-sdk-version 30

mapfile -t JAVA_SRCS < <(find "$SRC_DIR/stubs" "$SRC_DIR/app/src" -name '*.java' | sort)
javac --release 8 -d "$APP_BUILD/classes" "${JAVA_SRCS[@]}"

mapfile -t APP_CLASSES < <(find "$APP_BUILD/classes/com/local/btnormalsettings" -name '*.class' | sort)
"$D8" --min-api 30 --output "$APP_BUILD/dex" "${APP_CLASSES[@]}"

cp "$APP_BUILD/base.apk" "$APP_BUILD/withdex.apk"
(cd "$APP_BUILD/dex" && zip -q -0 "$APP_BUILD/withdex.apk" classes.dex)
"$ZIPALIGN" -f -p 4 "$APP_BUILD/withdex.apk" "$APP_BUILD/aligned.apk"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --out "$APP_BUILD/BtNormalSettings.apk" \
  "$APP_BUILD/aligned.apk"

# 3. Stage APKs into module/ and package zip
mkdir -p "$MODULE_DIR/system/product/overlay/BtProfilesOverlay"
mkdir -p "$MODULE_DIR/system/priv-app/BtNormalSettings"
cp "$OVERLAY_BUILD/BtProfilesOverlay.apk" "$MODULE_DIR/system/product/overlay/BtProfilesOverlay/"
cp "$APP_BUILD/BtNormalSettings.apk" "$MODULE_DIR/system/priv-app/BtNormalSettings/"
chmod 755 \
  "$MODULE_DIR/META-INF/com/google/android/update-binary" \
  "$MODULE_DIR/customize.sh" \
  "$MODULE_DIR/service.sh" \
  "$MODULE_DIR/system/bin/bt-tool"
chmod 644 \
  "$MODULE_DIR/system/product/overlay/BtProfilesOverlay/BtProfilesOverlay.apk" \
  "$MODULE_DIR/system/priv-app/BtNormalSettings/BtNormalSettings.apk"

VERSION="$(grep '^version=' "$MODULE_DIR/module.prop" | head -n 1 | cut -d= -f2)"
OUT_ZIP="$ROOT/firetv_normal_bt-v${VERSION}.zip"
rm -f "$OUT_ZIP"
(cd "$MODULE_DIR" && zip -r9 -q "$OUT_ZIP" .)

echo "Built: $OUT_ZIP ($(stat -c%s "$OUT_ZIP") bytes)"

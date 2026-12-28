#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK_DIR="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${SDK_DIR}/build-tools/35.0.0"
PLATFORM_JAR="${SDK_DIR}/platforms/android-35/android.jar"

SRC_DIR="${PROJECT_DIR}/src/main"
BUILD_DIR="${PROJECT_DIR}/build"
OUT_APK="/home/antigravity/ATN-Collection.apk"
KEYSTORE="${PROJECT_DIR}/atn-release.keystore"

rm -rf "${BUILD_DIR}"
mkdir -p "${BUILD_DIR}/res_compiled" "${BUILD_DIR}/gen" "${BUILD_DIR}/classes" "${BUILD_DIR}/dex"

echo "==> 1. Compiling Android resources with aapt2..."
"${BUILD_TOOLS}/aapt2" compile --dir "${SRC_DIR}/res" -o "${BUILD_DIR}/res_compiled/res.zip"

echo "==> 2. Linking resources, manifest, and assets..."
"${BUILD_TOOLS}/aapt2" link \
  -o "${BUILD_DIR}/app-unsigned.apk" \
  -I "${PLATFORM_JAR}" \
  --manifest "${SRC_DIR}/AndroidManifest.xml" \
  -A "${SRC_DIR}/assets" \
  --java "${BUILD_DIR}/gen" \
  --auto-add-overlay \
  "${BUILD_DIR}/res_compiled/res.zip"

echo "==> 3. Compiling Java sources..."
javac -encoding UTF-8 --release 11 \
  -cp "${PLATFORM_JAR}" \
  -d "${BUILD_DIR}/classes" \
  "${BUILD_DIR}/gen/com/arihant/atncollection/R.java" \
  "${SRC_DIR}/java/com/arihant/atncollection/ShareFileProvider.java" \
  "${SRC_DIR}/java/com/arihant/atncollection/MainActivity.java"

echo "==> 4. Converting classes to DEX with d8..."
mapfile -t CLASS_FILES < <(find "${BUILD_DIR}/classes" -name '*.class')
"${BUILD_TOOLS}/d8" \
  --release \
  --min-api 24 \
  --lib "${PLATFORM_JAR}" \
  --output "${BUILD_DIR}/dex" \
  "${CLASS_FILES[@]}"

echo "==> 5. Packaging classes.dex into APK..."
cp "${BUILD_DIR}/app-unsigned.apk" "${BUILD_DIR}/app-with-dex.apk"
(cd "${BUILD_DIR}/dex" && zip -q -u "${BUILD_DIR}/app-with-dex.apk" classes.dex)

echo "==> 6. Zipaligning APK..."
"${BUILD_TOOLS}/zipalign" -f -p 4 "${BUILD_DIR}/app-with-dex.apk" "${BUILD_DIR}/app-aligned.apk"

echo "==> 7. Signing APK..."
KEYSTORE_PASS="${KEYSTORE_PASS:-}"
if [ -z "${KEYSTORE_PASS}" ]; then
  echo "ERROR: Please set KEYSTORE_PASS environment variable before running build.sh"
  exit 1
fi
if [ ! -f "${KEYSTORE}" ]; then
  keytool -genkeypair -v \
    -keystore "${KEYSTORE}" \
    -alias atnkey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "${KEYSTORE_PASS}" \
    -keypass "${KEYSTORE_PASS}" \
    -dname "CN=ATN Collection, O=Arihant, C=IN"
fi

"${BUILD_TOOLS}/apksigner" sign \
  --ks "${KEYSTORE}" \
  --ks-key-alias atnkey \
  --ks-pass "pass:${KEYSTORE_PASS}" \
  --key-pass "pass:${KEYSTORE_PASS}" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out "${OUT_APK}" \
  "${BUILD_DIR}/app-aligned.apk"

echo "==> 8. Verifying APK signature and metadata..."
"${BUILD_TOOLS}/apksigner" verify --verbose "${OUT_APK}"
"${BUILD_TOOLS}/aapt2" dump badging "${OUT_APK}" | head -n 20
ls -lh "${OUT_APK}"
echo "==> DONE! Signed APK ready at: ${OUT_APK}"

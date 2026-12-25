#!/usr/bin/env bash
# Build the same dependency-free Kotlin sources without Android Gradle Plugin.
# Requires official Android SDK platform 35/build-tools 35.0.0, JDK 17+,
# Gradle 8.10.2 distribution (bundled Kotlin 1.9.24 compiler).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set Android SDK root}}"
G="${GRADLE_HOME:?Set Gradle 8.10.2 distribution path}"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-35/android.jar"
STDLIB="$G/lib/kotlin-stdlib-1.9.24.jar"
OUT="${OUTPUT_DIR:-$ROOT/standalone-output}"
mkdir -p "$OUT/classes" "$OUT/dex"
OUT="$(cd "$OUT" && pwd)"
cd "$ROOT"
python3 tools/check.py
python3 - "$OUT/AndroidManifest.xml" <<'PY'
import sys,xml.etree.ElementTree as ET
ns="http://schemas.android.com/apk/res/android"
ET.register_namespace("android",ns)
r=ET.parse("app/src/main/AndroidManifest.xml")
r.getroot().set("package","io.github.kaionmantatoolo.michi")
r.getroot().find("application").set("{"+ns+"}debuggable","true")
r.write(sys.argv[1],encoding="utf-8",xml_declaration=True)
PY
java -cp "$G/lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$JAR:$STDLIB" -d "$OUT/classes" $(find app/src/main/java -name '*.kt')
(cd "$OUT/classes" && zip -qr "$OUT/app-classes.jar" .)
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$OUT/AndroidManifest.xml" --min-sdk-version 28 --target-sdk-version 32 --version-code 2 --version-name 0.0.2 -A app/src/main/assets -o "$OUT/base.apk" "$OUT/res.zip"
"$BT/d8" --lib "$JAR" --min-api 28 --output "$OUT/dex" "$OUT/app-classes.jar" "$STDLIB"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$OUT/unsigned.apk" classes*.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KEYSTORE="${MICHI_KEYSTORE:-$HOME/.android/michi-debug.keystore}"
mkdir -p "$(dirname "$KEYSTORE")"
if [[ ! -f "$KEYSTORE" ]]; then
 keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias michidebug -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Michi Drive Debug,O=Development,C=HK'
fi
APK="$OUT/Michi-Drive-v0.0.2-HK-RHD.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias michidebug --ks-pass pass:android --key-pass pass:android --out "$APK" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$APK"
"$BT/aapt2" dump permissions "$APK" | tee "$OUT/permissions.txt"
python3 tools/check_apk_permissions.py "$OUT/permissions.txt"
"$BT/aapt2" dump badging "$APK" | tee "$OUT/badging.txt"
grep -F "versionName='0.0.2'" "$OUT/badging.txt"
(cd "$OUT" && sha256sum "$(basename "$APK")" > SHA256SUMS)

#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
BT="$PWD/toolchain/build/android-14"
JAR="$PWD/toolchain/platform/android-34-ext12/android.jar"
mkdir -p out/classes out/dex
find out/classes -name "*.class" -type f -delete
find out/dex -name "*.dex" -type f -delete
"$BT/aapt2" compile --dir res -o out/resources.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o out/unsigned.apk out/resources.zip
java -jar toolchain/ecj.jar -8 -encoding UTF-8 -classpath "$JAR" -d out/classes $(find src -name '*.java')
"$BT/d8" --min-api 28 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
(cd out/dex; zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
if [[ ! -f release-key.p12 ]]; then
    umask 077
    openssl rand -hex 24 >key.pass
    keytool -genkeypair -keystore release-key.p12 -storetype PKCS12 -storepass:file key.pass -alias morning-key -keyalg RSA -keysize 2048 -validity 7300 -dname 'CN=Morning Launch Local' >/dev/null
fi
"$BT/apksigner" sign --ks release-key.p12 --ks-pass file:key.pass --ks-key-alias morning-key --out out/app-route-scheduler.apk out/aligned.apk
"$BT/apksigner" verify --print-certs out/app-route-scheduler.apk
"$BT/aapt2" dump permissions out/app-route-scheduler.apk
sha256sum out/app-route-scheduler.apk

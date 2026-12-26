#!/usr/bin/env bash
# Builds Ember with Ubuntu's aapt2, dx, zipalign and apksigner (no Gradle).
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build && mkdir -p build/{gen,classes,test}
# The crash-report address is put in at build time and kept out of the source: it comes from crash-hook.txt if there is one.
mkdir -p build/gen/app/ember/launcher
HOOK=""
[ -f crash-hook.txt ] && HOOK=$(tr -d '[:space:]' < crash-hook.txt)
# The "Support Ember" link: a public address in donate-url.txt next to this script. Without one, Settings shows no such row.
# The keystore password is kept in keystore-pass.txt, which is never committed.
[ -f keystore-pass.txt ] || { echo "keystore-pass.txt is missing (the keystore password, one line)"; exit 1; }
KSPASS=$(tr -d '\r\n' < keystore-pass.txt)
# The one place the version lives is the VERSION file (major.minor.patch). The manifest and the file name follow it.
VERSION_NOW=$(tr -d ' \r\n' < VERSION)
echo "$VERSION_NOW" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$' || { echo "VERSION must look like 4.1.2"; exit 1; }
IFS=. read -r V_MAJOR V_MINOR V_PATCH <<< "$VERSION_NOW"
{ [ "$V_MINOR" -lt 100 ] && [ "$V_PATCH" -lt 100 ]; } || { echo "minor and patch must each stay under 100"; exit 1; }
VERSION_CODE=$((V_MAJOR * 10000 + V_MINOR * 100 + V_PATCH))
sed -i "s/android:versionCode=\"[0-9]*\"/android:versionCode=\"$VERSION_CODE\"/; s/android:versionName=\"[^\"]*\"/android:versionName=\"$VERSION_NOW\"/" AndroidManifest.xml
TOP_NOTE=$(grep -m1 -o '^ *{"[0-9][0-9.]*"' src/app/ember/launcher/Changes.java | tr -dc '0-9.')
[ "$TOP_NOTE" = "$VERSION_NOW" ] || { echo "The top entry of Changes.java is $TOP_NOTE but VERSION is $VERSION_NOW"; exit 1; }
DONATE=""
[ -f donate-url.txt ] && DONATE=$(tr -d '[:space:]' < donate-url.txt)
printf 'package app.ember.launcher;\n\nfinal class Secrets {\n    private Secrets() { }\n    static final String CRASH_HOOK = "%s";\n    static final String DONATE_URL = "%s";\n}\n' "$HOOK" "$DONATE" > build/gen/app/ember/launcher/Secrets.java
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/base.apk -I /usr/lib/android-sdk/platforms/android-23/android.jar \
  --manifest AndroidManifest.xml --java build/gen build/res.zip
javac -nowarn -source 8 -target 8 -classpath libs/android-all.jar -d build/classes \
  $(find src build/gen -name '*.java')
javac -nowarn -d build/test src/app/ember/launcher/{Ranker,Pack,Folders,Schedule,SystemSettings,Grid,SearchEngines,Weather,Calc,Plans,AiSort,Slots,Match,Commands,Screens,Museums,Tone,Hook,Recent,Quiet,Daily,Money,Nasa,Update,Answers,Weekly,Goal,Digest,Wiki,Hands,LookCode,Assist,MiniJson,GitUpdate,Tags,Feeds,Shake,Suggest,Places,TwoFinger,VaultNote,Sky}.java test/CoreTest.java
java -cp build/test app.ember.launcher.CoreTest
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && zip -qj base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
[ -f ember.keystore ] || keytool -genkeypair -keystore ember.keystore -storepass "$KSPASS" -alias ember \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Ember"
VER=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
APK="ember-$VER.apk"
apksigner sign --ks ember.keystore --ks-pass "pass:$KSPASS" --out "$APK" build/aligned.apk
apksigner verify "$APK"
echo "Built $(pwd)/$APK"

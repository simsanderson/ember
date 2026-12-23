#!/usr/bin/env bash
# Builds Ember inside WSL (ext4) from the Windows source folder, then copies ember-<version>.apk back.
# Usage: tools/build-wsl.sh [test]   ("test" also runs the Robolectric RenderTest)
set -e
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../src"
work="$HOME/ember-build"
deps="$HOME/ember-deps"
mkdir -p "$work/libs"
find "$work" -mindepth 1 -maxdepth 1 ! -name libs ! -name build -exec rm -rf {} +
(cd "$src" && tar cf - --exclude=./build --exclude=./libs --exclude=./ember-*.apk --exclude=./shots .) | tar xf - -C "$work"
# the crash-report address stays outside the source folder; put it in %USERPROFILE%\.claude\secrets\ember-crash-webhook.txt
hookfile="${EMBER_CRASH_HOOK_FILE:-/mnt/c/Users/$USER/.claude/secrets/ember-crash-webhook.txt}"
if [ -f "$hookfile" ]; then cp "$hookfile" "$work/crash-hook.txt"; else echo "No crash-report address set: this build can't send crash reports"; fi
cp "$deps/android-all-14-robolectric-10818077.jar" "$work/libs/android-all.jar"
cd "$work"
bash build.sh
rm -f "$src"/ember*.apk
cp ember-*.apk "$src/"
if [ "${1:-}" = "test" ]; then
  mkdir -p shots build/rtest
  CP="build/classes:$(ls $deps/*.jar | grep -v 'android-all' | tr '\n' ':')"
  J21=/usr/lib/jvm/java-21-openjdk-amd64/bin
  $J21/javac -nowarn -cp "$CP:libs/android-all.jar" -d build/rtest test/RenderTest.java
  mkdir -p build/rtest/com/android/tools
  printf 'android_merged_manifest=%s\nandroid_resource_apk=%s\nandroid_custom_package=app.ember.launcher\n' \
    "$PWD/AndroidManifest.xml" "$PWD/build/base.apk" > build/rtest/com/android/tools/test_config.properties
  $J21/java -cp "build/rtest:$CP:libs/android-all.jar" \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$deps" \
    org.junit.runner.JUnitCore app.ember.launcher.RenderTest 2>&1 | tee build/render.log | grep -E "^[0-9]+\) |^OK|^Tests run|^java\.|^Caused" | grep -v "^\s*at " || true
  mkdir -p "$src/shots" && cp shots/*.png "$src/shots/"; cp build/render.log "$src/render.log"
fi

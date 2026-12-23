#!/usr/bin/env bash
set -e
here="$(cd "$(dirname "$0")" && pwd)"
out="$HOME/ember-deps"
mkdir -p "$out"
cd "$here"
mvn -q -B dependency:copy-dependencies -DoutputDirectory="$out" 2>&1 | grep -E 'ERROR|BUILD' | head -20 || true
# AARs: pull classes.jar out so they can sit on a plain classpath
for a in "$out"/*.aar; do
  [ -e "$a" ] || continue
  unzip -p "$a" classes.jar > "${a%.aar}.jar" && rm "$a"
done
ls "$out" | wc -l
ls "$out" | grep -E 'android-all|robolectric-4|junit|monitor|idling'

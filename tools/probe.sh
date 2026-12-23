#!/usr/bin/env bash
cd /tmp && rm -rf rj && mkdir rj && cd rj
for j in "$HOME"/ember-deps/robolectric-4.14.1.jar "$HOME"/ember-deps/resources-4.14.1.jar "$HOME"/ember-deps/pluginapi-4.14.1.jar; do unzip -qo "$j"; done
grep -rl "android_merged_resources" . | head
for f in $(grep -rl "android_merged_resources" . | head -3); do strings -a "$f" | grep -E "android_|apk" | head -20; done

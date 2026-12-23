#!/usr/bin/env bash
for t in java javac aapt2 dalvik-exchange zipalign apksigner mvn zip unzip; do
  if command -v "$t" >/dev/null; then echo "$t: yes"; else echo "$t: missing"; fi
done
ls /usr/lib/android-sdk/platforms 2>&1

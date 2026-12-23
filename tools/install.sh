#!/usr/bin/env bash
set -e
sudo apt-get update -qq 2>&1 | tail -3
sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq default-jdk-headless aapt dalvik-exchange zipalign apksigner libandroid-23-java maven zip 2>&1 | tail -8
for t in java javac aapt2 dalvik-exchange zipalign apksigner mvn zip; do
  if command -v "$t" >/dev/null; then echo "$t: yes"; else echo "$t: missing"; fi
done
dpkg -L libandroid-23-java | grep -E 'jar$|platforms' | head
ls -la /usr/lib/android-sdk/platforms/*/ 2>&1 | head

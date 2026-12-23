#!/usr/bin/env bash
sudo apt-get update -qq 2>&1 | tail -1
sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq openjdk-21-jdk-headless 2>&1 | tail -3
ls /usr/lib/jvm

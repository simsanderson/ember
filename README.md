# Ember

A custom Android launcher (package `app.ember.launcher`). Plain Java and platform APIs only: no Gradle, no androidx.

- `src/` the app. `src/VERSION` holds the version; see `src/VERSIONING.md`.
- `tools/build-wsl.sh [test]` builds in WSL and, with `test`, runs the tests. Output: `src/ember-<version>.apk`.
- Releases: https://github.com/simsanderson/ember/releases (Ember updates itself from there).
- `tools/release.ps1` publishes the built APK as a GitHub release, which the app's updater reads.

## Keep private, and keep a copy somewhere safe

`src/ember.keystore` and `src/keystore-pass.txt` are not in this repository on purpose. Android only installs an update signed with the same key, so **losing the keystore means every installed copy would have to be uninstalled before a new build can be installed**. Back both files up somewhere other than this PC and this repository.

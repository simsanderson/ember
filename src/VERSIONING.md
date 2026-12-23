# Versioning

The version lives in one file, `VERSION`, as `major.minor.patch` (for example `4.1.2`).
`build.sh` reads it and sets the manifest's `versionName` and `versionCode` and the APK's file name from it, so they cannot disagree.

| Change | Bump | Example |
|---|---|---|
| Only fixes, no new feature | patch | 4.0.0 to 4.0.1 |
| New features that keep everything working | minor (patch back to 0) | 4.0.1 to 4.1.0 |
| A big redesign, or a change that needs your settings migrated | major (minor and patch back to 0) | 4.1.0 to 5.0.0 |

`versionCode` is `major * 10000 + minor * 100 + patch`, so 4.12.3 is 41203. Android only accepts a higher code, so a number is never reused or lowered. Minor and patch must each stay under 100.

Every release also needs a new entry at the very top of `Changes.java` with exactly the same version. The build stops if the two differ.

The numbering starts at 4.0.0. Earlier builds (3.1 to 3.61) were simply counted up as they were made; 4.0.0 is higher than all of them, so updates keep working.

Release tag: `v` plus the version, for example `v4.1.2`.

# Before a Play Store release

Play reviews these. PRIVACY.md needs to be hosted at a public address and linked in the listing.

| Permission | Why Ember uses it | Risk |
|---|---|---|
| All files access (MANAGE_EXTERNAL_STORAGE) | File names in search | Likely refused for a launcher. Plan to remove file search from the Play build. |
| Usage access (PACKAGE_USAGE_STATS) | Ranking apps by use | Declare it; optional and off until granted. |
| Accessibility service | Double-tap or swipe to lock the screen, and split screen | Needs a declaration and in-app disclosure; may be questioned. |
| Notification access | Dots and music controls; reads who posted, not contents | Declare it. |
| Uninstall requests | The Uninstall button | Low. |

Also needed: a private release key, a store listing and screenshots, and a data safety form matching PRIVACY.md.

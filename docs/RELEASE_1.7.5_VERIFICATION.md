# Nagi 1.7.5 release verification

Nagi 1.7.5 uses versionCode 34 and application ID `com.takeruf.nagi`. The
signed upload bundle was rebuilt from clean source `9231ee05461aa35ebfa3e5b8d96482c7f8dc9fc4`, tagged `v1.7.5`.

## Candidate checks

- 393 JVM tests passed. Play Debug and Play Release lint had zero errors,
  with 76 Debug warnings and 75 Release warnings.
- The final preview APK passed all 16 selected external-app and authentication
  regression cases in three runs on the API 36 QA emulator. One run timed out
  waiting for the Play Store popup fallback; the same APK passed the next two
  runs. The repeated local popup test passed in all four runs after changing
  the test input to Android touchscreen events and moving its fixture link
  away from the browser notice.
- The QA preview also opened WeChat from Tencent Docs and the native Google Maps
  app from its website. With external app blocking on, an allowed WeChat entry
  survived restart and remained editable. Google Maps still required permission.
  The Tencent Docs handoff reached WeChat's sign-in screen.
- The upload-signed QA APK upgraded from 1.7.4 in place with the same app UID.
  The selected tab, cookie, and local storage survived a cold restart. The
  installed APK hash matched the tested artifact.
- Bundle validation, upload certificate, permissions and device declarations,
  native 16 KiB alignment for 64-bit libraries, and third-party notices passed.

## Google Play production

Play accepted the versionCode 34 upload with AAB SHA-256 `ffdfbf7b2b3d49689a8fc452e6454c34a21ceb1411a1686f25fa1d5b2888082f`.
The saved production draft and 100% request were read back with the exact
[six-language notes](play-store/release-notes-1.7.5.txt).
The 177 countries and regions, store listings, and other tracks were retained.
Play Console showed managed publishing off.

At 20:56:45 JST on 2026-12-15, 1.7.5 / code 34 is IN_REVIEW and 1.7.4 / code 33 is PUBLISHED.
[Google Play listing](https://play.google.com/store/apps/details?id=com.takeruf.nagi).

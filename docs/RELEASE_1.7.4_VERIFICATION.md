# Nagi 1.7.4 release verification

Google Play accepted the verified code33 bundle and is reviewing the request
for a **100% production rollout**. The official lifecycle reported **IN_REVIEW**
at **14:25:56 JST on 2026-12-13**. The published production version was 1.7.3, code32.

## Source and artifacts

- Binary source commit `0ff0097bc00b5715a47b52a026d703e9772c1b22` and immutable tag
  [v1.7.4](https://github.com/TakeruF/android-tab-browser/tree/v1.7.4).
- Source integration [PR #29](https://github.com/TakeruF/android-tab-browser/pull/29).
- Signed AAB of 74,346,703 bytes, SHA-256
  `6d3b4bc1c22f87d6f8f216c5ef3a075ca43b777ae328bb52b5af8d5774c4db5a`.
- Signed local QA APK of 84,639,690 bytes, SHA-256
  `050b1c179adab15e00b5a86d740ebba93607f6350c3d63ba3eb71f7651862e23`. Google Play is the distribution channel.
- Upload certificate SHA-256 `a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`.
  Play's app-signing certificate SHA-256 is
  `4e8950a7922886ba495048edfdc46f009134f1f4c8e65264ec8613ca51e99e49`.

Bundletool, signature verification, ZIP and native library alignment, and
license-notice verification passed. The signed package is `com.takeruf.nagi`
with minSdk 26 and targetSdk 36. Its text share filters cover `text/plain`
and `text/html`. We checked release build boundaries and matched the published
1.7.3 permission and device declarations. The main worktree's pending edits
were preserved.

## Validation

- Play Debug JVM suite passed all 386 cases. Debug lint reported 0 errors
  and 94 warnings. Release lint reported 0 errors and 93 warnings.
- Play Debug app and instrumentation APKs assembled. All 26 selected
  Android cases passed on the dedicated API 36 emulator with WebView
  133.0.6943.137. Coverage includes mouse and touch link drops,
  Android text shares on cold and warm launches, clipboard replacement,
  and phone and Split layouts.
- The signed QA APK updated the signed 1.7.3 baseline in place with its
  application UID intact. The selected page, test cookie and local storage
  survived a cold restart. The installed APK hash matched the signed file.
- The signed app opened the selected Android shared URL and showed the
  copied-text URL before its preview was revealed. Both links loaded once
  in the local fixture after selection.

Physical-device behavior and managed-publishing controls were outside these
checks.

## Play and GitHub

The largest previously uploaded version code was 32 across all tracks.
The accepted code33 AAB hash and all six
[release-note blocks](play-store/release-notes-1.7.4.txt) matched the verified
candidate. We independently reread the saved draft and the production request.
All 177 countries and regions, listings and other tracks remain as before.
Play is continuing its review. GitHub holds a source-only release draft.

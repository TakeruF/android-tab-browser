# Nagi 1.7.6 release verification

Nagi 1.7.6 uses application ID `com.takeruf.nagi` and versionCode 35.
The upload bundle was built from clean source
`be53e489911e79446bd6520be619284621bd26cb` and tagged `v1.7.6`.
SHA-256 of the signed AAB is
`61788c0278c02467c1a36f155b06c0f945415a4b5bf8ca366efcb9c5c0d7de2b`.

## Candidate checks

- All 405 JVM tests passed. Play Debug and Release lint each had zero errors
  and 92 warnings. The full instrumentation suite was not run.
- All 20 selected API 36 emulator cases passed across runs. The first run
  passed 19 cases and timed out waiting for the new icon after a JavaScript
  link change during resizing. The case passed twice in isolation on the same
  APK. Other cases included authenticated document downloads, external link
  fallbacks, keyboard shortcuts, unsaved input, themes and Split focus.
- The signed upgrade test initially timed out on the previous version while
  Android displayed a System UI dialog. On retry, 1.7.5 upgraded in place to
  1.7.6 with the same UID. The selected tab, cookie and local storage survived
  a cold start. The installed APK hash matched the upload-signed QA APK.
  Physical devices and Play-delivered updates were not tested.
- Bundletool validation, signatures, package and SDK levels, non-debuggable
  status, 64-bit native 16 KiB alignment, APK alignment and the bundled license
  notice passed. Permissions and device declarations matched 1.7.5.
  The upload certificate matched the prior Play-accepted AAB and differed
  from the certificate used for Play-generated APKs.

## Google Play production

The highest prior upload code was 34 across bundles, APKs and all tracks.
The production lifecycle and Japanese public listing confirmed 1.7.5.
The privacy policy landing page and four localized pages returned HTTP 200.

Play accepted code 35 with the SHA-256 above. After saving the production
draft, we checked the bundle and the [six-language notes](play-store/release-notes-1.7.6.txt)
against the submitted files. Google Play validated the production release
and accepted the request for a 100% rollout. A separate read confirmed
the same bundle and notes, the same 177 countries and regions, unchanged
store listings and unchanged testing tracks.

At 09:11:27 JST on 2026-12-19, the Android Publisher API reported 1.7.6
as IN_REVIEW and 1.7.5 as PUBLISHED. The Japanese public listing still
showed the 1.7.5 notes. The Play Console publishing overview was unavailable
during this check, so the managed publishing setting was not confirmed.
Recheck the production lifecycle and public listing after review.

GitHub hosts the source tag and a draft with no binary attachments.
There was no website or profile deployment.

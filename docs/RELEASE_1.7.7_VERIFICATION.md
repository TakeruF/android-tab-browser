# Nagi 1.7.7 release verification

The signed Play bundle for `com.takeruf.nagi` (versionCode 36) was built
from clean commit `3a671b50f7420c154d1d128d17785fa84bb22396`, tagged
[`v1.7.7`](https://github.com/TakeruF/android-tab-browser/tree/v1.7.7).
The AAB SHA-256 is
`d29c610c2595e919db167e9257d0e354fdea27bf44b63f86a833c6658d7f1642`.

## Candidate checks

- 407 JVM tests passed with no skips, including Room upgrades from schema 4
  and 5. Play Debug and Release lint each reported 0 errors and 92 warnings.
- All 20 selected API 36 instrumentation cases passed across runs. The first
  run passed 19 cases. One timed out waiting for the compact footer after
  closing the Command Bar. That case passed twice in isolation on the
  same APK. The cause of the timeout was not established.
- A separate API 36 emulator upgraded from the upload-signed 1.7.6 APK to
  1.7.7. The UID, selected fixture page, cookie and local storage survived
  the upgrade and a cold restart. The installed APK matched the tested
  artifact's SHA-256.
- Bundletool validation, bundle and APK signatures, non-debuggable status,
  SDK levels, native alignment, APK alignment and bundled notices passed.
  The device and permission declarations matched 1.7.6. The upload
  certificate matched the previous Play-accepted bundle and differed
  from the certificate of Play-generated APKs.
- The full instrumentation suite, physical devices and a Play-delivered
  upgrade were not tested.

## Google Play

Before upload, Play reported 1.7.6 as published and 35 as the highest
version code across APKs, bundles and all four tracks. The Japanese store
listing showed all six points from 1.7.6. The privacy landing page and
four localized pages returned HTTP 200.

The initial upload connection dropped and its uncommitted edit expired.
A fresh check confirmed that code 36 was absent. Play then accepted the
same AAB with the SHA-256 recorded above. A separate read confirmed the
draft and the [six localized notes](play-store/release-notes-1.7.7.txt).

Play validated the production release and accepted a 100% rollout request.
The subsequent read matched the bundle and notes, all 177 countries and
regions, store listings and unchanged testing tracks. At 17:01:57 JST
on 2026-12-29, Play reported code 36 as IN_REVIEW and code 35 as PUBLISHED.
The Japanese public listing still showed 1.7.6. Managed publishing was
not verified. Review submission does not establish store availability.

## Source publication

The [GitHub release](https://github.com/TakeruF/android-tab-browser/releases/tag/v1.7.7)
was published at 17:02:42 JST on 2026-12-29 with no binary attachments.
Google Play remains the only official app distribution channel.

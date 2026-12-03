# Nagi 1.7.1 verification — 2026-12-03

## Source and scope

- Package `com.takeruf.nagi`, **1.7.1 / code 29**, minSdk 26, targetSdk 36.
- Clean signed-binary source: `84435f1477fd16557f9ce6f33478f097503f9584` / immutable tag `v1.7.1`.
- Only runtime difference from `v1.7.0`: exact engine change in `a9c8986`,
  skipping synchronous history snapshots on scroll/fling releases, multi-pointer
  gestures and cancellation. Version metadata and six-language notes accompany it.
- The separate Favorites/home/icon/haptics experiments remain unchanged in the
  original worktree and are excluded from this release. No automatic workflow,
  database, permission, signing-key, package or official distribution change.
- Live preflight found highest uploaded code 28 across bundles, APKs and all
  tracks, with 1.7.0 **PUBLISHED**. Confirmation edits were discarded unsaved.

## Validation

All **328 Play Debug JVM tests** passed without failures, errors or skips on the
exact runtime source. All **15 focused API-36 native WebView/UI cases** passed:
tap-driven SPA multi-step previews, normal and predictive Back/Forward, scrolling
and two-finger input, Split/draft retention and native selection. Phone/light
and tablet/dark preview captures were inspected. Debug/Release lint reported
**0 errors**, with 98/97 warnings. Full connected-suite and physical-device/FPS
results are not claimed. Scroll/swipe-driven script navigation without a tap can
retain an older preview; that specific case was not added to the selected tests.

JDK 17 / SDK 36 built the signed Play AAB and optimized Release APK from the clean
revision. Bundletool validation, JAR/APK signatures, non-debuggable package/version,
16KB packaging, native ELF alignment and license-asset equality passed. Device
and permission declarations match the accepted 1.7.0 baseline; debug IME/autofill/
passkey providers and the legacy updater are absent. Packaging validation is not
a 16KB runtime execution claim. The accepted 1.7.0 AAB digest and Play-generated
app-signing certificate reconfirm the distinct existing upload/signing roles.

- AAB: **74,214,206 bytes**, SHA-256
  `ebbebb799f8adc24a6878fc2c2108b5e902f51e3ab9984ef91de63d17845aa15`.
- Local signed QA APK: **84,583,166 bytes**, SHA-256
  `e3eb26bd77f0ae046719be0c1b7f20fbf2d655c4d0025902c55520df7dc5a982`.
- Upload-certificate SHA-256:
  `a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`.

## Signed update

Dedicated empty `Nagi_171_Scroll_QA_20261203` / `emulator-5588`, API 36, WebView
133.0.6943.137. The installed baseline matched the exact signed 1.7.0 QA APK.
The **28 → 29 in-place update** retained its UID, selected fixture tab, five
Command Bar choices, bottom-search setting, Cookie and localStorage. They
survived a cold restart; fixture seeding occurred exactly once. Installed
candidate SHA-256 matches the signed build. No uninstall or data clearing was
used. These are local upload-key QA builds, not Play-delivered-device proof.

The former QA AVD's temp files were missing, so an isolated empty AVD was used
without modifying that registration or any personal/account-bearing device.
An initial shell URL quoting error was corrected before the single seed visit.

## Production submission

The exact AAB was accepted, saved as a validated draft and submitted for **100%
production rollout**. Official independent readback on **2026-12-03 at 09:15:21 JST** reports
code 29 **IN_REVIEW** and code 28 **PUBLISHED**. **Public 1.7.1 availability is
not confirmed.** The accepted digest and all six approved note blocks match
the canonical source. All 177 countries, store listings and other tracks match
the preflight. Commits used `ERROR_IF_IN_REVIEW`; no existing review was cancelled.

GitHub has the immutable source tag and a source-only release draft with no
APK/AAB assets. Managed-publishing/browser controls were not inspected. Raw
evidence is in ignored `artifacts/1.7.1-20261203/`; earlier exact-source regression
evidence is in `artifacts/1.7.1-scroll-only-20261203/`.

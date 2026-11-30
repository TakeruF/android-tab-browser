# Nagi 1.7.0 verification — 2026-12-01

## Source and preparation

- Package `com.takeruf.nagi`, version **1.7.0 / code 28**, minSdk 26, targetSdk 36.
- Features: explicit copied-text/link suggestions, three-column phone Favorites
  and pinned shortcuts, shorter long-press tiles, centered home search, and the
  retained Escape/Ctrl-arrow navigation fixes. Liquid Glass is excluded.
- Live preflight found highest uploaded code **27** across bundles, APKs and all
  tracks, with production 1.6.3 **PUBLISHED**. Read-only edits were discarded
  without committing changes.
- The accepted baseline AAB digest matches the local 1.6.3 baseline. The live
  Play-generated APK app-signing certificate differs from the local upload key;
  signing roles and the upload certificate were rechecked.
- Clean binary source: `d06f1780701227a81cbe241634ab97e7c38da725`; immutable tag
  `v1.7.0`. The user-approved final store notes are in metadata-only commit
  `fc66bd3`; `git diff v1.7.0 -- app` is empty. The tag was not moved.

## Checks and signed artifacts

All **328 Play Debug unit tests** passed without failures, errors or skips.
Play Debug/Release lint reported **0 errors and 97 warnings each**. The JDK 17
Wrapper built the signed Play AAB and optimized Release APK from the clean
binary source.

The 30-file app-source inventory matches the most recent focused feature UI
source inventory. The latest copied-text batch passed **13 distinct emulator
cases**; the preceding phone refinement passed ten focused cases. Exact source
boundaries, initial harness failures and executed feature coverage are recorded
in [validation](VALIDATION.md), rather than treating these as a full UI suite.

- AAB: **74,213,435 bytes**, SHA-256
  `1ab91eccf12179910b959151a55cb5dd5541b09f745ccc2bd4f320698bc733a7`.
- Local signed QA APK: **84,583,166 bytes**, SHA-256
  `e1138e52c1405147a3a11d8086edbeda4f3ba326cc095578f866d3a9dd6dbb60`.
- Upload-certificate SHA-256:
  `a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`.

Bundletool validation, JAR/APK signatures, non-debuggable package/version,
16KB bundle packaging, APK zip alignment, native ELF alignment and license
asset equality passed. Device and permission declarations match the accepted
1.6.3 baseline. Debug IME/autofill/passkey providers and the legacy updater are
absent. Packaging alignment does not establish 16KB runtime execution.

## Signed runtime

Dedicated `Nagi_Auth_QA` / `emulator-5588`, API 36 and WebView 133.0.6943.137:

- The existing installed baseline matched the exact signed 1.6.3 QA APK hash.
  A **27 → 28 in-place update** retained the same UID without uninstalling or
  clearing app data. The installed candidate hash matches the verified APK.
- The selected fixture page, all five Command Bar category choices, bottom-search
  preference, Cookie and localStorage survived the update and cold restart.
  The fixture was seeded exactly once.
- The optimized Release APK retained the native popup opener, copied
  sessionStorage, postMessage delivery and child-window close/return behavior.

These are local signed-APK emulator checks. They do not prove Play-delivered or
physical-device behavior, completed provider authentication, or full connected-
suite coverage. The QA AVD was started read-only to preserve its original state.

## Production submission

The exact AAB was accepted, saved as a validated production draft, then submitted
for **100% rollout** with the six final approved notes. Official independent
readback on **2026-12-01 at 08:34:06 JST** reports code 28 **IN_REVIEW**, with
code 27 still **PUBLISHED**. **Public 1.7.0 availability is not confirmed.**

The accepted bundle digest, all six note blocks, 177 production countries,
store listings and every other track match the preflight snapshots. Commits
used `changesInReviewBehavior=ERROR_IF_IN_REVIEW`; no prior review was cancelled.
Read-only verification edits were deleted without committing changes.

The GitHub release is a source-only draft without APK/AAB assets. Browser access
to Console was unavailable, so managed-publishing controls were not inspected.
No automatic workflows, new official sideload channel, signing-key changes or
unrelated store/declaration changes were introduced. Compact raw evidence is in
ignored `artifacts/1.7.0-20261201/`.

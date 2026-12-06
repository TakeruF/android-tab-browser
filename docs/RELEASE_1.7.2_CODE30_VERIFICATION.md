# Nagi 1.7.2 / code 30 historical draft verification

Observed on **2026-12-06 15:48:11 JST**: production **1.7.2 / code 30 is DRAFT**.
The exact signed bundle was accepted, validated and saved with six-language
notes. Independent readback matched its digest, all notes, 177 production
countries, store listings and other tracks. **Review submission, rollout and
public availability are not confirmed.** Code 29 / 1.7.1 is PUBLISHED.

## Source and artifacts

- Binary source: `685dd8f9eb1fbab881b2354c91009a1e55adfbf2`; immutable tag `v1.7.2`.
- Source PR: [#23](https://github.com/TakeruF/android-tab-browser/pull/23).
- Built from a clean isolated worktree based on current `origin/main`; changes
  were split into phone/icons, links/downloads and current-page/search commits.
- AAB SHA-256: `a6ce5fdb7760cb4aaecebb393c6da4c8bd2c961f94fc5af2f2786a3fdcf72101`.
- Local signed QA APK SHA-256: `5ae7c5d7eb4bcaa57dcbc105b2cd5587035508affb62fc70e8a70811245be56d`.
- Package `com.takeruf.nagi`; version 1.7.2/code 30; minSdk 26, targetSdk 36;
  non-debuggable. Bundletool validation, AAB/APK signatures and zip alignment pass.
- Accepted code-29 baseline AAB matches its live Play digest. Upload certificate
  SHA-256 remains `a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`.
  Play's app-signing certificate differs; no signing keys were changed.
- Permissions/device declarations match 1.7.1. No debug IME/autofill/passkey
  providers, legacy APK updater or install permission are present. Bundled
  notices match source. Bundle config and native ELF/ZIP alignment pass the
  16KB packaging checks; 16KB runtime execution was not tested.

## Candidate checks

JDK 17 / SDK 36, included Gradle Wrapper, no parallel tasks:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel -PnagiSideBySide=true
./gradlew :app:bundlePlayRelease :app:assemblePlayRelease --no-parallel
```

All **353 JVM tests** pass, with no failures/errors/skips. Debug/Release lint
passes with **0 errors and 98/97 warnings**. Both QA APKs and signed Release
artifacts build successfully. Query repository, suggestion and exported v4 → v5
migration cases cover scope, caps, ordering, exact destinations, deletion and
existing workspace preservation.

On dedicated API-36 `emulator-5588`, WebView 133.0.6943.137, **25 distinct selected
UI cases passed** on the clean-source 1.7.2/code-30 `.preview` build. The first
batch ran 24 and passed 23: the existing home-search motion test observed screen
bottom 1592 versus panel bottom 1495. That unchanged test passed on focused
rerun, together with the Android web-search case missed by the first selector's
incorrect method name. The transient coordinate mismatch's root cause is not
established; the initial failure is retained. The earlier matching development
source also passed all 25 together. This is not a full connected-suite result.

Native phone top/light, bottom/dark, copied feedback, home recent searches and
wide Split/right-pane/dark screenshots were inspected. Selected tests cover
actual address-entry provenance, copy/share intents without source navigation,
hiding actions after edits/composition, private exclusion, search persistence,
repeat/edit/remove, native selection menus and Japanese/Chinese/Korean IME.
Earlier matching native-download/icon inputs passed 32 focused download cases
and 7 icon cases; the supplied live Box ZIP result and limits are recorded in
[validation](VALIDATION.md).

## Signed in-place update

The dedicated QA device had no normal package initially. The verified saved
signed 1.7.1/code-29 APK was installed as a synthetic baseline without clearing
any app data. One local fixture request seeded Cookie/localStorage. The actual
signed 1.7.2/code-30 APK then updated it with `adb install -r`.

UID, selected fixture tab, all five custom Command Bar choices, bottom-search
setting, Cookie and localStorage survived the update and cold restart. The
installed code-30 APK hash matches the verified signed artifact; the seed URL
was requested exactly once. This checks local signed APKs, not Play-delivered
installation or a physical device. Only this task's server/reverse/emulator
were stopped; original 1080×2400 size and existing 320dpi override were retained.

## Store state and remaining action

Live preflight found highest uploaded code **29** across bundles, APKs and every
track. Code 30 was accepted with the exact AAB digest above. The saved production
draft has the [code-30 draft notes](https://github.com/TakeruF/android-tab-browser/blob/v1.7.2/docs/play-store/release-notes-1.7.2.txt), each under
500 characters. Independent readback verified unchanged countries, listings and
other tracks, and official lifecycle **DRAFT**. GitHub has a source-only draft
with no binary assets. Console UI/managed-publishing controls were not inspected.

Automatic approval review rejected the attempted **review submission and 100%
production rollout** because explicit authorization for those actions was not
established. The command was not executed. The next action is explicit user
approval to submit this saved code-30 draft for review and request 100% rollout.
Do not describe the saved draft as submitted or publicly available.

Opaque/cookie-bearing one-use endpoints remain a download compatibility limit;
the physical ColorOS Xiaobu QR chooser and the older combined icon theme/Split/
recreation test remain unverified/incomplete. See [validation](VALIDATION.md).

Compact build, signature, runtime, failed/retry UI and Play readback evidence is
kept in ignored `artifacts/1.7.2-20261206/`. The original dirty development work
was preserved byte-for-byte across all 73 snapshotted paths.

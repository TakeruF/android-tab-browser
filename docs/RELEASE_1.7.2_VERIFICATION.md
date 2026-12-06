# Nagi 1.7.2 / code 31 verification

**1.7.2 / code 31 is IN_REVIEW**, independently observed on **2026-12-06 17:40:28 JST**.
The exact signed bundle was accepted, saved with the approved notes, validated
and submitted for **100% production rollout**. Public 1.7.2 availability is not yet confirmed.
The user explicitly requested publication with the five Japanese points below;
the earlier authorization block for code 30 no longer applies to this request.

## Source and artifact identity

- Binary source: `0072ba659f411c0e08b758e3e77dfa6e3b424208`; immutable tag `v1.7.2-code31`.
- Source PR: [#26](https://github.com/TakeruF/android-tab-browser/pull/26).
- Base: latest main including address-entry order and equal-height refinements.
  The original dirty development checkout remains unchanged.
- AAB SHA-256: `eb7a060a887fb78d3388b81ceb061f46d632393e673354feaff814a6ee659142` (74285053 bytes).
- Local signed QA APK SHA-256: `f8ca02d32bec3d548de90810679565bb6fb229a82d97cf6aa95cb8ed72832793` (84606146 bytes).
- Package `com.takeruf.nagi`, 1.7.2/code31, minSdk26/targetSdk36, non-debuggable.
- Bundletool validation, AAB/APK signatures, ZIP alignment and bundled notice
  identity pass. Permissions/device declarations match the published 1.7.1
  baseline. No debug IME/autofill/passkey providers, legacy installer or update
  transport is in the Release manifest.
- Accepted code-30 digest matches its saved signed bundle; the new accepted code31
  digest exactly matches this clean-source AAB. Upload certificate SHA-256 remains
  `a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`.
  Play-generated baseline APKs use a different app-signing role; no key was changed.
- Bundle config and native ELF/ZIP alignment pass the 16KB packaging checks.
  This does not establish 16KB runtime execution.

The existing `v1.7.2` remains on the earlier accepted code-30 draft source. It
was not moved. Code31 supersedes that production draft; the historical record
is retained in [code-30 verification](RELEASE_1.7.2_CODE30_VERIFICATION.md).

## Checks on the selected clean source

JDK17, Android SDK36, included Wrapper, no parallel Gradle tasks:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel -PnagiSideBySide=true
./gradlew :app:bundlePlayRelease :app:assemblePlayRelease --no-parallel
```

All **358 JVM tests** pass, with zero failures/errors/skips. Debug/Release lint
passes with **0 errors, 98/97 warnings**. QA/test and signed artifacts build.
Exported Room v4 → v5 migration coverage preserves existing workspace records;
there is no destructive migration and the database remains `orbit.db`.

Dedicated API36 `emulator-5588`, WebView133.0.6943.137: **28 selected standard-font
UI cases** pass together, plus **two additional geometry cases at font scale1.5**.
They cover current-page sharing/copying, address provenance, related visits before
recent searches, equal row sizes, private exclusion, repeat/edit/remove, layouts,
real native selection, Japanese/Chinese/Korean composition and Android web-search
delivery. The inspected development revisions and retained failures leading to
the final geometry are documented in [validation](VALIDATION.md). This final
code31 run has no failures or skips. It is not the full connected-device suite.

Native download/popup and manifest inputs are byte-identical to the earlier
code-30 source whose local one-use fixtures and supplied live Box ZIP were
verified; those earlier runtime results are not relabeled as fresh code31 live
provider checks. No production host exception was added for Box.

## Signed update and native UI

The existing signed code30 QA installation, UID and APK digest were verified
before updating. Its fixture page, Cookie and localStorage already existed from
the earlier run. No app was uninstalled, no data was cleared, and the fixture
seed URL was requested **zero times** in this run.

`adb install -r` updated the actual non-debuggable package from code30 to31.
The selected fixture page, UID, five custom Command Bar choices, bottom-search
setting, Cookie and localStorage survived update and cold restart. The installed
APK hash equals the signed QA artifact above. A native smoke check on that signed
APK then confirmed current-page Share/Copy with search suggestions disabled,
exercised Copy, hid actions after editing, and retained the source document.
No share target was selected or message sent.

This is a local signed code30 →31 check, not direct signed code29 →31, a
Play-delivered update or a physical-device test. The full Room migration chain
was tested separately. All QA display/font settings were restored; only the task's
server, reverse and emulator were stopped, with app data and old fixtures retained.

## Approved release notes and Play state

Japanese text is byte-for-byte equal to the user's five sentences:

- アドレスバーから現在のページを共有・リンクコピーできるようになりました。
- ホームやアドレスバーから最近の検索履歴を開けるようになりました。
- アドレスバーの候補表示と、スマートフォンのホーム画面・お気に入り・固定タブの操作を改善しました。
- 外部リンクの安定性と、他のアプリからリンクを開く際の互換性を改善しました。
- ダウンロード処理とファイル名の表示を改善しました。

All six locale blocks contain equivalent five-point content and are within
500 characters. The icon-flicker item is omitted from public notes as requested;
its implementation remains included in source. Exact saved and submitted blocks
match [the canonical file](play-store/release-notes-1.7.2.txt).

Live preflight found maximum code30 across bundles/APKs/all tracks. Code31 was
accepted, saved as production draft and independently reread. Submission uses
`changesInReviewBehavior=ERROR_IF_IN_REVIEW`; no other review was cancelled.
Independent final readback matches the accepted digest, canonical notes, all
177 countries, store listings and other tracks, with 100% requested and lifecycle
**IN_REVIEW**. Public 1.7.2 availability is not yet confirmed. Console UI and current managed-publishing controls
were not inspected. GitHub remains a source-only draft without binary assets.

## Limits and retained evidence

Opaque/cookie-bearing one-use download endpoints remain a compatibility limit.
The physical ColorOS Xiaobu QR chooser, full physical-device suite and old combined
system-theme/Split/recreation icon case remain unverified/incomplete. These are
separate from the passing focused cases. The earlier source checkout's 73
snapshotted dirty paths remain byte-identical.

Compact source, build, signatures, screenshots, signed update/smoke and official
Play readback records are in ignored `artifacts/1.7.2-publish-20261206/`.

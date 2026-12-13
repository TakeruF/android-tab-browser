# Nagi 1.7.3 / code 32 verification

Status on 2026-12-13: **IN_REVIEW**, independently observed through the official
production lifecycle at **11:08:37 JST** after submission for **100% rollout**.
The accepted artifact and six-language notes match the verified candidate.
**Public availability is not confirmed.** The current user explicitly requested
releasing 1.7.3, superseding the earlier planned-change publication hold.

## Source scope

The release integrates the current fixes plus planned 1.7.3 private-browsing
changes onto origin/main `5ee2d1d`. Published 1.7.2 suggestion ordering and row
geometry are retained. The original development checkout's 122 dirty paths are
preserved byte-for-byte; unrelated attachment cleanup and the local obsolete
1.7.2 notes draft were excluded. No automatic workflow triggers were added.

## Checks before signed build

JDK17 / SDK36, included Gradle Wrapper with no parallel tasks:

- 376 Play Debug JVM cases pass, zero failures/errors/skips.
- Play Debug app/test assembly and Debug/Release lint pass (0 errors, 97/96 warnings).
- 61 selected API36/WebView133 UI executions pass, plus four extra focused
  repetitions/visual checks: 65 successful final executions with no skips.
- Phone/light, wide/dark Split, editor keyboard reachability, four notification
  handler states, private storage/Favorite isolation, read-only favicon reuse,
  actual secure private Activity and rendered private preview contrast are covered.
- Initial wrong-width Home selection and IME transition timing were corrected
  in the harness; no production behavior was changed to satisfy those tests.
  The private component preview now supplies NagiApp's Surface/content color.
  See [detailed validation](VALIDATION.md#nagi-173-release-candidate-integration-2026-12-13-local).

The normal database remains `orbit.db`, schema v5, unchanged from 1.7.2. Private
Favorite copies stay in the session's in-memory Room database. No destructive
migration or fallback to the normal WebView profile is introduced.

## Play preflight and notes

Official live preflight on 2026-12-13 found 1.7.2/code31 PUBLISHED and maximum
uploaded code31 across bundles, APKs and every track. Production supports 177
countries/regions. The accepted baseline AAB digest matches the saved signed
code31 bundle. The upload certificate remains
`a36f6aa66c975c3fc2d2b2d4c424dbb911cbef08b4e16532eba82acd6d7468cc`;
Play-generated APKs use the separate app-signing role. No signing key changed.

All six [canonical release-note blocks](play-store/release-notes-1.7.3.txt)
contain the same seven points and are within 500 characters per locale.
Upload, saved draft and review submission were each independently verified.
Both commits used `changesInReviewBehavior=ERROR_IF_IN_REVIEW`; no other review
was cancelled. Public availability remains a separate unconfirmed stage.

## Signed source and artifacts

- Clean binary source: `0df289412deaecfd8fadb87cd44faa4e4d03c07f`.
- Immutable source tag: [`v1.7.3`](https://github.com/TakeruF/android-tab-browser/tree/v1.7.3).
  Later documentation-only commits record submission and do not move this tag.
- Integration PR: [#27](https://github.com/TakeruF/android-tab-browser/pull/27).
- `:app:bundlePlayRelease :app:assemblePlayRelease --no-parallel` passed
  from that clean source with JDK17 / SDK36 and the existing external upload key.
- AAB: 74,333,290 bytes, SHA-256
  `e4f8d0a06c40edbdf79abd1c5a3c9b04495b6c78b38c310d699e1a1754444319`.
- Local signed QA APK: 84,638,814 bytes, SHA-256
  `06e1a067756247b9394d49667726f6ea8538bfd472213ed67b86304ad0a3ed94`.
  This APK is not a public release asset.
- Package `com.takeruf.nagi`, version 1.7.3/code32, min26/target36, non-debuggable.
  Bundletool validation, JAR/APK signatures, 16KB ZIP/64-bit ELF alignment and
  third-party notice bytes passed. Device declarations and permissions match
  the published baseline. No release debug authentication providers or legacy
  APK installer/update transport are present.
- Play app-signing certificate SHA-256:
  `4e8950a7922886ba495048edfdc46f009134f1f4c8e65264ec8613ca51e99e49`.
  It is distinct from the upload certificate above; neither role changed.

## Signed update and behavior checks

A fresh dedicated API36 arm64 emulator (`Nagi_173_Release_QA`, WebView133)
installed the saved signed 1.7.2/code31 baseline, then updated to the exact
signed code32 APK using `adb install -r`, without uninstalling or clearing data.
The application UID stayed unchanged and a pull of the installed APK matched
the candidate digest. The selected tab, five Command Bar preferences, bottom
search preference, Cookie and localStorage survived the update and a cold
restart, with zero reseeding requests.

Native UI automation against this signed Release verified the Copy action
immediately left of Share, hidden actions while editing, alert acknowledgement,
prompt default and entered value, and confirm cancellation. The unsaved-page
fixture issued no destination request while the shared leave confirmation was
pending. Stay retained the source document, entered draft, Cookie and storage;
Leave then navigated and issued exactly one destination request.

These are local fixture/emulator results, not physical-device or live-Luma
claims. The temporary fixture server, reverse port and dedicated emulator were
stopped after verification; AVD data and evidence were preserved.

## Google Play readback

The API accepted code32 with exactly the AAB SHA-256 above. A saved production
DRAFT was independently reread before submission. The final edit validated and
committed a completed production track with no userFraction (100% requested).
Independent post-commit reads matched the accepted bundle, all seven points in
all six canonical note blocks, all 177 countries/regions, every store listing
and all other tracks. The official release lifecycle reported code32
`IN_REVIEW` at 11:08:37 JST; code31 remained `PUBLISHED` at that observation.
Track status `completed` records the requested rollout, not completed review.
Current managed-publishing controls were not inspected. The GitHub release
remains a source-only draft with zero binary assets while Play review is pending.

## Limits and evidence

Physical devices/live Luma, completed third-party authentication and 16KB-page
runtime remain separate checks. Android/provider-owned permission, picker,
share and viewer UI remains native. Google Play is the official channel; no
public sideload APK/updater manifest is created.

Compact evidence is retained in ignored `artifacts/1.7.3-20261213/`.

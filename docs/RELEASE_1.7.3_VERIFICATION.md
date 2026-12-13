# Nagi 1.7.3 / code 32 verification

Status on 2026-12-13: source/runtime candidate checks complete; signed build,
update verification and Google Play upload/submission are pending. This record
is not a claim of store availability. The current user explicitly requested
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
Upload, saved draft, review submission and public availability must each be
verified separately. Publication must not cancel another review; commit uses
`changesInReviewBehavior=ERROR_IF_IN_REVIEW`.

## Limits and evidence

Physical devices/live Luma, completed third-party authentication and 16KB-page
runtime remain separate checks. Android/provider-owned permission, picker,
share and viewer UI remains native. Google Play is the official channel; no
public sideload APK/updater manifest is created.

Compact evidence is retained in ignored `artifacts/1.7.3-20261213/`.

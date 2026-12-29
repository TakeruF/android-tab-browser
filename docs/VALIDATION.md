# Validation

## Multiple browser windows

Local QA on 2026-12-29 passed all 407 Play debug unit tests and both Play lint tasks (92 warnings each). The API 30 and 36 emulators passed `MultiWindowUiTest` and the four `BrowserIntentResolutionTest` cases. API 36 also passed `PrivateBrowsingLifetimeTest` and `SplitNewTabUiTest.keyboardNewTabPreservesPairThroughRecreation`. The phone layout opened stacked windows and the wide dark layout showed Personal and Work side by side. After background process termination on API 36, reopening the pair from Recents restored three tabs on the left and one on the right. No physical-device check was performed.

### Regression checks

- Run `WindowWorkspaceTest`, `SearchHistoryMigrationTest` and `KeyboardShortcutsTest` for isolation, shared Space changes, saved Split pairs, migration from v4 and v5, and shortcut mapping.
- Run `MultiWindowUiTest` on dedicated Android 11 and Android 12+ targets. It opens two local fixture pages, checks both task IDs and independent selections, recreates the second Activity and removes its task. It checks separate private profile names when supported. Run `PrivateBrowsingLifetimeTest` on an isolated-profile provider for the actual private screen and task removal.
- In a normal window, choose **New window** from the page menu. Check both tasks in Recents. Where adjacent placement is available, choose a different Space in each and create a tab on one side. Check the other side retains its selection and tab count. Repeat at compact and wide widths. Check that private browsing has no New window action.

## External app messages and favicon changes (2026-12-18, local)

On the API 36 QA emulator with WebView 133.0.6943.137, a diagnostic Nagi
engine followed four taps to the public realme launch page. At phone width
the page loaded and requested `store://` without a web fallback. The fixed
engine marked that request as silent. The probe recorded app handoffs
without launching another app. `ExternalAppLinksTest` separately checks
the toast and fallback behavior with an unavailable Android handler.

On the live ChatGPT page in dark mode, the probe alternated focus and
WebView height after loading. At wide width it saw 12 changes to the
published dark icon path during resizing before the fix and zero after.
The fixed phone run also saw zero during resizing. Initial loading can
still change the icon. These are sampled cache observations on public
pages, separate from the rendered Favorite checks in `FaviconThemeUiTest`.
Local logs are under ignored `artifacts/tap-icons-20261218/`.

## Single-request authenticated attachments (2026-12-17, local)

The API 36 emulator with WebView 133.0.6943.137 served a cookie-protected
attachment whose second GET returned login HTML. The recognized attachment
path saved exactly the bytes from the first response with one attachment
GET, including a course-page redirect, popup and iframe. A separate opaque
link still reached the late callback and rejected the HTML on replay.
The fixture used ZIP bytes with a .docx filename and checked byte equality.
It did not exercise Word, live Moodle, a physical device or a chosen SAF tree.

- During development, the popup test exposed missing request headers on
  WebView navigation. After the null-safe fix, 19 focused phone tests passed
  on Play Debug, including all 15 HttpDownloadUiTest cases.
- After hardening response closure, the side-by-side 1.7.5-beta/code 34
  build passed six focused phone/light and eight wide/dark checks including
  Split acceptance and cancellation. The installed and local APK hashes
  matched. Evidence is under ignored `artifacts/auth-download-20261217/`.
- The focused 51 JVM tests passed on both builds, including redirect
  cookie isolation, cookie rotation, loop handling and HTML rejection.
  Side-by-side Debug and Play Release lint reported 0 errors and 94/93
  warnings respectively. No Play upload or release was performed.

## HTML returned for a document download (2026-12-17, initial guard)

On the dedicated API 36 phone emulator with WebView 133.0.6943.137, the
cookie-protected fixture returned attachment headers to WebView and HTTP 200
HTML on the second request. The original build reported “Saved to Downloads”.
After the change, all 11 `HttpDownloadUiTest` cases passed, including the
failure notice with no public document or remaining DownloadManager row,
and a control that compared the exact bytes of a ZIP fixture named .docx.
Play Debug app and instrumentation builds passed. The focused download and
localization JVM tests passed (40), and Play Debug lint reported 0 errors
and 93 warnings. The fixture does not establish why a live site returned
HTML. No physical device, live Moodle login or chosen-folder UI was tested.

## Nagi 1.7.3 release candidate integration (2026-12-13, local)

The candidate integrates the current development fixes and planned 1.7.3
private-browsing work from `fix/commandbar-link-actions-173` onto origin/main
`5ee2d1d`. Published address-context suggestion order and equal-height geometry
are retained; Copy uses a chain-link icon immediately before Share. The source
checkout's 122 original dirty paths remain byte-identical. Unrelated attachment
cleanup and the obsolete local 1.7.2 draft notes were not replayed.

JDK17 / SDK36, included Wrapper, `-PnagiSideBySide=true`, no parallel Gradle:

- Full Play Debug JVM suite: **376 passed**, zero failures/errors/skips.
- Play Debug app/test assembly and final Debug/Release lint pass, with 0 errors
  and 97/96 warnings. The previously failing ordinary-HTTP host test now checks
  the current completion-notification contract: wait for permission, still
  enqueue after denial, and do not request again when already granted.
- Fresh dedicated API36 `Nagi_173_Release_QA` / `emulator-5588`, WebView
  133.0.6943.137: **61 final selected UI executions pass**, no failures/skips.
  Groups are settings/editors 13, link drops 9, dark wide Split website dialogs
  and leave paths 11, private isolation/cache/UI plus images 14, light phone
  website/leave paths 12, actual secure private Activity 1, and completion
  notification viewer/default/no-viewer states 1 (four handler states).
- Two extra focused prompt repetitions and two final visual cases pass
  (**65 successful final executions** in total). The final visual cases cover
  wide dark Split prompt/IME layout and localized phone/wide private previews,
  including rendered Favorite-label contrast in both normal theme choices.
- The private preview fixture now supplies the same Surface/content color as
  NagiApp. Its earlier Box-only preview did not inherit the application's
  foreground color. This changes the preview harness, not production colors;
  real private windows retain FLAG_SECURE throughout the actual Activity check.

Early selection included the compact-only Home control at a wide viewport;
wide coverage now excludes that control and phone coverage still exercises it.
A prompt repetition initially timed out when the harness touched the underlying
WebView during native dialog/IME dismissal. It now waits for the old dialog to
close, lets native layout settle, and checks the next prompt's default before
cancelling. Both failures and the final runs are retained separately.

Phone/editor, private-preview and wide dark Split prompt screenshots were
visually inspected. Private cache checks verify no fetch/index publication or
normal file mutation; cookie/storage and independent Favorite changes are
checked separately. No physical device, live Luma site, completed credential
provider login or 16KB-page runtime is established by these checks. Signed
artifact/update and Play submission evidence is recorded separately in
[1.7.3 verification](RELEASE_1.7.3_VERIFICATION.md).

Compact logs and screenshots: ignored `artifacts/1.7.3-20261213/`, especially
`integrated-checks-summary.json`, `ui-results.json`, `ui-prompt-focused-*.log`
and `ui-visual-final.log`.

## Shared app and website dialogs (2026-12-12, local)

WebView `alert`/`confirm`/`prompt` now use `NagiDialog` and the shared
`BrowserNoticeCard`. The remaining 12 Play app settings/editor dialog sites
(plus the disabled historical APK-updater site) use the same layout. The
scrollable body keeps outlined Cancel / filled primary actions reachable above
the keyboard. No application `AlertDialog` calls remain. Android/provider-owned
permissions, file/photo/folder pickers and share surfaces retain their own UI.

JDK 17 / SDK 36, current dirty workspace with `-PnagiSideBySide=true`:

- Play Debug app/test APK assembly passed. Debug and Release lint completed
  with 0 errors, 97 Debug warnings and 96 Release warnings.
- Whole Play Debug JVM run: 367 cases, 366 passed, 1 failed, 0 skipped. Both
  new `ScriptDialogHostTest` cases passed: request/default preservation,
  queued/single-use replies, empty input versus cancellation, withdrawal,
  disposal and stale callbacks.
- The remaining JVM failure is the unchanged
  `BrowserActionsHostTest.ordinaryHttpDownloadsKeepDownloadManagerNotificationsWithoutAnAppPrompt`.
  It expects immediate acceptance with notification permission denied; the
  existing dirty download implementation requests permission and waits.
  This task does not change that behavior/test.
- All 31 final selected instrumentation executions passed, with no failures
  or skips: 13 settings/editor cases (Favorites, new-tab backgrounds, download
  location, phone shortcut management, Space/color preview/cancel, Lucide,
  Spaces confirmation and site-data clearing), six website-dialog cases at
  tablet 2560x1600/dark Split, and 12 phone 822x1640/light cases covering the
  six website-dialog and six existing page-leave paths. Final logs are
  `nagi-dialog-settings-verified.log`, `nagi-dialog-web-tablet-verified.log`
  and `nagi-dialog-web-phone-verified.log` under ignored `artifacts/`.

The dedicated API-36 `Nagi_Sidebar_QA_20261208` / `emulator-5588` uses WebView
133.0.6943.137. Real local-fixture WebViews check that scripts wait for a reply,
confirmation does not request the destination before OK, prompt defaults and
Unicode/spaces survive exactly, accepted empty input differs from null,
sequential dialogs have fresh input, tab closure withdraws the prompt and the
Split peer/source draft survive. Keyboard submission uses the Compose IME Done
action; physical CJK IME composition is not established by that test.

Initial harness failures were corrected: compare EditableText separately from
its field label, inspect the JS prompt result instead of whitespace-normalized
HTML titles, await the ready browser before sending a settings shortcut after
resize/theme changes, await persisted background-mode changes, and check the
custom-color tile's current accessible description rather than its former text
label. Wide-only checks must start at a wide viewport. The early shortcut race
occurred before NavHost setup; the harness now waits for browser content and
idle, without changing production startup behavior.

Compact logs and screenshots are retained under ignored `artifacts/script-dialog-*`
and `artifacts/nagi-dialog-*`. Phone keyboard/dark Favorite and tablet/light
background-editor screenshots were visually inspected, along with website
dialogs at phone/light and tablet/dark Split widths. No physical-device/live
provider test, release build, version bump, commit, push or Play upload was run.
The dedicated QA emulator's size override was restored to 822x1640 before shutdown.

## Unsaved-page leave confirmation (2026-12-12, local)

WebView beforeunload confirmation now uses Nagi's common notice card, the source
page origin and five new strings in all six locales. Stay, Back and outside
dismissal cancel native navigation. Explicit URL/Home presentation and Room
metadata wait for native page-start; predictive/trackpad previews reset during
the pending choice. Replies are single-use and are withdrawn/cancelled when the
engine/host is disposed. Host disposal is idempotent.

JDK 17 / SDK 36, current dirty workspace with `-PnagiSideBySide=true`:

- Play Debug app/test APK assembly and Debug/Release lint passed. Lint reported
  0 errors, 97 Debug warnings and 96 Release warnings.
- Final whole Play Debug JVM run: 365 cases, 364 passed, 1 failed, 0 skipped.
  Both new `PageLeaveHostTest` cases passed (queued/single-use decisions,
  withdrawal, disposal and stale responses).
- The remaining failure is the existing
  `BrowserActionsHostTest.ordinaryHttpDownloadsKeepDownloadManagerNotificationsWithoutAnAppPrompt`:
  it expects immediate acceptance with notification permission denied, while the
  existing working-tree download path requests that permission and waits for its
  result. That download behavior/test was not changed by this task.
- Dedicated API-36 `Nagi_Sidebar_QA_20261208` / `emulator-5588`, WebView
  133.0.6943.137: all 26 final selected instrumentation executions passed, with
  no failures/skips. Phone 822x1640/light ran six leave paths: site link, address
  entry, Home, predictive Back, trackpad Back and reload. Tablet 2560x1600/dark
  Split ran five leave paths plus 15 existing reload, history-preview,
  predictive/trackpad and link-drop regressions.
- Checks cover the visible source/Room URL while waiting, no destination GET
  before confirmation, retained live Japanese draft/token on Stay, correct
  source-origin display, unchanged Split peer, and navigation/reload only after
  Leave. Phone/light and tablet/dark Split screenshots were visually inspected.

Early test assertions incorrectly treated native getUrl/history values as
committed documents; those getters can expose the pending target. Final checks
use Room, source visibility/translation, request counts and the actual DOM after
Stay. Initial repeated-dispose testing exposed a host cleanup crash; the guard
above fixes it. Compact evidence is under ignored `artifacts/page-leave-*`.
No physical-device or live Luma test, release build, version bump, commit, push
or Play upload was performed. The QA size override was restored to 822x1640.

## Link drop destinations (2026-12-11, local)

Dragged HTTP(S) links now fill the receiving address editor or new-tab search
editor, with a caret at the end and no navigation before explicit confirmation.
The + controls (phone top/bottom layouts, tab sheet, expanded/collapsed sidebar)
and the space below the sidebar tab list open a new tab. A drop on an already
blank page's background opens the receiving tab. Image long-press menus remain.
Settings descriptions and user guidance were updated together in six locales.

JDK 17 / SDK 36, side-by-side Play Debug: both APK assemblies, the two focused
`WebUrlDropTest` JVM cases and `lintPlayDebug` passed (0 errors / 97 warnings).
Dedicated API-36 `Nagi_Sidebar_QA_20261208` / `emulator-5588`, WebView
133.0.6943.137: all 18 final instrumentation executions passed with no failures
or skips. Results are recorded in ignored
`artifacts/link-drop-final-*-checked.log` plus `link-drop-final-collapsed.log`.
Phone 822x1640 exercises top/bottom bars; tablet 2560x1600 exercises Split,
light/dark themes, sidebar targets and the collapsed + control. Checks use real
WebView touch drags, verify zero destination GETs before editor confirmation,
append a URL fragment at the caret before Enter, preserve the source's live
Japanese draft and Split pair, insert the URL into a website input, and verify
cancellation. Existing tab reorder/pin/unpin and image-save menu cases also ran.
Phone and wide Split editor screenshots were visually inspected.

An initial test compile lacked the experimental key-input opt-in; it was fixed.
The first cancellation test used Back instead of cancelling the actual drag;
it now injects ACTION_CANCEL. Initial Split tests incorrectly converted CSS
positions using layout viewport width after resize, long-pressing outside the
link and receiving a native text-only payload. Native WebView scale fixes the
input coordinates. Temporary diagnostic logging was removed before the final
build. Full JVM/instrumentation suites, Release lint, physical devices and
third-party app drop destinations were not checked. No version bump, commit,
push, release or Play upload was performed. QA screen size was restored.


## Image long-press actions (2026-12-11, local)

HTTP(S) images and linked images retain Nagi's image action menu even with
native page dragging enabled. Ordinary links retain the existing drag setting.
The setting label/description now reflects link dragging in all six locales.

JDK 17 / SDK 36: Play Debug and instrumentation APK assembly passed with
`-PnagiSideBySide=true`; `lintPlayDebug` passed with 0 errors / 97 warnings.
On dedicated API-36 `Nagi_Sidebar_QA_20261208` / `emulator-5588`, WebView
133.0.6943.137, the final six selected cases passed in the 822x1640 phone
configuration: three image/linked-image engine cases, the existing link/image
action case, and two actual menu-to-save-confirmation UI cases. The same two UI
cases also passed at 2560x1600 with dark theme and Split enabled. Screenshots
were visually inspected; save cancellation preserves the live Japanese draft,
active tab and saved Split pair. Engine checks cover image URL copy, new-tab
handoff and the cookie-bearing download request, not completed file storage.

Initial engine-test runs timed out before the menu appeared (two new cases,
then one existing link case). Waiting for WebView visual readiness before
input fixed the test harness; the final six-case run has no failures or skips.
Logs/screenshots are under ignored `artifacts/image-long-press*` and
`artifacts/image-menu-*`. The QA screen override was restored to 822x1640.
No JVM/full instrumentation suite, Release lint, physical-device or live-site
check was run for this change. No release/upload or version bump was performed.

## Completed download notification taps (2026-12-09, local)

HTTP downloads now retain DownloadManager progress and use Nagi's completion
notice. Generated downloads pass the saved URI through the host/progress contract.
All successful notices open through the same private Activity and read-only content
URI grant. Legacy API 26–28 generated files use a Downloads-scoped FileProvider.

- Focused Play Debug unit tests: **29 passed**, covering download contracts,
  notifications, folders, localization and `OpenDownloadActivityTest` (API 26/35
  for notification/opening tests). Coverage includes distinct targets for equal
  filenames, MIME fallback, readable FileProvider output and missing/denied viewers.
- Play Debug and Release lint: **0 errors, 96 warnings each**. Play Debug and
  instrumentation APK assembly passed. The full unit/instrumentation suites did
  not run.
- Dedicated `Nagi_Notification_QA_20261209`, `emulator-5586`, API 36, 1080×2400
  pixels at 420dpi (411×914dp): `DownloadNotificationTapTest` passed its final
  four-state test. Real notification taps showed the cannot-open Toast with no
  viewer, opened a sole viewer directly, displayed both candidates without a
  default, and opened the chosen default directly with both viewers still enabled.
  Both successful opening paths read the original fixture bytes in the test APK.
- Separately, both selected `DownloadUiTest` cases passed: ordinary HTTP progress,
  saved bytes and Nagi completion notice; and page-generated progress/completion
  with the source draft retained. HTTP used ordinary DownloadManager scheduling,
  without forced jobs or provider/network configuration changes.

Earlier instrumentation attempts failed on test-viewer setup and SystemUI text
queries/notification expansion timing. Test-only Java viewer controls and explicit
animation/tap-consumption waits resolved these; the final four-state run passed.
The viewer/control activities exist only in the instrumentation APK.

Local/installed development APK SHA-256 both equal
`373c74f5d8eb721153e67b139a67cbdc6c52289d1515f5c5b4b23bb4a3a2b9ab`.
Logs, screenshots and APK identity evidence are under ignored
`artifacts/notification-tap-20261209/`. These checks cover the local working tree
with existing pending changes. No physical-device, API 26–28 runtime, real SAF
provider tap, wide-window/Split/theme matrix, signed-release or Play publication
check ran. Existing pre-change notifications retain their original tap action.

## One-way private Favorites and cached icons (2026-12-08, planned for 1.7.3)

New private sessions copy the normal Favorites into their own in-memory Room
database, preserving IDs, order, labels, URLs and icon references. Empty lists
remain empty. Session edits/additions/removals stay local; a later new session
reads fresh normal defaults. Phone private home now shows these copies below
search. Normal browsing/search history, tabs, ordinary Bookmarks and login
storage are not imported.

Private Favicon rendering uses managed saved PNG/index data through a lookup
that neither publishes missing origins nor writes/touches/prunes the normal
cache or fetches remote paths. It prefers the matching theme and can reuse a
light-only image with a contrast backing on the private dark surface. Normal
cache updates may refresh the view; private page icon discoveries still cannot
write to that cache. Normal-mode theme selection and recovery are unchanged.

JDK 17 passed 36 focused JVM tests (FaviconDiskCacheTest 7,
WorkspaceRepositoryTest 29), Debug/test APK assembly and Play Debug lint
(0 errors, 98 warnings), with `-PnagiSideBySide=true --no-parallel`.
`git diff --check` passed. On dedicated API-36 `Nagi_Sidebar_QA_20261208` /
`emulator-5588`, all 12 selected instrumentation cases passed together:

- Seven FaviconThemeCacheTest cases, including read-only reuse, exact rendered
  image colors, opposite-theme reuse, normal-cache updates, no private-origin
  publication, identical normal cache bytes/mtime and zero fixture requests.
  Existing refresh/first-frame/theme/cache concurrency regressions also passed.
- Three PrivacyReaderEngineTest cases: real AppContainer default copying with
  private edits/removal/addition leaving normal bookmarks unchanged, new-session
  refresh, private history/favicon exclusion and actual WebView cookie/storage
  isolation and cleanup without clearing normal data.
- The actual wrapped private Command Bar kept an uncached origin unrequested
  and unpublished. The phone start-page preview passed Favorite activation,
  responsive/large-text/six-language scrolling and readable-title checks.

An additional real PrivateActivity phone case passed at 411dp: secure flag,
toolbar position, focused empty search, dismissal and return to normal mode.
QA size was restored. These are selected fixture/emulator results, not full
JVM/instrumentation suites, physical-device, arbitrary-live-site or Play proof.
Release lint and the full task-removal suite were not rerun. No version bump,
tag, upload, review submission or publication was performed. Logs remain in
ignored `artifacts/` in the isolated development worktree.

## Sidebar icon alignment and private header follow-up (2026-12-08)

All collapsed-rail controls and tab tiles now share its horizontal center in
standard and compact density. The full-width private-mode bar is removed;
the sidebar's Nagi label becomes a hat-and-glasses menu button, also available
in the private rail and phone tab sheet. Close private browsing is available
from that identity menu and the page menu. The phone's existing menu button
uses the private symbol without adding another toolbar row. Secure-window,
profile ownership and task lifetime code were not changed.

JDK 17 Debug/test APK assembly and Play Debug lint passed with
`-PnagiSideBySide=true --no-parallel` (0 errors, 98 warnings), as did
`git diff --check`. A dedicated temporary API-36 `Nagi_Sidebar_QA_20261208`
AVD was created because the previous QA AVD/worktree were no longer present;
existing account-bearing AVDs and the original dirty checkout were preserved.
Final selected QA results on `emulator-5588`:

- Both existing collapsed-sidebar touch/compact and mouse/standard Split drag
  cases passed, preserving insertion/Split destinations, saved pairs and live
  page drafts. The new alignment case passed all four light/dark and standard/
  compact combinations, comparing the real center coordinates of expand,
  search, new-tab, all three tab tiles, Space, History and Settings to the rail
  center with one-pixel tolerance. The four screenshots were inspected.
- The real private Activity case passed at tablet width and again at 411dp:
  no separate private bar or Nagi label, exactly the normal toolbar position,
  a focused empty search editor, secure-window flag, and return to the normal
  browser. The wide run closed through the identity menu; phone used the page
  menu. This proves those selected flows, not the full task-lifetime suite.
- The updated empty start-page preview case passed its responsive, localized
  large-text and rendered-title checks after removing the obsolete bar.

The initial five-case batch passed three and failed two new harness checks:
semantics lookup nested inside runOnIdle, and an inactive seed tab chosen for
private geometry. Lookup is now outside Main while bounds are read together
on Main; private geometry uses the selected Space's active tab. Both corrected
checks passed together, followed by the phone pass. No product assertion was
relaxed. Logs/screenshots remain in ignored `artifacts/` in the isolated worktree.

The delivered side-by-side Nagi Test APK retains 1.7.2/code 31 and includes the
planned 1.7.3 changes. Its installed/file SHA-256 was compared before handoff.
Full JVM/connected suites, Release lint, physical devices and the full private
task-removal test were not rerun. No release/tag/upload/publication was performed.

## Private-browsing visual redesign (2026-12-07, planned for 1.7.3)

Private browsing now has a fixed charcoal frame/sidebar, a hat-and-glasses
session marker, and a dedicated scrollable start page with search and privacy
explanations. Groups use two columns at pane widths of at least 600dp and stack
below that. Normal theme, Space colors, saved backgrounds, private profile/data
ownership and task lifetime are unchanged in storage. Only private background
customization is hidden; the normal editor remains available.

JDK 17 Debug/test APK assembly and Play Debug lint passed with
`-PnagiSideBySide=true --no-parallel` (0 lint errors, 98 warnings).
Nine added strings were checked in all six locales. `git diff --check` passed.
On dedicated API-36 `emulator-5588`, final selected results are:

- `PrivateStartPageUiTest`: passed 1000dp/light-setting, 360dp/dark-setting and
  480dp narrow-pane previews, stacked/two-column geometry, readable rendered
  title pixels, search/close callbacks and scrolling with all six locales at
  1.5 font scale. Japanese wide/phone, Chinese narrow-pane and large-text
  screenshots were visually inspected. These are empty composable previews,
  not screenshots of a live private session or actual Split panes.
- `PrivacyReaderUiTest#privateModeOpensWithSecureWindowAndClosesBackToNormal`:
  passed on the real wide private Activity, including the new start page,
  focused empty search editor, dismissal, secure-window flag and return to the
  normal browser without that flag. No secure-window protection was disabled
  for the previews. The QA size override was restored afterward.

The initial preview caught headings inheriting a black content color; they now
use the private on-surface color, with a rendered-pixel assertion. An initial
lint failure in the preview test was corrected to use LocalConfiguration.
The first combined final run passed the preview and failed a new empty-editor
assertion because text semantics included its placeholder. Checking EditableText
instead corrected that harness assertion; the actual private case then passed.
Failed attempts and final logs/screenshots remain under ignored `artifacts/` in
the dedicated development worktree.

Full JVM/instrumentation suites, Release lint, full private task-removal/profile
regressions, physical devices and store builds were not rerun for this visual
change. Version metadata remains 1.7.2/code 31. No tag, release draft, upload,
review submission or publication was performed.

## Command Bar link icon and action order (2026-12-06, planned for 1.7.3)

The initial current-page suggestion uses a chain-link Copy icon, followed by
Share at the far right. The temporary copied check mark, accessible labels,
native callbacks and existing row sizing remain intact.

From the selected latest-main source, JDK 17 Debug/test APK assembly and
Play Debug lint passed with `-PnagiSideBySide=true --no-parallel`; lint reports
0 errors and 98 warnings. `git diff --check` passed. On dedicated API-36
`emulator-5588`, all three selected `CommandBarPageActionsUiTest` cases passed:
`phoneAddressActionsCopyShareAndPreserveLivePage`,
`bottomAddressUsesSameActionsOnDarkPhone`, and
`splitRightAddressCopiesThatPaneInWideDarkWindow`. Phone light/dark and wide
Split dark screenshots were inspected. The fixtures check the clipboard URL,
intercepted chooser payload and retained source WebView/draft. External chooser
interaction, physical devices, full JVM/instrumentation suites and Release lint
were not run for this display-only change. Logs and screenshots are in ignored
`artifacts/` in the dedicated development worktree.

This is planned 1.7.3 content, not a released artifact. Version metadata stays
at 1.7.2/code 31; no tag, release draft, Play upload or publication was performed.

## Equal suggestion-row heights (2026-12-06, local development)

The user's screenshot identified uneven current-URL, visit and recent-search
rows. Their buttons previously made some rows 60dp while two-line visits used
48dp. All suggestion rows now share a minimum that includes the unchanged
button size and vertical padding: 48dp compact, 60dp phone and 64dp wide at the
default font size. Actual single-line title/subtitle layouts are measured with
a cached TextMeasurer and bounded width; their maximum content height raises
that common minimum when larger fonts require it. Rows can grow instead of
clipping vertically; no font-size/provider preference is changed in the app.

The first implementation converted typography line heights directly. Its
standard-font 15-case run passed, but both 1.5-font-scale checks found the visit
rows taller (phone: expected 122px, actual 135px). Actual text measurement fixed
that enlarged-font discrepancy. The final APK passed **15 selected standard-font
UI cases** (page actions/history and dropdown layout) and **2 additional runs at
1.5 font scale**, phone/light and Split-right/dark. Existing cases now compare
actual heights and widths of the URL, two visits and search term together on
Main, with a one-pixel rounding tolerance; no expected-size formula is copied
into the assertions. Enlarged-font screenshots were inspected. The temporary
QA font scale was restored to its original value.

Debug/test APK assembly and Debug lint passed (**0 errors, 98 warnings**).
This layout-only change did not rerun JVM tests, Release lint, the full connected
suite or physical-device checks. The development APK is Nagi Test,
`com.takeruf.nagi.preview`, 1.7.2/code 30; delivered and installed APK hashes
match. Initial/final runs and screenshots are retained under ignored
`artifacts/commandbar-row-heights-20261206/`. Existing dirty work, release tags,
accepted Play artifacts and the saved production draft are preserved.

## Address-entry suggestion order (2026-12-06, post-draft development)

The supplied `Record_2026-12-06-16-10-33` recording shows a recent search term
above the ChatGPT visits and no current-page actions. Inspection found that the
current-URL row depended on Search and URLs visibility, while search terms were
added before ordinary history. No settings value was extracted from the video.

Untouched address entry now lists the current URL with Share/Copy first, up to
four newest distinct same-origin visits from the current Space next, then up to
ten recent search terms. Other paths on the same origin qualify; scheme/host/
effective-port boundaries, lookalikes and stale other-Space rows are excluded.
Search and URLs can be off while the page actions remain available. The History
switch hides both history groups; private entry hides both, even with a supplied
normal-history snapshot. Typing/composition still hides page actions and returns
to ordinary filtering. Home search retains its existing shortcuts and history.

The final source passed all **358 JVM tests**, no failures/errors/skips; Debug
lint passed with **0 errors, 98 warnings**. QA/test APK assembly passed. On the
dedicated API-36 `emulator-5588`, WebView 133.0.6943.137, all **28 selected UI
cases passed together**: current-page actions/history (10), private exclusion
(2), native input (1), dropdown layouts/live-state retention (5), native selection
menus (6), Japanese/Chinese/Korean IME (3), Android web-search delivery (1).
Phone/light and tablet Split-right/dark screenshots were inspected. The Split
case uses two local server origins and proves the tapped pane owns the related
history and copied URL; the source page's live token and draft survive.

The first 28-case batch passed 27 and failed the existing home-search motion
geometry assertion (screen bottom 1592, panel bottom 1354). It fetched each
rectangle separately while native IME animation could advance. The test now
reads the compared bounds together on Main, retaining all strict assertions;
the complete final batch passed. The final source also adds a no-selected-Space
check to avoid exposing unowned legacy visits. Both attempts are retained.

The delivered comparison APK is **Nagi Test**, `com.takeruf.nagi.preview`,
1.7.2/code 30. Its SHA-256 matches the APK pulled from the tested installation:
`e81eaef46e258b5cf2a595eba81febfb018a8a61fb7ab36e87ba691081ce3a3a`.
Evidence and screenshots are under ignored
`artifacts/address-entry-history-order-20261206/`. This is a local development
revision after the saved Play code-30 draft; that accepted AAB and immutable
`v1.7.2` tag were not replaced. No release/upload/submission was performed for
this change. Physical-device and full connected-suite checks were not run.

## Current-page actions and recent searches (2026-12-06)

The supplied Chrome search recording was inspected. The Command Bar now shows
recent search terms below Favorites from home and untouched existing-page
address entry. Current-page Share/Copy appear only after an actual page address
tap, and remain hidden after any text edit or IME composition in that session.
Search terms are scoped to the current Space, stored only on explicit search,
and excluded from private browsing. The exported v4 → v5 Room migration adds
the query table without replacing the existing workspace or inferring old queries.

The development source passed all **353 JVM tests**, with no failures/errors/
skips, and Debug/Release lint with **0 errors, 98/97 warnings**. Debug and test
APK assembly passed. The final focused API-36 / WebView 133.0.6943.137 run on
dedicated `emulator-5588` passed **25 instrumentation cases** together: eight
page-action/history UI cases, private-history exclusion, native input, five
dropdown cases, six native selection-menu cases, Japanese/Chinese/Korean IME
composition, and warm Android web search. The latter also checks query recording.
New repository/suggestion/migration tests cover ordering, deduplication, saved
destinations, limits, scope, deletion, restart and existing-data preservation.

Native screenshots were inspected for phone top/light, bottom/dark, copied
feedback, home history and tablet Split/right-pane/dark. Test setup failures
(off-main WebView inspection and a placeholder-sensitive empty-text assertion)
were corrected before the final run; they are retained in the logs. This is a
selected device run, not the full connected suite or a physical-device check.
Evidence is under ignored `artifacts/home-search-history-20261206/`, including
`delivery-build-checks.log`, `delivery-ui-25.log` and `screenshots/`.

The tested development package is `com.takeruf.nagi.preview`, still 1.7.0/code
28. Source identity was checked when transferring all app inputs into the clean
1.7.2 candidate; signed-candidate and Play results are recorded separately in
[1.7.2 release verification](RELEASE_1.7.2_VERIFICATION.md).

## Favicon refresh continuity (2026-12-06, local)

The supplied `VID_20261206_132703.mp4` was inspected at its recorded 50fps:
715 frames show a globe drawn over the still-present orange favicon for one
frame near each one-second refresh (including 0.88s, 1.90s and 2.90s).
The pending shared `Favicon` change already removes that asynchronous-state
overlay, uses Coil's placeholder and retains the last decoded image within the
same origin/theme while a source exists. That product change was preserved,
and is included in the exact `36a62b...` comparison APK below; no further
product changes were needed for this request.

Two new `FaviconThemeCacheTest` cases add pixel checks for the first frame of
14 consecutive native icon replacements and for releasing retained images
when the origin, theme or source changes. The final selected run passed all
7 cases together: 6 cache/rendering cases and the actual-WebView dynamic/media
favicon case. Product APK and installed APK hashes still match the download-
verified artifact. These checks do not prove the user's physical-device result.

The existing combined system-theme/Split/narrow-window/recreation case is not
counted as passed: two 8-case attempts passed 7 and failed on its obsolete
phone Favorites route. A further attempt reached the actual phone search
Favorites and displayed the correct black icon, but stopped in
`captureToImage` / `waitForNextChoreographerFrame` / Espresso idle waiting.
A read-only debugger inspection found Main idle; the debugger was resumed and
its forward removed. That run was stopped only on the dedicated QA app.
Temporary test-route changes were restored. This legacy combined check remains
incomplete, rather than a claim that all device tests passed.

Video crops, frame analysis, retained failed/interrupted attempts, the final
7-case result and fixture/state notes are in ignored
`artifacts/favicon-refresh-20261206/`. The earlier 344 JVM tests, both lints,
32 download regressions and live Box result below cover the same product APK;
Debug lint was repeated after these test additions.

## Shared HTTP download handling (2026-12-06, local fix)

The confirmed Box failure was a consumed one-use URL: WebView received the ZIP
before native confirmation, then DownloadManager retried the same URL and got
HTTP 400. The repair uses shared download intent handling for HTTP navigations,
download/export routes, explicit attachment metadata and same-origin download
attributes. There is no production Box host/path exception. Recognized,
cookie-free intents reach native confirmation before their first network GET;
cancelled requests are not consumed. Ordinary viewer pages, fetch/XHR, images,
media and unrecognized iframes retain browser handling. Valid header names still
win in the response fallback; intact URL/link metadata can recover a lost name,
and confirmation/storage share a Unicode- and byte-aware sanitizer.

The final side-by-side Debug APK is `com.takeruf.nagi.preview`, label Nagi Test,
1.7.0/code 28, built from the current dirty workspace based on `a9c8986`.
It includes the earlier external-popup/MIME-link fixes and existing unrelated
pending work. No version bump, commit, push, release or Play upload was done.
APK SHA-256:
`36a62b0a52a9561684a9617b168de96eba17ec3f38e1c6fea15df26ce04a3def`.

On dedicated API-36 `emulator-5588`, WebView 133.0.6943.137, ordinary
DownloadManager scheduling was used without forcing jobs or changing provider
or network configuration. Final checks:

- All 344 Play Debug JVM tests passed, with no failures or skips. Debug/Release
  lint passed with zero errors and 98/97 warnings; Debug/test APK assembly passed.
- Tablet 2560×1600 / 320dpi, dark app theme: 23 selected instrumentation cases
  passed (`HttpDownloadUiTest` 9, existing `DownloadUiTest` 12, external fallback
  lifecycle checks 2). Phone 1080×2400 / 320dpi, light app theme: the 9 common
  HTTP cases passed. These are focused regressions, not the full device suite.
- Local one-use ZIP fixtures verify zero GETs before acceptance, one GET after
  acceptance, cancel/retry, duplicate frames, same-name collision preservation,
  correct saved bytes, a retained source document/draft, and exclusion of
  ordinary viewers/iframes/fetches and forged cross-origin/credentialed messages.
  A cookie-protected fixture verifies the browser first hop, header filename and
  completed native download; site click handlers run only once. Existing checks
  cover Blob/data output, empty child tabs, background selection and saved Split
  pairs/drafts.
- The supplied public Box folder was then opened in the final APK's real
  WebView. Native taps accepted its ordinary confirmation. A read-only CDP
  observer installed no Fetch interception; the browser received the app's
  local uncached 204 instead of consuming the ZIP. DownloadManager row 74
  succeeded with the identical original-URL SHA-256 and 44,709,288 saved bytes.
  Confirmation showed `配布資料（Handouts）.zip`; storage preserved the existing
  file and created `配布資料（Handouts）-1.zip`. ZIP CRC validation passed, with
  10 PDF entries totaling 47,691,947 uncompressed bytes. Entry names, CRCs and
  sizes match the earlier successful Android Chrome download. The same live
  source document marker and visible page were retained after completion.

An intermediate run exposed WebView's omitted iframe navigation callback;
request-stage frame detection fixed both failing local cases. Another batch
ended after OS DownloadProvider crashed updating a removed MediaStore item;
Nagi's exit reason was dependency death. Test cleanup now waits for the system
completion broadcast before removing its own fixture jobs and preserves any
unfinished jobs. The isolated case and both final batches passed. This is a
test cleanup correction, not a claim that Android's provider bug was repaired.

Cookie-bearing first hops deliberately remain in WebView to preserve its
authentication/redirect handling. An opaque attachment with no prior URL/link
intent, or a cookie-bearing one-use endpoint, can still reach DownloadListener
after headers and needs a separate response-ownership solution. No universal
provider compatibility, physical ColorOS/Xiaobu chooser outcome or Play-build
verification is claimed. Compact evidence, screenshots, ZIP validation and the
comparison APK are under ignored `artifacts/http-download-fix-20261206/`.

## Box folder ZIP investigation before the shared fix (2026-12-05–06)

The user-supplied public Box folder was opened in the real QA Nagi WebView.
Its ten items total 47,691,947 bytes, and the page metadata permits folder/file
downloads. One normal folder-ZIP action received HTTP 200 in WebView; after
about 22 seconds at Nagi's confirmation, the new DownloadManager row failed
with HTTP reason 400 and zero saved bytes. The system failure notification was
also inspected. This reproduced on API 36 / WebView 133 with the combined APK
below, not the user's physical device or Play-delivered binary.

On 2026-12-06, Chrome 133.0.6943.137 on the same API-36 QA emulator
successfully saved a 47,702,102-byte ZIP. Its CRC check passed, with ten PDF
entries totaling the same 47,691,947 uncompressed bytes. Chrome's Downloads UI
was also inspected. Mac Chrome success is separately user-reported. The new
comparison used 1080×2400 with the already-present 320dpi override; the earlier
Nagi observation used 420dpi. Neither browser/provider nor scheduler settings
were changed for this comparison.

A fresh Nagi ZIP request received HTTP 200 at 10:57:52.387 JST. A native tap
accepted its confirmation 0.40 seconds later; DownloadManager row 16 became
RUNNING and then failed with reason 400 and zero bytes at 10:57:54.297. Thus
the earlier 22-second confirmation delay alone does not explain the failure.
The same installed APK hash below was verified. A separate filename-only
observation, cancelled at the confirmation, showed Chromium already receiving
`filename="?????Handouts?.zip"` with no `filename*` parameter. Nagi displayed
that value; Chrome's saved filename was `_____Handouts_.zip`. The header no
longer carries the Japanese characters to recover by decoding. The file naming
issue does not establish the HTTP 400 cause.

Further controls on the same frozen product APK intercepted the Box request
before Chromium sent its first GET, then handed its unmodified URL to the
existing `DownloadService`. DownloadManager saved a valid 44,709,288-byte ZIP
both immediately and after retaining an unused URL for 25 seconds. Each ZIP
passed CRC checks; its ten entry names, CRCs and uncompressed sizes matched the
Chrome download exactly. Captured and stored URL SHA-256 values matched. The
controls used ordinary DownloadManager scheduling, no cookies and no additional
Referer header, with no provider/network configuration changes.

The real endpoint was `/zip_download/zip_download`, distinct from Box's modern
ZIP API. Expanded fixed-word classification of the original failed row's
30-byte HTTP-400 response found `download`, `already` and `used`. Combined with
the controls above, this establishes the faulty stage: Nagi first consumes
the ZIP URL in WebView, then attempts to consume it again in DownloadManager.
The 22-second delay, missing Cookie/Referer and local file naming are not
supported as explanations for this reproduction. The old modern-API URL-lifetime
reference was a hypothesis, not proof of this endpoint's contract.

The original `ZipFileName` query parameter still contained
`配布資料（Handouts）.zip`, including in the actual failed row 16. It provides
a recoverable filename candidate without modifying the signed URL. Any future
compatibility change needs to restrict when that provider-specific metadata
is trusted, preserve valid header filenames and sanitize the local name.

`BoxDownloadDiagnosticTest` is opt-in only. Its new control accepts one scoped
Box URL through a test-only loopback socket and uses the real DownloadService;
CDP selects the visible folder and aborts the browser request before network
consumption. Signed URLs/cookies remain in memory; artifacts contain hashes,
status, fixed diagnostic classifications and the public filename. Six valid
diagnostic test executions completed, including both verified download controls.
An initial CDP connection before page readiness and one delayed-control setup
that selected a hidden tab were invalid; the latter timed out without enqueueing
and is excluded. Artifacts retain these attempts. The corrected selection checks
actual document visibility and the folder's Download button. Test APK assembly
and Play Debug lint passed. Product download code was not changed, and normal
Nagi confirmation/download behavior is still unfixed. No Play release ran.
The detailed investigation, timing, screenshots, remaining controls and repair
options are in ignored `artifacts/crash-record-20261205/box-investigation/INVESTIGATION.md`.

## MIME-typed web links in app pickers (2026-12-05, local)

The installed app matched ordinary HTTP(S) links but not those carrying
`text/html`, `text/plain` or `application/xhtml+xml`. Package-scoped Android
resolver queries reproduced this independently of the selected default browser.
The new separate MIME filter matches these web links while retaining the
ordinary no-MIME filter, browser application category and web-search handling.
It does not claim file/content URIs or PDF documents.

On dedicated API-36 `emulator-5588`, all eight final
`BrowserIntentResolutionTest` / `BrowserLaunchUiTest` cases passed: installed
manifest matching/exclusions, browser classification, actual cold/warm typed
links, ordinary links, retained source WebView/Japanese draft, web searches and
native popup return. The initial cold HTML-link test waited only on a Room flow
and timed out twice while the Compose test clock did not render the new pane.
Changing that test to `compose.waitUntil` advances the test frames; the final
run verifies the fixture's completed native page title, without changing app
startup behavior or removing an assertion.

All 336 Play Debug JVM tests, Debug/Release lint (zero errors; 98/97 warnings)
and Debug/test APK assembly passed. Debug lint was repeated after the test-only
synchronization correction. The actual ColorOS Xiaobu QR intent and its picker
have not been captured on the user's physical device, so this fixes a confirmed
standard-Intent compatibility gap without proving the vendor picker outcome.

The combined side-by-side development APK includes the earlier popup fixes and
existing pending work; metadata remains 1.7.0/code 28. SHA-256:
`6afe86e35d8cac5e2c2c8c1ed104100d5c27884485c2626973c24220874d8e93`.
Evidence is in ignored `artifacts/crash-record-20261205/browser-chooser-*.json`,
`chooser-*.log` and `nagi-links-and-chooser-fix-preview.apk`.
No release, version bump or default-browser preference change was performed.

## Repeated Google Play links on the actual portfolio (2026-12-05, local)

Following the crash fix below, a separate live Nagi WebView test of
`https://takeruf.com/zh` reproduced two successful child tabs followed by refusal
to open the third Google Play link. `onCreateWindow` was counting already-adopted
children toward its two-request limit. It now limits only pending handoffs;
user-gesture checks and connected-child lifecycle/opener tracking remain.

On dedicated API-36 `emulator-5588` / WebView 133.0.6943.137, the fixed APK opened
all four actual links in page order twice: Hanlu, Hanlu Dict, Per-App Language
and Nagi, for eight distinct child tabs. Every store page reached native loading
completion with its matching document title. Earlier tabs stayed open, and the
same portfolio document token survived all returns. The eighth visible store
page and saved link-by-link screenshots were inspected. This establishes Play
web-page rendering, not a launch of the external Play Store app.

All 336 Play Debug JVM tests, Debug/Release lint (zero errors; 98/97 warnings),
and Debug/test APK assembly passed. All 13 selected fixture/engine/auth-popup
cases and the one opt-in live case passed across the staged runs. The initial
13-case batch passed 12: the single-Play-link arrival assertion timed out;
its isolated rerun passed on the unchanged APK. No crash occurred in that batch,
and the timeout's cause was not established. The first phone batch passed three
of five cases: a previous external-app notice could cover the fixture's link.
The test host now dismisses that notice explicitly and waits for native visual
readiness before tapping; all five phone cases passed on the unchanged product
APK. One interim rerun was invalidated by overlapping instrumentation runners
and is not counted. The final execution of all 14 distinct cases
passed, with no skips. They cover five simultaneous children from one live
opener, original drafts, same-tab fallbacks, stale/disposed work, native popup
opener/messages/close/POST and cancellation.

The prior APK's live test failed specifically at link three; its two successful
records and failure log are retained separately. No physical-device check,
full instrumentation suite, version bump, commit/push or release ran.
Existing pending work and version 1.7.0/code 28 remain. The updated side-by-side
development APK includes the existing working-tree changes and both fixes.
Its build/installed/delivery SHA-256 is
`dda6a071a338d312e199d91e30dec925d76720209654d5893e57980633412cd9`.
Evidence and the updated APK are under ignored `artifacts/crash-record-20261205/`;
`repeated-live-before/`, `repeated-live-after/` and the `repeated-*.log` files
distinguish the two stages. `git diff --check` passed.

## External-app popup crash (2026-12-05, local)

A native tap on a Google Play `target="_blank"` link with `noopener noreferrer`
and external-app blocking enabled reproduced a process-ending `SIGTRAP` before
the fix. The native stack passes through `shouldOverrideUrlLoading`,
`NativeBrowserHost.openExternalLink` / `stayInBrowser`, and `WebView.loadUrl` while
Chromium completes popup creation. The engine now posts the web fallback after
that callback and rejects it after destruction or a superseding navigation.
The same regression passes on the fixed APK.

JDK 17 / SDK 36, dedicated `Nagi_171_Scroll_QA_20261203` / `emulator-5588`,
API 36 / WebView 133.0.6943.137, side-by-side `com.takeruf.nagi.preview`:

- All 336 Play Debug JVM tests passed with no failures, errors or skips.
  Play Debug/Release lint passed with zero errors and 98/97 warnings.
  Debug and instrumentation APK assembly passed; Debug lint was repeated after
  adding the final instrumentation cases.
- All 14 distinct focused instrumentation cases passed: four
  `ExternalAppPopupUiTest`, two `ExternalFallbackNavigationTest`, six existing
  authentication-popup cases and two `BottomBrowserNoticeUiTest`. The four
  external-popup cases also passed at phone width (18 executions total).
  Coverage includes light/dark, unavailable apps, completed local fallbacks,
  same-tab identity, retained live opener/Japanese draft, stale/destroyed queued
  work, popup opener/messages/close/POST and existing wide Split notice placement.
- The initial scroll investigation ran 12 existing scroll/history cases before
  the trigger was clarified: 11 passed; the positive horizontal mouse-wheel
  assertion timed out at `BrowserScrollTest.kt:127`, as previously documented in
  [history gestures](HISTORY_GESTURES.md). That test and scrolling code were not
  changed. This was a test timeout, separate from the reproduced popup crash.

The literal Play-link case verifies the native fallback request; completed
fallback rendering uses loopback fixtures. Actual Play Store launches, the
recording's physical device/provider and the full instrumentation suite remain
unverified. Existing pending work and version 1.7.0/code 28 were preserved.
No commit, push, version bump or release action ran. `git diff --check` passed.
Evidence and the matching installed/development APK (SHA-256
`9fa35295cc32e007eea4bb16f942408ba887a20be6ccfd84b6d4196aa1bfa67d`)
are retained in ignored `artifacts/crash-record-20261205/`.

## Restrained touch haptics (2026-12-01, local)

Touch/stylus tab and Favorite lifts now request one platform LongPress pulse
from the shared gesture host, including home/search shortcuts. The sidebar's old
separate pulse was removed. Pinned shortcut menus keep their single Compose
long-press pulse. Explicit touch Pin/Unpin and Settings switch actions request
ToggleOn/ToggleOff. Pointer observation does not consume input; mouse/keyboard
activation, ordinary taps, drag motion, drop, cancellation and state emissions
do not gain app pulses. Each control limits app pulses to one per 150ms.
See [haptics policy](HAPTICS.md) for system settings and hardware limits.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **11 selected JVM tests** passed: three `NagiHapticsTest`, three
  `FavoriteDragStateTest`, and five `TabSplitDragStateTest`; no failures/skips.
  Debug/test APK assembly and Play Debug/Release lint passed: zero errors,
  98/97 warnings. Debug lint was repeated after test-only corrections.
- **12 distinct focused UI cases** passed across the 12-case run (11 passed)
  and a one-case rerun: three `HapticsUiTest`, both `CompactTabDragUiTest`,
  both `CollapsedSidebarDragUiTest`, both `CompactUiSettingUiTest`, plus the
  phone Favorite drag and light/dark home-management cases. Counts cover one
  lift without motion/cancel pulses, no duplicate pinned long press, touch
  toggle on/off, quiet mouse/keyboard/disabled/cancelled interactions and state
  updates. Existing reorder/cancel, pin/unpin, live WebViews, saved Split pairs
  and Japanese drafts passed on phone/wide and light/dark states.
- Initial keyboard assertions failed because synthetic Compose key injection
  left the switch unfocused in Android touch mode. The corrected harness requests
  keyboard input mode and asserts focus before Space. That case passes on the
  unchanged product APK; no action or pulse-count assertion was removed.
- Phone home in both themes and a wide Split capture were inspected; fixture
  icons use deliberate colors. Build, installed and delivered APK SHA-256:
  `6923639765f16c47d73c35b7ce27d17444b00b52fa1a73fcc8acb55efdec332f`.
  Evidence is in ignored `artifacts/haptics-20261201/`.

Existing pending work, clipboard policy, six locales, version 1.7.0/code 28 and
release notes were preserved. `git diff --check` passed. These checks record
haptic requests, not physical strength/comfort or OEM behavior. No full JVM or
connected suite, physical-device check, commit, push or release is included.

## Favorites before copied text and links (2026-12-01, local)

Empty phone search now starts with the shared Favorite/pinned shortcut block,
followed by copied text/links and ordinary suggestion rows. Keyboard row indices
account for that leading block, so arrow selection reveals the clipboard row
even beneath a large legacy Favorite grid. Clipboard reads and navigation still
require explicit actions; wide windows retain their existing order.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- Debug/test APK assembly and Play Debug/Release lint passed: zero errors,
  98/97 warnings. The JVM suite was not rerun for this UI-only change.
- **11 distinct focused UI cases** passed across the 11-case run (10 passed)
  and a one-case rerun: seven `CopiedLinkUiTest`, two `PhoneShortcutsUiTest`,
  and both `CopiedLinkNavigationUiTest`. These cover light/dark ordering,
  selection beneath 48 legacy Favorites, empty Enter without reads/actions,
  visibility settings, menu scroll retention and dragging, reveal/replacement,
  real clipboard navigation/search, and live Split partner/draft retention.
- The ordering assertion failed against the preceding APK and passes on this
  APK. Initial test failures came from matching an empty editor's placeholder
  as content and assuming an offscreen clipboard/drag target was visible.
  Tests now check editable text and explicitly scroll both gesture endpoints
  into view; product code did not change during these test corrections.
- Phone light/link, dark/text and wide-window captures were inspected. Icons
  are controlled fixture colors. Build, installed and delivered APK SHA-256:
  `6b55a06ce23e31d30df94ee9eae9e9e1a8b571551d5af049bcb7a25e7b015b9c`.
  Evidence is in ignored `artifacts/favorites-first-search-20261201/`.

Existing pending work, clipboard policy, six locales, version 1.7.0/code 28 and
release notes were preserved. `git diff --check` passed. No full connected
suite, physical-device check, commit, push or release action is included.

## Tighter phone home and pinned tabs in the sheet (2026-12-01, local)

Phone home removes the extra 16/24dp spacer below search and the entire pinned
section, including empty Add/Edit controls. Favorites retain their visible
management actions. The current Space's pinned pages lead the tab sheet with a
small pin marker and no section header. Tapping a row's 48dp favicon target opens
Pin/Unpin; pinning does not select, close or recreate the tab. The empty Command
Bar and wide sidebar/resume UI retain their existing presentation.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- Debug/test APK assembly and Play Debug/Release lint passed: zero errors,
  98/97 warnings. The JVM suite was not rerun for these UI changes.
- All **14 focused UI cases** passed in one final run: seven
  `PhoneShortcutsUiTest`, three `NewTabShortcutEdgesTest`, both
  `NewTabShortcutsUiTest` and both `CompactTabDragUiTest`. Checks cover the smaller
  measured search/header gap, absent home pin controls with/without pinned pages,
  pin markers and ordering, touch-menu pin/unpin without closing or selecting,
  Favorites editing/empty recovery, live WebView/Japanese-draft retention, drag
  reorder/cancel and stable sheet geometry in both address layouts/themes.
- The spacing case failed against the preceding APK at **No spacer below phone
  search**, reproducing the annotated gap; it passed on the delivered APK.
  Transparency/search-scroll checks use a controlled 24-Favorite legacy collection
  to retain overflow coverage after removing the pinned home grid.
- Phone home, light/dark pinned sheets and wide resume screenshots were inspected.
  Fixture icons use deliberate colors. Build, installed and delivered APKs share
  SHA-256 `0e9ba7b07e4a5b86b42bc5f6edf18c077ff14384d40811e50fbf3b28eef2cc57`.
  Logs, source hashes and screenshots are in ignored
  `artifacts/phone-home-pin-sheet-20261201/`.

Existing pending work, version 1.7.0/code 28, six-locale strings, clipboard policy
and historical release notes were preserved. `git diff --check` passed. These are
selected emulator/fixture checks; no full connected suite, physical-device,
commit, push or release action is included.

## Full transparency and scrolling home search (2026-12-01, local)

This supersedes the fade experiment below. The home scroll viewport covers the
full page; spacing is inside its content, so it does not cut off headings/tiles
in the formerly excluded upper/lower bands. No fade, alpha mask or offscreen compositing
is used. Search starts centered independently of shortcut counts, then moves up
with the content and returns to the center at the start. The palette stays fixed;
80dp of bottom content padding lets the last controls scroll clear of it.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- Final Debug/test APK assembly and Play Debug/Release lint passed, with zero
  errors and 98/97 warnings. The JVM suite was not rerun for this layout change.
- All **12 selected UI cases** passed together on the final APK: three
  `NewTabShortcutEdgesTest`, seven `PhoneShortcutsUiTest` and both
  `NewTabShortcutsUiTest`. Pixel checks retain the full tile color in the former
  masked regions on default/gradient/photo backgrounds; geometry checks cover
  the full-height viewport, search's matching scroll offset and centered reset.
  Fixed-control taps, editing/removal, empty recovery, drag/cancel, live pinned
  WebViews and saved Split drafts also passed on phone/wide and light/dark states.
- Against the preceding fade APK, the new viewport check failed at the old
  924px upper boundary instead of the page's 0px edge. Earlier fixed-search
  drafts passed the opacity checks but failed added focus assertions; the final
  design follows the user's scrolling-search clarification and uses normal
  touch scrolling, without the draft's custom focus policy. Tests still assert
  that editing controls scroll clear of the palette before tapping. Intermediate
  test-API OptIn/syntax build failures were corrected; logs are retained.
- Phone home and scrolled light-gradient/dark-photo captures were inspected.
  Fixture icons/photos use deliberate colors. The installed, delivered and build
  APKs share SHA-256
  `21732a92255ae8295881276cb7f1dacbcc8c2a1ee579c7ff587cdec8c0885ad4`.
  Evidence is in ignored `artifacts/home-full-transparency-20261201/`.

Prior pending work, six locales, version 1.7.0/code 28, clipboard policy and
historical release notes were preserved. `git diff --check` passed. These are
focused emulator/fixture checks; no full connected suite, physical-device,
commit, push or release action is included.

## Transparent home shortcut edges (2026-12-01, local)

Superseded by the full-transparency entry above; this experiment was not released.

The shortcut viewport now fades its foreground to transparency over 24dp at an
edge with more content beyond it. The actual page background shows through,
including gradients/photos. The fade disappears at the corresponding scroll
limit. Search-field geometry, the palette touch area and existing management,
drag and session behavior remain unchanged.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- Debug/test APK assembly and Play Debug/Release lint passed: zero errors,
  98/97 warnings. Debug lint was repeated after matching the pixel-test host's
  Surface to the real app. The JVM suite was not rerun for this drawing change.
- All **12 focused UI cases** passed: three `NewTabShortcutEdgesTest`, seven
  `PhoneShortcutsUiTest` and both `NewTabShortcutsUiTest`. The pixel cases compare
  both edges against the same unobscured default, gradient and photo background,
  checking a gradual transition rather than a hard cut or flat-color overlay.
  Other cases retain centered search, Add/Edit/remove/empty recovery, dragging,
  live pinned WebViews and Split drafts across phone/wide and light/dark states.
  The three pixel cases also passed after the test-only Surface correction,
  against the same product APK.
- The gradient pixel case failed against the preceding preview APK because its
  edge retained the tile's full opacity; the revised APK passes. Phone default,
  light gradient and dark photo captures were inspected. The photos are controlled
  two-color JPEG fixtures, not provider or device-photo tests.
- Build, delivered and installed APK SHA-256:
  `d780217cc404c69d1ff4c6faa203f2cf48be8a6123f8f6394cf1cf8b9736ef0e`.
  Evidence is in ignored `artifacts/home-scroll-transparency-20261201/`.

Existing pending changes were preserved. Version, six-locale strings, clipboard
policy and release notes are unchanged. These are selected emulator/fixture
checks; no full connected suite, physical-device, commit, push or release action
is included. `git diff --check` passed.

## Favorite icon continuity and phone home management (2026-12-01, local)

Cached favicons are no longer covered by a globe on their first frame; a
same-origin/theme image remains while its replacement loads. Phone home section
headings expose Add/Edit: enter a Favorite URL or copy an open page, edit/remove
Favorites, and pin/unpin open tabs. Empty sections keep Add. The centered search
field, shorter tiles and long-press/drag behavior remain. Refresh-rate work and
mixed clipboard text/link policy are outside this change.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **333 Play Debug unit tests** passed without failures, errors or skips.
  Debug/Release lint passed with **0 errors**, 98/97 warnings. Debug and test APK
  assembly passed; Debug lint was repeated after the final test-only change.
- **19 distinct focused UI cases** passed across the final 19-case run and a
  two-case rerun: four `FaviconThemeCacheTest`, seven `PhoneShortcutsUiTest`,
  both `FavoriteEditingUiTest`, both `NewTabShortcutsUiTest`, `FaviconUiTest`,
  both `CommandBarFaviconUiTest`, and the chosen-pane/latest-link case in
  `CopiedLinkNavigationUiTest`. Checks cover pixel-level first-frame continuity,
  theme/cache isolation, Add/Edit/remove/empty recovery, editor draft restoration,
  three-column geometry, drag/cancel, retained WebViews/Japanese drafts and Split.
- Both new icon-frame tests failed against the preceding preview APK, reproducing
  the globe overlay and replacement flash; both pass against the delivered APK.
  Before the viewport fix, two new home cases failed because Pin Edit overlapped
  the palette control. A bounds assertion reproduced that overlap. The phone
  shortcut viewport now ends above the control; the same assertion and taps pass.
- The final 19-case run passed 18; the dark home case queried semantics before
  Compose had a root after Activity recreation. The test now waits for that root
  without relaxing draft/content assertions. Both light/dark management cases
  then passed on the unchanged product APK. Early missing-runner/install-race
  attempts and a canceled build are retained as infrastructure evidence.
- Phone light/dark, Add editor and tablet/light editor screenshots were inspected.
  Fixture icons use deliberate colors. The delivered, installed and build APKs
  share SHA-256 `cfab5d4ccc0db74a2020c1193f359be2bc7528031a79fb6b8bf1f77ab81733b3`.
  Logs, source hashes and screenshots are in ignored
  `artifacts/favorites-home-20261201/`.

Six-locale keys and `git diff --check` passed. These are selected emulator/fixture
checks, not the full connected suite, physical-device or live-provider proof.
Version 1.7.0/code 28, historical release notes and the held work were preserved.
No commit, push, release upload or publication is included.

## Copied-text search suggestion (2026-11-30, local)

The clipboard candidate now accepts ordinary text, including Android-classified
non-URL text. Its search icon and **Copied text** label conceal the content until
an explicit reveal. Tapping searches the latest clipboard text verbatim with the
configured default engine; valid web URLs retain direct navigation. Revealing
does not paste, navigate or request results/icons. Six locales include the text
label, reveal/hide descriptions and a shared unavailable-content message.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **328 Play Debug unit tests** passed without failures, errors or skips.
  Debug/Release lint passed with **0 errors**, 98/97 existing warnings. Debug
  and instrumentation APK assembly succeeded.
- **13 distinct focused UI cases** passed: all five `CopiedLinkUiTest`, both
  `CopiedLinkNavigationUiTest`, both `CommandBarKeyboardLayoutUiTest`, the three
  Command Bar language cases in `CjkInputTest`, and the copied-link/Favorites
  case in `PhoneShortcutsUiTest`. The final seven-case clipboard rerun passed.
- Native clipboard/fixture checks observed zero requests on text/link reveal,
  searched only the replacement text in the chosen Split pane, and retained the
  other live WebView, Japanese form draft and tab IDs. Other checks cover default
  engine selection, literal engine keywords, CJK/newline encoding, explicit
  keyboard selection, hide/clear, both layouts/densities and suggestion settings.
- The first ten-case run passed nine; the existing wide keyboard-density case
  read initial input bounds at 78px and immediately compared 56px before any
  density change. Its unchanged two-case class passed on standalone rerun after
  setting the QA viewport to 1000dp. No product or test assertions were changed
  for that rerun. A direct-run attempt also found the runner absent after Gradle
  cleanup; reinstalling the same development/test APKs enabled the final checks.
- Phone/dark and wide/light clipboard screenshots were inspected. The delivered
  APK's SHA-256 matches the installed APK used by the final checks. Evidence is
  in ignored `artifacts/copied-text-20261130/`.

The centered home search and shorter phone tiles, unrelated work, prepared
1.7.0/code 28 and approved Play notes were retained. Six-locale key checks and
`git diff --check` passed. These are focused emulator checks; no full connected
suite, physical-device validation, commit, push or release action is included.

## Centered home search and shorter phone tiles (2026-11-30, local)

The new-tab search field stays at the page area's horizontal/vertical center,
independent of shortcut counts. Its lower shortcut area scrolls separately.
Phone tiles are 72dp high normally and 64dp with compact spacing at the default
font scale (previously 96/88dp), with single-line labels and no visible ellipsis.
Hold/release opens Favorite actions; hold/drag reorders; pinned actions use long
press. Secondary-click and accessible actions remain available.

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **324 Play Debug unit tests** passed without failures, errors or skips.
  Debug/Release lint passed with **0 errors**, 98/97 existing warnings. Debug
  and instrumentation APK assembly succeeded.
- **10 distinct focused UI cases** passed: five `PhoneShortcutsUiTest`, both
  `FavoriteEditingUiTest`, both `NewTabShortcutsUiTest`, and
  `CommandBarDropdownUiTest.phoneNewTabSearchTravelsFromTheHomeFieldAndRetainsTheOtherLivePage`.
  Checks include centered home-field geometry with three/four shortcuts and wide
  resume links, shorter tiles, long-press editing/unpin, drag/cancel, scrolled
  menus, saved editor drafts, retained live pages/Split and home-to-search motion.
- The first ten-case run passed nine cases; the scrolled-menu comparison crossed
  a cold IME's first appearance. Its harness now waits for native IME visibility
  and the matching result-viewport bounds before measuring. That focused rerun
  passed, without changing production code or relaxing the position assertion.
- Phone light/dark and wide home screenshots were inspected. Icons are local
  fixture colors. The delivered APK's SHA-256 matches the installed APK used for
  these checks. Evidence is in ignored `artifacts/phone-shortcuts-refinement-20261130/`.

Existing unrelated work, six locales, prepared 1.7.0/code 28 and approved Play
notes were retained; `git diff --check` passed. These are focused emulator
results, not a full connected suite, physical-device check or release action.

## Phone search shortcuts (2026-11-30, local)

Below 600dp, shared Favorites appear below the new-tab search field and empty
Command Bar in three columns, followed by the current Space's pinned tabs.
The default three Favorites form one row; more entries wrap and scroll. The
phone tab sheet lists all open tabs without the old permanent Favorites/Pinned
headers or empty hints. Space management remains in its header, and conversion
targets appear during tab drags. See [Favorites](FAVORITES.md).

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **324 Play Debug unit tests** passed without failures, errors or skips.
  Play Debug/Release lint passed with **0 errors**, 98/97 existing warnings.
  Debug and instrumentation APK assembly succeeded.
- **30 distinct focused UI cases** passed on the final APK, without skips:
  five `PhoneShortcutsUiTest`, two `CompactTabDragUiTest`, two
  `FavoriteEditingUiTest`, the content-sized sheet and saved-Split cases in
  `CompactBrowserUiTest`, three Command Bar CJK cases, three `CopiedLinkUiTest`,
  one `CopiedLinkNavigationUiTest`, all five `CommandBarDropdownUiTest`, two
  `CommandBarKeyboardLayoutUiTest`, two `NewTabShortcutsUiTest` and all three
  `FavoritePaneDropUiTest` cases. Final passing evidence spans the seven-case
  phone/drag run, 20 passing cases from the 23-case regression run, and the
  corrected three-case pane-drop run.
- Checks cover three-column geometry, fourth-item wrapping, 27-item scrolling,
  menu open/close without a scroll jump, scrolled reordering, cancel, editing and
  draft restoration, Space-edit access, independent suggestion switches, query
  retention across themes/layouts, live pinned WebView/Japanese-draft retention,
  unpin, copied-link keyboard selection and no automatic navigation. Existing
  wide/Split resume, touch/mouse pane drops and source-tile painting also passed.
  Phone light/dark, top/bottom address bars and the shorter sheet were inspected.

Initial new checks exposed scroll anchoring when restoring empty-search tiles and
clipped drag-origin/slot coordinates in long grids; both were corrected and the
new cases passed. The harness used Android Back instead of an unavailable
Espresso dependency. Existing compact-drag cancellation now uses the stable sheet
when auto-scroll recycles the source row. Three initial pane-drop image checks
sampled transient RenderThread press/hover ink; they now await the exact original
pixel before asserting source paint, without adding a color tolerance. Their
final rerun passed.

Logs, eight phone screenshots, compact evidence and the debug-signed development
APK are in ignored `artifacts/phone-shortcuts-20261130/`. Screenshot site icons
are controlled fixture colors, not observations of public providers. The APK
SHA-256 matches the installed artifact. Existing copied-link work, all six string
resources, the prepared 1.7.0 / code 28 and approved Play notes were retained.
`git diff --check` passed. These are focused emulator results, not a full connected
suite or physical-device validation. No release action was performed.

## Copied-link suggestion (2026-11-30, local)

The empty Command Bar offers an opaque **Copied link** row using clipboard
metadata. Its eye button reveals/hides the URL; tapping the row reads the latest
URL and navigates the target pane. Content is not read to construct suggestions,
and reveal uses only cached favicons. See [Command Bar](COMMAND_BAR.md).

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / **Nagi Test**:

- All **324 Play Debug unit tests** passed, with no failures, errors or skips.
- Play Debug/Release lint passed with **0 errors**, 98/97 existing warnings.
  Debug and instrumentation APK assembly succeeded with `-PnagiSideBySide=true`.
- All **21 focused UI cases** passed without skips: three `CopiedLinkUiTest`,
  one `CopiedLinkNavigationUiTest`, one `CommandBarInputUiTest`, two each of
  `CommandBarKeyboardLayoutUiTest`, `CommandBarLayoutUiTest`,
  `CommandBarFaviconUiTest` and `CommandBarSettingsUiTest`, all five
  `CommandBarDropdownUiTest` cases, and the Japanese/Chinese/Korean Command Bar
  cases in `CjkInputTest`.
- The real Android clipboard/fixture check observed no page or favicon request
  on reveal, cleared the preview on background/resume and clipboard replacement,
  opened only the latest link in the chosen live Split pane, and retained the
  other pane's JavaScript token, Japanese form draft and original tab IDs.
  Phone/light, wide/dark and centered/dark screenshots were inspected.
- Four strings were added in all six locales; existing values/placeholders and
  the previously prepared 1.7.0 Play notes were retained. `git diff --check` passed.

The initial new test harness required Compose key-API opt-in, unmerged subtitle
lookup, and comparison against the Space's actual initial tab set (including its
automatically created blank tab). After those corrections, the final batch
passed. Logs, screenshots, compact evidence and the debug-signed development APK
are retained in ignored `artifacts/copied-link-20261130/`; the delivered APK's
SHA-256 matches the installed APK used by the final batch.

These are focused emulator results, not a full connected suite or physical-device
verification. The existing 1.7.0 / code 28 preparation was preserved; no release
tag, signed upload bundle, Play upload, review submission or publication was made.

## Escape and Ctrl-arrow history shortcuts (2026-11-28, local)

Unmodified Esc now lets the focused page handle the event, then consumes any
unhandled down/repeat/up events at the Activity window boundary. The ordinary
page and Reader clients also stop asynchronous unhandled Esc from reaching
Android's key-map fallback. Ctrl + Left/Right traverse the focused pane's native
history, retain tabs at history boundaries and preserve word/caret movement in
text editors. See [keyboard shortcuts](KEYBOARD_SHORTCUTS.md).

JDK 17 / SDK 36, dedicated API-36 `Nagi_Escape_QA` / `emulator-5590`, WebView
133.0.6943.137, side-by-side `com.takeruf.nagi.preview` / Nagi Test:

- The new blank-page regression failed before the fix: the Activity returned
  unhandled for Esc down. This establishes the fallback opportunity; an actual
  OEM keyboard producing Back from Esc was not reproduced on this emulator.
- All **314 Play Debug unit tests** passed, with no failures, errors or skips.
- Play Debug/Release lint passed with **0 errors**, 98/97 existing warnings.
  Debug and instrumentation APK assembly succeeded.
- All **14 keyboard UI cases** passed with no skips: five new
  `NavigationKeysUiTest`, two `KeyboardShortcutsUiTest`, three
  `BrowserActionsShortcutsUiTest` and four `CjkInputTest` cases.
  Coverage includes phone/light and tablet/dark blank pages, Esc down/repeat/up,
  page JavaScript receiving both Esc phases, repeated Esc after dismissing the
  Omnibox, retained drafts/tabs, focused Split Back/Forward, history boundaries,
  WebView word movement, Command Bar input, and Japanese/Chinese/Korean IME input.
- `PrivacyReaderUiTest.readerMenuFontControlsAndOriginalPage` also passed after
  applying the shared WebView client to Reader.
- `git diff --check` passed. Logs, compact evidence and the co-installable
  development APK are in ignored `artifacts/escape-key-20261128/`.

These are focused emulator results, not a full connected suite, physical-keyboard
or OEM validation. No version bump, release tag, signed upload or Play submission
was made for these changes.

## Tab-close previews and snapshot quality (2026-11-28, 1.6.3)

Back gestures that close a tab now preview the same opener/neighbor selected by
the transactional close policy, including the new-tab screen. The image remains
over the source while Room commits. Cancelling retains both live documents and
drafts. Closing a predicted destination mid-gesture prevents the source close.
History snapshots retain native resolution within a shared memory budget, up to
4 megapixels, with least-recently-used eviction across engines. See
[history gestures](HISTORY_GESTURES.md).

JDK 17 / SDK 36, dedicated API-36 `Nagi_Auth_QA` / `emulator-5588`, WebView
133.0.6943.137:

- All **313 Play Debug unit tests** passed, including destination selection,
  stale-destination refusal, native-size/bounded dimensions, shared byte eviction
  and owner-specific image cleanup.
- Debug/Release lint passed: **0 errors**, 98/97 warnings respectively.
- A **25-case focused device batch** passed: all predictive-back, snapshot and
  trackpad cases; three intent/popup UI cases; two authentication cases.
- After making tab-close settlement await its transaction and UI state,
  **17 final focused cases** passed without skips: all six
  `PredictiveHistoryBackUiTest`, all six `HistoryPagePreviewEngineTest`, all
  three `BrowserLaunchUiTest` and two popup/POST authentication cases.
  The close tests deliberately hold a Room transaction and require the preview
  to remain visible. Phone/light, tablet/dark/Split halfway and restored images
  were inspected. No speculative destination requests were observed.
- The calibrated CSS stripe fixture measured **1956 × 1604** native pixels:
  adjacent-pixel contrast was **255** in both the actual screen and saved
  Back/Forward images. Cache dimensions and byte bounds were checked separately.

The first detail test exceeded the QA heap's native-image budget and skipped.
A resized Canvas-only fixture then returned zero contrast without a calibrated
screen control. The final CSS fixture checks the real screen first and passed
through Back/Forward; HTML Canvas capture fidelity and a same-condition physical
Chrome comparison are not established by this measurement. Other initial cases
passed. The initial incomplete measurements and final results are retained in
ignored `artifacts/1.6.3/`.

These are focused emulator results, not a full connected suite, physical-device
verification or Play availability. Signed artifact and distribution evidence is
recorded separately in [1.6.3 verification](RELEASE_1.6.3_VERIFICATION.md).

## Authentication windows and Android web search (2026-11-28, local)

The reported Claude Google-auth screenshot stops on an opener-dependent popup
page. The previous adapter discarded the native child and opened its URL in a
different WebView. It now transfers the actual child into the session pool.
The supplied recording separately shows Android's selected-text web-search
chooser; the browser Activity now handles `ACTION_WEB_SEARCH` and its literal
query using the configured default engine. See
[browser integration behavior](BROWSER_INTEGRATIONS.md#authentication-windows-and-android-web-search).

Final local validation used JDK 17, SDK/API 36, WebView 133.0.6943.137 and the
dedicated temporary `Nagi_Auth_QA` emulator (`emulator-5588`). The APK used
`-PnagiSideBySide=true`, package `com.takeruf.nagi.preview` / **Nagi Test**:

- All 307 Play Debug unit cases passed, including literal search intent parsing,
  live-engine adoption and persisted popup IDs/collision protection.
- Play Debug and Play Release lint: 0 errors, 98/97 warnings respectively.
  Play Debug and instrumentation APK assembly succeeded.
- All 11 final focused instrumentation cases passed with no skips: three
  `BrowserLaunchUiTest` cases, six popup cases in
  `AuthenticationCompatibilityTest`,
  `WebViewEngineTest.targetBlankPopupUsesLiveChildWindow` and
  `TranslationNavigationTest.newTabsDoNotInheritManualTranslationButAlwaysRulesApplyAcrossTabsAndDirectEntry`.
- The fixtures verify the native opener, copied sessionStorage, cross-origin
  page-driven navigation, `postMessage`, `window.close()`, POST bodies, profile/
  cookie/UA inheritance, destination display modes without duplicate fetches,
  script-written blank documents and cancellation when the opener is destroyed.
  Real app checks cover cold/warm search delivery, default-engine query encoding,
  the same live opener and retained draft, plus saved Split restoration.
  An independent PackageManager query on the final installed APK returned Nagi
  alongside Chrome and Google; the real Android resolver visibly listed
  **Nagi Test** as a selectable web-search handler.
- At 411dp/light, 20 of 22 selected device cases passed. Two existing
  `DownloadUiTest` Split cases timed out waiting for the hidden right pane before
  opening a popup; that run did not meet their wide-window precondition.
  At 1000dp/dark, all 12 download cases and two popup checks passed (14/14),
  including both Split cases. Phone/light and tablet/dark/Split screenshots were
  inspected. The initial new intent test also required restoring the Activity's
  original launch intent for ActivityScenario teardown; this was a test-harness
  correction.

Compact logs, XML results, screenshots and the development APK are in ignored
`artifacts/auth-browser-picker/`. This is focused fixture/emulator coverage,
not a full instrumentation-suite run, physical-device proof or completed
provider authentication. Credential-free live navigation to `claude.ai/login`
in the final QA APK stopped at Cloudflare's human-verification screen before
the Google button; the reported Claude popup could not be validated live in
this environment. No version bump, release tag, signed upload bundle or Play
submission was made.

The [1.1.1 Play preparation](RELEASE_1.1.1_PLAY_PREPARATION.md) separates final Play validation from the [initial preflight](RELEASE_1.1.1_VERIFICATION.md) and saved Console state. The dated [1.1.0 release verification](RELEASE_1.1.0_VERIFICATION.md) records comprehensive tests, clean artifact checks and publication evidence. The [1.0.0 publication verification](RELEASE_1.0.0_VERIFICATION.md) and [0.3.0 verification](RELEASE_0.3.0_VERIFICATION.md) remain historical distribution records. These are recorded results, not a live Console or deployment status check.

## Automatic pointer selection menus and coverage audit, 2026-11-27

The working tree based on `bab7ca6` passed JDK 17 / SDK 36
`assemblePlayDebug`, `assemblePlayDebugAndroidTest`, the complete 299-case
`testPlayDebugUnitTest`, `lintPlayDebug` and `lintPlayRelease`, with
`--no-parallel`. The JVM suite had zero failures, errors or skips; both lint
variants reported zero errors and the existing 97 warnings. `node --check`
passed for `pointer-selection.js`, and `git diff --check` passed.

The final production APK passed all 36 selected UI cases on fresh dedicated
`Nagi_Pointer_Selection_QA_20261127` / `emulator-5706` (API 36, WebView
133.0.6943.137, 320 dpi), starting at 1000 × 820 dp:

- `NativeSelectionMenuTest` (11): actual mouse/trackpad drag release, native
  floating Copy, exact partial ranges, an editable draft, a cross-origin frame,
  ordinary-click exclusion, navigation/hiding cancellation, and the original
  finger/secondary-click selection cases.
- `CommandBarSelectionMenuTest` (4): phone/light, tablet/dark and centered/light
  native Copy/Cut/Paste, plus automatic menu display after an actual mouse drag.
- `CjkInputTest` (4), `CommandBarDropdownUiTest` (5), `HistorySwipeUiTest` (8)
  and `BrowserNoticeInputUiTest` (4): composition, phone/wide/Split layout and
  retained pages/drafts, native trackpad history/scroll arbitration, and
  protection against clicking the page through an app popup.

Two additional `CommandBarSelectionMenuTest` cases then passed on the same
production APK for automatic drag-release display in phone/dark and
centered/dark layouts, bringing the selected coverage to 38 distinct UI cases.
Only the test APK changed for these additional cases.

Initial diagnostic runs included a test-only MotionEvent API compilation error,
an obsolete test APK, incomplete input injection and fixture focus/window races.
The fixture now owns its native WebView window, waits for focus and injects
complete pointer events through Android. A later 34-case run passed 32 cases
while another task changed the original emulator's foreground app and screen
size; the fresh dedicated emulator's final 36-case run passed without skips.

The separate source/UI audit found 12 additional Compose fields and license
text still using the default mouse dropdown; five production components were
reproduced. Reader's separate adapter is a source-confirmed gap with runtime
mouse behavior unconfirmed. See [the inventory](MENU_LAYOUT.md#selection-audit-2026-11-27).
Those remaining surfaces were investigated, not modified by this change.

Builds, initial/final logs, screenshots and artifact hashes are retained under
ignored `artifacts/pointer-selection-20261127/` and
`artifacts/selection-menu-audit-20261127/`. This is selected API-36 emulator
coverage, not a full instrumentation suite, physical-input/OEM or older-API
result. No version bump, signed upload or release action was performed.

## Command Bar selection menu, 2026-11-27

The working tree based on `bab7ca6` passed JDK 17 / SDK 36
`assemblePlayDebug`, `assemblePlayDebugAndroidTest` and `lintPlayDebug`
with `--no-parallel`; Debug lint reported zero errors and 97 warnings.
The focused `CommandBarSuggestionsTest` (4) and `KeyboardShortcutsTest` (8)
JVM cases passed without failures, errors or skips. `git diff --check` passed.

On dedicated `Nagi_CommandSelection_QA` / `emulator-5596` (API 36, 320 dpi),
the three final `CommandBarSelectionMenuTest` cases passed: phone/light,
tablet/dark and centered/light at 411/1000 dp widths. Actual secondary clicks
and touch long presses opened floating native ActionMode; full/partial
selection, visible native Copy/Cut/Paste, CJK clipboard text and no unintended
navigation were checked. The six menu screenshots were visually inspected.
The 12 existing cases in `CommandBarDropdownUiTest`, `CommandBarLayoutUiTest`,
`CommandBarInputUiTest` and `CjkInputTest` also passed, covering both Split
panes, layout changes, retained live pages/drafts and Japanese/Chinese/Korean
composition. No case was skipped.

Initial new-test attempts exposed asynchronous dialog focus and native-toolbar
accessibility-window timing in the harness. The corrected final three-case
run passed after rebuilding the test APK and rerunning Debug lint. Logs,
screenshots and APK hashes remain under ignored
`artifacts/commandbar-selection-20261127/`. The full JVM/instrumentation suites,
Release lint, physical input devices and OEM menus were not rerun. This is a
development change, with no version bump or release action.

## History, native menus and permissions, 2026-11-26

The working tree based on `8f134a3` passed all 298 Play Debug JVM tests, with
zero failures, errors or skips. JDK 17 / SDK 36 Gradle Wrapper checks passed:
`testPlayDebugUnitTest`, `lintPlayDebug`, `lintPlayRelease`, `assemblePlayDebug`
and `assemblePlayDebugAndroidTest`. Both lint variants reported zero errors and
97 warnings. The last selection-only test adjustment also passed Debug lint
and instrumentation APK assembly; the final native selection protection passed
the full JVM suite and both lint variants again.

On dedicated `Nagi_Tablet_Preview_20261119` / `emulator-5586` (API 36,
WebView 133.0.6943.137, 320 dpi), the 31-case integration selection passed:

- Five `HistoryPagePreviewEngineTest` cases, including real SPA clicks followed
  by three Back and three Forward steps with destination URL and bitmap-color
  assertions, retained drafts, scrolled images and new-tab traversal.
- Eight `HistorySwipeUiTest` cases covering both preview directions, cancel,
  actual native touchpad event routing, momentum, mouse/touchscreen exclusion,
  horizontal-scroller priority, Split focus and history boundaries.
- Three `HistoryRegressionUiTest` cases covering Room visits, delayed SPA/video
  titles without duplicate visits, reload/display-mode changes and recreation.
- Four `NativeSelectionMenuTest` cases checking visible floating-toolbar Copy
  buttons and actual accessibility clicks, existing multiword selection,
  editable text and a click outside the old selection.
- Three predictive-back cases at phone/light and tablet/dark Split sizes,
  including a system-edge gesture, cancellation and commit.
- Four media-permission cases: real WebView `getUserMedia` audio-track creation
  and stop, denial/retry, document-navigation cancellation, and a synthetic
  geolocation prompt-hide callback. Two upload/link-action dialog cases and two
  existing HTTP/generated download regressions also passed.

At 822 × 1828 px (411 × 914 dp), the bidirectional preview case, all four
media-permission cases and both action-dialog cases passed; permissions and
action dialogs used the dark app theme. All four native selection cases passed
on their focused rerun after correcting wrapped-word test coordinates and
protecting active selection from input-triggered software snapshot capture.
The final selection timing guard also passed four tablet cases independently.
After the active-selection snapshot protection, the latest production sources
passed a further 17-case tablet run of all preview-engine, touchpad and native
selection cases; the four narrow-screen selection cases also passed.
Screenshots of both preview directions, native horizontal selection toolbars,
light/dark permission cards and upload/link actions were inspected.

The opt-in `YouTubeLiveHistoryTest` separately passed a real desktop YouTube
search-result click into a `/watch?v=` URL, a corresponding visit event, and
saved Back/Forward images. This is a time-sensitive public-site check, separate
from the repeatable SPA fixture and Room tests; it does not establish completed
video playback or logged-in provider behavior.

Initial diagnostic failures included fixture JavaScript/coordinate and test
cleanup errors, late native selection-mode timing, and snapshot interference
with active text selection. Corrected cases were rerun; raw initial/final logs,
source hashes, APK hashes and screenshots remain in ignored
`artifacts/history-spa-20261126/`. The QA screen-size override was restored.

These are selected emulator checks, not a full instrumentation suite. Physical
trackpads, OEM menus, real camera/GPS hardware, microphone quality/headset routing
and a completed ChatGPT voice session remain unverified. The scoped permission
review and app-owned/system popup boundary are documented in
[browser integrations](BROWSER_INTEGRATIONS.md). No version change, signed
release artifact, upload or publication is included.

The requested coexistence APK was then built with `:app:assemblePlayDebug
-PnagiSideBySide=true -PnagiAutofillDiagnostics=false`. Its manifest identifies
`com.takeruf.nagi.preview`, launcher label `Nagi Test`, and unchanged
1.6.0 / code 24. APK metadata and its Android Debug signature were verified.
An in-place install and cold launch on the same QA emulator succeeded while
both main and preview package UIDs remained unchanged. The independently named
artifact is `artifacts/history-spa-20261126/side-by-side/nagi-test-preview-20261126.apk`.
The feature tests above used the main debug package; the coexistence build has
separate build/metadata/installation/startup coverage, not a repeated full suite.

The same QA emulator's later network failure was isolated to unresponsive
virtual DNS aliases (`10.0.2.3` / `10.0.2.4`): direct public-DNS queries and
hostname-verified TLS/HTTP to a resolved address succeeded. Restarting the same
AVD/port with `-dns-server 1.1.1.1,8.8.8.8` restored ordinary resolution,
Google/gstatic HTTPS 204 responses, YouTube HTTPS 200 and Android `VALIDATED`.
Nagi Test then rendered an actual HTTPS page's title and body in a new tab.
Package UIDs and existing tabs were retained. The DNS override belongs to this
launch; use the same argument on later launches if needed. Evidence is under
ignored `artifacts/emulator-network-20261126/`; see the
[official emulator DNS option](https://developer.android.com/studio/run/emulator-networking-dns).

## Repeatable checks

Use JDK 17 and Android SDK Platform 36, following the [build setup](../README.md#build-and-run). Run instrumentation on a dedicated QA emulator; select its serial explicitly.

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease --no-parallel
./gradlew :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedPlayDebugAndroidTest --no-parallel
```

For signed Play AAB checks and local runtime-validation APKs, follow [RELEASING.md](RELEASING.md). A targeted instrumentation run establishes coverage only for its selected cases; it does not establish a passing full suite.

The legacy GitHub source set may still be checked for historical regressions, but new official releases use Play only.

## Feature coverage and limitations

- [New-tab background editor](NEW_TAB_APPEARANCE.md): preview, mode/color controls, saved-photo reuse and cancellation.

- [Compact-view spacing](UI_DENSITY.md): Settings, tabs/history, toolbar spacing and retained input/page state when keyboard availability changes.
- [Menu layout](MENU_LAYOUT.md): hardware-keyboard density, shared popup sizing, hover/dismissal and large-font reachability.
- [Favorites](FAVORITES.md): sidebar/sheet editing, URL validation, retained identity/order, draft restoration and fixture WebView navigation.
- [Command Bar settings](COMMAND_BAR.md): category/command visibility, saved choices, shortcut hints, empty-list navigation and retained live pages.
- [Narrow-window browsing](COMPACT_UI.md): window boundaries, tab sheets, phone UA/Client Hints, per-site choices, and page/draft retention through resizing.
- [Privacy, Reader, and blocking](PRIVACY_READER_BLOCKING.md): actual WebView requests, exceptions, storage isolation, Reader sanitization, and restoration of blocked-ad containers.
- [Page translation](PAGE_TRANSLATION.md): page-menu/language controls, live DOM translation and restoration, session cancellation, and an opt-in real-model download/translation smoke test.
- [Live-site advertising checks](AD_SLOT_COLLAPSE_VALIDATION.md): recorded DOM measurements, content preservation, and remaining detection gaps.
- [History by Space](HISTORY_SPACES.md): scoped recording, suggestions, per-Space limits, schema-v4 upgrades and legacy ownership.
- [History gestures](HISTORY_GESTURES.md): predictive edge-back previews, cancellation/commit, native WebView history, trackpad dispatch, nested scrolling and Split targeting. The 2026-11-23 record includes the baseline-matched horizontal mouse-wheel failure.
- [Video presentation](VIDEO_PRESENTATION.md): fullscreen/system-PiP lifecycle, single-surface ownership, repeated source returns, playback and per-site limits.
- [Password autofill](PASSWORD_AUTOFILL.md), [passkeys](PASSKEYS.md), [browser integrations](BROWSER_INTEGRATIONS.md), and [localization](LOCALIZATION.md): feature-specific scope and provider/device boundaries.

Video instrumentation uses local HTML5 fixtures for playback, fullscreen, system PiP, pop-out movement/resizing, cross-origin frames, and source-tab lifecycle. The previous release includes the recorded video regression results. Regenerate the checked-in six-second looping fixture when needed:

```sh
ffmpeg -f lavfi -i testsrc2=size=320x180:rate=15 -t 6 -an -c:v libx264 -profile:v baseline -pix_fmt yuv420p -crf 32 -movflags +faststart app/src/androidTest/assets/video.mp4
```

User-started playing videos automatically pop out when their source tab is hidden by a switch to another tab or Space. Showing the source again (including in either Split pane) returns the same video to its page without pausing or reloading. Going Home automatically enters Android system PiP only for an existing fullscreen or pop-out video, including when only one tab is open. Ordinary inline playback, including muted autoplay, never enables Home/PiP; leaving fullscreen disables it again. Autoplaying page demos do not pop out on tab switches; playback intent is tracked per video and cleared when its media source is reset. Paused or ended videos do not start an automatic presentation. Settings independently persist automatic tab pop-out and Home/PiP, both enabled by default; no manual pop-out button is injected into websites.

Local verification on 2026-11-04 passed 16 `VideoPresentationTest` cases (API 26/35), all 12 `VideoUiTest` cases on the API 36 `Nagi_113_PiP_Release_QA` emulator, GitHub Debug build, and lint. The final policy permits tab pop-out for user-started videos and existing fullscreen playback, while autoplaying page demos remain inline. The real WebView regression visits a muted autoplay demo without controls, performs an unrelated page action, switches tabs, and checks that no presentation is created. Existing tests cover manual playback pop-out, cross-origin frames, repeated zoomed tab switches, and fullscreen/system PiP. Logs and screenshots are saved in `artifacts/pip-manual-20261104/`. This does not establish verification on the recording's physical device or a distributed release.

The Home/PiP policy was checked against public browser sources on 2026-11-03. Chromium's [fullscreen video controller](https://github.com/chromium/chromium/blob/main/chrome/android/java/src/org/chromium/chrome/browser/media/FullscreenVideoPictureInPictureController.java) requires an active effectively fullscreen video with PiP allowed. Firefox's [Android PiP feature](https://github.com/mozilla/firefox/blob/main/mobile/android/android-components/components/feature/session/src/main/java/mozilla/components/feature/session/PictureInPictureFeature.kt) requires fullscreen plus playing media. Chromium also has a separate [site-registered automatic PiP feature](https://github.com/chromium/chromium/blob/main/media/base/media_switches.cc), disabled by default in the inspected source; it is not equivalent to promoting every playing HTML video. These are source observations, not tests of installed Chrome/Firefox versions. Nagi additionally preserves PiP continuation from an existing in-app video pop-out.

Local verification on 2026-11-03 passed 161 Play Debug unit tests, `assemblePlayDebug`, `assemblePlayDebugAndroidTest`, and `lintPlayDebug`. Four selected `VideoUiTest` cases passed on the API 36 `Nagi_111_PreRelease_QA` emulator: muted autoplay does not enter Home/PiP, manually started inline playback with one tab does not enter Home/PiP, fullscreen playback enters PiP and disables auto-entry again after leaving fullscreen, and an existing tab pop-out still supports playback/resize/PiP/return. Home screenshots were visually checked and retained under ignored `artifacts/pip-home-20261103/`. The initial instrumentation attempt stopped in setup because the emulator had a saved Chinese app locale while these tests expect English; rerunning with English passed. This is local fixture/emulator evidence, not verification on the recording's physical device or a Play release.

In-app pop-outs initially show only the video. A tap overlays Lucide controls (return at top left, close at top right, play/pause at center, playback time at bottom left, fullscreen at bottom right) without changing the window dimensions or passing the tap to the site. Controls hide after three seconds of inactivity, respecting the system's recommended accessibility timeout. Drag anywhere to move the window and pinch to resize it. Mouse users can also drag any corner to resize with the opposite corner anchored and the video's aspect ratio preserved; corners show diagonal resize cursors and only intercept primary mouse input. Instrumentation advances the Compose clock to verify the timeout, separately from the live WebView playback clock.

`PageVideoCompatibilityTest` checks YouTube-shaped players in WebView: unstarted channel trailers receive the matching video's thumbnail, SPA changes discard stale helper-supplied posters, site-supplied posters are preserved, and inline video presentation restores the page's original styles. Nagi injects no manual video button over YouTube miniplayers. The compatibility helper does not start playback or change YouTube's own miniplayer behavior.

Video presentation leaves WebView page zoom untouched; it does not normalize or restore zoom through asynchronous scale callbacks. A desktop-width regression sets a user zoom, switches tabs three times, and checks the original zoom, playback, and absence of reloads on every return.

Video surfaces fit the visual viewport's dimensions and offsets rather than assuming the visible origin remains at layout position zero. A zoomed WebView regression repeatedly shrinks and enlarges its native bounds, checking that all four video edges track the visible viewport and playback continues.

Physical devices/fold transitions, manufacturer IMEs and trackpad drivers, real camera/microphone/location hardware, Android 8–15 runtime behavior, mainland-China networking, general production video compatibility, DRM, and embedded players in closed shadow roots remain unverified. Retaining a live WebView does not establish DOM/form recovery after process death. Updater Robolectric coverage on API 26 and 35 is separate from device proof.

With Adaptive dark mode off (the default), WebView keeps its ordinary white canvas when the app theme changes. A pixel regression checks a transparent page after a live dark-theme switch, then confirms that an explicitly authored dark background survives both app themes.

Website color preference follows the effective app theme (System, Light, or Dark). Each engine uses an isolated native theme context; changes dispatch WebView configuration updates without navigation or JavaScript media-query shims. Optional native algorithmic darkening is controlled separately in Appearance settings. `WebViewEngineTest#websiteColorSchemeChangesWithoutReloadingOrLosingPageState` checks initial dark preference, live light/dark matchMedia events, actual CSS media-query colors, preserved JavaScript state, and a single document request.

Password autofill is disabled in the production configuration pending approval. Regression checks assert that native WebView autofill is excluded, direct manual requests return awaiting-approval status, the entire Settings section and page-menu action are absent, and no awaiting-approval notice is shown in the normal UI. Retained synthetic-provider tests explicitly opt in to the implementation and are not evidence that the production feature is available.

## Commit validation (2026-11-09)

Play Debug unit tests passed all 180 cases. Play Debug/Release lint reported
zero errors and 72 warnings each; Debug and instrumentation APK builds passed.
On the API 36 `Nagi_114_Camera_QA` emulator (`emulator-5580`, WebView 133),
all 12 `VideoUiTest` cases passed. The initial combined run then crashed while
closing an unused private profile. `PrivateProfiles.clear` now checks that the
profile exists before accessing provider storage; the added unused-profile
regression and all 15 selected private-lifetime, privacy/Reader-engine, and
camera-settings cases passed on rerun.

Camera settings also passed standalone at 1280×800 dp in light mode and
540×360 dp in dark mode, with screenshots visually inspected. The narrow run
initially timed out because the test assumed a visible sidebar Settings button;
the test now opens the compact tab sheet when needed and passed on rerun.
Evidence is retained under ignored `artifacts/commit-review-20261109/`.
Split-pane camera layout and physical-device behavior were not checked in this
run. These results do not establish a full instrumentation suite or store release.

## Landscape camera avoidance

The camera behavior matches the shipped 1.1.7 source: Settings → Appearance
registers the camera's physical side in landscape. Extra spacing of 0–64 dp
(default 32 dp) is applied only when the camera is on the left, following
180-degree display rotation. Portrait and right-side camera positions add no
camera margin. Registration and margin survive preference updates and restarts.
The expanded sidebar continues its background into the left margin.

The 2026-11-09 commit initially reintroduced the earlier symmetric-margin
implementation from the old 1.1.2 branch. The follow-up restores camera-specific
production code, translations, and calibration regression tests from `v1.1.7`,
while preserving the Spaces setting and private-profile crash fix. Earlier
symmetric-margin test results above describe that superseded implementation.

Follow-up validation on 2026-11-09 passed all 180 Play Debug unit tests,
Debug/Release lint (zero errors, 72 warnings each), and Debug/test APK builds.
Both restored `CameraAvoidanceUiTest` cases passed on `emulator-5580`:
position registration, half-turn left/right switching, portrait exclusion,
fine adjustment/reset, and Activity recreation. The position selector screenshot
was inspected in the wide light layout. Evidence is under ignored
`artifacts/camera-preserve-20261109/`. Narrow/dark and Split were not rerun for
this follow-up; physical camera placement remains unverified.

## Settings category navigation (2026-11-10)

`SettingsNavigationUiTest` passed both cases on the dedicated API-36
`Nagi_Download_QA` emulator (`emulator-5584`, WebView 133.0.6943.137).
It verifies the category/detail hierarchy at 360/700/768/1000 dp, the 760 dp
available-content boundary, selection and preference retention through Activity
recreation, meaningful confirmations, hidden unapproved autofill, and returning
to the same live WebViews, Split pair, drafts and saved sidebar width.

Sixteen distinct existing settings-related cases passed across focused runs:
camera, Spaces, common/AI/custom engine settings, CJK engine-name composition,
Japanese UI navigation, video settings, new-tab appearance, theme persistence,
the bottom search bar, site-data confirmation/workspace retention, and the
autofill gate. Initial harness failures were corrected for the new categories
and hidden browser sidebar, a fixed English label, horizontal Space scrolling,
and portrait display-cutout geometry. All selected cases passed on their final
runs; this is not a full instrumentation suite.

Debug and instrumentation APK builds passed. Screenshots for wide/light,
wide/dark, compact/dark and the two-pane boundary were inspected and retained
with logs and frozen artifacts under ignored `artifacts/settings-ui-20261110/`.
The privacy lifetime/download explanation, camera instructions, and destructive
action confirmations remain. About shows its version once; update dialogs keep
their version display. Physical devices, OEM rendering and a store release were
not verified by this UI task.

## Download lifecycle and notifications (2026-11-10)

The local working tree, including pre-existing UI work, passed all 190 Play Debug
unit tests, Play Debug/Release lint (zero errors, 72 warnings each), and Debug/test
APK builds. Download contract/notification unit coverage includes API 26/35;
native confirmation-dialog callbacks are covered on API 35.

On the dedicated `Nagi_Download_QA` emulator (`emulator-5584`, API 36, WebView
133.0.6943.137), all seven `DownloadUiTest` cases passed at 411×914 dp with a
light app theme and 1000×800 dp with a dark app theme. They cover an attachment
opened in a new tab, redirects, live opener/draft retention, saved Split pairs,
cancellation, manually created tabs, already-rendered popup pages, and selection
changes while confirmation is open. A paced 2 MiB HTTP fixture completes through
DownloadManager with byte-for-byte verification. An 8 MiB Blob fixture exercises
the native progress notification, destination copy, completion notification and
saved output length. Screenshots include the notification shade, opener and Split.

Five selected `WebViewEngineTest` cases also passed: native acceptance before
cleanup, navigation during confirmation, cookie/filename preservation, Blob/data
exports after object-URL revocation, and actual Downloads collection output.
Initial test-harness failures involved dialog scheduling, a fixture route collision,
notification accessibility lookup and Split rendering/hit-test timing; the
corrected final runs passed. The HTTP notification can be minimized by Android;
generated-file notifications visibly showed percentage, byte counts and a progress
bar. Evidence and frozen Debug/test APKs are under ignored
`artifacts/download-qa-20261110/`.

This is selected local emulator coverage, not a full instrumentation suite,
physical-device/OEM notification validation, live-site compatibility proof, or
a store release. No version bump, tag, upload or publication was performed.

## Combined feature validation (2026-11-10)

After integrating Settings navigation, native page zoom, the six additional
keyboard actions and download handling, all 193 Play Debug unit tests passed.
Play Debug/Release lint each reported zero errors and 81 warnings; Debug and
instrumentation APK assembly passed. Debug lint passed again after adding the
download fixture diagnostics. Selected Settings, zoom/video and keyboard/IME
emulator results are recorded above and in `KEYBOARD_SHORTCUTS.md` and
`COMPACT_UI.md`; this was not a full connected-test run.

The final three-case download rerun passed generated-file progress/output and
Split restoration under normal scheduling. Its HTTP case closed the temporary
tab and preserved the live opener/draft, but DownloadManager stayed pending with
zero bytes. The QA emulator's default network lacked Android's validated-network
capability. A data-preserving reboot and an A/B run with the previously passing
download-only APK both reproduced that wait. Ordinary HTTP worker startup is
therefore not established by this final integrated run.

For a separate controlled loopback check, `DownloadUiTest` accepts the explicit
instrumentation argument `forceLocalDownloadJob=true`. Only its paced HTTP
fixture can force its own pending DownloadProvider job once through
`cmd jobscheduler run -f`; the default test path and production code do not
bypass scheduling constraints or change persistent device configuration.
All three selected cases passed in this mode (24.981 s), including native HTTP
progress notification, byte-for-byte 2 MiB output, temporary-tab close, live
opener/draft preservation, an 8 MiB Blob notification/save and the visible Split
pair. This verifies the transfer after explicit job execution, not normal OS
scheduling on the current QA network.

The frozen integrated main APK has SHA-256
`0ef992d15caf81b66610c7ebce5249a265a692d95be3969c7d7d23873bf2cb6f`.
Final logs, diagnostic output, test APK and compact evidence are retained under
ignored `artifacts/integration-20261110/`; the main APK and zoom evidence are in
`artifacts/page-zoom-20261110/`. No physical-device test or release was performed.

## Settings selective commit validation (2026-11-15)

An isolated checkout from `7a566ce` validated category/detail Settings navigation,
the Settings-only sidebar visibility change, four-language labels, and the
single About-version display in both distribution source sets.

All 193 Play Debug unit tests passed with zero failures, errors or skips.
Play Debug/Release lint each reported zero errors and 81 warnings.
The JDK-17 Gradle Wrapper passed these tasks with `--no-parallel`:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest :app:compileGithubDebugKotlin --no-parallel
```

Dedicated `Nagi_Selected_20261115` (`emulator-5586`, API 36, WebView
133.0.6943.137) passed all 22 selected instrumentation executions:

- Both `SettingsNavigationUiTest` cases passed across 360/700/768/1000 dp,
  light/dark themes, Activity recreation, persisted preference/category
  selection, the 760 dp available-content boundary, confirmation cancellation,
  the production autofill gate, and return to identical live Split WebViews,
  edited Japanese drafts and the saved sidebar width.
- Nineteen affected regression cases passed for search engines, custom-engine
  persistence, engine-name CJK composition, theme chips, camera registration
  and rotation, Spaces, video settings, new-tab appearance, background
  suspension, site-data confirmation, autofill availability, the bottom-search
  setting, and keyboard navigation through Settings/Omnibox.
- `LocalizationUiTest#japanese` passed category navigation, search customization,
  theme selection and return to browsing with Japanese UI labels.

No selected case failed or skipped. The original IME was confirmed restored.
The three new Settings strings exist in all four locales with matching numbered
placeholders. Narrow category/detail, wide light/dark and boundary screenshots
were inspected. Installed main/test APK hashes matched the selected build.

Logs, exact regression selections, screenshots and content hashes are retained
under ignored `artifacts/settings-commit-20261115/`. This is selected emulator
coverage, not a full instrumentation suite, physical-device/OEM validation or
a store release. No version bump or release action was performed.

## Download, page zoom and resume validation (2026-11-15)

An isolated checkout from `ab003cc` validated download lifecycle/notifications
and the shared Compose confirmation, native page-menu zoom, and new-tab resume
links for current-Space pinned tabs and saved Split pairs.

The selected tree passed all 190 Play Debug unit tests with no failures, errors
or skips. Play Debug/Release lint each reported zero errors and 72 warnings.
The following JDK-17 Gradle Wrapper tasks passed with `--no-parallel`:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel
```

After the final download-test update, instrumentation APK assembly and Play
Debug lint passed again. Four-language resource checks confirmed all ten added
strings and matching numbered placeholders.

Dedicated `Nagi_Selected_20261115` (`emulator-5586`, API 36, WebView
133.0.6943.137) passed 28 selected instrumentation executions:

| Window and theme | Selection | Passed |
| --- | --- | --- |
| 1000 × 800 dp, dark | DownloadUiTest, PageZoomEngineTest, PageZoomUiTest, NewTabShortcutsUiTest | 14 |
| Approximately 411 × 914 dp, light | DownloadUiTest, PageZoomUiTest, NewTabShortcutsUiTest | 11 |
| Wide window | WebViewEngineTest native-acceptance and navigation-during-confirmation cases; VideoUiTest returningFromPopupPreservesDesktopPageZoomAcrossRepeatedTabSwitches | 3 |

Both HTTP runs used ordinary DownloadManager scheduling, with no forced-job
argument. The paced 2 MiB fixture completed with byte-for-byte verification,
automatic empty-tab closure and retention of the live opener/draft. Generated
8 MiB exports passed progress/completion notification and saved-length checks.
Cancellation, manual tabs, previously displayed popup documents, changed
selection, saved Split/opener restoration, metadata and Back dismissal passed.

Zoom checks cover native whole-page scale, reset, rapid operations, viewport
limits, pending-work protection, live state and snapshot scale/scroll restoration.
Resume checks verify pinned selection and restoration of both saved Split panes,
identical WebViews, edited Japanese drafts and a single document request.
Phone/light and tablet/dark screenshots of resume links, restored Split, page
zoom, download confirmation and progress were inspected.

An earlier shared-device attempt reported a process crash; its installed APK
hash differed from the selected build when inspected afterward. The final runs
used the separate AVD, complete confirmation-UI dependencies and a matching
installed APK. The selected main APK SHA-256 is
`dea5dfb7b097d6803ed26b74ef7465bbd824c24c02e9c393f70260d992e5fa2b`.
Exact selections, logs, screenshots and content hashes are retained in ignored
`artifacts/selected-commit-20261115/`.

This is selected emulator coverage, not a full instrumentation-suite result,
physical-device/OEM validation, other-provider or live-site compatibility proof.
No version bump or release action was performed.

## Local artifact retention

Generated output belongs in Git-ignored `artifacts/` or `app/build/`. Keep the latest and previous signed release APK/AAB, checksums/update metadata, and compact final verification evidence. Remove superseded Debug APKs, repeated downloads, build intermediates, raw logcat/build logs, interrupted runs, and obsolete screenshots after their useful results are recorded.

The 2026-10-11 cleanup removed older local runs and chronological development reports. Source tests, reusable scripts, branding/store assets, README images, and release notes remain. Earlier tracked records can be recovered from Git history; ignored raw outputs are not retained.

## Adaptive dark mode checks

- `PageDarkeningSettingsTest` covers the upgrade default (off), atomic concurrent
  theme/exception updates, persistence after reopening, and retained exclusions
  while disabled.
- `EnginePoolTest#darkeningPolicyReachesBothPanesBackgroundNewAndResumedEnginesWithoutReloads`
  covers live panes, background engines, new sessions and suspended restoration.
- `PageDarkeningEngineTest` uses local HTTP fixtures and native screenshot pixels:
  default off, dark-theme opt-in, light-theme inactivity, live site/global
  switches, drafts and scroll without reload, destination-host policy through
  redirects/history, authored dark colors, author opt-out, and the Google
  editors title input (hidden unfocused, visible while editing).
- `SettingsNavigationUiTest#adaptiveDarkModeSettingAndSiteMenuUpdateLiveSplitAndSurviveRecreation`
  exercises the actual Appearance toggle and page-menu actions at 1000dp and
  411dp, both themes, two live Split WebViews, site-specific exclusions,
  re-enabling and Activity recreation. Screenshots are kept in ignored artifacts.

These checks use the dedicated API 36 QA emulator. Other WebView versions,
physical devices and arbitrary public websites remain separate verification.

## Theme-aware favicon validation (2026-11-17)

See [favicon acquisition, storage and validation](FAVICONS.md) for the 218-unit-test
build/lint results, 11 selected local WebView/UI cases, two separate GitHub/ChatGPT
live/restart checks, screenshot coverage, cache limits and provider limitations.


## Settings retention audit (2026-11-18)

An isolated candidate based on `22934d3` fixes two settings-retention paths:
legacy search-engine selections without an automatic-region flag keep their
manual web/AI choices; download-folder grants are released only after saving
succeeds and are retained while selected by the normal workspace. Private-only
replacement grants can still be released when no longer selected.

`SettingsPersistenceTest` checks all 36 `BrowserSettings` fields against raw
shipped preference keys, disk reopening, concurrent unrelated updates, cleared
nullable/empty values, unknown keys and seeding markers. Its legacy search tests
failed before the fix on API 26 and 35, then passed. Download-folder tests cover
write failure, release ordering, reselecting the same folder and private/normal
separation.

The JDK-17 Wrapper passed all 233 Play Debug unit tests with zero failures,
errors or skips, Play Debug/Release lint (zero errors, 96 warnings each), and
Debug/main-test APK assembly using `--no-parallel`:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel
ANDROID_SERIAL=emulator-5590 ./gradlew :app:connectedPlayDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.takeruf.nagi.DownloadLocationSettingsUiTest,com.takeruf.nagi.CommandBarSettingsUiTest,com.takeruf.nagi.SettingsNavigationUiTest#adaptiveDarkModeSettingAndSiteMenuUpdateLiveSplitAndSurviveRecreation' --no-parallel
```

All five selected UI cases passed with no failures or skips on dedicated
`Nagi_SettingsRetention_QA_20261118` (`emulator-5590`, API 36, WebView
133.0.6943.137). They cover cancellation/resetting of a saved download folder,
Command Bar choices, Activity recreation, live Split/draft retention and page
darkening across phone/light and tablet/dark states. Both download-location
cases also passed a direct-instrumentation screenshot rerun; the 411dp/light
and 1000dp/dark screenshots were visually inspected.

The folder UI test uses a synthetic URI. Actual document-provider grants,
physical/OEM devices, full instrumentation and Google Play update delivery
were not tested. The earlier reported Command Bar reset remains unreproduced;
these findings do not establish its cause. Compact evidence and the focused
patch are under ignored `artifacts/settings-retention-20261118/`. No version
bump or release action was performed.


## Command Bar read recovery (2026-11-19)

The reported update was clarified as 1.3.1 → 1.4.0, with Settings switches
returning to ON. A fresh locally signed 1.3.1/code-20 install on dedicated
`Nagi_CommandBar131Upgrade_QA_20261119` (`emulator-5592`, API 36) retained all five
OFF choices through process restart, an in-place 1.4.0/code-21 update and another
restart. Real Command Bar screenshots before/after the update showed only the
input with all suggestions hidden. This ordinary APK-replacement path did not
reproduce the reset; it is separate from Google Play delivery and the user's
physical device.

An independent injected-read-failure test found a matching model-state defect:
`IOException` produced empty preferences, enabling every category, and completed
the observer so later saved values were no longer received. Before the fix,
eight of ten API-26/API-35 test executions failed. Read recovery now retries
transient I/O after 500ms, including startup seed reads, without emitting defaults
or writing settings. Cancellation stops retries. Corruption and other unexpected
errors propagate; the ViewModel disables readiness and uses the existing error
screen while retaining its last settings value. A permanent I/O outage waits for
storage instead of pretending that the store is empty.

All six recovery cases pass on both API 26 and 35 (12 executions). They cover
startup failure, failure after valid settings, seed-marker reads, continued
outages, cancellation, and corruption/non-I/O failures. The isolated candidate
and original working tree both passed all 245 Play Debug unit tests, with zero
failures/errors/skips, and Debug/Release lint (zero errors, 96 warnings each).
The candidate also passed Debug and instrumentation APK assembly:

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel
ANDROID_SERIAL=emulator-5590 ./gradlew :app:connectedPlayDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.takeruf.nagi.CommandBarSettingsUiTest,com.takeruf.nagi.SettingsNavigationUiTest#adaptiveDarkModeSettingAndSiteMenuUpdateLiveSplitAndSurviveRecreation' --no-parallel
```

All three selected UI cases passed without failures or skips on dedicated
`Nagi_SettingsRetention_QA_20261118` (API 36, WebView 133.0.6943.137), covering
phone/light and tablet/dark Command Bar settings, recreation, retained live
Split/drafts and adaptive dark mode. These emulator tests did not inject storage
errors; read-failure evidence is from the separate JVM tests.

Evidence is under ignored `artifacts/commandbar-131-140-20261119/`. The actual
user-device cause remains unconfirmed. No version bump or release action ran.

## Reload, bottom notices and compact tab dragging (2026-11-23)

The dedicated API-36 `Nagi_CompactPanel_QA_20261118` emulator (`emulator-5588`,
WebView 133.0.6943.137) reproduced reload selecting native history before the
requested document committed. The first HTTP load returned to `about:blank` /
New tab; a subsequent pending load reloaded the previous page. A controlled
late blank-history callback also overwrote the requested URL. Three of the four
initial engine regressions failed before the fix; committed POST resubmission
already passed. This is local fixture/provider evidence, not a reproduction on
the user's physical device or the live Google Play website.

The final source passed all 251 Play Debug unit tests (no failures, errors or
skips), Debug/test APK assembly, and Play Debug/Release lint (zero errors and
96 warnings each). Seventeen selected instrumentation cases passed without
failures or skips:

- Six `ReloadNavigationEngineTest` cases: pending initial/next GET, blank-history
  callback, redirects, native committed-POST resubmission and retained Referer.
  Header input is controlled; the original request is retried rather than
  forwarding its headers directly to a redirect destination.
- Two `ReloadButtonUiTest` cases: actual toolbar/menu controls at phone/bottom/
  dark and tablet/top/light widths, retained selection/identity and a freshly
  rendered document after a committed reload.
- Two `BottomBrowserNoticeUiTest` cases: external-app and translation cards
  above the bottom toolbar or actual IME, top-layout restoration, wide Split,
  retained translation choice and the same live WebView/document/draft.
- Two `CompactTabDragUiTest` cases: top/light and bottom/dark sheet bounds,
  pointer tracking, cancellation without mutation and intended reorder.
- Existing whole-row reorder/pin/cancel, Split-pair drag and Favorite landing
  cases in `SidebarDragTest`, plus content-sized sheet and resize/draft/mode/
  reload cases in `CompactBrowserUiTest`.

Initial post-fix harness failures were corrected for a provider-omitted Referer,
a legitimate pre-URL state-reset sample, and clipped off-screen preview bounds.
The final runs above passed. Screenshots were visually inspected; logs, baseline
and final hashes and compact results are under ignored
`artifacts/parallel-browser-fixes-20261123/`. The full instrumentation suite,
physical devices and other WebView/OEM versions remain unverified. No version
bump, release build, tag, upload or publication was performed.

## Mouse clicks through non-modal notices (2026-11-23)

The supplied recording showed a translation-card click navigating a page link
under the card. A raw-window-event fixture reproduced a page click from the
card's inert title with a mouse; the touchscreen case passed before the fix.
`NativeSurface` now accepts generic mouse button events only for its own
device/down-time gesture, including a matching final release after `UP`.
Clearing ownership immediately at `UP` dropped that late-release page click;
the final implementation waits for the matching sequence to end instead.

All 27 selected API-36 emulator cases passed in the final runs: four
`BrowserNoticeInputUiTest`, two `BottomBrowserNoticeUiTest`, seven
`HistorySwipeUiTest`, the nested/fractional/pane-targeted three
`BrowserScrollTest` cases, seven `PageTranslationUiTest`, and four
`OverflowMenuUiTest`. The input fixture checks inert areas, disabled controls,
one translation callback, dismissal, both release orders, zero underlying page
clicks/down events, and normal outside/subsequent page clicks. The translation
callback fixture does not download models or establish live translation quality.
Existing checks cover top/bottom/IME placement, wide Split and retained pages.

Debug/test APK builds, Play Debug/Release lint (zero errors, 97 warnings each),
and `git diff --check` passed. JVM and full instrumentation suites, physical
input hardware, the original live article and other OEM/WebView versions were
not rerun. The source video was inspected locally; frames, baseline/final logs
and Debug-signed parallel-APK metadata are in ignored
`artifacts/popup-input-20261123/`. The preview package remains
`com.takeruf.nagi.preview`; no release/publication or version bump is included.

## Single photo control in the background editor (2026-11-23)

The separate Choose photo button was removed. Photo opens the picker when no
photo is saved; switching from another style reuses a saved photo. Tapping an
already selected Photo opens the picker again. Canceling keeps the current photo
and style. The existing localized Choose photo label describes the picker action
to accessibility services. Import progress remains visible, and the photo storage
description is shown only in photo/import states. Private-mode import restrictions
and the stored-photo pipeline remain in place.

Both `NewTabAppearanceTest` cases passed at 1000 dp/light and 411 dp/dark
(four executions), with an additional wide visual check. This covers removal of
the duplicate control, picker launch and cancellation, reuse without launching a
picker, settings navigation/recreation, bounded EXIF-oriented import and retained
images after the source is deleted. Picker results are controlled through the
real activity-result contract; cloud-photo providers and physical devices are
not established by these fixtures. Phone/tablet editor screenshots were inspected.

Debug/test APK builds, Play Debug lint (zero errors, 97 warnings) and
`git diff --check` passed. JVM/full instrumentation suites and Release lint were
not rerun for this small UI change. Evidence and the Debug-signed parallel test
APK are under ignored `artifacts/photo-chip-20261123/`. No version bump or
publication is included.

## Compact preference and background editor (2026-11-24, local)

Appearance now offers Always off, With a physical keyboard (default), and
Always on for shared chrome spacing, menus and Command Bar suggestions.
Settings category width stays 236 dp and browser window/Split breakpoints do
not change. The background editor has a search-field preview, two-column mode
samples and grouped preset/HEX color controls; its existing photo import,
replacement, cancellation and saved-image reuse remain available.

Empty Command Bar input lists only the selected Space's open tabs. Explicit
search still includes other Spaces and prefixes those tab subtitles with their
Space name. The previous global empty list could show a second, identically
named blank tab from another Space even though the sidebar listed only one.
Different tab IDs remain separate even when their URLs match; no tabs or
workspace data are removed.

Play Debug JVM tests passed 257 cases with no failures or skips, including
mode defaults/unknown values, concurrent preference edits, disk reopening and
cross-Space suggestion behavior. Play Debug/Release lint each reported zero
errors and 97 warnings. Debug and instrumentation APK assembly passed. The
first integration build caught two stale `dimensions.keyboard` references in
the background editor after the shared field became `compact`; both were
corrected before the final successful source build.

On the dedicated API-36 emulator `Nagi_CompactPanel_QA_20261118`
(`emulator-5588`), 17 selected cases passed: CompactUiSettingUiTest (2),
HardwareKeyboardUiTest (2), CommandBarKeyboardLayoutUiTest (1),
CommandBarDropdownUiTest (4), CommandBarFaviconUiTest (2), OverflowMenuUiTest
(4), and NewTabAppearanceTest (2). The background cases ran at 1000 dp/light;
both passed again at 411 dp/dark (19 successful executions total). Screenshots
of both background layouts and compact Settings were visually inspected.
Controlled Android keyboard configurations cover automatic and forced modes;
these checks do not establish physical-keyboard/OEM behavior. Live WebView and
Japanese draft retention, including Split, passed during preference changes.
Photo results use the real picker contract with controlled test results, not a
live cloud-photo provider. The full instrumentation suite was not run.

The local debug APK `nagi-test-20261124-r6.apk` uses `com.takeruf.nagi.preview`,
launcher label Nagi Test, and unchanged 1.4.1/code 22. APK metadata and its v2
Android Debug signature were verified. Installing with `-r` retained both main
and preview package UIDs, and the preview cold launch reached the foreground.
SHA-256: `a96571e27ff1535764b66353a8b29ca7a7da36206b2aee9c360455705458ac61`.
Logs, screenshots and artifact metadata are in ignored
`artifacts/ui-refinement-20261124/`. No physical device, release upload, tag,
publication or version change was performed.

## Search layout choice, migration tip and AFPBB recovery (2026-11-24, local)

Command Bar settings now save Address bar (new) or Centered (previous), defaulting
to Address bar for existing/missing/unknown values. The new panel has a return
and a Dismiss tip action pinned below its scrollable results. Explicit layout
choices and dismissal suppress the migration tip persistently; Settings retains
the selector. Changing layout keeps the same editor node, text, selection,
focused suggestion and InputConnection. It does not rebuild the live page.
Centered placement uses the safe area above the IME, independently of the
browser toolbar's top/bottom choice and compact spacing. Five added labels are
present once in each of the six locales. No analytics collection was added.

Play Debug JVM tests passed 261 cases without failures/errors/skips, including
layout/dismissal persistence, all-field concurrent settings retention and
canonical main-document URL comparisons. Debug/test APK assembly and Play
Debug/Release lint passed (zero errors and 97 warnings each). The final input
placement follow-up was checked again with assembly and both lint tasks.

On dedicated API-36 `emulator-5588`, the final 13-case UI run passed:
CommandBarLayoutUiTest (2), CommandBarDropdownUiTest (4),
CommandBarSettingsUiTest (2), CommandBarMotionUiTest (2),
CommandBarReducedMotionUiTest (1), CommandBarInputUiTest (1) and the TLS/image/404
case from PageErrorUiTest (1). The layout cases use 411 dp/light/bottom and
1000 dp/dark/Split, covering touch and Tab/Enter return actions, current text
selection at activation, candidate selection, compact spacing, persistent
choice/dismissal, empty suggestions and retained live WebViews/Japanese drafts.
Native InputConnection Japanese, Chinese and Korean cases each passed in both
ANCHORED and CENTERED modes (six further executions). Screenshots of both
layouts and the pinned actions were visually inspected.

The initial layout checks found that moving the field between separate
composable call sites collapsed the selection on a phone bottom-to-center
switch. A stable two-child Layout now changes placement without recreating the
field; both cases passed afterward. The tablet assertion was also corrected to
compare selection at button activation, after ordinary Tab focus movement.
The first bottom-motion case ran in a wide window (where bottom bars are
inactive); the final run used phone width and passed both directions and reduced
motion. No case was skipped in the final selected runs.

An explicitly opted-in live Nagi-engine check first reproduced the AFPBB bare
HTTPS timeout while a direct www control rendered the site. Accepting WebView's
canonical root slash in the current-document check fixed the skipped recovery;
both mobile and desktop live cases then reached the www site with no page error
and an AFPBB title (two further executions). Certificate cancellation and normal
validation of the new www navigation remain enforced. See
[page-error recovery](PAGE_ERRORS.md#bare-https-host-recovery). There were 21
successful final instrumentation executions in total. These selected emulator
and time-sensitive live results are not a full instrumentation suite or a
physical-device claim.

The local parallel-install debug APK `nagi-test-20261124-r7.apk` uses
`com.takeruf.nagi.preview` / Nagi Test, with unchanged 1.4.1/code 22. Its APK
metadata and v2 Android Debug signature were verified. An in-place QA install
preserved main/preview UIDs, and a cold launch reached the foreground.
SHA-256: `bcd46f67910c89e9c455f73b28cb8162a8d585c4606d0a5644e304a982397c19`.
Logs, inspected screenshots and compact evidence are retained in ignored
`artifacts/command-layout-20261124/`. No release upload, tag or publication was
performed.

## Binary design and compact switches (2026-11-24, local)

Command Bar now exposes Use the new design as a switch (on = anchored,
off = centered). Appearance exposes Compact view as a switch showing the
effective spacing. Its untouched AUTO default still follows physical keyboards;
a manual toggle saves explicit ON/OFF. Existing saved layout/spacing values,
new-design default and migration-tip dismissal remain intact. No preference
keys, defaults or persistence mappings were changed for this UI follow-up.
The obsolete popup choices were removed, and the new title has six-language
resources.

Debug/test APK assembly, Play Debug lint (zero errors, 97 warnings) and
`git diff --check` passed. On dedicated API-36 emulator-5588, the existing two
CommandBarLayoutUiTest and two CompactUiSettingUiTest cases all passed at
411 dp/light and 1000 dp/dark, including Split. They use the real switches and
check checked states, initial keyboard-following behavior, persistent manual
overrides, Settings re-entry, saved layout, tip dismissal, 236 dp category width,
and retained live WebViews/Japanese drafts. Phone/tablet Settings screenshots
were visually inspected. No new tests were added. JVM, Release lint, the full
instrumentation suite, live-provider checks and physical devices were not rerun
for this display/control-only change.

The parallel debug APK is `nagi-test-20261124-r8.apk`, com.takeruf.nagi.preview /
Nagi Test, unchanged 1.4.1/code 22. APK metadata/v2 Android Debug signature,
in-place coexistence with preserved package UIDs, and cold foreground launch
were verified. SHA-256:
`bfb3179ce10da8834f39e94f0da0d1a8c02ad6ec182d408bab53fb8d483db8ae`.
Evidence is in ignored `artifacts/design-toggle-20261124/`. No release action
was performed.

## Adaptive settings, Space history, phone search, media and pane drops (2026-11-24, local)

Theme and Compact interface use current-value/chevron menus with three choices
and a checked current option. Compact keeps AUTO as its default and offers AUTO
again after explicit OFF/ON overrides. Use the new design remains an on/off
switch. The collapsed sidebar shows the current Space with a picker for the
others, at 52dp with compact spacing or 72dp otherwise. Horizontal Space swipes
retain the phone tab sheet; explicit selection, Back and close still dismiss it.

History recording, display, removal and Command Bar candidates are scoped to
the originating/selected Space. Room v4 preserves orbit.db, IDs and timestamps;
older shared visits stay once in Personal or the first existing Space, without
being copied to every Space. Favorites remain shared. See [HISTORY_SPACES.md](HISTORY_SPACES.md).

On phones the new search design fills the safe viewport above the IME and moves
the touched field to the top over 200ms, reversing on dismissal. Keyboard
shortcut entry and zero-duration animation are immediate. The resting bottom
address-bar preference, old centered design, wide Split dropdown, editor
text/selection and retained background WebViews remain supported.

Completed system PiP returns the resumed video presentation to fullscreen.
Native holders declare their current surface owner and keep one child, avoiding
restoration of a video over another live tab. The regressions distinguish
completed entry, canceled entry, playback stop and finishing tasks.

Collapsed wide-sidebar tab icons support touch-hold and primary-mouse dragging
for insertion, combining standalone tabs and page Split creation/replacement.
Saved pairs move together; cancellation and a resize below 600dp clear the drag.
Favorites dropped into an existing pane open there and focus that side while
retaining its partner's live WebView and draft. On a single page, the central
60% opens in the current tab; each 20% edge atomically creates, inserts, pairs
and selects a new tab. The shortcut's identity, editable fields and ordering
remain unchanged; ordinary favicon caching is allowed. See [FAVORITES.md](FAVORITES.md).

Play Debug's complete JVM suite passed 280 tests without failures, errors or
skips, including four Favorite pane transaction cases, all 22 video-policy
executions on API 26/35, and three v3 history migration cases. Debug/test APK
assembly and Play Debug/Release lint passed; each lint report has zero errors
and 97 warnings. The final test-only mouse-cancellation update rebuilt both
Debug APKs. Six-locale resource checks and git diff --check passed.

Staged selected UI runs on dedicated API-36 emulator-5588 (WebView 133) cover 62
distinct cases; each case's final execution passed. They include VideoUiTest
(14), PageVideoCompatibilityTest (4), phone/wide Command Bar dropdown (5), motion
(3), reduced motion (1), layout (2), keyboard layout (2), CJK input (4), Settings
navigation (3), Appearance (2), Compact UI settings (2), localization (6), Spaces
(3), scoped history (2), private lifetime (1), passkey dispatch (4), collapsed
sidebar drag (2) and Favorite pane drag (2). Coverage includes 411dp/light and
1000dp/dark, Split, physical-keyboard policy, IME composition, retained live
WebViews/Japanese drafts and both touch/mouse cancellation. Phone search,
menus, collapsed rail, pane drops and PiP screenshots were visually inspected.
These were staged runs as changes landed, not 62 executions against one final
APK or a full instrumentation suite. The final four drag cases all passed
against the final production source.

Initial harness failures were corrected without relaxing product invariants:
optional schema indices, editable text versus placeholders, obsolete phone
Split grouping, width prerequisites, asynchronous sheet dismissal, visual-
viewport geometry, and selection of the resumed non-finishing Activity.
The engine-name CJK test now opens the phone tab sheet to reach Settings.
Compose ui-test 1.10.1 routes mouse CANCEL differently from DOWN/MOVE/UP; the
shared test helper clears its button state and sends native cancellation to
the original Compose touch stream. Favorite comparisons allow only normal
favicon enrichment; editable fields/order remain strict.

The passkey probe confirms native credential-provider dispatch and the exact
origin tuple, including Chromium's optional root slash. Its synthetic provider
is debug-only and enabled on API 34+. Both provider settings were restored and
read back. Actual external-provider selection UI, QR and account authentication
remain unverified/unresolved. No production approval or trust gate was bypassed.
See [PASSKEYS.md](PASSKEYS.md).

The parallel-install debug APK is `nagi-test-20261124-r10.apk`,
`com.takeruf.nagi.preview` / Nagi Test, unchanged 1.4.1/code 22. APK metadata,
v2 Android Debug signature, in-place coexistence with unchanged package UIDs
and a cold foreground launch were verified.
SHA-256: `5a79b572a0e4604601bead974fd8a2b74607726a7c19a8090b7cba5062f62871`.
Evidence, inspected screenshots, source/artifact metadata and the per-case
staged UI result index are retained in ignored `artifacts/collapsed-drag-20261124/`,
with earlier stage logs in `artifacts/choice-menus-20261124/`,
`artifacts/phone-search-20261124/` and `artifacts/passkeys-20261124/`.
Source is the dirty working tree at b1685db. Physical devices, arbitrary live
sites/providers and release availability are separate and were not established.
No tag, upload, rollout or publication occurred.

## Favorite drag preview and source visibility follow-up (2026-11-24, local)

The Favorite-only edge/center/edge targets added in r10 produced a narrow
column-shaped Split preview. Favorite drags now use the same equal left/right
halves as tab drags on a single wide page; either half creates and focuses a
new adjacent tab. An existing Split still opens the Favorite in the actual
destination pane and retains its partner. The original Favorite tile stays
painted during dragging and landing, while a separate preview follows the
pointer. Bookmark identity, editable fields and order remain unchanged.
This supersedes the central-60%/edge-20% behavior recorded above for r10.

Focused Play Debug unit tests passed 12 cases (FavoritePaneDropTest 4,
TabSplitDragStateTest 5, FavoriteDragStateTest 3). Debug/test APK assembly and
Play Debug lint passed with zero errors and 97 warnings. The final test APK
was rebuilt after adding the touch half-width regression.

On dedicated API-36 emulator-5588, all seven selected UI cases passed:
FavoritePaneDropUiTest (3), CollapsedSidebarDragUiTest (2), and the existing
SidebarDragTest Favorite mouse-reorder and touch-landing cases (2). Tests cover
both equal-half destinations with touch/light and mouse/dark, absence of the
third region, rendered source-tile pixels while held, cancellation, saved
shortcut fields/order, unfocused existing Split panes, retained partner
WebViews/Japanese drafts and the 599dp boundary. Left/light and right/dark held-
drag screenshots were visually inspected. Full unit/instrumentation suites,
Release lint, actual sites and physical devices were not rerun for this focused
UI follow-up. git diff --check passed.

The parallel-install debug APK is `nagi-test-20261124-r11.apk`,
`com.takeruf.nagi.preview` / Nagi Test, unchanged 1.4.1/code 22. Metadata and its
v2 Android Debug signature were verified. Evidence, hashes, check logs and
inspected screenshots remain in ignored `artifacts/favorite-two-pane-20261124/`.
SHA-256: `4294b895f8e3cca20dddce7ef3c3c7d63302618b9e36d35e03701dc84328ccc9`.
In-place QA installation preserved all package UIDs, and a cold launch reached
the preview foreground Activity. Source remains the dirty working tree at b1685db; no release action occurred.

## Compact Chrome-style page menu (2026-11-24, local)

The compact page menu uses a right-aligned popup overlapping the actual bottom
toolbar by 12dp, 72% of the app-window width up to 280dp, with an 8dp right gap and 24dp
corners. Its scrolling area respects system bars and the toolbar, with a 640dp
cap. Back, Forward, Pin/Unpin and Reload stay fixed in a four-icon row at the
bottom. Each button stays square at the shared menu row height (48dp normally,
36dp compact), without horizontal stretching. The list above can scroll without
moving or hiding these four controls. New tab, History and Settings remain
ordinary text rows. There is no separate navigation footer, dimmed sheet,
handle or extra Close button. The visible bottom trigger, outside taps and
Android Back dismiss the popup. Home and direct tab Close controls remain.

JDK-17 side-by-side Debug/test APK assembly and Play Debug/Release lint passed
(zero errors; 98/97 warnings). The fixed-footer revision passed six selected UI cases on
dedicated API-36 emulator-5588 / WebView 133.0.6943.137, with no failures or skips:

- `phoneMenuKeepsChromeWidthAndFourFixedBottomActions`: 320dp/top/light,
  411dp/bottom/dark and 360x540dp short-window proportions; all four buttons are
  48dp square, at the bottom and stationary/visible after scrolling to Settings.
- `phonePopupClosesFromTriggerOutsideTapAndBack`: WindowManager taps on the
  bottom trigger and outside the popup, plus Android Back, with one fixture
  request and unchanged tab selection/count and live drafts.
- `phoneHomeAndMenuKeepTabIdentityAndSimplifyTabRows`: Pin/Unpin, Settings,
  History, Home and the direct tab controls through the popup.
- `bottomChromeToolbarUsesOneRowAndKeepsNavigationAndPageActions`: narrow
  toolbar bounds, actual Back/Forward through the restored footer and tab changes.
- `ReloadButtonUiTest#compactBottomMenuReloadKeepsPendingPageAndSelectedTab`:
  pending and committed native reload through the fixed Reload button.
- `savedSplitUsesOneSelectedPageInCompactAndRestoresBothLivePagesWhenWide`:
  compact/wide boundaries, themes, saved pairs and the same live drafts.

The earlier popup work corrected trigger callbacks to toggle instead of always
opening. Its dismissal tests were also corrected to use WindowManager taps and
wait for popup focus before sending Back. Those corrections remain in the final
passing tests. Evidence for that revision remains under ignored
`artifacts/chrome-popup-footer-20261124/`.

After adding the 12dp toolbar overlap, the first four-case run exposed an
incorrect whole-toolbar overlap in the top-address layout: clipped bounds of
the zero-sized popup host lost its origin. This also let a native trigger tap
hit Reload. Preserving the host origin and translating the actual toolbar
bounds into popup coordinates corrected both failures. The final build and
Debug/Release lint passed again with the same warning counts. Four selected
cases were rerun and all passed without failures or skips: menu geometry/fixed
actions, native dismissal, Home/tab identity, and saved Split restoration.
The geometry test measures screen coordinates across both popup and Activity
windows, asserting 12dp overlap for 320dp/top/light, 411dp/bottom/dark and
360x540dp/bottom/dark. Light/dark and scrolled-footer screenshots were visually
inspected. `git diff --check` passed. Final source/APK hashes, logs and screenshots
are in ignored `artifacts/chrome-popup-overlap-20261124/`; the initial failing
logs remain there as well. The separate Back/Forward and pending-reload cases
listed above were not rerun after the placement-only correction.

Unit tests, the full instrumentation suite, physical devices and live providers
were not rerun for this UI update. No version or release action changed.

## Compact five-action footer follow-up (2026-11-24, local)

The fixed row now contains Back, Forward, Copy link, Share and Reload. It has
no Pin button or duplicate Copy/Share text rows. The five buttons stay square
and shrink equally in narrow popups, retaining the existing width and 12dp
toolbar overlap. The first geometry run found rounding squeezed the last
button by two pixels at 320dp. Dividing the available whole pixels before
converting to dp corrected the actual layout; the assertion was unchanged.

JDK-17 side-by-side Debug/test APK assembly and Play Debug/Release lint passed
(zero errors; 98/97 warnings). All eight selected UI cases passed on the final
APK on dedicated API-36 emulator-5588: five CompactBrowserUiTest cases covering
five-action geometry/scrolling, Home/tab identity, native dismissal, toolbar
navigation and saved Split restoration; the pending-reload case; and both
AddressActionsUiTest cases covering wide/narrow pane actions and Split copying.
The geometry case covers 320dp/top/light, 411dp/bottom/dark and 360x540dp/bottom/dark.
Screenshots of these layouts and the scrolled fixed row were visually inspected.

The Home/menu case checks actual clipboard contents and captures the Android
share chooser intent, including the URL, title and MIME type, while intercepting
its launch. It verifies disabled Copy/Share controls on the new-tab home. It
does not establish interaction with the external system chooser or a recipient.
Unit/full instrumentation suites, physical devices and live sites were not run.
No version or release action changed. `git diff --check` passed. Final results,
source/APK hashes, screenshots and the initial failing run remain in ignored
`artifacts/chrome-popup-five-actions-20261124/`.

## Wide sidebar tab actions (2026-11-25, local)

Wide sidebar tab rows omit the separate three-dot button, matching the compact
tab sheet. Direct Close controls keep their previous sizing and visibility;
secondary-click menus, accessibility actions and drag destinations remain.
JDK-17 side-by-side Debug/test APK assembly and Play Debug/Release lint passed
(zero errors; 98/97 warnings). Four selected UI cases passed on dedicated
API-36 emulator-5588: SidebarDragTest hover/secondary-click, Split grouping,
row reorder/pin/cancel, and CompactBrowserUiTest Home/menu/tab identity.
Light/dark hovered-row and narrow-sidebar Split screenshots were inspected.

The first Split case timed out at an obsolete width check below 450 pixels.
The configured 220dp sidebar is 577.5 pixels at the QA device's density of
2.625. The test now asserts 220dp converted at the actual density, within one
pixel, and passed on rerun. The other three cases passed initially. The test
APK and Debug lint were rerun after this test-only correction. Unit/full
instrumentation suites and physical devices were not run. No version or release
action changed. `git diff --check` passed. Logs, results, hashes and screenshots
remain in ignored `artifacts/sidebar-without-ellipsis-20261125/`.


## Download cancellation cleanup (2026-11-26)

The native HTTP result distinguishes acceptance, explicit cancellation and
failure. Cancelling or dismissing the confirmation closes only a page-opened
tab that has never committed a document. Transactional close returns to its live
opener and saved Split pair; a newer selection, manually created tab, existing
document and failed enqueue remain protected. Generated exports keep their
source document.

Code-25 validation passed 299 unit tests and Debug/Release lint (zero errors,
97 warnings each). The 17-case WebView run passed 16; the generated-download
completion notification timed out during the interrupted combined run and
passed its isolated rerun. The preceding 31-case run passed 30, with the HTTP
case failing on multiple DownloadManager rows; fixture isolation now ignores
pre-existing IDs. Four focused cancellation cases also passed at phone width
(1080x2400 / 420 dpi). See [release verification](RELEASE_1.6.1_VERIFICATION.md) for
phone checks, signed artifacts and publication status. These are selected
emulator checks, not the full instrumentation suite or physical-device proof.

# Liquid Glass Android experiment

## Status: on hold, 2026-11-30

Saved on local branch `experiment/liquid-glass-20261130` at the user's request.
Further implementation, merge and distribution are on hold. The separate
`release/1.7.0` preparation (version 1.7.0/code 28 and its Play notes) is excluded
from this experiment commit. Recorded APKs below were built with that local
version preparation present; this branch retains the base 1.6.3/code 27 metadata.
Existing APKs, screenshots and verification logs remain under ignored `artifacts/`.

This local development experiment ports parts of the material shader and
Alert/Menu component definitions from
[robinWongM/liquid-glass](https://github.com/robinWongM/liquid-glass/tree/c87b06546329bc25f71a019664d728731d44813b)
to Android AGSL. The upstream React/WebGPU package needs Chromium 157+ and
cannot directly style Nagi's native Compose controls. Kotlin/Compose and AGSL
implement the port; the npm package is not running inside WebView. The complete
WebGPU material calibration and animation system are not reproduced.

## Build and scope

With JDK 17 and SDK 36:

```sh
./gradlew :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest -PnagiLiquidGlass=true --no-parallel
```

The debug-only flag enables a separate `com.takeruf.nagi.glass` / **Nagi Glass**
application. Do not combine it with other diagnostic package flags when using
this documented package name. It has its own empty workspace and site data;
the normal app and Nagi Test are separate. The current version values are
inherited without a release bump. No release action is part of this experiment.
Ordinary Debug and all Release variants retain the normal materials and layout.

The expanded experiment applies the port across native application surfaces:

- Address fields, their toolbars, compact navigation, bottom-address toolbar
  and Split title strips.
- Wide sidebar, sidebar address field, Favorites, selected/tab-sheet rows and
  compact tab sheet; existing drag targets and previews retain their controls.
- Page menu and all shared overflow menus, including Theme/Compact choices,
  tab/Space/Favorite actions, translation and blocking menus.
- Settings categories and segmented rows, customization pages and app-owned
  confirmation/editor dialogs.
- New-tab search/resume panels, Command Bar/dropdown and its phone input,
  history panels/rows, Find and shared browser-notice cards.
- App-owned download and site-permission alerts, including their existing
  cancellation, dismissal and permission callbacks.

Native Material controls retain hit targets, focus, selection, indication and
accessibility semantics. Color swatches and preview diagrams retain their real
colors. Android-owned IME, file/permission/account pickers and text-selection
toolbars keep the platform presentation. Website documents retain site styling.

## Alert and Menu component mapping

The component geometry comes from the same pinned upstream revision's
`src/glass/alert.tsx`, `src/glass/menu.tsx` and `src/glass/platform/ios26_5.ts`:

- Alerts use a 320dp maximum width, 34dp corner radius, 30dp content side inset,
  16dp action inset, 8dp gap and 48dp capsule actions. Typography is 17sp for
  titles/actions and 15sp for messages. Actions appear Cancel/Confirm when both
  labels fit; longer labels stack Confirm/Cancel. Preferred actions use the
  upstream blue, destructive actions its red, and other actions neutral fills.
  Destructive confirmations focus Cancel. Disabled confirmation remains disabled.
- Alert entrance uses the upstream critically damped 1.2-to-1 spring
  (stiffness 522.3503), with light/dark dim amounts 0.2/0.48. Native IME insets,
  bounded scrolling and large text are retained. Editors with their own scroller
  keep that scroller instead of nesting another one.
- Menus use a 250dp width, 32dp outer radius, 10dp inset, 17sp labels, 17dp icons
  centered in 24dp slots, upstream label/icon offsets and a 520dp height cap.
  Nagi's compact mode uses 230dp width. Existing 48dp touch and 36dp compact
  minimum targets replace upstream's fixed 42px rows; accessibility font scaling
  increases row height and padding. Existing menu order, actions and compact
  browser footer controls remain available.
- Settings toggles follow `src/glass/toggle.tsx`'s 63x28 track, 37x24 capsule
  thumb and 2dp inset, with a 64x48 native target and the existing row semantics.
  Editor fields keep native TextFieldState/IME handling and share a neutral,
  24dp capsule treatment, including visible focus and validation states.

Native fonts, ripple/focus feedback, anchoring and callback/dismissal timing
remain Compose implementations. The upstream WebGPU menu morph, pointer-slide
selection and delayed closing animation have not been ported. These are concrete
remaining differences, so this experiment is not a pixel-identical direct import.

## Rendering and limits

- Android 13/API 33+ uses RuntimeShader. Older Android versions use a themed
  translucent surface. The minimum app API remains 26.
- The sphere profile, negative inner/positive outer refraction, size-dependent
  heights/blur, neutral face colour matrix/fill and 1dp directional rim follow
  the upstream shaders and IOS26_5 recipe. Analytic rounded rectangles, bounded
  25-tap Gaussian sampling and SDR output replace the WebGPU SDF/mip pipeline.
  This is a partial recipe adaptation, not its complete calibration. See the notice.
- Toolbars now reserve their normal page area, correcting the first prototype's
  obscured page edges. Their material uses a clamped adjacent page-edge sample.
  Split keeps independent live page textures. Menus/alerts sample the real
  Activity window, including settings controls, in aligned screen coordinates.
- A visible native page is drawn into a memory-only bitmap at at most 5 Hz and
  512 pixels on its longest edge. A focused source is shared by its controls.
  The shader samples it in screen coordinates across Activity/Dialog/Popup windows,
  never captures its own controls and never reads a hidden tab. Textures clear
  when the surface hides or the Activity stops; nothing is saved or sent.
  Rapid scrolling can lag. Video, protected content and WebGL/Canvas can differ
  in software WebView captures. GPU/physical-device fidelity is unverified.
- Native panels outside webpage bounds use a shared, theme-colored gradient
  environment on a quiet neutral backing plane. Accent glows follow the current
  Space/light-dark palette at low opacity without changing saved colors or choices.
- Native menus/alerts use asynchronous PixelCopy of the visible main Activity
  window, at up to 10 Hz and 768 pixels on its longest edge. Their own separate
  windows are excluded, preventing self-capture. Capture is UI/lifecycle scoped,
  memory-only, and stops on dismissal or Activity stop. Other overlay windows
  are not part of this source; nested dialogs are not a complete compositor.
- New-tab search/resume materials sample the saved solid/gradient/photo
  background with matching crop and scrim. Photo decoding runs off the UI thread,
  bounded to 512 pixels. These textures exclude foreground controls to avoid
  recursive captures. Reader/error screens use the shared environment.

## Validation

Record executed builds/checks and inspected phone/light and tablet/dark/Split
captures separately from signed/store/physical-device claims. Generated output
belongs under ignored `artifacts/liquid-glass-20261129/` (initial prototype) and
`artifacts/liquid-glass-full-20261129/` (expanded experiment).

### Initial prototype result, 2026-11-29

JDK 17 / SDK 36; dedicated read-only `Nagi_Auth_QA`, `emulator-5588`, API 36:

- Experimental Debug and instrumentation APK assembly passed. All 314 Play
  Debug unit tests passed without failures/errors/skips. Debug/Release lint
  passed with zero errors and 100/99 warnings respectively. `git diff --check`
  passed. The pre-existing version preparation and Play notes were preserved.
- Five selected experimental UI cases passed in their final executions across
  staged runs: the new `LiquidGlassUiTest` and `CompactBrowserUiTest`'s saved
  Split, keyboard/footer, bottom-toolbar actions, and Home/menu cases.
  The new case requires a real page's red-to-blue change to reach the field,
  independent red/blue Split textures, and the same live document/Japanese
  draft across phone/light, bottom-address/dark and tablet/dark layouts.
- Two comparison UI cases passed with `nagiLiquidGlass` absent and
  `nagiSideBySide=true`: bottom-toolbar actions with the original page-external
  layout assertion, and saved Split restoration. This comparison is a separate
  `com.takeruf.nagi.preview` build, not the delivered experimental APK.
- Phone/top/light, phone/bottom/dark and tablet/Split/dark screenshots were
  visually inspected. APK metadata, v2 Android Debug signature and the exact
  SHA-256 match between the delivered and installed/tested glass APK were
  verified. The artifact is `nagi-glass-20261129.apk`, `com.takeruf.nagi.glass`,
  inherited **1.7.0 / code 28**, from the working tree based on `da9111c`.
  SHA-256: `d24b9fe2089ba385fd8f20c45a03d2668b8fa3ef51b68c21303d633584fbfc59`.

Initial runs exposed an off-main-thread title read in the new test harness and
the existing bottom-toolbar test's page-external geometry assumption. The
harness now reads on the UI thread. The geometry case explicitly checks the
experimental overlay when enabled and retains the original assertion otherwise;
both configurations passed. Initial logs and final results remain in artifacts.
The full connected suite, API 26–32 fallback, physical devices, arbitrary live
sites and video/GL fidelity were not tested. No tag, upload or publication ran.

### Expanded component result, 2026-11-29

The expanded port restores normal page space below/above toolbars and adds the
shared environment, new-tab background sampling, native panels and component
mapping described above. The initial prototype's overlay statement is historical.
JDK 17 / SDK 36 and the same dedicated read-only API 36 emulator were used.

Selected instrumentation checks exercise actual WebViews, phone/light and
tablet/dark/Split, page updates while a menu holds focus, retained live documents
and drafts through Settings, CJK editor composition, Command Bar/IME geometry,
Favorite editing, menus at large font sizes, download cancellation and a denied
microphone request followed by successful retry. New alert checks cover source
width, capsule dimensions, Cancel/Confirm order, destructive cancellation,
stacked long labels and disabled confirmation.

Intermediate failures are retained with their logs in the expanded artifacts:

- A native-IME/frozen-Compose-clock measurement race in the Command Bar test
  required waiting for stable geometry before its original strict assertions.
- A reentrant dialog measurement and nested vertical scrolling were fixed by
  removing an unnecessary constraints layout and retaining editors' own scroller.
- Large-font menu rows needed growing padding/minimum targets, and redundant
  Cancel/Block content descriptions were removed from already-labelled buttons.
- Final screenshot review found native shadows drawn over the glass material,
  leaving a rectangular interior patch. Glass surfaces and overflow menus now
  draw the shadow outside/before the shader and suppress the inner native shadow.

Final experimental assembly, all 314 Play Debug JVM tests (no failures, errors or
skips), and Debug/Release lint passed. Lint has zero errors and 102/101 warnings
respectively. These are debug development artifacts, not release-signed builds.

The expanded artifact is `nagi-glass-full-20261129-r4.apk`, package
`com.takeruf.nagi.glass`, label **Nagi Glass**, inherited **1.7.0 / code 28**,
from the working tree based on `da9111ca1fd0d7ef1d0db543bc7f66a66a41866f`.
SHA-256: `f0788112f7806393ad395014fafc5784e55b4fc635f6331f4e3735a0c659739d`.
Its Android Debug v2 signing certificate SHA-256 is
`623f25e9ec57d3d339eff16af24ffa21a8807fa1046d7d024846032546b38565`.
The installed/tested APK's SHA-256 exactly matches that artifact.

Nine focused UI cases passed on the final shadow-corrected APK in two sequential
runs (`shadow-alert-ui.log`: 2; `shadow-menu-ui.log`: 7). These cover both alert
cases, all four overflow-menu cases, cancelled download, actual Settings/editor/
page-menu navigation with a retained WebView, and microphone denial/retry.
The shadow patch was also confirmed absent in the final alert screenshot.
Other live Split/texture, CJK, Command Bar, Favorite, download-Back and compact
geometry cases passed on earlier component builds; this is not a full connected
suite run on the final artifact.

Two comparison cases passed with `nagiLiquidGlass` absent and
`nagiSideBySide=true` (`comparison-ui-final.log`): expanded Settings navigation
with retained live Split and the bottom toolbar's navigation/page actions.
This comparison preceded the final experiment-only shadow ordering adjustment;
its non-experimental rendering branch is unchanged. Final source diff checks
passed, and the pre-existing version preparation and Play notes were preserved.

The full connected suite, API 26–32 fallback, physical-device/GPU fidelity and
arbitrary live providers remain unverified. There was no release/tag/upload.

### Whole-appearance refinement, 2026-11-29

Feedback on the expanded prototype identified overall material/visual roughness.
The refinement changes these specific relationships rather than merely adding
more glass surfaces:

- The backing plane is neutral in both themes, with low-opacity Space accents.
  The earlier strong coloured backdrop no longer washes over Settings and alerts.
- The inner refraction sign, size-dependent heights/blur, neutral face response
  and thinner rim follow the pinned IOS26_5 recipe. A bounded Gaussian kernel
  replaces sparse taps. Smooth procedural environments bypass that filter;
  photos and captured UI retain it. The phone search backing plane paints the
  shared environment directly, while its controls remain material surfaces.
- Native menus and alerts sample the actual Activity window via PixelCopy,
  including Settings content. A new instrumented check changes a real native
  background from red to blue and requires the separate Dialog's glass to follow.
- Settings use joined groups and subtle inset separators. Address chrome no
  longer draws two overlapping capsule rims. The compact footer has an inset
  capsule while preserving its reserved page area and native action targets.
- Toggle geometry and editor capsule treatment share the component system.
  Native input/IME state, focus, validation, existing callbacks and strings remain.
  Menu separators and fixed footer actions use the same neutral treatment.

An intermediate 19-case run passed 17 cases and exposed two issues: a 4dp menu
anchor discrepancy introduced by the footer inset, and a Command Bar closing
timeout during the batch. The footer now reports the visible material's bounds.
Unnecessary full-screen/smooth-environment filtering was also removed before
rechecking closing under the original timeout; its exact failure cause was not
established solely by that batch. Original failures are retained in
`artifacts/liquid-glass-refined-20261129/final-ui.log`.

The corrected candidate passed all 19 selected cases on its exact APK across two
sequential runs (`fixed-ui.log`: 2; `remaining-ui.log`: 17). Final screenshot review
then replaced the editor's outlined floating-label cutout with native filled
fields in the experiment; the original outlined field remains the normal branch.
This last visual adjustment is verified separately with the String/CJK and
TextFieldState/Favorite editor cases, rather than claiming another full 19-case
run on it.

Final refinement validation used JDK 17 / SDK 36 and the dedicated read-only
`Nagi_Auth_QA` / `emulator-5588`, API 36. Final assembly, 314 JVM tests (zero
failures/errors/skips), and Debug/Release lint passed, with zero lint errors and
100/99 warnings. Both final editor cases passed (`fields-ui.log`). Three normal
comparison cases passed (`comparison-ui.log`): Settings/live Split, CJK editor
composition and bottom-toolbar actions. That comparison preceded only the final
experiment-only filled-field adjustment; the normal branch retains outlined
Material fields. Final screenshots include phone/light, phone/dark editor and
alert, wide/dark/sidebar/Command Bar and live Split; these are emulator evidence.

Delivery: `artifacts/liquid-glass-refined-20261129/nagi-glass-refined-20261129.apk`,
**Nagi Glass**, `com.takeruf.nagi.glass`, inherited **1.7.0 / code 28** from the
uncommitted working tree based on `da9111ca1fd0d7ef1d0db543bc7f66a66a41866f`.
SHA-256: `8e57ac66153ccf330300d3d6d9b4023ecb53ab59ba6a0fab5ed1e99a6271b229`.
The delivered and installed/tested APK hashes match. Android Debug v2 certificate
SHA-256: `623f25e9ec57d3d339eff16af24ffa21a8807fa1046d7d024846032546b38565`.
The user-prepared version and Play notes were preserved. Full-suite/older-API,
physical-device, arbitrary-provider and complete WebGPU-calibration claims remain
out of scope; no release, upload, commit, push or tag was performed.

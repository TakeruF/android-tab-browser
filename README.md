# Nagi

A workspace browser for Android tablets and phones, built with Kotlin, Jetpack Compose, Material 3, WebView, Room, and DataStore.

![Nagi 0.1.1 in the light theme](docs/screenshots/readme-home.png)

## Download

<a href="https://play.google.com/store/apps/details?id=com.takeruf.nagi"><img src="docs/badges/google-play.png" alt="Get it on Google Play" height="90"></a>

[Website & download details](https://takeruf.com/nagi)

Google Play is the sole official distribution channel for new Nagi releases, starting with 1.1.1. Play handles installation and updates. GitHub hosts source code, version tags and release notes; existing APK releases are historical archives.

Existing GitHub/website APKs and Google Play use different signing certificates. Android may refuse an in-place switch; uninstalling removes app-private tabs, bookmarks, settings and site data. Do not uninstall assuming your workspace will migrate. See [distribution and migration](docs/RELEASING.md).

## Features

[Version 1.7.7](docs/releases/1.7.7.md) adds multiple
browser windows, improves keyboard behavior on compact screens and fixes
overlapping document titles in Google Docs in dark mode.
The [source release](https://github.com/TakeruF/android-tab-browser/releases/tag/v1.7.7)
is available. On 2026-12-29 Google Play showed 1.7.7 in review and 1.7.6 published.

Version 1.7.6 improves signed-in document downloads, site icons, external app
messages and keyboard navigation in Split. It adds shortcuts for History and
Home. See [1.7.6 notes](docs/releases/1.7.6.md).

Version 1.7.5 improves opening external apps from web pages and adds an
editable per-app allowlist in **Settings → General**. Google Play publication
was confirmed on 2026-12-19.
See [1.7.5 notes](docs/releases/1.7.5.md).

Version 1.7.4 shows links from copied text automatically, opens links from
Android text shares in a new tab, and fixes mouse link drag previews and drops.
The 100% Google Play production rollout was submitted for review on 2026-12-13.
See [1.7.4 notes](docs/releases/1.7.4.md).

Version 1.7.3 adds URL drag-and-drop destinations, keeps image-save actions
available on long press, unifies app/site dialogs, and preserves unsaved pages
until confirmation. It also improves download notification opening, private
browsing Favorites/design and Copy/Share controls. Google Play publication
was confirmed through the official production lifecycle on 2026-12-13.
See
[1.7.3 notes](docs/releases/1.7.3.md).

Version 1.7.2 adds current-page sharing and link copying in the address field,
Space-specific recent searches, and phone shortcut improvements. It also
improves external links, downloads and icon refresh continuity. Google Play publication
was confirmed through the official production lifecycle on 2026-12-13; this is
the observation date. See
[1.7.2 notes](docs/releases/1.7.2.md).

Version 1.7.1 improves stuttering during scrolling. Google Play publication
was confirmed through the official production lifecycle on 2026-12-06; this is
the observation date. See
[1.7.1 notes](docs/releases/1.7.1.md).

Version 1.7.0 adds copied-text/link suggestions, phone Favorites and pinned
shortcuts beneath search, a centered new-tab search field, and safer navigation
keys. Google Play publication was confirmed through the official production
lifecycle on 2026-12-03; this is the observation date. See
[1.7.0 notes](docs/releases/1.7.0.md).

Version 1.6.3 fixes a Claude sign-in popup issue, adds Android web-search handling, and improves touch Back and Back/Forward preview quality. Google Play publication was confirmed by the official production lifecycle on 2026-12-01; this is the observation date. See [1.6.3 notes](docs/releases/1.6.3.md).

Version 1.6.2: Made some improvements. Google Play publication was confirmed by the official production lifecycle on 2026-11-28; this is the observation date. See [1.6.2 notes](docs/releases/1.6.2.md).

Version 1.6.1 improves history previews and trackpad navigation, records in-page visits, unifies selection and permission dialogs, fixes microphone/download permission handling, and closes empty download tabs when cancelled. Google Play publication was confirmed by the official production lifecycle on 2026-11-27; this is the observation date, not the precise publication time. See [1.6.1 notes](docs/releases/1.6.1.md).

Version 1.6.0 refreshes the phone toolbar and page menu, adds a Home button, and simplifies tab rows. Google Play publication was confirmed by the official production lifecycle on 2026-11-26; this is the observation date, not the precise publication time. See [1.6.0 notes](docs/releases/1.6.0.md).

Version 1.5.0 adds a new search design, keyboard-aware compact spacing, Space-specific history and improved dragging and video behavior. Google Play publication was confirmed on 2026-11-25. See [1.5.0 notes](docs/releases/1.5.0.md).

Version 1.4.1 retains the 1.4.0 phone/keyboard improvements and fixes custom-settings retention. Google Play code 22 is published, confirmed by the release lifecycle API on 2026-11-19. See [1.4.1 notes](docs/releases/1.4.1.md) for scope, verification and release status.

Version 1.4.0 improves the phone UI and on-screen keyboard behavior, adds native
page-error screens, and improves theme-aware website icons. Google Play code 21 is published, confirmed by the release lifecycle API on
2026-11-19. See
[1.4.0 notes](docs/releases/1.4.0.md) for scope, validation and release status.

Version 1.3.0 added page zoom, pinned-tab/Split resume links, keyboard actions, category-based Settings and download improvements. The code-19 update included UI, Command Bar, download-folder and password-autofill changes with six-language notes and store copy. See [1.3.0 notes](docs/releases/1.3.0.md) for its historical scope and verification.

Version 1.2.0 adds a confirmed Spaces on/off setting, improves Android browser-picker recognition, and fixes a private-mode close crash. See [1.2.0 notes](docs/releases/1.2.0.md) for verification and release status.

Version 1.1.7 improves private-tab retention and requests keyboard learning suppression during private input. See [1.1.7 notes](docs/releases/1.1.7.md) for session limits and release status.

Version 1.1.6 prevents autoplaying page videos from opening a floating window when switching tabs. Videos started manually can still continue in a floating window. See [1.1.6 notes](docs/releases/1.1.6.md).

Version 1.1.4 adds a setting to avoid overlap with the in-display camera (off by default). See [1.1.4 notes](docs/releases/1.1.4.md).

Version 1.1.2 added automatic video pop-out when switching tabs, independent video settings, YouTube channel-video preview fixes, and removal of the manual pop-out button. See [1.1.2 notes](docs/releases/1.1.2.md). Play Console showed 1.1.2 active at 100% on 2026-11-03; the earlier [1.1.1 preparation](docs/PLAY_CONSOLE.md) and [verification](docs/RELEASE_1.1.1_VERIFICATION.md) remain dated records.

Version 1.1.0 adds on-device page translation, remembered target languages, same-tab link continuation, new-tab backgrounds, a mobile-view retry for rejected desktop Google sign-in, and Favorite/sidebar fixes. See [release notes](docs/releases/1.1.0.md) and [release verification](docs/RELEASE_1.1.0_VERIFICATION.md).

Version 1.0.0 adds narrow-window bottom navigation and a tab sheet, phone-style mobile sites, resize-safe pages and drafts, and empty blocked-ad container collapse. See [release notes](docs/play-store/release-notes-1.0.0.txt).

- Spaces with ordinary and pinned tabs and separate browsing history; shared Favorites and Bookmarks.
- A Command Bar for URLs, search, tabs, Spaces, and commands.
- Choose which suggestion categories the Command Bar lists in Settings → Command Bar; hiding Commands keeps their keyboard shortcuts working. See [Command Bar settings](docs/COMMAND_BAR.md).
- Standard search and “Ask ChatGPT” actions, selected with arrow keys and Enter or by touch/click. Questions and requests for explanations or comparisons, and input of at least 80 characters, prioritize ChatGPT. Explicit URLs and engine keywords take precedence.
- Resizable Split panes in windows at least 600dp wide, with saved left/right tab pairs retained during single-page narrow-window browsing, a resizable/collapsible sidebar, and drag-and-drop organization for tabs and pairs.
- Light, dark, and system themes with adjustable theme colors and selection contrast.
- Japanese, Chinese, and Korean IME composition, keyboard shortcuts, and mouse/trackpad scrolling.
- Video picture-in-picture when returning Home, plus draggable/resizable in-browser pop-out videos across tabs and Spaces. Both are independently configurable under **Settings → Video**, enabled by default.
- Find in page, remembered desktop/mobile display choices per website, HTTP downloads, page-generated Blob/data downloads (up to 32 MB), and the system document picker.
- Customizable new-tab backgrounds: solid colors, gradients, or a photo resized and stored on your device. Open the palette on a new tab or use Settings → Appearance.
- Camera photo uploads, native link/image drag, URL drop targets on pane address bars, and background-tab suspension with automatic restoration.
- Optional camera avoidance under Settings → Appearance: register the camera position and reserve an adjustable 0–64 dp margin only when the camera is on the left in landscape.
- Bookmark management, link/image context menus, site-data clearing, and Google Play-managed updates.
- Android password autofill and a manual retry action; suggestions depend on the selected system provider. See [availability and limits](docs/PASSWORD_AUTOFILL.md).
- Advertisement/tracker blocking with site exceptions and pause/resume for a visit, isolated private browsing, and Reader mode with adjustable text size; see [privacy, blocking, and Reader](docs/PRIVACY_READER_BLOCKING.md).
- On-device web page translation powered by [Google Translate](https://cloud.google.com/translate) through ML Kit. Open **… → Translate this page** to choose languages; download language models once, then translate offline. Includes automatic language detection, same-tab link continuation, optional always-translate rules, newly added text, and original-text restoration; see [page translation](docs/PAGE_TRANSLATION.md).
- Supported external app links with an optional launch-blocking setting, disabled by default.

See the supported behavior and limitations below, including WebView requirements and device-validation coverage.

## Build and run

Open this directory in Android Studio, sync Gradle, and run `app` on an Android 8.0+ tablet. Landscape is recommended; rotation and Android multi-window remain available.

- JDK 17
- Android SDK Platform 36; Android Studio/Gradle resolves the build tools
- minSdk 26 / targetSdk 36
- Included Gradle Wrapper

```sh
git clone https://github.com/TakeruF/android-tab-browser.git
cd android-tab-browser
./gradlew :app:assemblePlayDebug --no-parallel
adb install -r app/build/outputs/apk/play/debug/app-play-debug.apk
adb shell am start -n com.takeruf.nagi/.MainActivity
```

For a development APK that installs alongside the normal app, run
`./gradlew :app:assemblePlayDebug -PnagiSideBySide=true --no-parallel`.
It uses `com.takeruf.nagi.preview` and the launcher name **Nagi Test**, with its own
tabs, settings and site data. The flag affects Debug only; ordinary builds keep
their existing package/name. Use `-r` when updating an existing test install.

Set `ANDROID_HOME` or add `sdk.dir` to the Git-ignored `local.properties`. Debug development needs no release keystore; Release signing is configured separately outside Git. With multiple devices, use `adb -s <serial>`.

The development APK is `app/build/outputs/apk/play/debug/app-play-debug.apk`. Build the signed Google Play upload bundle with `./gradlew :app:bundlePlayRelease` (output: `app/build/outputs/bundle/playRelease/app-play-release.aab`). It contains no GitHub update transport, APK installer, install permission or update FileProvider. See [signing and release preparation](docs/RELEASING.md).

The legacy `github` source set remains for historical reproducibility and regression checks; it is no longer an official release channel. Local Debug builds use a separate signing identity and are not Play updates.

Privacy policy: [takeruf.com/nagi/privacy](https://takeruf.com/nagi/privacy), with English, Japanese, Korean and Simplified Chinese text. Spanish and French interfaces link to the English policy.

## Using Nagi

- Switch Spaces with the icons at the bottom of the sidebar. Edit a Space's name, color, and icon from its menu.
- Press `Ctrl L` to search URLs, queries, tabs, Spaces, and commands. Prefix input with `>` to show commands only.
- Suggestions and keyword searches use the selected common search engines. Initial choices are Google + ChatGPT, or Baidu + Qwen in mainland China. Your chosen combination persists across region changes. Add, edit, or delete engines in the customization screen.
- Hold a tab row to drag it; mouse and favicon dragging start directly. Insertion lines and a preview show the destination, with edge auto-scrolling.
- Drop across the divider to pin/unpin, at the top to create a Favorite, below Favorites to restore a tab, or on a Space icon to move it. Tab menus include save and right-pane actions.
- Choose **New window** from the page menu or press **Ctrl / Command + N** in a normal window. Android decides where to place the new task. Each window has its own tabs, selected Space, sidebar and Split pairs. Normal windows share Space definitions, browsing data and settings. Removing an additional task returns its saved pages to the primary workspace without changing the active tab.
- Use the page menu for desktop mode, find, Reader, private browsing, or saving to Bookmarks/Favorites. Split controls appear in windows at least 600dp wide. Open and remove saved pages from the sidebar's Bookmarks button.
- Use the address-bar shield to inspect blocked requests, pause/resume blocking for the visit, or save a site exception. Settings → Privacy controls blocking globally. On narrow panes, hidden Share, Copy link, and blocking controls move to the top of the page menu.
- Long-press an image, including a linked image, for actions such as Save image and Open image in new tab. With “Drag links” enabled, long-press ordinary links to drag them. Drop on an address/search field to edit the URL before opening it, on a + control to open a new tab, or on a blank-page background to open it there. Right-click for Nagi link/image actions; turning off the setting also restores the long-press menu for ordinary links.
- Drag the Split divider to resize. Drop a tab onto either pane or use the tab menu to show it on the right; swap or exit Split from the page menu.
- Drag the sidebar boundary right to expand/resize, or far left to collapse.
- Swipe two fingers right on the trackpad to go back, or left to go forward. In Split, the gesture applies to the pane under the pointer. Trackpad gestures preserve horizontal page/nested scrolling; a gesture at the end of history keeps the tab open.

| Shortcut | Action |
| --- | --- |
| Ctrl / Command + L | Open the Omnibox |
| Ctrl / Command + T | New tab |
| Ctrl / Command + W | Close the focused pane's tab |
| Ctrl / Command + Shift + T | Restore the last closed tab |
| Ctrl / Command + Tab / Shift + Tab | Next / previous tab |
| Ctrl / Command + 1–9 | Open sidebar item N: Favorites, pinned tabs, then ordinary tabs. 9 selects item 9; missing items do nothing. Numpad supported. |
| Ctrl / Command + R | Reload |
| Ctrl / Command + F | Find in page |
| Ctrl / Command + + / − / 0 | Zoom the focused page in / out / reset. `=` and numpad keys also work. |
| Ctrl / Command + H | Open browsing history |
| Ctrl + Y | Open browsing history, except while editing text |
| Alt + Home or Ctrl + Shift + H | Open Nagi Home in the focused tab |
| Ctrl / Command + , | Open Settings |
| Ctrl / Command + N | Open a new browser window from normal browsing |
| Ctrl / Command + Shift + N | Open private browsing when supported |
| Alt + Left / Right | Back / forward |
| Ctrl + Left / Right | Page history back / forward, except while editing text. History boundaries keep the tab open. |

Esc dismisses the Omnibox, Find, fullscreen video, or the compact tab sheet.
Otherwise it reaches the page without closing a tab or traversing history.

Page zoom shortcuts apply to the visible, focused browser pane. They do not zoom a page behind Settings, History, Reader, the Omnibox, or another browser overlay. See [keyboard shortcuts](docs/KEYBOARD_SHORTCUTS.md).

## Architecture

See [architecture and the Room schema](docs/ARCHITECTURE.md). `WebViewBrowserEngine` owns WebView configuration and API calls; Compose attaches the native surface through an Android rendering adapter. The session pool pauses hidden sessions and can suspend eligible background pages idle for 10 minutes when more than 6 pages are live. Selected/split pages and pages with edited forms or active media are protected. Settings also offers manual background suspension. Up to 32 history snapshots are kept in memory; selecting a suspended tab recreates its WebView. See [browser integrations](docs/BROWSER_INTEGRATIONS.md).

## Supported behavior and limitations

Version 1.0.0 adds a full-width narrow-window layout with thumb-accessible controls and an on-demand tab sheet while retaining the wide sidebar. Unspecified sites use the current mobile/wide display default on their next navigation or manual reload; resizing alone preserves the loaded document and drafts. Saved per-site choices take priority. See [narrow-window browsing and validation](docs/COMPACT_UI.md).

Archive runs on launch and on manual request.

- Spaces organize tabs; Favorites are shared across Spaces. Cookies, Web Storage, and site logins are also shared.
- Room restores URLs, titles, order, and selected tabs after restart. Eligible hidden pages can sleep; waking restores their in-Activity history snapshot and scroll position where available, otherwise reloads the URL. WebView does not serialize the live DOM or arbitrary JavaScript state. Form values, scroll position, and in-page history are not guaranteed after Activity/process termination.
- Cookies are enabled; third-party cookies are blocked. “Clear cookies and site data” resets site logins, storage, and page cache across Spaces while retaining tabs, Bookmarks, and history. Certificate errors are canceled; site permissions require confirmation.
- User-initiated `target="_blank"` and `window.open` retain their live child window in a new tab, including opener communication and script-written `about:blank` documents. Provider restrictions on embedded-browser authentication still apply.
- Android's **Web search** app chooser can open selected text in Nagi using the configured search engine.
- HTTP downloads normally use DownloadManager. Recognized same-origin downloads with cookies use one request and save the original response after confirmation. Main-frame Blob/data exports up to 32 MB use a bounded page-file transfer after confirmation, then save to Downloads. Android 8–9 uses app-specific Downloads; Android 10+ uses public Downloads. Generated downloads need a supported WebView message API; iframe-generated exports are not supported.
- Uploads use the system document picker, with a photo option for single-image or unrestricted uploads. Image capture requests open the camera directly and return a scoped content URI. Camera output is JPEG; video/audio capture and folder uploads are not implemented.
- Sync, in-app AI chat, and Userscripts are not implemented.
- Advertisement/tracker blocking uses Brave adblock-rust, EasyList/EasyPrivacy, and AdGuard's Japanese filter, with a global switch, site exceptions, and site-session pause/resume. Site-specific cosmetic rules also collapse matching advertising containers.
- Reader mode uses Mozilla Readability with sanitized HTML, adjustable font size and the app theme.
- Private browsing uses isolated AndroidX WebView profiles and an in-memory workspace. It requires runtime support for MULTI_PROFILE and DELETE_BROWSING_DATA. Closing the private Activity clears its site data; stale profiles after abrupt termination are removed on the next cold startup.
- See [content blocking, private browsing, and Reader](docs/PRIVACY_READER_BLOCKING.md) for behavior, OSS provenance, and limitations.
- ChatGPT integration opens `https://chatgpt.com/?q=…` without an API key or page-content submission. Login, query prefill, and sending depend on ChatGPT; successful answers/login are not established by URL-handoff tests.

Search templates must use HTTPS and `{query}`. The 11 initial engines include Baidu (`bd`), Sogou (`sg`), 360 (`360`), Douyin (`dy`), Shenma (`sm`), Qwen (`qwen`), and Perplexity (`pplx`). Qwen includes the mainland-China region label in Settings and a shorter name in suggestions. GitHub, Google Scholar, Wikipedia and YouTube are no longer registered on fresh installs; existing saved engines and selections are retained. Site-specific search can still be added as a custom engine.

The interface supports English, Spanish, French, Japanese, Korean, and Simplified Chinese, following the device language. Android 13+ also supports per-app language selection. See [localization and search engines](docs/LOCALIZATION.md).

Fresh installs enable automatic search by region. Existing saved defaults remain unchanged until automatic mode is enabled. An IP country code of `CN` selects Baidu; other countries select Google. Lookup does not block startup. Fallback order is mobile network, SIM, then device region; language alone does not imply mainland China. IP results are cached for 24 hours, fallback/failures for one hour, with checks on launch/foreground and “Check again” in Settings. Manual engine selection disables automatic mode. Deleted engines are not recreated; missing required engines leave the current choice intact.

Region lookup uses HTTPS to [api.country.is](https://github.com/lineofflight/country). The service sees your source IP, but receives no queries, browsing history, or device IDs. A VPN can change the detected country. Mainland-China network reachability has not been verified.

See [Arc references and refinements](docs/ARC_REFINEMENT.md). CJK input retains IME composition and does not use uncommitted Enter/arrow input for Command Bar navigation. Instrumentation uses a debug-only test IME; normal use relies on the device keyboard.

## Tests and screenshots

```sh
./gradlew :app:testPlayDebugUnitTest :app:lintPlayDebug :app:lintPlayRelease --no-parallel
./gradlew :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest --no-parallel
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedPlayDebugAndroidTest --no-parallel
```

Signed Release checks require the external signing configuration described in [RELEASING.md](docs/RELEASING.md). The [final 1.1.1 Play preparation](docs/RELEASE_1.1.1_PLAY_PREPARATION.md) records 151 Play unit passes and 222 full-suite passes with seven opt-in skips and no failures, plus signed artifact/runtime checks and the saved Console stop point. The [initial preflight](docs/RELEASE_1.1.1_VERIFICATION.md) remains a separate dated record. These results do not establish Play publication or completed account login.

Replace `emulator-5554` with your device serial. [Validation guidance](docs/VALIDATION.md) covers repeatable checks, retained evidence and remaining device validation. Historical release evidence remains under `docs/RELEASE_*_VERIFICATION.md`.

| Dark theme | Split browsing |
| --- | --- |
| ![Nagi 0.1.1 dark theme](docs/screenshots/readme-home-dark.png) | ![Nagi 0.1.1 Split browsing](docs/screenshots/readme-split.png) |


README screenshots are historical captures of the signed 0.1.1 Release on the API-36 tablet emulator; they do not show all current controls. The Split image uses local demonstration pages.

## License

Nagi is licensed under the [MIT License](LICENSE). See [third-party notices](THIRD_PARTY_NOTICES.md) for dependencies. Original license texts and copyright notices are included in the APK under `assets/licenses/`.

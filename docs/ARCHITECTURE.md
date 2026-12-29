# Architecture

## Responsibility boundaries

```mermaid
flowchart TD
  UI[Compose / Navigation] --> VM[BrowserViewModel: workspace state and actions]
  VM --> REPO[Tab / Space / Library / Search repositories]
  REPO --> ROOM[Room: source of truth]
  VM --> STORE[SettingsStore / DataStore]
  UI --> SESSION[BrowserSessionController]
  SESSION --> POOL[EnginePool: live open-tab sessions]
  POOL --> ENGINE[BrowserEngine interface]
  ENGINE --> WEB[WebViewBrowserEngine]
  WEB --> HOST[NativeBrowserHost: Android platform capabilities]
  SESSION --> REPO
  UI --> SURFACE[AndroidEngineSurface / NativeSurface]
```

`MainActivity` handles launch intents, window keyboard events, and host creation. `BrowserViewModel` holds no Activity/View/WebView references. URL resolution and suggestion generation are pure functions. Compose-owned tab IDs and Split ratios are separate from engine-owned page state.

## Directory structure

```text
app/src/main/java/com/takeruf/nagi/
├── MainActivity.kt / NagiApplication.kt
├── domain/model/          Space, BrowserTab, SearchEngine, HistoryEntry, Bookmark, Settings
├── data/
│   ├── room/              Entities, BrowserDao, NagiDatabase, mappings
│   ├── datastore/         SettingsStore
│   └── repository/        Workspace, Tab, Space, Library, SearchEngine repositories
├── browser/
│   ├── engine/            BrowserEngine, WebView implementation, Android rendering bridge, native host
│   ├── tabs/              EnginePool, BrowserSessionController
│   ├── search/            InputResolver, seeds, SuggestionProvider
│   ├── downloads/         DownloadService, Content-Disposition filename policy
│   ├── blocking/          native adblock engine policy, lists, site exceptions
│   ├── privacy/           isolated WebView profiles, memory-only preferences
│   └── reader/            sanitized Readability article model
├── updates/               shared update-state model
└── ui/
    ├── NagiApp.kt        navigation composition and activity-scoped sessions
    ├── browser/           ViewModel, panes, new-tab page, shortcuts, surface adapter
    ├── sidebar/           Spaces, favorites, pinned/ordinary/archived tabs, drag targets
    ├── commandbar/        IME-aware input and categorized candidates
    ├── splitview/         resizable two-pane layout
    ├── settings/          preferences and search-engine editor
    ├── library/           history
    ├── components/        icons / touch targets
    └── theme/             independent light / dark palette
```

The `github` source set owns release metadata, APK verification, and installation under `updates/`; `play` supplies the Play listing action without the APK transport or installer. Both flavors share the browser code. The debug source set contains an IME and autofill provider used only by instrumentation tests. They are absent from release variants.

## Multiple browser windows

`BrowserWindows` maps Android task IDs to the original workspace (slot zero) or a secondary workspace. It reconciles saved assignments with Recents on entry and resume. Android 12 and later use `singleInstancePerTask`. On Android 8–11 the public entry stays `singleTask` and an internal document Activity owns each extra window. New window requests adjacent placement. The system chooses the final layout.

Normal tasks share one Room database, the default WebView profile, Space definitions, search engines, library and global preferences. Each task has its own session controller, engine pool, tab repository and Space selection. `SettingsStore` scopes sidebar and selected Space keys to the window. `WindowDao` scopes tabs, Split links, active selections, recently closed tabs and archive operations. Each live workspace creates a blank tab for a newly shared Space. Deleting a Space affects all normal windows.

Removing a secondary task moves its saved tabs into the original workspace in one transaction, preserving IDs and Split pairs. Unused blank tabs are discarded. The original selection stays in place. This preserves saved URLs and metadata, not live documents or unsaved form state. The task assignment remains on disk until cleanup completes so an interrupted merge can be retried. Removing the original task leaves slot zero available for the next new task.

## Room schema v6

| Table | Primary key | Fields / indexes |
| --- | --- | --- |
| spaces | id: String | name, icon, color, position, activeTabId |
| window_spaces | (windowId, spaceId) | activeTabId for secondary windows, spaceId FK cascade and index |
| tabs | id: String | windowId (default 0), spaceId FK cascade, url, title, faviconUrl, isPinned, position, lastAccessedAt, closedAt, archivedAt, parentTabId, splitRightTabId; indexes on spaceId / closedAt / lastAccessedAt |
| search_engines | id: String | name, keyword unique index, urlTemplate, iconUrl |
| history | id: Long auto | url, title, faviconUrl, visitedAt, nullable spaceId FK cascade; indexes on url / visitedAt / (spaceId, visitedAt) |
| search_history | (spaceId, query) | executed search URL, searchedAt, spaceId FK cascade; index on (spaceId, searchedAt) |
| bookmarks | id: String | url, title, faviconUrl, nullable spaceId FK cascade, isFavorite, createdAt; indexes on spaceId / url |

`Space.activeTabId` is a logical reference to avoid a cyclic foreign key. Tab deletion, movement, and restoration update the affected Space selection in Room transactions; closing its final tab creates a new tab. The final Space and search engine cannot be deleted. Shared Favorites use `isFavorite=true` and `spaceId=null`; ordinary Bookmarks use `isFavorite=false` and `spaceId=null`. Legacy Space-scoped Favorites are migrated to shared entries on startup. Favorite ordering updates the existing `createdAt` field as an order value. [Favorite editing](FAVORITES.md) updates the name and URL in place, preserving identity and ordering; only a changed URL clears the old favicon.

Each window retains up to 30 recently closed tabs. History stores up to 5,000 records per Space, exposing that Space's latest 2,000 to suggestions and the history screen. The selected Space scopes the repository observation; UI and suggestion filtering also reject stale rows from another Space while selection changes. Favicons refer to content-addressed PNGs in app-private files. A bounded origin index selects independent light/dark variants, with legacy paths retained as unclassified fallbacks; see [favicon storage and theme behavior](FAVICONS.md).

Room JSON schemas are exported to `app/schemas/`. Schema v2 adds nullable `parentTabId`; v3 adds nullable `splitRightTabId` for saved left/right pairs; v4 adds history ownership and its foreign key/index; v5 adds executed search terms without rewriting prior tables. Schema v6 adds window ownership with existing tabs and selections in slot zero. Non-destructive auto-migrations cover v1 → v2 → v3 → v4 → v5 → v6. Older shared visits contain no trustworthy Space information: the v4 migration preserves their ids, metadata and timestamps in existing Personal, or the first existing Space if Personal was deleted. A database without Spaces keeps unowned rows until initialization seeds an owner. The normal workspace retains the database filename `orbit.db` for upgrade continuity. Future schema changes require explicit migration coverage; destructive migration is not used.

Search history retains at most 200 distinct executed terms per Space with their last chosen HTTP(S) destination. Repeating a term updates its destination and order. Queries over 2,000 characters are not saved or shortened; the search itself still executes. Existing visited URLs are preserved during upgrade. Space deletion and history clearing include search terms. UI and ViewModel guards prevent private-mode recording or display.

`LibraryRepository` tracks the last URL, history-row ID and owner Space per tab for the application lifetime. Completion callbacks resolve ownership from that tab in a Room transaction, including background pages; deleted or closed tabs cannot recreate history. Reloading or updating the same URL in the same Space updates metadata without creating another visit; visiting a different URL then returning, or moving the tab to another Space, creates a new row. Space deletion cascades its visits. Individual history-screen removals are scoped to the current Space; Settings → Privacy → Clear history deliberately removes all Spaces after an explicit confirmation. See [Space history](HISTORY_SPACES.md). `SiteDisplayModeStore` separately persists explicit desktop/mobile choices by normalized host in `site_display_modes` SharedPreferences and applies them before page loads and restoration.

DataStore persists theme, sidebarWidth, sidebarCollapsed, defaultSearchEngineId, selectedSpaceId, restoreTabs, desktopDefault, openLinksInNewTab, and archivePeriod, along with theme-color, search, native page-drag, external-app blocking, video PiP/pop-out, and content-blocking preferences. Changes read and apply the current value inside atomic `edit` operations.

Observations and atomic edits use the same preference decoder, including upgrade
defaults. If `automatic_search_region` is absent but a legacy default search
engine is saved, keep that choice manual. An explicit automatic-mode preference
always wins; a fresh install still defaults to automatic selection.
`SettingsPersistenceTest` checks every model field against the shipped storage
keys, real disk reopening, concurrent unrelated edits, nullable/empty values,
seed-marker retention and legacy search choices through startup.

Transient DataStore read I/O failures retry after 500ms for both settings and
startup seed-marker reads. They never emit empty preferences or terminate the
settings observer. A continuing I/O failure leaves cold startup waiting for
storage, or retains the last observed values in an active session. Cancellation
stops retries. Corruption and other unexpected read errors propagate to the
ViewModel's existing workspace-error screen, with readiness disabled and the
last observed settings retained. No read-recovery path writes or clears data.

## Navigation

Navigation starts at `browser` and includes `settings` and `history`. The sidebar is shared; the session controller is retained outside NavHost. Command Bar, Space editing, and search-engine editing use dialogs. Navigation does not destroy every WebView.

System edge-back progress is composition-owned and translates only the focused
page. `AndroidEngineSurface` supplies bounded, memory-only recent viewport
previews and native visual-commit signals; history moves only when the gesture
commits. See [history gestures](HISTORY_GESTURES.md).

## Engine lifecycle

1. A Compose pane retrieves a session by tab ID.
2. EnginePool retains opened live sessions and tracks access with a monotonic clock. Once per minute, eligible hidden pages idle for at least 10 minutes can be suspended when more than 6 engines are live. Settings can request immediate background suspension.
3. Compact windows render only the selected tab and retain saved Split relationships. Both members of the selected saved pair remain protected from suspension and archiving, so widening can reattach the same live pages. Only the displayed member is visible to the lifecycle and video controllers. In wide windows, both visible Split IDs are provided. Hidden sessions receive `onPause`, visible sessions `onResume`; leaving the browser screen or stopping the Activity also pauses sessions.
4. Returning to a live tab or Space reuses its engine/page. A suspended tab recreates its engine and restores a history/scroll snapshot where available, otherwise loading the last URL. At most 32 full snapshots are retained in memory.
5. Closing, archiving, or deleting a tab detaches and destroys its native surface/session. Ending the Activity destroys all sessions.

Video overlays temporarily own their source's native surface. The normal pane
holder records its currently bound owner and holds at most one child, so a
returning video cannot attach over a different tab in a reused holder. Actual
system-PiP exit followed by host resume promotes an existing pop-out to
fullscreen without replacing its live player. See [video presentation](VIDEO_PRESENTATION.md).

Selected and Split tabs remain protected during Settings and Activity stops. Suspension checks reject unsafe pages, including edited forms, active media, pending uploads/downloads, and permission requests; eligibility is rechecked before disposal. WebView `pauseTimers()` affects the entire process and is not called. `onPause()` does not guarantee that every JavaScript timer stops. Snapshots do not preserve live DOM or arbitrary JavaScript state. After Activity/process termination, pages reload from their Room URLs. See [browser integrations](BROWSER_INTEGRATIONS.md).

## Private workspace, blocking, and Reader

`NagiApplication.privateWorkspaces` owns a task-scoped `AppContainer`, acquired by `PrivateActivity`, with in-memory Room, memory-only settings and site display choices, and a fresh WebView profile assigned before loading pages or scripts. Normal history recording and favicon disk writes are disabled. Session startup clones normal Favorites into the private Room database alongside the existing search-engine snapshot. Saved normal favicon images are available only through a read-only local lookup; private origins, image discoveries and Favorite edits are not written back. Both `MULTI_PROFILE` and `DELETE_BROWSING_DATA` must be available. Home, Activity recreation, and leaving/reopening the private screen retain the in-memory workspace, but Activity destruction still disposes live WebViews. Explicit close or task removal destroys the workspace and clears profile data; process death does not restore private tabs. Private Compose and WebView editors request keyboard learning suppression. Stale profile directories are removed on the next cold startup. Active WebView storage can still use disk. See [private browsing guarantees](PRIVACY_READER_BLOCKING.md).

`AdBlocker` wraps the native Brave engine and bundled/downloaded lists. EnginePool applies global blocking preferences and persistent exceptions to live/new engines. Visit pauses use registrable site names, apply across that site's tabs, and expire when its last tab leaves or the workspace ends. Normal and private pools keep separate visit pauses.

Reader runs Mozilla Readability on a clone of the current document, sanitizes the extracted HTML with jsoup, and renders it in a separate restricted WebView. The original engine remains alive; closing Reader returns to its existing DOM, form fields, scroll position, and history.

## Chromium migration seam

Implement the `BrowserEngine` API, `PageState`/`EngineEvent`, and `AndroidEngineSurface` for Android rendering. Replacing the factory preserves repositories, URL resolution, Spaces, and the Command Bar. Snapshots use a marker interface interpreted only within the engine. Android permission/upload/download/fullscreen operations use host contracts.

Cross-engine history-snapshot compatibility and cookie migration are outside this seam. Building Chromium, sandboxing, update distribution, and ABI support require separate work.

## Implementation phases

1. Gradle / domain / schema / settings / URL and keyword resolution. Compile.
2. Repository invariants / closed-tab and launch restoration. Compile.
3. BrowserEngine / live-session pool / native capability host. Compile.
4. Sidebar / browsing panes / editable engines / history / navigation. Assemble.
5. Split / command suggestions / shortcuts / drag and archive-on-launch. Assemble and integration tests.
6. CJK composition regression tests / lint / tablet rendering / release compile.

## IME input policy

Command Bar uses `TextFieldState`, retaining text, selection and composition together in the synchronous editing buffer. The IME receives key events before application dispatch. If Enter / arrows / Escape still reach the application during composition, the command bar consumes them without navigation or focus movement. IME Go also checks composition. A committed query is resolved from the current buffer, never stale suggestions. Engine keywords are lowercased when saved, never during editing. The UI input is not fed asynchronously through the ViewModel.

References: [TextFieldValue and composition](https://developer.android.com/reference/kotlin/androidx/compose/ui/text/input/TextFieldValue), [Compose input](https://developer.android.com/develop/ui/compose/text/user-input), [WebChromeClient](https://developer.android.com/reference/android/webkit/WebChromeClient), [AGP 8.13](https://developer.android.com/build/releases/agp-8-13-0-release-notes).


## Sidebar drag and regional search

`SidebarDragState` registers visible row / section / Space rectangles in root coordinates. The stable sidebar owns the pointer gesture, so `LazyColumn` recycling the source row during edge scrolling does not cancel the drag. Touch holds a row; the favicon and mouse use touch-slop-based immediate dragging. Cancel only clears the preview. A drop uses an explicit insertion side, removes the source before calculating its new index, and updates pin status and positions in one Room transaction. Favorite conversion and removal are transactional; Favorites remain a shared shortcut model and do not preserve an active WebView session.

Favorite-to-page drops open the shortcut without changing the Bookmark. An
existing Split pane is navigated and focused explicitly, leaving its partner's
live engine alone. A single wide page has two equal left/right drop regions
that create an adjacent tab and pair it atomically with the anchor. The shared
Favorite tile stays visible while its separate drag preview moves.
Repository validation rejects stale/cross-Space targets and newly paired
anchors. Browser navigation remains in `BrowserSessionController`; the ViewModel
only returns the validated tab and URL. See [Favorite pane drops](FAVORITES.md#drop-into-a-browser-pane).

Collapsed wide rails register the current Space's icon tiles with this same drag
host and transactional destinations. Touch holds an icon; a primary mouse drag
starts after touch slop. Tile edges insert/reorder, while a standalone tile's
center combines tabs and browser-pane targets create or replace Split panes.
Grouped icons move the whole saved pair and cannot re-split over a page.
Collapsed previews keep their icon-sized geometry, list edges auto-scroll, and
resizing into narrow browsing cancels the gesture before a drop can commit.

`RegionalSearchDefaults` runs outside workspace initialization, on launch and foreground transitions. An injectable IP lookup and fallback provider make the country policy testable without external requests. A mutex serializes checks; the DataStore atomic edit rechecks the automatic-mode flag so manual choices made during a request win. Region/source/timestamp and the one-time Baidu seed marker are DataStore preferences. The regional-search implementation did not change Room schema v1; current schema v6 is described above. An existing saved default from older versions is treated as manual because the old schema had no manual-choice flag. Fresh installs default to automatic mode; existing users can enable it in Settings.

# New-tab appearance

Open the palette on a new tab, or Settings → Appearance → New tab background.
Changes apply immediately; Done closes the editor. A live preview shows the
chosen background behind a search field, using the same readable surface as
the new-tab page.

The search field starts at the page area's horizontal and vertical center,
independently of Favorite, pinned-tab or resume-link counts. It scrolls upward
with the shortcuts in a full-page viewport, and returns to the center when the
page is scrolled back to the start. No internal bands clip or fade the content
around search or the palette, including on gradient/photo backgrounds. The
palette button stays in front at the bottom right. Bottom padding lets every
shortcut and management control scroll clear of that button.

Below 600dp, shared Favorites appear directly under that search field in three
columns, without the extra 16/24dp gap. The default three Favorites form
one row, with a favicon and name on each short tile. Hold a tile for actions;
there is no visible ellipsis button. More entries wrap
and the page scrolls beside the palette. Bottom content padding lets the
last row scroll clear of the palette. Pinned tabs are shown first in the phone
tab sheet with a small pin marker; the home has no pinned heading, tiles or
empty controls. Saved unpinned Split-member
resume links remain available individually. Wide new-tab pages retain their
existing pinned/Split resume list and sidebar. See [Favorites](FAVORITES.md).

The phone Favorites heading provides Add and Edit actions. Favorites can be added
by URL or copied from an open page. The management list exposes editing/removal
without a long press. The empty section retains Add. These controls occupy the scrollable
shortcut area and do not change the search field's initial centered position.

Default, Solid color, Gradient and Photo are arranged as two-column options
with small background samples, a selected border and a check. Solid color and
Gradient share their saved color. The palette offers preset swatches; the
current HEX value and pencil open the custom color editor. Switching modes
retains the saved color and photo.

Photo opens Android's image picker if no photo is saved. Selecting it from
another mode reuses the saved photo. Selecting the already active Photo option
opens the picker to replace it; cancellation preserves the current mode, photo
and stored file. The Photo option exposes the localized Choose photo action to
accessibility services. Importing disables mode and color changes and shows
progress. Private browsing uses its own fixed charcoal start page and does not
show this editor or saved background artwork. Its presentation does not rewrite
the normal workspace's background choices. See [private browsing](PRIVACY_READER_BLOCKING.md).

The editor uses the shared UI-density dimensions. Its preview has a bounded
height, labels can grow for large text, and the content scrolls in short
windows. Mode names, color labels and photo guidance use the six existing
localizations.

`NewTabAppearanceTest` checks preset-to-preview color updates, shared color
between Solid color and Gradient, custom editing, Settings access and Activity
recreation. Its photo case supplies controlled results through the real picker
contract, checks accessible replacement/cancellation/reuse, and verifies the
bounded EXIF-oriented copy after deleting the source. The controlled picker
does not establish a particular cloud-photo provider's behavior.

The 2026-11-24 local run passed both cases at 1000 dp/light and 411 dp/dark.
Screenshots were inspected; physical-device and cloud-photo-provider behavior
remain separate checks. See [validation](VALIDATION.md#compact-preference-and-background-editor-2026-11-24-local).

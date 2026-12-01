# Customise Home

Two entry points, deliberately separate:

| Where | What it edits |
|---|---|
| **Manage** pill (Quick Access heading) | The library — groups and the sites inside them |
| **Gear** (header, next to the palette) | The presentation — how that library is shown |

The gear opens **Customise Home**, a full-height sheet in the same iOS idiom as
`ManageLibrarySheet`: grabber, large title, `Done` pill, inset-grouped rows.

## Controls

**Cards** — cards per row (`Auto` / 3 / 4 / 5), show site names, tile shape
(squircle / circle). `Auto` follows the window: 4 columns on a phone, 5 at ≥600 dp,
6 at ≥900 dp. The icon size is derived from the cell, so a 5-up grid never clips:

```kotlin
val cellWidth = (gridWidth - screenSide * 2 - GridGap * (columns - 1)) / columns
val tileIconSize = (cellWidth * 0.88f).coerceIn(40.dp, 60.dp)
```

**On the home screen** — greeting & mascot, protection card, Community Packs band,
Favorites row, Quick Access heading. The palette and gear buttons are *not* part of any
section, so settings stay reachable with everything turned off. With every section hidden
the grid says so and points back at the gear.

## The mascot

`apex.browser.ui.ios.character.BuddyCharacter` — a flat violet creature in the header, next to
the date. It is deliberately **one solid silhouette and three flat colours** (body, eye,
pupil): a soft blob with two blunt tufts and two teardrop eyes, no gradients, blush, whiskers
or highlights. That is what keeps it readable at 70 dp (and in a future launcher mark) where a
shaded character turns to mush.

The art is drawn in a fixed 100 × 100 unit space and scaled to `size`, with `ART_SCALE` making
it fill ~93 % of its layout box — so "make it bigger" is a `size` change at the call site, not a
geometry rewrite. Expressions come from `BuddyState`: open teardrop eyes for idle/talking, lid
arcs for blink/happy/sleepy, a mouth only while it speaks or beams (a closed lid set would
otherwise read as a second mouth). Tap squash/stretch, ear wiggle and the slow levitation are
cheap `Animatable`s around the same draw call.

**Tap it** and it says one of a few rotating lines; the line replaces the date row (tinted) for
a couple of seconds — a floating bubble above it would be clipped by the status bar, since the
mascot sits at the top of the screen. The tenth tap in a row switches to `EXCITED` instead.
The mascot **owns its own click** (it animates the squish), so the handler is passed in as
`onClick`; wrapping it in a second `clickable` silently swallows every tap.

**Group order** — numbered rows, drag by the handle, or the up/down arrows (a D-pad
cannot drag). The numbers are the order on the home screen, and the reorder applies
immediately. Rows are keyed by group id so a drag survives the reorder it causes.

**Reset layout** — restores the display defaults. It **never** touches groups, sites or
favorites: those are library data, and silently unpinning everything is not a "reset".

## Favorites

A favorite is a **URL**, resolved against the live library on every render
(`favoriteEntries`), so a site that gets deleted out of its group simply stops appearing
instead of leaving a dangling entry. Order is the order you pinned.

Two ways to pin, on purpose:

* **Discoverable** — Manage Library → **Favorites** tab: one row per site with a star.
  This is the path that works with a remote (own focus target).
* **Shortcut** — long-press a home tile → *Add to Favorites* (the menu that already
  existed for Open / Copy link / Remove).

With no favorites, the home screen renders **no Favorites section at all** — no empty
row, no "Favorites 0" label. The row sits under Quick Access, below the Community Packs
band.

## Storage

`apex_home_prefs` → `home_settings_v1` (JSON), separate from `apex_speed_dial_prefs`:

```kotlin
data class HomeSettings(
    cardsPerRow, showLabels, tileShape,
    showHeader, showProtection, showPacks, showFavorites, showQuickAccessTitle,
    favorites: List<String>,   // URLs
    groupOrder: List<String>   // group ids
)
```

Ids the order doesn't know about (a freshly installed pack) keep their library order and
land after the ordered ones.

## Group renames

`SpeedDialPersistence` applies a one-time, id-keyed rename on load (`media` / `Media` →
`Movies & TV`) so installs that pinned the old label get the new one, while a user who
named a group "Media" themselves is left alone. `INITIAL_GROUPS` only seeds installs
with no saved library.

## Tests

`scripts/tests/home_customise_tests.py`, group `home-customise`:

```
python scripts/tests/run.py --device SERIAL --group home-customise
```

The suite reads two channels, chosen for cost: the **settings blob** (`run-as cat`,
milliseconds) proves a control stored what it claims, and the **accessibility tree**
(expensive — one explicit snapshot per state change) proves the *rendered* effect, e.g.
that five Anime tiles share a top edge after picking 5-per-row, or that the Favorites
heading sits above the first group. Every test clears `apex_home_prefs` while the app is
stopped, so layout never leaks between tests.

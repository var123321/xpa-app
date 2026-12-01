# Design prompt — "Hatch" editorial browser UI

A copy-ready prompt. Feed it to a design model / designer to produce screens in this
language. It describes **visual design only** — no implementation.

---

## The prompt

You are designing a mobile web browser. Produce high-fidelity screen designs — not code.

**Art direction: "a printed zine that happens to be software."** The product should read
as warm paper with one editorial accent, not as a glassy app. Surfaces are warm off-white
rather than pure white; ink is warm near-black rather than `#000`; separation comes from
1dp hairlines, not from shadows. One saturated accent carries the whole personality.

### Palette

Light theme (primary):

| Role | Hex | Notes |
|---|---|---|
| Page background | `#FAF7F2` | warm paper, never `#FFF` |
| Card / surface | `#FFFFFF` | cards sit *on* warm paper |
| Paper surface (chrome) | `#FFFDFA` | the floating toolbar |
| Hairline / stroke | `#EFE9DF` | warm, 1dp only |
| Ink (primary text) | `#201A17` | warm near-black |
| Muted text | `#8C8377` | summaries, hints |
| Accent (mint) | `#99FFCC` | the one saturated colour |
| Accent ink | `#06281B` | text *on* mint |
| Tile fill | `#EDF8F1` | icon tiles |
| Tile icon | `#0E9F6E` | green on mint tint |
| Error | `#F44336` | |

Dark theme: background `#111417`, card `#1A1E23`, stroke `#262B30`, ink `#F0F2F5`,
muted `#9AA1A8`, tile `#1B2C24`, tile icon `#A6F0C6`. **Mint stays light in every theme**,
so anything on mint always uses the dark mint-ink `#06281B`.

Rules: exactly one accent. Never tint a surface with the accent — use it for active state,
selection, the progress line, and small marks. No gradients. No coloured shadows.

### Typography

- **Display: Fraunces** (serif), weight 600 only. Screen titles and section headers only.
- **Body/UI: Plus Jakarta Sans**, weights 400 and 600 only. Never request 500 or 700.
- Six steps, no others: 25 / 18 / 16 / 14 / 13 / 11 sp
  (display / title / field / body / label / micro).
- Letter-spacing: slightly tight on display (-0.5), slightly open on micro labels (+0.4,
  uppercase for badges).

### Shape language

One radius set, applied **by role**. Any radius outside this list is a bug:

- `24dp` grouped container / floating bar
- `16dp` card
- `14dp` row highlight, address field
- `12dp` icon tile
- full pill (`999dp`) chips and badges

Nesting rule: an inner shape inset by 1dp inside a 16dp stroke uses **15dp**, so the corners
stay optically concentric. Never nest a pill inside a pill.

### Stroke and depth

- **1dp hairline is the only separator.** No elevation, no drop shadows on cards.
- Exactly one soft shadow is allowed: under the search/suggestion popup, warm
  (`#1F1A1714`), so faint it reads as a paper edge rather than as "shadow UI".
- Hairlines on cream are warm at 35% (`#591A1714`), never solid black — a hard black ring
  next to warm paper reads as digital.

### Spacing

4dp grid. `4 / 8 / 12 / 16 / 24 / 32`. Component-internal gaps stay tight (4–8);
gaps between sections are generous (24–32).

### The floating toolbar (signature element)

- A floating card, **one compact row** — **56dp** tall, inset **14dp** from the screen
  edges, **24dp** radius, sitting above the page content rather than welded to the top.
- The card follows the active zine palette — paper in light zines, graphite in dark ones —
  with a 1dp hairline. It is never transparent, so themed ink stays readable over any
  page. The address field is the only inner surface.
- **The row, left to right:** address field · reload/stop · tab-count chip · bolt (menu).
  There are **no back/forward arrows** in the bar: navigation belongs to the system back
  gesture and the page, not to the chrome.
- The field is the visual centre: **44dp** tall with a **14dp** radius — deliberately
  well under the bar's 24dp so it reads as a field, never as a pill inside a pill. At
  rest it is a plain wash with **no outline**; focus adds the accent ring. (No third
  nested rounded rect.)
- The two trailing chips are **36dp cream circles** (`#F5F4F0`, 1dp ink ring): the
  tab count with its number, and the bolt. The reload glyph sits directly on the paper
  between the field and the chips — quiet, no circle. Everything is kept slim: this bar
  is deliberately **not** a 48dp-control block.
- While the search screen is up, the chips and bolt hide and **Cancel** takes their
  place, so the bar becomes just the field.
- Page-load progress is a **2dp** line in mint, sitting exactly on the card's flat top
  edge, inset **38dp** from each side (the bar inset + the corner radius) so it never
  floats past the corner arcs. Rounded caps.

### Cards and rows

- Tab cards: cream card, 1dp warm hairline, **no shadow**; the active card keeps the cream
  surface but gains a **2dp mint ring**, bold ink, and (in the drawer) a small uppercase
  `ACTIVE` micro-badge — the ring is the active marker in both tab styles, so no card is
  ever filled with a page colour. Card imagery is clipped to the card radius. The same
  language spans the horizontal tab shelf above the bar and the vertical drawer.
- Settings rows: 14dp row highlight inside a 16dp card, 12dp icon tile on the left,
  title 16sp / summary 13sp muted, hairline between rows only (never around each row).
- Dialogs: paper card, 24dp radius, 1dp hairline, generous 24dp padding, buttons as
  text actions — no filled primary button unless the action is destructive.

### Motion (design intent, to be specified in the prototype)

- Motion is **spring, not easing curves**: press and release overshoot slightly and settle.
- Press depth: rows and cards scale to **0.97**; small icon buttons to **0.92**.
  Rows must never press deeper than 0.97 — it reads as heavy.
- Durations: press 120ms, release 200ms, medium transition 280ms, dialog entrance 260ms
  (scale 0.88 → 1.0 with overshoot), exit 180ms.
- Lists stagger in at 35ms per item, capped at the first ~12 items so scrolling never
  re-animates.
- Everything must have a **still** state: with system animations off, every element is
  fully visible and instantly settled.

### Hard don'ts

- No pure `#000` text, no pure `#FFF` page background, no neutral-grey hairlines.
- No shadows on cards, no elevation stacking, no glassmorphism, no gradients.
- No second accent colour. No radius values outside the five roles.
- No serif for body text; no Jakarta for display headings.
- No filled pill button inside the floating pill.

### Deliver

Screens at 1240 × 2772 (≈ 393 × 878 dp, 3× density), light and dark for each:
home with quick access + content cards, the floating toolbar in context, tab drawer
(grid of tab cards, one active), search overlay with suggestions, settings root,
and a dialog. Annotate spacing and type sizes in dp/sp.

---
name: sleek-mobile-design
description: Modern sleek mobile design principles: full-width floating toolbars, frosted glass blur, minimal typography, crisp squircle icons.
---

# Sleek Mobile App Design

Core design principles for state-of-the-art mobile interfaces inspired by modern iOS and Material You aesthetics.

## 1. Full-Width Floating Surfaces
- **Edge Cushioning:** Floating bars should span the full width minus a balanced margin (`10dp..14dp` on left and right) rather than awkward narrow centered blocks.
- **Elevation & Depth:** Ground floating elements above web or scrollable content using soft diffuse shadows and frosted glass blurs rather than solid opaque blocks.
- **Adaptive Insets:** Bottom toolbars must float with safe padding (`6dp..12dp`) above 3-button navigation bars or the gesture indicator line, seamlessly adapting to device insets.

## 2. Frosted Glass (Haze / Blur)
- **Layering:** Apply real-time backdrop blur (e.g., `HazeMaterials.thin()` with subtle alpha tint `0.88f..0.92f`).
- **Edge Separation:** A `0.5dp` translucent border (`Color.Black.copy(alpha = 0.08f)` in light mode, `Color.White.copy(alpha = 0.12f)` in dark mode) gives blurred glass a tangible, precision-milled edge.
- **No Background Contamination:** Never allow arbitrary page color tinting (e.g. site theme colors) to bleed into system toolbars or gutters unless explicitly styled as an intentional ambient accent.

## 3. Minimalist Typography & Unified Status
- **Single Loading Indicator:** Exactly ONE loading indicator across the interface. Integrate the progress line directly into the pill's top hairline (`2dp` height with pill radius clipping).
- **Secondary Domain Labeling:** Clean, centered or right-aligned domain labels (`github.com`, `netflix.com`) without cluttering http/https protocols or tracking query parameters.
- **Squircle Corners:** Round corners with Apple-style continuous curves (`16dp` to `25dp` depending on element height).

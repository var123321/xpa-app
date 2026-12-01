---
name: improve-ui
description: UI craft, micro-interactions, spacing rhythm, typography contrast, visual hierarchy, and anti-slop guidelines for polished native mobile and desktop interfaces.
---

# Improve UI: Craft & Interface Polish

A disciplined design engineering skill for creating distinctive, hand-crafted, high-contrast interfaces.

## 1. Visual Hierarchy & Typographic Contrast
- **Three-Tier Hierarchy:** Every screen must clearly separate Primary (high emphasis), Secondary (supporting context), and Tertiary (metadata, disabled, captions).
- **Size vs. Weight:** Prefer contrast in weight and color rather than giant size jumps. E.g., `15sp Medium` for title with `13sp Normal` for subtitle in a muted tint.
- **Tabular Numbers:** Always use tabular or monospaced figures (`fontFeatureSettings = "tnum"`) for timers, counters, progress percentages, and stock/crypto stats to prevent jitter.
- **Leading & Line-height:** Ensure line height is proportional (typically 1.3x–1.4x for body, 1.1x–1.2x for display).

## 2. Spacing Rhythm & Layout Geometry
- **Consistent Grid:** Use 4dp/8dp base units (`4dp`, `8dp`, `12dp`, `16dp`, `20dp`, `24dp`, `32dp`). Never mix arbitrary values like `11dp` or `17dp`.
- **Optical Padding:** Horizontal padding inside pill buttons and chips should be 1.5x the vertical padding (e.g. `12dp` horizontal vs `6dp..8dp` vertical).
- **Card & Surface Nesting:** Child corner radius must equal `parent_radius - padding` so nested corners look concentric, not pinched.

## 3. Surface & Border Discipline
- **Hairline Separators:** Use `0.5dp` or `1dp` subtle borders (`Color.Black.copy(alpha = 0.08f)` or `Color.White.copy(alpha = 0.12f)`). Avoid thick 2dp borders unless indicating a focused state.
- **Diffuse Lighting:** Shadows must feel ambient and soft:
  - Low elevation: `2dp..4dp` with `alpha = 0.06..0.10f`.
  - Floating pill / sheet: `6dp..12dp` with `alpha = 0.12..0.20f`.
  - In dark mode, favor subtle edge highlights over heavy black drop shadows.

## 4. Interactive Feedback & Touch Targets
- **Hit Area vs Visual Size:** Interactive touch target must be at least `48dp x 48dp`, even if the visual icon inside is `20dp` or `24dp`.
- **Haptic Discipline:** Call `view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)` on significant discrete user actions (switching tabs, expanding pill, toggling shield).
- **Pressed States:** Downscale slightly on press (`0.95x` scale via spring) to provide physical tactility.

---
name: human-ui-design
description: Guidelines and anti-AI-slop design rules to make interfaces look intentional, disciplined, handcrafted, and professional rather than template-driven or AI-generated. Use when designing, redesigning, or refining UI components, layouts, typography, and iconography.
---

# Human UI Design & Anti-AI-Slop Guidelines

A comprehensive design discipline skill that eliminates generic "AI-generated" aesthetics (emoji clutter, rainbow gradients, arbitrary glow effects, glassmorphism overload) and replaces them with craftsmanship, intentionality, and product-grade polish.

---

## 1. Hard Constraints (Anti-AI-UI Rules)

* **No Emojis in UI Chrome:**
  * Never use emojis as functional button icons, action triggers, status indicators, or navigation items. (e.g., replace `⚡` with a proper vector `Icon(Icons.Default.Bolt)` or Material Symbol, replace `⛩️`/`🎬` with custom curated categories or vector marks).
  * Use real, properly weighted vector drawables / SVGs / Material Symbols that match the platform's visual stroke and weight.

* **No Cliché AI Aesthetic Tropes:**
  * **No unnecessary glassmorphism:** Avoid blurry backgrounds where solid, high-contrast elevated surfaces or clean borders are clearer and perform better.
  * **No arbitrary neon glow / rainbow borders:** Restrict color usage to an intentional 1-2 brand accents, adhering strictly to platform guidelines (Material Design 3 / Apple HIG).
  * **No decorative floating cards / bento grids for simple actions:** Group content with subtle 0.5dp separators, cohesive background levels, or clean spacing instead of heavily nested boxes.

* **Material Honesty & Hierarchy:**
  * Every layer must have a purpose. Don't add shadows, borders, AND backgrounds simultaneously unless defining explicit elevation levels.
  * Contrast must pass WCAG AA standards (>= 4.5:1 for body text, >= 3:1 for large text and key icons).

---

## 2. Platform Craft (Android / Native UI)

* **Touch Targets & Margins:**
  * Minimum 48dp x 48dp interactive touch target on all clickable controls.
  * Use responsive padding (12dp, 16dp, 20dp grid steps).
* **Typography:**
  * Strict typographic hierarchy (Title, Headline, Body, Label) using unified platform font stacks (Plus Jakarta Sans, Roboto, Inter, San Francisco).
  * Never mix 3+ different font families on a single screen.
* **Haptics & Motion:**
  * Haptic feedback only on deliberate discrete interactions (toggle, long press, sheet snap), not on continuous scroll.
  * Physics-based spring animations with sensible damping (dampingRatio ~0.8-0.85, stiffness MediumLow) rather than bouncy rubber-band oscillations.

---

## 3. Review Rubric

When reviewing or building any screen, audit against:
1. **Does this look like an AI generated it?** (Are there random emojis, mismatched corner radiuses, excessive blur, or purple/cyan gradient text?)
2. **Is it clear what is tappable?** (Are active states distinct, contrast high, targets >= 48dp?)
3. **Is the chrome restrained?** (Does the browser chrome step back and let the web content take center stage?)

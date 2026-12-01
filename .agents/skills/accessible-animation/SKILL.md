---
name: accessible-animation
description: Smooth, accessible animations with appropriate durations, reduced-motion fallbacks, and spring physics.
---

# Accessible Animation Guidelines

Design and engineer fluid, physically grounded, accessible animations for mobile interfaces.

## 1. Physical Spring Dynamics
- **Natural Dampening:** Use slightly under-damped springs (`dampingRatio = 0.82f..0.86f`) to give interfaces organic responsiveness without excessive bouncy wobble or overshoot.
- **Stiffness Matching:**
  - Micro-interactions (press, toggle, checkmark): `StiffnessMedium` or `StiffnessMediumLow`.
  - Layout morphing (compact pill to expanded bar): `StiffnessMediumLow` (`dampingRatio = 0.82f`).
  - Screen / Sheet transitions: `StiffnessLow` with smooth deceleration.

## 2. Duration Budgets
- **Instant Taps:** `100ms - 150ms`.
- **Component Transitions:** `200ms - 280ms`.
- **Page / Modal Expansions:** `250ms - 350ms`.
- Never create UI animations longer than `400ms` for standard interactive operations. Users should never feel they are waiting for an animation to finish before they can tap.

## 3. Interruptibility & State Consistency
- Every in-flight animation must be cancelable and immediately redirect toward the new target without jumping or snapping to `0` or `1`.
- In Compose, use `animateDpAsState`, `animateFloatAsState`, or `Animatable` with spring specs, which naturally preserve current velocity on retargeting.

## 4. Accessibility & Reduced Motion
- Always respect the system animator duration scale / reduce-motion preference.
- If reduce-motion is enabled:
  - Replace large spatial translations with subtle crossfades (`fadeIn` / `fadeOut`).
  - Disable bounce and scaling effects.
  - Set durations to `0ms` or minimal `100ms` alpha fades.

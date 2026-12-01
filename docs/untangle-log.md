# Untangle Codebase — Structural Decision Log

## Overview
This log documents the structural simplifications, dead code removals, and concurrency hardening performed in the Apex Browser codebase under the `untangle-codebase` pass.

---

## 1. Hidden Links Fixed (Implicit Dependencies & Unbounded Spins)

- **`AbpBlockerManager.kt` (line 201)**:
  - *Problem*: Network thread had an unbounded spin-wait `while (!listsLoaded) { Thread.sleep(50) }` without a timeout guard. If list initialization encountered an error or network stall, this thread was blocked indefinitely.
  - *Fix*: Added a 1500ms ceiling with timestamp tracking and graceful early return (`if (!listsLoaded) return null`).

---

## 2. Special Cases Eliminated (Thread Stalls & Spin Polling)

- **`WebPageClient.kt` (line 759)**:
  - *Problem*: Synchronous `Thread.sleep(100)` directly on the WebView UI/client thread before injecting JavaScript theming. This caused visible UI jank during page error transitions.
  - *Fix*: Replaced with asynchronous, non-blocking `webview.postDelayed({ webview.evaluateJavascript(script) {} }, 100)`.

- **`AdBlockSettingsFragment.kt` (line 307)**:
  - *Problem*: Polling loop `while (fileUri == null) delay(200)` waiting for the document picker to return.
  - *Fix*: Replaced with `CompletableDeferred<Uri?>` resolved directly inside `onActivityResult()`, eliminating the polling loop.

- **`AdBlockSettingsFragment.kt` (line 450)**:
  - *Problem*: In `onDestroy()`, an integer counter was polled with `while (updatesRunning > 0) delay(200)` to wait for background updates before reloading lists.
  - *Fix*: Replaced with structured coroutine `Job` tracking in a synchronized job list. `onDestroy()` calls `job.join()` on each active job without wasting CPU cycles.

---

## 3. Surplus Removed & Archived

- **53 Orphaned `probe_*.py` Test Scripts**:
  - *Problem*: 53 one-off probe scripts resided in `scripts/tests/`, unreferenced by `run.py`, the test runner, or CI.
  - *Action*: Safely archived into `scripts/tests/archive/probes/` so they no longer clutter the active test tree while preserving historical diagnostic utility.

---

## 4. Test Infrastructure Hardening

- **`scripts/tests/tab_swipe_tests.py`**:
  - Rewrote swipe coordinate calculation to target the Compose bottom toolbar pill (`field_center()`) rather than the mid-screen WebView height.
  - Replaced title-dependent readback with domain-based readback (`example.com` / `wikipedia.org`), matching the redesigned floating toolbar's display model.
- **`scripts/tools/adb.py`**:
  - Enhanced `open_tab_switcher()` with Compose accessibility content-description fallback (`"Tabs, N open..."`).
  - Enhanced `tab_entries()` with Compose node recognition.
  - Hardened screen wakefulness detection for wireless ADB devices operating on battery power.

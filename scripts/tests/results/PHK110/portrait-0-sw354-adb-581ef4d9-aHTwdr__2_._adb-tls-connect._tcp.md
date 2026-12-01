# Test run — PHK110 · portrait-0-sw354

- **When:** 2026-10-24T21:34:06+00:00
- **Device:** PHK110 (Oneplus PHK110) — Android 16 (serial `adb-581ef4d9-aHTwdr (2)._adb-tls-connect._tcp`)
- **Config:** portrait, rotation 0°, smallest width 354dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=reload_button
- **Result:** 0/5 passed in 261.0s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_reload_button_hidden_after_load` | Reload/stop button stays hidden on a loaded scrollable page | ❌ fail | 51.0s |
| | _reload button should be hidden after load, got NOTFOUND_ | | |
| `test_reload_button_hidden_after_reload` | Stop button reappears during a second load, then hides again | ❌ fail | 51.4s |
| | _precondition: button hidden after load_ | | |
| `test_short_page_shows_reload_button` | On a short non-scrollable page the reload button stays visible | ❌ fail | 43.0s |
| | _short page should keep the reload button visible, got NOTFOUND_ | | |
| `test_reload_button_tracks_tab_on_ctrl_tab` | CTRL+TAB tab switch updates the reload button to match the tab | ❌ fail | 54.8s |
| | _tab A (scrollable) should hide the button_ | | |
| `test_reload_button_tracks_tab_via_tab_menu` | Tab switch via the tab list drawer updates the reload button | ❌ fail | 55.7s |
| | _scrollable tab should hide the button_ | | |

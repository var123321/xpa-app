# Test run — PHK110 · landscape-90-sw354

- **When:** 2026-09-28T15:32:54+00:00
- **Device:** PHK110 (Oneplus PHK110) — Android 16 (serial `192.168.0.168:40911`)
- **Config:** landscape, rotation 90°, smallest width 354dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=all
- **Result:** 5/5 passed in 41.0s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_smoke_launch` | The app launches and reaches the main browser UI in the foreground | ✅ pass | 2.9s |
| `test_smoke_open_website` | Navigating to a web site loads and the address bar shows its label | ✅ pass | 15.0s |
| `test_smoke_open_settings` | The settings activity opens via its component and renders its content | ✅ pass | 8.9s |
| `test_smoke_background_app_switch` | KEYCODE_APP_SWITCH backgrounds the app; launching brings it back to the front | ✅ pass | 6.6s |
| `test_smoke_background_home` | KEYCODE_HOME backgrounds the app; the activity intent brings it back to the front | ✅ pass | 6.5s |

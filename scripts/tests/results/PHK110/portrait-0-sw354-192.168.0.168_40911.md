# Test run — PHK110 · portrait-0-sw354

- **When:** 2026-09-28T21:26:57+00:00
- **Device:** PHK110 (Oneplus PHK110) — Android 16 (serial `192.168.0.168:40911`)
- **Config:** portrait, rotation 0°, smallest width 354dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=all
- **Result:** 5/5 passed in 37.9s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_smoke_launch` | The app launches and reaches the main browser UI in the foreground | ✅ pass | 3.4s |
| `test_smoke_open_website` | Navigating to a web site loads and the address bar shows its label | ✅ pass | 11.6s |
| `test_smoke_open_settings` | The settings activity opens via its component and renders its content | ✅ pass | 7.8s |
| `test_smoke_background_app_switch` | KEYCODE_APP_SWITCH backgrounds the app; launching brings it back to the front | ✅ pass | 6.8s |
| `test_smoke_background_home` | KEYCODE_HOME backgrounds the app; the activity intent brings it back to the front | ✅ pass | 6.6s |

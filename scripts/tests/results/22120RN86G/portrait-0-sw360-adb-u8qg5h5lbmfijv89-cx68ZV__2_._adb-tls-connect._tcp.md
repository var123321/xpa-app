# Test run — 22120RN86G · portrait-0-sw360

- **When:** 2026-12-01T15:21:01+00:00
- **Device:** 22120RN86G (Redmi 22120RN86G) — Android 14 (serial `adb-u8qg5h5lbmfijv89-cx68ZV (2)._adb-tls-connect._tcp`)
- **Config:** portrait, rotation 0°, smallest width 360dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=all
- **Result:** 1/5 passed in 1232.7s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_smoke_launch` | The app launches and reaches the main browser UI in the foreground | ✅ pass | 5.4s |
| `test_smoke_open_website` | Navigating to a web site loads and the address bar shows its label | ❌ fail | 81.3s |
| | _app lost the foreground while loading the site (top: 'com.google.android.googlequicksearchbox')_ | | |
| `test_smoke_open_settings` | The settings activity opens via its component and renders its content | ❌ fail | 1018.1s |
| | _settings screen did not render (nodes: [])_ | | |
| `test_smoke_background_app_switch` | KEYCODE_APP_SWITCH backgrounds the app; launching brings it back to the front | ❌ fail | 62.7s |
| | _precondition: app in the foreground_ | | |
| `test_smoke_background_home` | KEYCODE_HOME backgrounds the app; the activity intent brings it back to the front | ❌ fail | 62.8s |
| | _precondition: app in the foreground_ | | |

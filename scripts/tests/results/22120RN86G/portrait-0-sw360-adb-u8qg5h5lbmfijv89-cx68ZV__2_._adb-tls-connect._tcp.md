# Test run — 22120RN86G · portrait-0-sw360

- **When:** 2026-12-02T14:42:14+00:00
- **Device:** 22120RN86G (Redmi 22120RN86G) — Android 14 (serial `adb-u8qg5h5lbmfijv89-cx68ZV (2)._adb-tls-connect._tcp`)
- **Config:** portrait, rotation 0°, smallest width 360dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=all
- **Result:** 5/5 passed in 93.4s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_smoke_launch` | The app launches and reaches the main browser UI in the foreground | ✅ pass | 5.8s |
| `test_smoke_open_website` | Navigating to a web site loads and the address bar shows its label | ✅ pass | 55.0s |
| `test_smoke_open_settings` | The settings activity opens via its component and renders its content | ✅ pass | 11.7s |
| `test_smoke_background_app_switch` | KEYCODE_APP_SWITCH backgrounds the app; launching brings it back to the front | ✅ pass | 9.5s |
| `test_smoke_background_home` | KEYCODE_HOME backgrounds the app; the activity intent brings it back to the front | ✅ pass | 9.0s |

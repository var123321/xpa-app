# Test run — 22120RN86G · portrait-0-sw360

- **When:** 2026-12-01T18:56:07+00:00
- **Device:** 22120RN86G (Redmi 22120RN86G) — Android 14 (serial `adb-u8qg5h5lbmfijv89-cx68ZV (2)._adb-tls-connect._tcp`)
- **Config:** portrait, rotation 0°, smallest width 360dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=toolbar_rearms_on_focus_gain
- **Result:** 0/1 passed in 119.5s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_toolbar_rearms_on_focus_gain` | After a first auto-hide, regaining web-view input focus restarts the countdown | ❌ fail | 118.2s |
| | _tool bar never hid again within 17 s of the re-arm_ | | |

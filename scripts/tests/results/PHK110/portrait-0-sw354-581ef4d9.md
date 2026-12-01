# Test run — PHK110 · portrait-0-sw354

- **When:** 2026-11-18T10:11:37+00:00
- **Device:** PHK110 (Oneplus PHK110) — Android 16 (serial `581ef4d9`)
- **Config:** portrait, rotation 0°, smallest width 354dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=test_internal_pages_render_after_scheme_rename
- **Result:** 0/1 passed in 195.0s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_internal_pages_render_after_scheme_rename` | apex:// internal pages load after the fulguris:// scheme rename | ❌ fail | 193.9s |
| | _apex://home left the app without an address bar_ | | |

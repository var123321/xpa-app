# Test run — 22120RN86G · portrait-0-sw360

- **When:** 2026-11-26T20:46:22+00:00
- **Device:** 22120RN86G (Redmi 22120RN86G) — Android 14 (serial `adb-u8qg5h5lbmfijv89-cx68ZV._adb-tls-connect._tcp`)
- **Config:** portrait, rotation 0°, smallest width 360dp
- **Package:** `com.apex.browser.full.agent.debug`
- **Options:** restart=False, keep_tabs=False, orientation=default, filter=all
- **Result:** 3/8 passed in 228.8s

| Test | Description | Result | Duration |
|---|---|---|---|
| `test_home_customise_sheet_opens` | Gear in the header opens the Customise Home sheet; all sections reachable | ✅ pass | 33.2s |
| `test_home_customise_cards_per_row` | Cards-per-row re-flows the grid and survives a relaunch | ❌ fail | 20.9s |
| | _Customise Home sheet did not open_ | | |
| `test_home_customise_hide_labels` | Show site names off hides tile captions, keeps group headers | ❌ fail | 26.5s |
| | _tile labels are still on screen after turning 'Show site names' off_ | | |
| `test_home_customise_sections_hidden_but_gear_reachable` | Sections hide independently; the gear stays reachable | ❌ fail | 32.6s |
| | _greeting should be hidden_ | | |
| `test_home_customise_reset_layout` | Reset layout restores display defaults without unpinning favorites | ⚠️ error | 19.9s |
| | __require() got an unexpected keyword argument 'lowest'_ | | |
| `test_home_favorites_hidden_until_starred` | No favorites = no row; starring in Manage Library reveals it above the groups | ⚠️ error | 20.7s |
| | __require() got an unexpected keyword argument 'lowest'_ | | |
| `test_home_favorites_from_tile_long_press` | Long-press a tile to pin it; it then shows in Favorites and its group | ✅ pass | 26.4s |
| `test_home_customise_group_order` | Moving a group up reorders the home screen, and the order persists | ✅ pass | 45.6s |

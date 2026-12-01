# Shareable Focus Spaces

A **space** is a named session (a set of tabs) encoded into a single link that another
Apex user can open in one tap. It makes the app's most distinctive feature — keeping
several isolated sets of tabs instead of one crowded window — something you can hand to
someone else, instead of something only you see.

## Link format

```
apex://space/v1/<base64url(deflate(json))>
```

The payload is intentionally tiny and versioned by the path segment:

```json
{"n":"Research","t":[{"u":"https://example.com","t":"Example"}, ...]}
```

- `n` — the space name (also the name of the session it is imported as).
- `t` — the tabs, in order. Only the **URL and title** travel.
- Deflate (raw, no zlib header) then Base64url, no padding, no line wraps.

Code: `app/src/main/java/apex/browser/browser/sessions/FocusSpaces.kt`
(`encode` / `decode` / `fromSessionFile` / `importAsNewSession`).

## Where it is exposed in the UI

- **Sessions list** (`session_list_item.xml`) — a share button on every row, hidden in
  edit mode. Built in `SessionViewHolder.shareSpace()` and encoded by
  `WebBrowserActivity.buildFocusSpace(name)`.
- The current session is encoded from the **live tab list**, because its file on disk is
  written asynchronously and lags behind what the user sees. Any other session is read
  from its persisted file — that is the only copy that exists.

Long-press on a row is deliberately **not** a share trigger: `SessionsPopupWindow`
attaches an `ItemTouchHelper` with `aLongPressDragEnabled = true`, so long-press is
already the drag-to-reorder gesture.

## Import path

1. `AndroidManifest.xml` declares a dedicated `VIEW` filter for
   `scheme="apex" host="space"`. It is separate from the generic browser filter because
   that one also declares mime types, and a typeless `ACTION_VIEW` does not match a
   filter that declares mime types.
2. `WebBrowserActivityNewIntent.kt` — `focusSpaceLinkFrom()` runs **first** inside
   `doOnNewIntent()`, before the domain-rules/URL handling, and accepts either:
   - `ACTION_VIEW` with the link as intent data (tapping the link), or
   - `ACTION_SEND` with the link embedded in shared text (forwarding a chat message).
3. `WebBrowserActivity.importFocusSpace()` decodes, writes a new session file, and
   `switchToSession()`es to it (`doOnceAfterInitialization`, so a cold start from a link
   works too).

`importAsNewSession()` deliberately does **not** call `SessionsManager.setCurrentSession()`:
`TabsManager.switchToSession()` saves the previous session, then early-returns when the
target is already current — setting it early would make the import appear to succeed
while no tab ever loaded.

## Safety

The payload is hostile input from another app, so:

- **Only `http` / `https` with a host** are kept, on both encode and decode. A shared
  space can never inject `javascript:`, `data:`, `intent:`, `file:` or `content:`.
- The inflated JSON is capped at **256 KB**, so a decompression bomb cannot exhaust memory.
- At most **50 tabs** are imported.
- The name is sanitised against the characters the session-name input filter forbids
  (it becomes a file name: `SESSION_<name>`) and made unique against existing sessions.
- No cookies, form data, history or WebView state is carried; imported tabs load fresh.

## Known limitation — no https landing page

The link only resolves on a device where **Apex is installed**. A link that unfurls in a
chat and works for anyone needs an owned https domain serving a landing page (plus
`assetlinks.json` for app links). This app owns no domain, so the custom scheme is the
honest version. If a domain is ever bought, the same payload can move behind
`https://…/space/<payload>` and the encoder does not change.

## Manual verification

```powershell
python scripts/tools/install.py --build --all
python scripts/tools/launch.py --restart --all
# Sessions list -> share button on a row -> copy the apex://space/v1/... link
python scripts/tools/adb.py  # or any adb shell:
adb shell am start -a android.intent.action.VIEW -d "apex://space/v1/<payload>"
```

Expected: a snackbar `Imported "<name>" with N tabs`, a new entry in the sessions list,
and the tab list switched to it.

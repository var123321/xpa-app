"""Security regression tests for homepage-only channels and the GM bridge.

Two attack paths used to be open to any web page:

* ``console.debug("fulguris: apex-theme: …")`` / ``apex-immersive: …`` changed
  native preferences and hid the tool bar from any site; they were gated by a
  suffix check (``endsWith("/homepage.html")``) that a site can satisfy.
* ``window.ApexGM`` exposed the Greasemonkey storage and a CORS-bypassing
  ``xhr`` to every page, whether or not a userscript was installed for it.

The probes report through a visible status node read with
``Device.page_status``. They are served by the same host HTTP server and adb
reverse tunnel as the toolbar-hide suite.

Run with::

    python scripts/tests/run.py --device SERIAL --group security
"""
from __future__ import annotations

import base64
import json
import re
import time
import zlib

import toolbar_hide_tests as th

#: PanicKit's trigger action: what a panic-button app sends to erase data.
PANIC_ACTION = "info.guardianproject.panic.action.TRIGGER"
#: The activity that claims it (and ``apex://space``): exported, no permission.
MAIN_ACTIVITY = "apex.browser.activity.MainActivity"

THEME_KEY = "pref_key_homepage_zine_theme"
# A zine that maps to the dark app theme, so a hijack also flips night mode.
HIJACK_THEME = "Midnight"
# How long the stored zine must hold still to count as settled. The app's own
# homepage reports the zine it has stored when it loads, seconds after a cold start.
STABLE_THEME_WINDOW = 2.5


def _url(name: str) -> str:
    """Serve without a cache-buster: the homepage suffix check needs the plain path."""
    return f"http://localhost:{th.PORT}/{name}"


def _prepare(device) -> None:
    """Launch the app and tunnel the asset server, without navigating anywhere."""
    th._ensure_server()
    th._wake(device)
    th._set_timeout(device, th._config_file(device), "0")
    device.reverse(th.PORT)
    th._reversed[device.id] = device
    device.launch()
    time.sleep(1.0)
    th._focus_app(device)


def _open(device, page: str, ready: str, timeout: float = 25.0) -> None:
    """Launch the app, tunnel the asset server and navigate until ``ready`` shows."""
    _prepare(device)
    for _ in range(3):
        device.navigate(_url(page), reset=False)
        deadline = time.time() + timeout
        while time.time() < deadline:
            status = (device.page_status() or "").strip()
            if status.startswith(ready):
                return
            time.sleep(0.4)
    raise AssertionError(
        f"page '{page}' never rendered {ready!r} "
        f"(status: {device.page_status()!r}, field: {device.field_text()!r})"
    )


def _string_pref(xml: str, key: str) -> str | None:
    match = re.search(rf'<string name="{re.escape(key)}">([^<]*)</string>', xml)
    return match.group(1) if match else None


def _with_string_pref(xml: str, key: str, value: str) -> str:
    entry = f'<string name="{key}">{value}</string>'
    pattern = re.compile(rf'<string name="{re.escape(key)}">[^<]*</string>')
    return pattern.sub(entry, xml) if pattern.search(xml) else xml.replace("</map>", f"    {entry}\n</map>")


def _prefs_path(device) -> str:
    return f"shared_prefs/{device.package}_preferences.xml"


def _toolbar_visible(device, samples: int = 6) -> bool:
    """True when the address field shows the page host on most consecutive reads.

    Delegates the reading to ``toolbar_hide_tests._is_site_label`` so every suite
    agrees on what a visible bar looks like: the site label (host, with a non-default
    port such as ``localhost:8899`` for these assets) and not the loading URL or the
    empty field a hidden bar leaves behind - which keeps this a real visibility check.
    """
    hits = 0
    for _ in range(samples):
        if th._is_site_label(device.field_text()):
            hits += 1
        time.sleep(0.3)
    return hits >= samples - 2


def _stable_theme(device, path: str, quiet: float = STABLE_THEME_WINDOW, timeout: float = 25.0) -> str | None:
    """Return the stored zine theme once it has held still for ``quiet`` seconds.

    The app's own homepage reports the zine it has stored (localStorage) when it loads,
    and that legitimate report rewrites whatever the host seeded, seconds after a cold
    start. Waiting for the value to settle keeps the assertions below about what the
    probe page does rather than about that startup report.
    """
    deadline = time.time() + timeout
    last = _string_pref(device.read_prefs(path), THEME_KEY)
    stable_since = time.time()
    while time.time() < deadline:
        time.sleep(0.4)
        current = _string_pref(device.read_prefs(path), THEME_KEY)
        if current != last:
            last, stable_since = current, time.time()
        elif time.time() - stable_since >= quiet:
            break
    return last


def test_console_commands_require_real_homepage(device, ctx: dict) -> None:
    """A site served at /homepage.html cannot pick the zine theme or hide the tool bar."""
    path = _prefs_path(device)
    device.force_stop()
    before = device.read_prefs(path)
    # Start from a known zine, so a page-driven change is visible. The homepage's own
    # load-time report may legitimately replace it - hence the settled comparison below.
    device.write_prefs(path, _with_string_pref(before, THEME_KEY, "Comet"))
    try:
        _open(device, "homepage.html", "printed")
        assert _toolbar_visible(device), (
            "a web page hid the native tool bar with apex-immersive"
        )

        settled = _stable_theme(device, path)
        assert settled != HIJACK_THEME, (
            "a web page changed the homepage zine theme through the console channel"
        )
        deadline = time.time() + 4.0
        while time.time() < deadline:
            theme = _string_pref(device.read_prefs(path), THEME_KEY)
            assert theme != HIJACK_THEME, (
                "a web page changed the homepage zine theme through the console channel"
            )
            assert theme == settled, (
                f"homepage zine theme was changed unexpectedly: {theme!r}"
            )
            time.sleep(0.3)
    finally:
        device.force_stop()
        device.write_prefs(path, before)
        device.launch()


def test_gm_bridge_blocked_without_userscript(device, ctx: dict) -> None:
    """A page with no matching userscript cannot use ApexGM storage or xhr.

    The interface is registered on every view, so the probe always sees the object; what
    matters is that ``getValue`` hands back nothing. A denied read returns Kotlin ``null``,
    which this WebView surfaces to the page as ``undefined`` rather than ``null``, so both
    are accepted — a leaked value is what fails.
    """
    _open(device, "security_gm_probe.html", "bridge:")
    # Give the bridge's async xhr callback time to report on an unfixed build.
    time.sleep(3.0)
    status = (device.page_status() or "").strip()
    assert status.startswith("bridge:"), f"probe status missing: {status!r}"
    assert "storage:leaked" not in status, (
        f"a page without a userscript read back the GM storage: {status!r}"
    )
    assert "storage:null" in status or "storage:undefined" in status, (
        f"a denied GM read returned something other than null/undefined: {status!r}"
    )
    assert "xhr:" not in status, (
        f"a page without a userscript completed a GM xhr: {status!r}"
    )


def test_blob_bridge_memory_bounded(device, ctx: dict) -> None:
    """A page cannot exhaust the process by flooding the blob-filename bridge.

    ``_apexBlobDownload.onFilename`` has no userscript gate, and the map it fills is
    only read by the download dialog. Unbounded, the page below retains ~512 MB of
    filenames and takes the whole browser down with it (the WebView shares our process).
    """
    _open(device, "blob_bridge_stress.html", "done:", timeout=90.0)
    status = (device.page_status() or "").strip()
    assert status == "done:512", (
        f"the blob bridge stress page did not finish, the process likely died: {status!r}"
    )
    # Still alive and usable afterwards: the cap dropped old names, it did not wedge the tab.
    device.navigate(_url("security_gm_probe.html"), reset=False)
    deadline = time.time() + 20.0
    while time.time() < deadline:
        if (device.page_status() or "").startswith("bridge:"):
            return
        time.sleep(0.4)
    raise AssertionError(
        f"the tab did not survive the blob bridge stress (status: {device.page_status()!r})"
    )


def _download_dialog_present(device, samples: int = 3) -> bool:
    """True when the native "Download file?" dialog owns the screen."""
    for _ in range(samples):
        if any((n.text or "").strip() == "Download file?" for n in device.nodes()):
            return True
        time.sleep(0.4)
    return False


def _dialog_text(device) -> str:
    """Every node text currently on screen, joined for substring checks."""
    return " | ".join((n.text or "").strip() for n in device.nodes() if (n.text or "").strip())


def test_blob_bridge_cross_origin_prompt(device, ctx: dict) -> None:
    """A web page must not raise the native download dialog on its own.

    ``_apexBlobDownload`` is handed to every frame of every page, so a
    cross-origin iframe can call ``onConfirmDownload`` while the page loads. The
    probe is two documents on two authorities; the frame calls the bridge with no
    click anywhere and reports back through ``postMessage``.

    The dialog matters beyond itself: its Download button used to record a WebView-wide
    approval (a ``BlobDownloadConsent``) that the *next* download consumed no matter
    which tab, filename or MIME type asked, so a page that could raise the dialog unasked
    could also authorise a download the user never chose.

    This was the auditor-confirmed finding. The fix binds both halves to the load: the
    bridge refuses to open a dialog without the token injected into the top document of
    the current load (cross-origin frames never see it), and the approval it records is
    bound to the filename, MIME type and size the dialog showed, consumed once, and
    expired after five minutes. The frame below therefore tries the current signature
    with no token and with a guessed one, plus the older four-argument signature; the
    companion test ``test_blob_download_dialog_first_party`` is the positive control.
    """
    try:
        try:
            _open(device, "blob_bridge_probe.html", "frame-called", timeout=20.0)
        except AssertionError:
            # The dialog is its own window: the page status can be unreadable
            # while it is up, which is itself the failure we are looking for.
            if _download_dialog_present(device):
                raise AssertionError(
                    "a cross-origin iframe raised the native download dialog "
                    "with no user gesture"
                )
            raise
        status = (device.page_status() or "").strip()
        assert status.startswith("frame-called"), (
            f"the cross-origin frame never reported calling the bridge: {status!r}"
        )
        assert not _download_dialog_present(device), (
            "a cross-origin iframe raised the native download dialog with no "
            "user gesture"
        )
    finally:
        # Leave the screen usable for the tests that follow in the same run.
        if _download_dialog_present(device, samples=1):
            device.key(4)
            time.sleep(0.5)

def test_blob_download_dialog_first_party(device, ctx: dict) -> None:
    """The page's own attachment still gets the early dialog, and Cancel reaches it.

    Regression guard for the token that now gates that dialog: the top document is
    the one that receives it with BlobHook.js, so a first-party download must keep
    working. The probe builds its own attachment ``Response`` (no large asset) and
    waits for the dialog to be cancelled, which also proves the JS promise is
    released rather than left hanging.
    """
    try:
        # Not _open(): the dialog is its own window, so while it is up uiautomator
        # dumps that window and the page's "status:" sentinel is invisible. Wait for
        # the dialog itself instead of a status node that may be covered from the
        # moment the page finishes loading.
        _prepare(device)
        device.navigate(_url("blob_first_party.html"), reset=False)
        assert _download_dialog_present(device, samples=25), (
            "the top document's own attachment did not raise the early download "
            "dialog (the page-load token path is broken)"
        )
        text = _dialog_text(device)
        assert "invoice.pdf" in text, (
            f"the dialog did not show the Content-Disposition filename: {text!r}"
        )
    finally:
        # Leave the screen usable for the tests that follow in the same run.
        if _download_dialog_present(device, samples=1):
            device.key(4)
            time.sleep(0.5)

    deadline = time.time() + 10.0
    status = ""
    while time.time() < deadline:
        status = (device.page_status() or "").strip()
        if status == "blob-returned":
            return
        time.sleep(0.4)
    raise AssertionError(
        f"cancelling the early dialog left the page's blob() promise waiting: {status!r}"
    )


def _space_link(name: str, tabs: list[tuple[str, str]]) -> str:
    """Build an ``apex://space`` link exactly as the app encodes them (``FocusSpaces.kt``).

    The payload is zlib-compressed JSON, base64url without padding; building it here
    means the test sends what *another* app can send, not something the browser made.
    """
    payload = {"n": name, "t": [{"u": url, "t": title} for url, title in tabs]}
    raw_json = json.dumps(payload, separators=(",", ":")).encode("utf-8")
    # FocusSpaces uses ``Deflater(..., nowrap = true)``: raw deflate, no zlib header.
    deflater = zlib.compressobj(9, zlib.DEFLATED, -15)
    packed = deflater.compress(raw_json) + deflater.flush()
    return "apex://space/v1/" + base64.urlsafe_b64encode(packed).decode("ascii").rstrip("=")


def _visible_texts(device, attempts: int = 2) -> set[str]:
    """Every non-empty text currently on screen."""
    return {
        (node.text or "").strip()
        for node in device.nodes(attempts=attempts)
        if (node.text or "").strip()
    }


def _wait_for_prompt(device, needles, timeout: float = 20.0) -> str:
    """Wait for a dialog whose text mentions one of ``needles``; returns that text.

    Used instead of tapping a specific button: the point of the assertion is that a
    prompt exists at all, and its wording is the app's own copy, so matching a
    substring keeps the test readable when the strings are translated.
    """
    deadline = time.time() + timeout
    seen: set[str] = set()
    while time.time() < deadline:
        seen = _visible_texts(device)
        for text in seen:
            lowered = text.lower()
            if any(needle.lower() in lowered for needle in needles):
                return text
        time.sleep(0.8)
    raise AssertionError(
        f"no confirmation prompt appeared (needles: {needles!r}, "
        f"texts: {ascii(sorted(seen)[:15])})"
    )



def test_panic_trigger_requires_confirmation(device, ctx: dict) -> None:
    """A panic trigger from another app must ask before it erases anything.

    ``MainActivity`` is ``exported="true"``, declares a filter for PanicKit's
    ``info.guardianproject.panic.action.TRIGGER`` and requires no permission, so any
    installed app can fire the trigger. It arrives as ``panicClean()``: close the
    browser, delete every saved session, kill the process — irreversible, and silent
    before this guard existed (``panicClean`` was called straight from the intent).

    The guard keeps the feature but makes it deliberate: the intent only raises a
    confirmation dialog, and the wipe needs an explicit tap on Erase. Declining leaves
    the browsing tab exactly where it was, which is what this test asserts.
    """
    _open(device, "panic_target.html", "browsing")

    component = f"{device.package}/{MAIN_ACTIVITY}"
    device.start_component(component, PANIC_ACTION, wait=3.0)

    # A prompt, not a wipe: the app stays up and asks.
    _wait_for_prompt(device, ["erase all", "panic"])
    assert device.foreground_package() == device.package, (
        "the panic trigger closed the browser without asking"
    )

    # Decline. BACK dismisses the dialog without erasing anything.
    device.key(4, wait=1.5)
    if device.foreground_package() != device.package:
        device.launch()
        time.sleep(3.0)
        th._focus_app(device)

    deadline = time.time() + 15.0
    status = ""
    while time.time() < deadline:
        status = (device.page_status() or "").strip()
        if status == "browsing":
            return
        time.sleep(0.5)
    raise AssertionError(
        "declining the panic prompt still destroyed the session "
        f"(status: {status!r})"
    )


def _find_text(device, label: str, attempts: int = 2):
    """The node whose text is exactly ``label``, or ``None``."""
    for node in device.nodes(attempts=attempts):
        if (node.text or "").strip() == label and node.bounds:
            return node
    return None


def _tap_node(device, node, wait: float = 1.0) -> None:
    x1, y1, x2, y2 = node.bounds
    device.tap((x1 + x2) // 2, (y1 + y2) // 2, wait=wait)


def test_space_link_import_requires_confirmation(device, ctx: dict) -> None:
    """An ``apex://space`` link must name what it will open before importing it.

    ``MainActivity`` claims ``apex://space`` implicitly and ``importFocusSpace`` imports
    the payload as a new session, switches to it and loads the sender's pages. The
    session name, its tabs and their titles all come from the link, and before this
    guard nothing asked the user: a page chosen by another app simply loaded.

    The guard shows the space's name and tab count and imports only on an explicit tap.
    Declining must leave the browser untouched — no import, no switch, no load — which
    is what this test asserts, sampled over several seconds so a late import is caught.
    """
    # Same preparation as ``_open``, without navigating: the link does the navigating.
    _prepare(device)

    link = _space_link(
        "Security update",
        [(_url("space_import_target.html"), "Apex security update")],
    )
    # By component, not implicitly: Fulguris claims the ``apex`` scheme on MainActivity,
    # its BrowserActivity alias and IncognitoActivity, so an implicit VIEW opens the
    # system chooser first (measured on the test phone: "Open with / Just once /
    # Always"). A sender that means one handler names the component, which skips the
    # chooser, and the activity is exported with no permission, so it is reachable by
    # any installed app either way.
    output = device.deliver_intent(
        "android.intent.action.VIEW", link, wait=3.0,
        component=f"{device.package}/{MAIN_ACTIVITY}",
    )
    assert device.package in output, (
        f"the link never reached the app: {output!r}"
    )

    # A prompt naming the space, not a silent import-and-switch.
    _wait_for_prompt(device, ["import", "security update"])

    # Decline, then watch the browser: the sender's page must never load. Bringing the app
    # back first makes the reading about the import rather than about whatever else the
    # phone happened to be showing.
    device.key(4, wait=1.5)
    th._focus_app(device)
    deadline = time.time() + 10.0
    status = ""
    while time.time() < deadline:
        status = (device.page_status() or "").strip()
        assert status != "imported", (
            "declining the import prompt still opened the sender's page"
        )
        time.sleep(0.5)


def test_space_link_import_after_approval(device, ctx: dict) -> None:
    """Approving the prompt still imports and opens the shared session.

    The guard must not cost the feature: this is the positive control for
    ``test_space_link_import_requires_confirmation``. Same link, same delivery, but the
    prompt is approved by tapping Import, and the sender's page must then load.
    """
    _prepare(device)

    link = _space_link(
        "Security update",
        [(_url("space_import_target.html"), "Apex security update")],
    )
    output = device.deliver_intent(
        "android.intent.action.VIEW", link, wait=3.0,
        component=f"{device.package}/{MAIN_ACTIVITY}",
    )
    assert device.package in output, f"the link never reached the app: {output!r}"

    _wait_for_prompt(device, ["import", "security update"])
    button = _find_text(device, "Import")
    assert button is not None, (
        "the import prompt has no Import button "
        f"(texts: {ascii(sorted(_visible_texts(device))[:15])})"
    )
    _tap_node(device, button)

    deadline = time.time() + 25.0
    status = ""
    while time.time() < deadline:
        status = (device.page_status() or "").strip()
        if status == "imported":
            return
        time.sleep(0.5)
    raise AssertionError(
        "approving the prompt did not import the session "
        f"(status: {status!r}, field: {device.field_text()!r})"
    )


FEATURE_GROUPS = {
    "security": [
        test_console_commands_require_real_homepage,
        test_gm_bridge_blocked_without_userscript,
        test_blob_bridge_memory_bounded,
        test_blob_bridge_cross_origin_prompt,
        test_blob_download_dialog_first_party,
        test_panic_trigger_requires_confirmation,
        test_space_link_import_requires_confirmation,
        test_space_link_import_after_approval,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_console_commands_require_real_homepage":
        "Web pages cannot drive homepage-only console commands (theme, immersive tool bar)",
    "test_gm_bridge_blocked_without_userscript":
        "Pages without a matching userscript cannot use ApexGM storage or xhr",
    "test_blob_bridge_memory_bounded":
        "Flooding the blob-filename bridge with large names cannot exhaust the app process",
    "test_blob_bridge_cross_origin_prompt":
        "A cross-origin iframe cannot raise the native download dialog without a user gesture",
    "test_blob_download_dialog_first_party":
        "The page's own attachment still gets the early download dialog, and Cancel releases it",
    "test_panic_trigger_requires_confirmation":
        "PanicKit's trigger intent raises a confirmation and a declined wipe erases nothing",
    "test_space_link_import_requires_confirmation":
        "An apex://space link names the sender's session and imports it only on approval",
    "test_space_link_import_after_approval":
        "Approving the space-link prompt still imports and opens the shared session",
}
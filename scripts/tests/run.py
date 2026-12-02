#!/usr/bin/env python3
"""Run the device UI tests over adb.

Without ``--test`` or ``--group`` the fast **smoke** group is the default
(launch, open a site, open settings, background/foreground) — pass ``--group all``
or ``--test <substr>`` to select something else.

Examples:
    # Run the smoke group on a specific device (the default selection)
    python scripts/tests/run.py --device 192.168.178.67:5555

    # Run every test on every connected device
    python scripts/tests/run.py --all --group all

    # Run a single test (by name or unique prefix)
    python scripts/tests/run.py --device SERIAL --test suggestions

    # Restart the app between tests (default keeps it running, which is faster)
    python scripts/tests/run.py --all --restart

    # Keep the tabs tests create (default closes them after each test, as
    # hygiene; the tab count itself has no performance impact)
    python scripts/tests/run.py --all --keep-tabs

    # Force an orientation and record the configuration it ran in
    python scripts/tests/run.py --device R58R91GBTZK --orientation landscape

    # Show a device notification with the test currently running
    python scripts/tests/run.py --device 192.168.178.67:5555 --notify

    # List available tests
    python scripts/tests/run.py --list

Each run is saved under scripts/tests/results/<MODEL>/ as a YAML record plus a
Markdown table (with per-test descriptions) so runs, results and regressions
can be tracked for a specific device model and screen/orientation — see
results.py.
"""
from __future__ import annotations

import argparse
import os
import re
import sys
import time
import traceback

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "tools"))
import adb
import framework
import results as results_store
import url_field_tests as suite
import smoke_tests
import cursor_tests
import rotation_tests
import settings_tests
import toolbar_hide_tests
import link_handling_tests
import homepage_pom_tests
import tab_swipe_tests
import security_tests
import home_customise_tests

# All tests across every suite, plus a merged description map for the reports.
ALL_TESTS = (suite.ALL_TESTS + smoke_tests.ALL_TESTS + cursor_tests.ALL_TESTS
             + rotation_tests.ALL_TESTS + settings_tests.ALL_TESTS
             + toolbar_hide_tests.ALL_TESTS + link_handling_tests.ALL_TESTS
             + homepage_pom_tests.ALL_TESTS + tab_swipe_tests.ALL_TESTS
             + home_customise_tests.ALL_TESTS
             + security_tests.ALL_TESTS)
TEST_DESCRIPTIONS = {**suite.TEST_DESCRIPTIONS, **smoke_tests.TEST_DESCRIPTIONS,
                     **cursor_tests.TEST_DESCRIPTIONS, **rotation_tests.TEST_DESCRIPTIONS,
                     **settings_tests.TEST_DESCRIPTIONS,
                     **toolbar_hide_tests.TEST_DESCRIPTIONS,
                     **link_handling_tests.TEST_DESCRIPTIONS,
                     **homepage_pom_tests.TEST_DESCRIPTIONS,
                     **tab_swipe_tests.TEST_DESCRIPTIONS,
                     **home_customise_tests.TEST_DESCRIPTIONS,
                     **security_tests.TEST_DESCRIPTIONS}

# Named feature groups that can be run as a subset via --group. The address-bar groups come
# from url_field_tests; cursor_tests defines the cursor feature groups. "cursor" is a
# convenience alias for all of them, and "all" runs every test.
FEATURE_GROUPS = dict(smoke_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(suite.FEATURE_GROUPS)
FEATURE_GROUPS.update(cursor_tests.FEATURE_GROUPS)
FEATURE_GROUPS["cursor"] = cursor_tests.ALL_TESTS
FEATURE_GROUPS.update(rotation_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(settings_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(toolbar_hide_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(link_handling_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(homepage_pom_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(tab_swipe_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(home_customise_tests.FEATURE_GROUPS)
FEATURE_GROUPS.update(security_tests.FEATURE_GROUPS)
FEATURE_GROUPS["all"] = ALL_TESTS


def select_tests(name: str | None, group: str | None) -> tuple[list, str | None]:
    """Resolve the tests to run.

    Returns ``(tests, group_or_None)``. When neither ``--test`` nor ``--group``
    is given, the fast **smoke** group is the default — a full-suite run is an
    explicit choice (``--group all``) because it is slow on real devices.
    """
    if name:
        base = ALL_TESTS  # --test searches every suite, not just the default group
        tests = [t for t in base if name in t.__name__]
        if not tests:
            print(f"No test matches '{name}'.")
            sys.exit(2)
        return tests, None
    if group is None:
        group = "smoke"
    if group not in FEATURE_GROUPS:
        print(f"Unknown group '{group}'. Available: {', '.join(sorted(FEATURE_GROUPS))}")
        sys.exit(2)
    return FEATURE_GROUPS[group], group


def run_one(t, device, ctx: dict) -> tuple[float, str | None]:
    """Run a single test with timing. Returns (elapsed seconds, error line or None).

    The tabs the test created are closed again afterwards (hygiene) unless
    --keep-tabs was passed; see framework.tabs_opened() / framework.keep_tabs().
    """
    framework.reset_tab_counter()
    t0 = time.monotonic()
    try:
        t(device, ctx)
        result: str | None = None
    except AssertionError as e:
        result = f"FAIL  {t.__name__}: {e}"
    except Exception as e:  # noqa: BLE001
        traceback.print_exc()
        result = f"ERROR {t.__name__}: {e}"
    elapsed = time.monotonic() - t0
    if not framework.keep_tabs() and framework.tabs_opened() > 0:
        device.close_tabs(framework.tabs_opened())
    return elapsed, result


#: The app's own direct-ad system persists its on/off switch in this file. It is a
#: separate SharedPreferences file, not the main settings one.
AD_PREFS_PATH = "shared_prefs/direct_ads_prefs.xml"


def _disable_direct_ads(device) -> str:
    """Turn the app's direct-ad system off for the duration of the run.

    ``DirectAdSystem`` opens a NEW in-app tab every 4 page loads (and after a 15 s
    cooldown) pointing at a Monetag direct link. That tab becomes the current one,
    so an address-bar test that navigated to its own page suddenly reads — and types
    into — the ad page instead: the observed symptom was ``resultsearchnow.com``
    (the Monetag redirect target) replacing example.com midway through a test, which
    then read an empty field because the overlay had been dismissed by the tab swap.
    Every ad also leaves a tab behind, which is why a session drifted to 4+ tabs.

    Flipping the persisted switch is the least invasive way to get a deterministic
    page: it is host-side, needs no product-code change, and it is the same prefs
    rewrite the cursor suite already does. The app is stopped first so it cannot
    write its in-memory value back over ours on exit.

    Returns a short status line for the run header.
    """
    device.force_stop()
    xml = device.read_prefs(AD_PREFS_PATH)
    if "<map" not in xml:
        # Not created yet: write a minimal file, which makes the code default (on)
        # irrelevant because the stored value now wins.
        xml = ('<?xml version=\'1.0\' encoding=\'utf-8\' standalone=\'yes\' ?>\n'
               "<map>\n</map>\n")
    if '<boolean name="enabled"' in xml:
        xml = re.sub(r'<boolean name="enabled" value="[^"]*" />',
                     '<boolean name="enabled" value="false" />', xml)
    else:
        xml = xml.replace("</map>", '    <boolean name="enabled" value="false" />\n</map>')
    device.write_prefs(AD_PREFS_PATH, xml)
    return "direct-ad system disabled (no ad tabs stealing the page)"


def _status(error: str | None) -> str:
    if error is None:
        return "pass"
    return "error" if error.startswith("ERROR") else "fail"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--device", help="Target a specific adb device serial")
    parser.add_argument("--all", action="store_true", help="Run on all connected devices")
    parser.add_argument("--test", help="Run only tests whose name contains this substring (searches all suites)")
    parser.add_argument("--group", help="Run only a named feature group (e.g. smoke, cursor, cursor-movement, all); default: smoke")
    parser.add_argument("--package", help="Override the app package to test")
    parser.add_argument("--restart", action="store_true",
                        help="Restart the app between tests (default: keep it running, faster)")
    parser.add_argument("--keep-tabs", action="store_true",
                        help="Do not close the tabs tests create (default: close them after each test; hygiene, no perf impact)")
    parser.add_argument("--orientation", choices=framework.ORIENTATIONS,
                        help="Force device orientation before running (portrait/landscape/sensor); recorded in the results")
    parser.add_argument("--no-save", action="store_true",
                        help="Do not append the run to scripts/tests/results/")
    parser.add_argument("--notify", action="store_true",
                        help="Show a device notification with the test currently running (dismissed at the end)")
    parser.add_argument("--list", action="store_true", help="List available tests and exit")
    args = parser.parse_args()

    framework.reset_between_tests(args.restart)
    framework.set_keep_tabs(args.keep_tabs)

    if args.list:
        for t in ALL_TESTS:
            print(t.__name__)
        return 0

    devices = framework.resolve_devices(args.device, args.all, args.package)
    tests, selected_group = select_tests(args.test, args.group)
    if not args.test and not args.group:
        print("No --test/--group given; running the default 'smoke' group "
              f"({len(tests)} tests). Use --group <name> or --group all to select otherwise.")

    overall_ok = True
    total_start = time.monotonic()
    for device in devices:
        package = device.package
        saved_state = None
        if args.orientation:
            saved_state = device.orientation_state()
            device.set_orientation(args.orientation)
        config = device.config()
        print(f"\n=== {device.label()}  [{package}] ===")
        print(f"  config: {config['config_id']}  "
              f"({config['orientation']}, rot {config['rotation']}°, sw{config['smallest_width_dp']}dp, "
              f"Android {config['android']})")
        # Start from a single home tab. The app's session persists across runs and
        # belongs to whoever used it last: a leftover page can redirect or open a
        # popunder that steals the current tab *while a test is navigating*, so the
        # label/focus assertions then read another site's state. --keep-tabs protects
        # the tabs THIS run creates (see run_one); the tabs inherited from an
        # earlier run are exactly the ones to close, so the reset always runs.
        try:
            # The switcher is read from a dump of the app's own window, so the app
            # has to be on screen: closing the tabs of a killed or backgrounded
            # app would silently do nothing.
            device.launch(wait=2.0)
            ok = adb.close_all_tabs(device.id)
            if not ok:
                # Anything covering the app window (a confirmation dialog left
                # behind by an earlier run, a fullscreen video) hides the tool
                # bar, and the reset used to be skipped: the leftover tab then
                # poisoned the next run's first navigate. Dismiss and retry.
                adb.key(device.id, adb.KEY_BACK, 1.0)
                ok = adb.close_all_tabs(device.id)
            if ok:
                print(" tabs: session reset to a single home tab")
            else:
                print(" note: could not reset tabs (session hygiene); continuing")
        except Exception as e:  # noqa: BLE001 - hygiene must never fail a run
            print(f" note: tab reset failed ({e}); continuing")
        # A phone left plugged in drops into Doze mid-run; while dozing, injected keys
        # are swallowed and every UI read comes back empty, which fails tests for
        # reasons that have nothing to do with the app. Hold it awake for the run.
        try:
            adb.keep_awake(device.id, True)
            adb.ensure_awake(device.id)
            print(f"  awake: held awake for the run (was {adb.wakefulness(device.id)})")
        except Exception as e:  # noqa: BLE001 - must never fail a run
            print(f"  note: could not hold the device awake ({e}); continuing")
        # The app's own direct-ad system opens a new tab every 4 page loads and that
        # tab steals the page under test (see _disable_direct_ads).
        try:
            print(f"  ads: {_disable_direct_ads(device)}")
        except Exception as e:  # noqa: BLE001 - must never fail a run
            print(f"  note: could not disable the direct-ad system ({e}); continuing")
        ctx: dict = {"notes": []}
        passed = 0
        timings: list[tuple[str, float]] = []
        test_records: list[dict] = []
        device_start = time.monotonic()
        if args.notify:
            # Clear any leftover from a previously crashed run, then show the run banner.
            try:
                adb.dismiss_test_notification(device.id)
                adb.post_test_notification(device.id, f"Running {len(tests)} test(s) on {device.label()}")
            except Exception as e:  # noqa: BLE001 - never let a notification fail a run
                print(f"  note: --notify unavailable on this device ({e}); continuing without it")
        for i, t in enumerate(tests, 1):
            if args.notify:
                try:
                    adb.post_test_notification(device.id, f"({i}/{len(tests)}) {t.__name__}")
                except Exception:  # noqa: BLE001 - notification is cosmetic; never fail a run
                    pass
            # Cheap guard: a long test can still outlive the screen-off window.
            try:
                adb.ensure_awake(device.id)
            except Exception:  # noqa: BLE001 - never fail a run over this
                pass
            elapsed, error = run_one(t, device, ctx)
            timings.append((t.__name__, elapsed))
            record = {"name": t.__name__, "status": _status(error), "duration_s": round(elapsed, 1)}
            if error:
                overall_ok = False
                record["message"] = error.split(": ", 1)[-1]
                print(f"  {error}  ({elapsed:.1f}s)")
            else:
                passed += 1
                print(f"  PASS  {t.__name__}  ({elapsed:.1f}s)")
            test_records.append(record)
        device_elapsed = time.monotonic() - device_start
        print(f"  -> {passed}/{len(tests)} passed in {device_elapsed:.1f}s")
        if timings:
            slowest = max(timings, key=lambda item: item[1])
            print(f"  slowest: {slowest[0]} ({slowest[1]:.1f}s)")
        for note in ctx["notes"]:
            print(f"  note: {note}")
        if args.notify:
            try:
                summary = f"Done: {passed}/{len(tests)} passed" + (
                    f" on {device.label()}" if len(devices) > 1 else "")
                adb.post_test_notification(device.id, summary)
                adb.dismiss_test_notification(device.id)
            except Exception:  # noqa: BLE001 - best effort
                pass

        if not args.no_save:
            previous = results_store.load_last_run(config["model"], config["config_id"], device.id)
            record = results_store.build_record(
                config, package,
                {"restart": args.restart, "keep_tabs": args.keep_tabs,
                 "orientation": args.orientation, "test_filter": args.test,
                 "group": selected_group},
                test_records, device_elapsed,
            )
            diff = results_store.compare(previous, record)
            yaml_path, md_path = results_store.save_run(record, TEST_DESCRIPTIONS)
            if diff["regressions"]:
                print(f"  REGRESSIONS vs last run: {', '.join(diff['regressions'])}")
            if diff["fixes"]:
                print(f"  fixed since last run: {', '.join(diff['fixes'])}")
            if previous is None:
                first = f"  saved (no previous run to compare) -> {os.path.relpath(yaml_path)}"
            else:
                first = f"  saved (compared to {previous['timestamp']}) -> {os.path.relpath(yaml_path)}"
            print(first + f"  [+ {os.path.basename(md_path)}]")

        try:
            adb.keep_awake(device.id, False)
        except Exception:  # noqa: BLE001 - restoring is best effort
            pass
        if saved_state is not None:
            device.restore_orientation(*saved_state)
    print(f"\nTotal: {time.monotonic() - total_start:.1f}s across {len(devices)} device(s)")

    return 0 if overall_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())

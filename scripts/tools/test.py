#!/usr/bin/env python3
"""Run the app's JVM unit-test suite (app/src/test) — the Robolectric/JUnit tests.

The on-device suite is a different thing: see scripts/tests/run.py and AGENTS.md.

    python scripts/tools/test.py                          # whole unit suite
    python scripts/tools/test.py --tests '*SettingsThemeTokensTest'
    python scripts/tools/test.py --build-type agentRelease

Use this instead of calling gradlew directly (AGENTS.md).
"""
from __future__ import annotations

import argparse

import adb


def main() -> int:
    parser = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--build-type", choices=sorted(adb.AGENT_UNIT_TEST_TASKS),
                        default=adb.DEFAULT_BUILD_TYPE,
                        help="Which variant's unit tests to run (default: agentDebug)")
    parser.add_argument("--tests", action="append", metavar="PATTERN",
                        help="Restrict to tests matching a Gradle --tests pattern "
                             "(repeatable), e.g. '*SettingsThemeTokensTest'")
    args = parser.parse_args()

    code = adb.gradle_unit_test(args.build_type, args.tests)
    if code != 0:
        print("Unit tests FAILED.")
        return code
    print("Unit tests passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

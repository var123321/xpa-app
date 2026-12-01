#!/usr/bin/env python3
"""Connect adb to a wireless-debugging device advertised over mDNS.

Usage:  python scripts/tools/connect_wifi.py [IP[:PORT] ...]

With no arguments it discovers `_adb-tls-connect._tcp` services with
`adb mdns services` and tries each endpoint until one connects. Prints the
serial to use for the other tools (adb reports it as `IP:PORT`).
"""
from __future__ import annotations

import subprocess
import sys

import adb


def _mdns_endpoints() -> list[str]:
    out = subprocess.run(
        [adb._get_adb_bin(), "mdns", "services"],
        capture_output=True,
        encoding="utf-8",
        errors="replace",
        timeout=30,
    ).stdout or ""
    hosts = []
    for line in out.splitlines():
        # Columns are tab separated and the service *name* may contain spaces
        # ("adb-... (2)"), so only ever trust the tabs.
        parts = [p.strip() for p in line.split("\t") if p.strip()]
        if len(parts) >= 3 and parts[1] == "_adb-tls-connect._tcp":
            host = parts[-1]
            if host not in hosts:
                hosts.append(host)
    return hosts


def main(argv: list[str]) -> int:
    hosts = argv[1:] or _mdns_endpoints()
    if not hosts:
        print("No _adb-tls-connect._tcp services advertised. Enable Wireless debugging on the phone.")
        return 1
    print("Trying:", ", ".join(hosts))
    for host in hosts:
        if adb.connect(host):
            print("Connected:", host)
            print("Serial:", host)
            return 0
        print("  failed:", host)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
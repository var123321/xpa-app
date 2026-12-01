"""Navigate all devices to a URL via adb.navigate."""
import sys
sys.path.insert(0, "scripts/tools")
import adb

PKG = adb.DEFAULT_PACKAGE
url = sys.argv[1] if len(sys.argv) > 1 else "https://wikipedia.org"
devices = adb.list_devices()
for serial in devices:
    try:
        adb.navigate(serial, PKG, url)
        print(f"{serial}: navigated to {url}")
    except Exception as e:
        print(f"{serial}: error - {e}")

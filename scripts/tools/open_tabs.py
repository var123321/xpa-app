"""Open tab switcher in the Apex browser, then screenshot."""
import sys, time
sys.path.insert(0, "scripts/tools")
import adb

PKG = adb.DEFAULT_PACKAGE
devices = adb.list_devices()
for serial in devices:
    # Bring app to foreground
    adb.launch(serial, PKG)
    time.sleep(2)
    # Open tab switcher via adb
    try:
        adb.open_tab_switcher(serial, PKG)
        print(f"{serial}: opened tab switcher")
    except Exception as e:
        print(f"{serial}: open_tab_switcher error: {e}")
    time.sleep(1)

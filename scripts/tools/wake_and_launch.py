"""Wake up device and unlock."""
import sys, time
sys.path.insert(0, "scripts/tools")
import adb

devices = adb.list_devices()
for serial in devices:
    print(f"Waking {serial}...")
    adb._adb(serial, ["shell", "input", "keyevent", "224"])  # KEYCODE_WAKEUP
    time.sleep(0.5)
    adb._adb(serial, ["shell", "wm", "dismiss-keyguard"])
    time.sleep(0.5)
    # Swipe up just in case
    adb.swipe(serial, 500, 1800, 500, 600, 300)
    time.sleep(1)
    # Launch browser
    adb.launch(serial, adb.DEFAULT_PACKAGE)
    time.sleep(2)
print("Done waking and launching")

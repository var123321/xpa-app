import sys, os
sys.path.insert(0, os.path.dirname(__file__))
import adb

devices = adb.list_devices()
print(f"Connected devices ({len(devices)}): {devices}")
for d in devices:
    try:
        model = adb.device_model(d)
        print(f"  Device {d}: {model}")
    except Exception as e:
        print(f"  Device {d}: error reading model: {e}")

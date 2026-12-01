import subprocess, sys, os
sys.path.insert(0, os.path.dirname(__file__))
import adb

adb_bin = adb._get_adb_bin()
print("Using adb binary:", adb_bin)
subprocess.run([adb_bin, "reconnect"], capture_output=True)
devices = adb.list_devices()
print("Devices after reconnect:", devices)

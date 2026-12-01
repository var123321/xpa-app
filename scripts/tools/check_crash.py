import subprocess, sys, os
sys.path.insert(0, os.path.dirname(__file__))
import adb

devices = adb.list_devices()
if not devices:
    print("No devices found!")
    sys.exit(1)
serial = devices[0]
adb_bin = adb._get_adb_bin()

print(f"Checking device {serial} logcat for crash...")

# Check logcat crash buffer and recent AndroidRuntime errors
cmd = [adb_bin, "-s", serial, "logcat", "-b", "crash", "-d"]
res = subprocess.run(cmd, capture_output=True, text=True, errors="replace")
print("=== CRASH BUFFER ===")
print(res.stdout[-4000:] if len(res.stdout) > 4000 else res.stdout)

cmd2 = [adb_bin, "-s", serial, "logcat", "-d", "-t", "1000"]
res2 = subprocess.run(cmd2, capture_output=True, text=True, errors="replace")
lines = [l for l in res2.stdout.splitlines() if "FATAL" in l or "AndroidRuntime" in l or "apex.browser" in l]
print("=== FILTERED RECENT LOGCAT ===")
print("\n".join(lines[-60:]))

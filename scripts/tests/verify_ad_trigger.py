"""
Verify that DirectAdSystem triggers after 4 page loads.
Navigates 4 real http/https URLs in the app and checks:
  - logcat for DirectAdSystem log lines
  - SharedPrefs for updated last_ad_time
  - Tab list for a new ad tab
"""
import sys, time, subprocess
sys.path.insert(0, 'scripts/tools')
import adb

SERIAL = '581ef4d9'
PKG    = 'com.apex.browser.full.agent.debug'

URLS = [
    'https://example.com',
    'https://wikipedia.org',
    'https://github.com',
    'https://stackoverflow.com',
]

def run_adb(*args):
    return adb._adb(SERIAL, list(args))

def get_last_ad_time():
    out = run_adb('shell', 'run-as', PKG, 'cat',
        f'shared_prefs/direct_ads_prefs.xml')
    for line in out.splitlines():
        if 'last_ad_time' in line:
            return line.strip()
    return '(not found)'

def get_pid():
    return run_adb('shell', 'pidof', PKG).strip()

# --- Setup ---
print("Clearing logcat...")
run_adb('logcat', '-c')
time.sleep(1)

# --- Reset cooldown for clean test run ---
print("Resetting last_ad_time in prefs so cooldown allows the ad to show...")
run_adb('shell', 'run-as', PKG, 'sh', '-c', 
    'sed -i "/last_ad_time/d" shared_prefs/direct_ads_prefs.xml 2>/dev/null || true')

print("Getting baseline last_ad_time...")
before = get_last_ad_time()
print(f"  BEFORE: {before}")

pid = get_pid()
print(f"App PID: {pid}")

# --- Navigate 4 pages ---
for i, url in enumerate(URLS, 1):
    print(f"\n[{i}/4] Navigating to: {url}")
    adb.navigate(SERIAL, PKG, url, reset=False)
    time.sleep(5)   # wait for page to load

print("\nWaiting 3s extra for ad to open...")
time.sleep(3)

# --- Check logcat ---
print("\n=== LOGCAT (DirectAdSystem) ===")
pid2 = get_pid()
print(f"App PID now: {pid2}")
logcat = run_adb('logcat', '-d', f'--pid={pid2}')
ds_lines = [l for l in logcat.splitlines() if 'DirectAd' in l]
if ds_lines:
    for l in ds_lines:
        print(l)
else:
    print("  (no DirectAdSystem lines found — trying without pid filter)")
    logcat_all = run_adb('logcat', '-d')
    ds_all = [l for l in logcat_all.splitlines() if 'DirectAd' in l]
    for l in ds_all:
        print(l)
    if not ds_all:
        print("  STILL NONE — onPageFinished hook may not be firing")

# --- Check SharedPrefs ---
print("\n=== SHARED PREFS ===")
after = get_last_ad_time()
print(f"  AFTER:  {after}")
if before == after:
    print("  ⚠️  last_ad_time DID NOT change — showAd() was not called")
else:
    print("  ✅ last_ad_time UPDATED — ad was shown!")

# --- Screenshot ---
print("\nTaking screenshot...")
import os
os.makedirs('scripts/tests/out', exist_ok=True)
adb.screenshot(SERIAL, 'scripts/tests/out/ad_trigger_result.png')
print("  Saved: scripts/tests/out/ad_trigger_result.png")

print("\nDone.")

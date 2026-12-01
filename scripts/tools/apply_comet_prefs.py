import subprocess
import sys

serial = 'adb-581ef4d9-aHTwdr._adb-tls-connect._tcp'
pkg = 'com.apex.browser.full.agent.debug'

print("Stopping app...")
subprocess.run(f'adb -s "{serial}" shell am force-stop {pkg}', shell=True)

print("Reading prefs...")
cmd = f'adb -s "{serial}" shell "run-as {pkg} cat shared_prefs/{pkg}_preferences.xml"'
output = subprocess.check_output(cmd, shell=True).decode('utf-8', errors='ignore')

output = output.replace('<string name="pref_key_homepage_zine_theme">Paper</string>', '<string name="pref_key_homepage_zine_theme">Comet</string>')
output = output.replace('<string name="pref_key_theme">LIGHT</string>', '<string name="pref_key_theme">DARK</string>')

with open('temp_prefs.xml', 'w', encoding='utf-8') as f:
    f.write(output)

print("Writing updated prefs...")
subprocess.run(f'adb -s "{serial}" push temp_prefs.xml /data/local/tmp/prefs.xml', shell=True, check=True)
subprocess.run(f'adb -s "{serial}" shell "run-as {pkg} cp /data/local/tmp/prefs.xml shared_prefs/{pkg}_preferences.xml"', shell=True, check=True)

print("Removing cached homepage and tab sessions...")
subprocess.run(f'adb -s "{serial}" shell "run-as {pkg} rm -f files/homepage.html files/SESSION_Default files/SESSIONS"', shell=True, check=True)

print("Done resetting preferences to Comet!")

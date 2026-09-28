import os, shutil

apk_dir = r"c:\Users\w\Desktop\browser app\app\build\outputs\apk\slionsFullDownload\debug"
target_apk = r"c:\Users\w\Desktop\browser app\apex-browser-debug.apk"

for r, d, files in os.walk(r"c:\Users\w\Desktop\browser app\app\build\outputs\apk"):
    for f in files:
        if f.endswith(".apk"):
            src = os.path.join(r, f)
            print("Found APK:", src)
            shutil.copy(src, target_apk)
            print("Copied to:", target_apk)

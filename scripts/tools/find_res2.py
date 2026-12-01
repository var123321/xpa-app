import os

for root, dirs, files in os.walk(r"app\src"):
    for f in files:
        if f in ["strings.xml", "styles.xml"] or "ic_launcher" in f or "tv_banner" in f:
            print(os.path.join(root, f))

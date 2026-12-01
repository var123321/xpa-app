import os

for root, dirs, files in os.walk(r"c:\Users\w\Desktop\browser app\app\src"):
    for f in files:
        if f.endswith(".xml"):
            p = os.path.join(root, f)
            with open(p, "r", encoding="utf-8", errors="ignore") as fp:
                c = fp.read()
                if "Theme.App.Black" in c or "tv_banner" in c:
                    print(f"Found in {p}")

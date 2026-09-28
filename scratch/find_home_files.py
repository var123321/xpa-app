import os

root = r"c:\Users\w\Desktop\browser app\app\src\main"
matches = []
for r, d, files in os.walk(root):
    for f in files:
        if "home" in f.lower() or "start" in f.lower() or "dial" in f.lower() or "bookmark" in f.lower() or "grid" in f.lower():
            matches.append(os.path.join(r, f))

for m in sorted(matches):
    print(m)

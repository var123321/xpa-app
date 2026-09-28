import os

path = r"c:\Users\w\Desktop\browser app\app\src\main\java\apex\browser\activity\WebBrowserActivity.kt"
with open(path, "r", encoding="utf-8", errors="ignore") as f:
    lines = f.readlines()
for i, l in enumerate(lines):
    if "executeAction" in l or "R.id.action_" in l:
        print(f"{i+1}: {l.strip()}")
